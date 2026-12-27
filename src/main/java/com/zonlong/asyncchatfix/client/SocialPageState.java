package com.zonlong.asyncchatfix.client;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** Client-thread only. Never used to authorize a chat message. */
public final class SocialPageState {
    public enum Status {
        WAITING, BLOCKED, ALLOWED, UNAVAILABLE, LEFT;

        public String translationKey() {
            return this == WAITING ? "async_chat_fix.checking" : "async_chat_fix.unavailable";
        }
    }

    private static final int MAX_ENTRIES = 4096;
    private static final int BATCH = 32;
    private static final long TIMEOUT_MS = 15_000;
    private static SocialPageState active;

    private final BiFunction<UUID, Consumer<Boolean>, Runnable> query;
    private final Map<UUID, Status> results = new HashMap<>();
    private final ArrayDeque<UUID> queued = new ArrayDeque<>();
    private final Map<UUID, Request> running = new HashMap<>();
    private boolean refresh;
    private boolean unavailable;
    private boolean blockedTab;

    private static final class Request {
        final long start;
        Runnable cancel;

        Request(long start) {
            this.start = start;
        }
    }

    SocialPageState(BiFunction<UUID, Consumer<Boolean>, Runnable> query) {
        this.query = query;
    }

    public static SocialPageState open(boolean blockedTab) {
        reset();
        if (BlockListCoordinator.online()) {
            active = new SocialPageState(BlockListCoordinator::query);
            active.blockedTab = blockedTab;
        }
        return active;
    }

    public static SocialPageState current() {
        return active;
    }

    public static Status blockedTabStatus() {
        return active != null && active.blockedTab ? active.incomplete() : null;
    }

    public static void reset() {
        var old = active;
        active = null;
        if (old != null) old.clear();
    }

    public Status status(UUID id) {
        return results.getOrDefault(id, Status.UNAVAILABLE);
    }

    public Status request(UUID id) {
        Status existing = results.get(id);
        if (existing != null) return existing;
        if (results.size() >= MAX_ENTRIES) {
            unavailable = true;
            return Status.UNAVAILABLE;
        }
        results.put(id, Status.WAITING);
        queued.addLast(id);
        return Status.WAITING;
    }

    /** Used only for the blocked tab. Null means the usual vanilla empty state is valid. */
    public Status incomplete() {
        if (!queued.isEmpty() || !running.isEmpty()) return Status.WAITING;
        return unavailable ? Status.UNAVAILABLE : null;
    }

    public boolean tick(long now) {
        // Only a bounded number of outstanding subscriptions, even on a large server.
        for (var it = running.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Request task = entry.getValue();
            if (now - task.start >= TIMEOUT_MS) {
                UUID id = entry.getKey();
                it.remove();
                finish(id, null);
                task.cancel.run();
            }
        }
        int capacity = BATCH - running.size();
        while (capacity-- > 0 && !queued.isEmpty()) {
            UUID id = queued.removeFirst();
            Request task = new Request(now);
            running.put(id, task);
            task.cancel = query.apply(id, blocked -> {
                if (running.remove(id, task)) finish(id, blocked);
            });
        }
        boolean changed = refresh;
        refresh = false;
        return changed;
    }

    private void finish(UUID id, Boolean blocked) {
        Status result = blocked == null ? Status.UNAVAILABLE : blocked ? Status.BLOCKED : Status.ALLOWED;
        results.put(id, result);
        unavailable |= result == Status.UNAVAILABLE;
        refresh = true;
    }

    public void remove(UUID id) {
        queued.remove(id);
        Request task = running.remove(id);
        if (task != null) task.cancel.run();
        // Vanilla leaves an offline row visible. Don't restart its cancelled query
        // when rebuilding entries from the chat log after another result arrives.
        Status old = results.get(id);
        if (old == Status.WAITING || old == Status.UNAVAILABLE) results.put(id, Status.LEFT);
        if (old == Status.UNAVAILABLE) {
            unavailable = results.containsValue(Status.UNAVAILABLE);
        }
    }

    public void rejoin(UUID id) {
        if (results.remove(id, Status.LEFT)) request(id);
    }

    void clear() {
        queued.clear();
        results.clear();
        var pending = running.values().toArray(Request[]::new);
        running.clear();
        for (Request task : pending) task.cancel.run();
        refresh = false;
        unavailable = false;
    }
}
