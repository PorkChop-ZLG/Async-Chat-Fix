package com.zonlong.asyncchatfix.client;

import net.minecraft.network.chat.MessageSignature;
import java.util.*;
import java.util.function.*;

/** The first queue owns the callback until it is handed to vanilla's delay queue. */
public final class PendingChatQueue {
    private static final int CAPACITY = 256, PER_TICK = 32, MAX_SYSTEM = 64;
    private static final long TIMEOUT = 15_000_000_000L;
    private static final UUID NIL = new UUID(0, 0);

    private final Deque<Entry> waiting = new ArrayDeque<>();
    private final Deque<Entry> system = new ArrayDeque<>();
    private final Map<MessageSignature, List<Entry>> signed = new HashMap<>();
    private final Map<UUID, Set<Entry>> delayed = new HashMap<>();
    private final LongSupplier now;
    private final BiFunction<UUID, Consumer<Boolean>, Runnable> query;
    private final BiConsumer<MessageSignature, BooleanSupplier> deliver;
    private Entry overlay;
    private long generation;

    public PendingChatQueue(BiConsumer<MessageSignature, BooleanSupplier> deliver) {
        this(deliver, System::nanoTime, BlockListCoordinator::query);
    }

    public PendingChatQueue(BiConsumer<MessageSignature, BooleanSupplier> deliver, LongSupplier now,
                            BiFunction<UUID, Consumer<Boolean>, Runnable> query) {
        this.deliver = deliver;
        this.now = now;
        this.query = query;
    }

    private final class Entry {
        final UUID sender;
        final MessageSignature signature;
        final BooleanSupplier handler;
        final long born = now.getAsLong();
        final long session = generation;
        Runnable cancel;
        Boolean blocked;
        boolean ready, consumed;

        Entry(UUID sender, MessageSignature signature, BooleanSupplier handler) {
            this.sender = sender;
            this.signature = signature;
            this.handler = handler;
            if (signature != null) signed.computeIfAbsent(signature, unused -> new ArrayList<>()).add(this);
            if (NIL.equals(sender)) {
                ready = true;
                blocked = false;
            } else {
                cancel = query.apply(sender, this::complete);
            }
        }

        void complete(Boolean value) {
            if (ready || session != generation) return;
            ready = true;
            blocked = now.getAsLong() - born >= TIMEOUT ? null : value;
            cancel = null;
        }

        void hide() {
            ready = true;
            blocked = null;
            if (cancel != null) cancel.run();
            cancel = null;
        }

        boolean accept() {
            if (session != generation || consumed) return false;
            consumed = true;
            Set<Entry> earlier = delayed.get(sender);
            if (earlier != null && earlier.remove(this) && earlier.isEmpty()) delayed.remove(sender);
            if (signature != null) {
                List<Entry> entries = signed.get(signature);
                entries.remove(this);
                if (entries.isEmpty()) signed.remove(signature);
            }
            return ChatQueryContext.run(sender, blocked, false, handler);
        }

        void expire(long time) {
            if (!ready && time - born >= TIMEOUT) hide();
        }
    }

    public void submit(UUID sender, MessageSignature signature, BooleanSupplier handler) {
        if (waiting.size() == CAPACITY) releaseFirst();
        waiting.addLast(new Entry(sender, signature, handler));
    }

    private void releaseFirst() {
        Entry first = waiting.removeFirst();
        if (!first.ready) first.hide();
        deliver.accept(first.signature, first::accept);
        if (!first.consumed && first.session == generation && Boolean.FALSE.equals(first.blocked)) {
            delayed.computeIfAbsent(first.sender, unused -> new HashSet<>()).add(first);
        }
    }

    /** Never expose an earlier queued message after a newer lookup blocked this sender. */
    public void block(UUID sender) {
        Set<Entry> earlier = delayed.remove(sender);
        if (earlier != null) earlier.forEach(Entry::hide);
        for (Entry entry : waiting) if (entry.sender.equals(sender) && entry.ready) entry.hide();
        for (Entry entry : system) if (entry.sender.equals(sender) && entry.ready) entry.hide();
        if (overlay != null && overlay.sender.equals(sender) && overlay.ready) overlay.hide();
    }

    // A pending signature must advance the tracker even if deletion wins the race.
    public boolean revoke(MessageSignature signature) {
        List<Entry> entries = signed.get(signature);
        if (entries == null) return false;
        entries.forEach(Entry::hide);
        return true;
    }

    public void supersedeOverlay() {
        if (overlay != null) overlay.hide();
        overlay = null;
    }

    public void submitSystem(UUID sender, boolean actionBar, Runnable show) {
        Entry entry = new Entry(sender, null, () -> { show.run(); return true; });
        if (actionBar) {
            supersedeOverlay();
            overlay = entry;
        } else {
            if (system.size() == MAX_SYSTEM) system.removeFirst().hide();
            system.addLast(entry);
        }
    }

    private void showSystem(Entry entry) {
        if (entry.blocked != null && entry.session == generation)
            ChatQueryContext.run(entry.sender, entry.blocked, true, entry.handler);
    }

    public void tick() {
        long time = now.getAsLong();
        for (Entry entry : waiting) entry.expire(time);
        for (Entry entry : system) entry.expire(time);
        for (int n = 0; n < PER_TICK && !waiting.isEmpty() && waiting.peekFirst().ready; n++) releaseFirst();
        for (int n = 0; n < PER_TICK && !system.isEmpty() && system.peekFirst().ready; n++)
            showSystem(system.removeFirst());
        if (overlay != null) {
            overlay.expire(time);
            if (overlay.ready) {
                Entry next = overlay;
                overlay = null;
                showSystem(next);
            }
        }
    }

    /** Called after vanilla has consumed its earlier delayed callbacks. */
    public void clear(boolean disconnected) {
        if (disconnected) {
            generation++;
            signed.clear();
            delayed.clear();
        }
        while (!waiting.isEmpty()) {
            Entry entry = waiting.removeFirst();
            entry.hide();
            if (!disconnected) entry.accept();
        }
        system.forEach(Entry::hide);
        system.clear();
        supersedeOverlay();
    }
}
