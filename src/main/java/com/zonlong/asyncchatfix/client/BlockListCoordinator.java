package com.zonlong.asyncchatfix.client;

import com.mojang.authlib.minecraft.UserApiService;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * One client, one serial worker. Only the client thread touches the subscriptions.
 * A worker gets the service and UUID but never a reference to a message or screen.
 */
public final class BlockListCoordinator {
    private static final int MAX_QUERIES = 384;
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(MAX_QUERIES + 2), task -> {
            Thread thread = new Thread(task, "Async Chat Fix - block list");
            thread.setDaemon(true);
            return thread;
        });

    private static UserApiService current;
    private static final Map<UUID, Request> requests = new LinkedHashMap<>();
    private static Refresh refresh;

    private static final class Request {
        final Work work;
        final List<Consumer<Boolean>> listeners = new ArrayList<>();
        Request(Work work) { this.work = work; }
    }

    private record Work(UserApiService service, UUID id, CompletableFuture<Boolean> result) implements Runnable {
        @Override public void run() {
            try {
                result.complete(service.isBlockedPlayer(id));
            } catch (RuntimeException error) {
                result.complete(null);
            }
        }
    }

    private record Refresh(UserApiService service, CompletableFuture<Void> done) implements Runnable {
        @Override public void run() {
            try {
                service.refreshBlockList();
            } catch (RuntimeException ignored) {
                // A failed prefetch must not poison later lookups or the next login.
            } finally {
                done.complete(null);
            }
        }
    }

    private BlockListCoordinator() {}

    public static boolean online() { return current != null; }

    public static CompletableFuture<Void> start(UserApiService service) {
        stop();
        if (service == UserApiService.OFFLINE) return CompletableFuture.completedFuture(null);
        current = service;
        refresh = new Refresh(service, new CompletableFuture<>());
        try {
            WORKER.execute(refresh);
        } catch (RejectedExecutionException ignored) {
            refresh.done.complete(null);
        }
        return refresh.done;
    }

    public static void stop() {
        resetSession();
        current = null;
        if (refresh != null && WORKER.remove(refresh)) refresh.done.complete(null);
        refresh = null;
    }

    public static void resetSession() {
        SocialPageState.reset();
        for (Request request : requests.values()) WORKER.remove(request.work);
        requests.clear();
    }

    /** Null means a local failure, not the false returned by Authlib during a cooldown. */
    public static Runnable query(UUID id, Consumer<Boolean> listener) {
        Request request = requests.get(id);
        if (request == null) {
            if (!online() || requests.size() >= MAX_QUERIES) {
                listener.accept(null);
                return () -> {};
            }
            Work work = new Work(current, id, new CompletableFuture<>());
            try {
                WORKER.execute(work);
            } catch (RejectedExecutionException ignored) {
                listener.accept(null);
                return () -> {};
            }
            request = new Request(work);
            requests.put(id, request);
        }
        Request subscribed = request;
        subscribed.listeners.add(listener);
        return () -> {
            subscribed.listeners.remove(listener);
            // A running request stays shareable until it actually returns.
            if (subscribed.listeners.isEmpty() && WORKER.remove(subscribed.work)) requests.remove(id, subscribed);
        };
    }

    public static void tick() {
        tick(ignored -> {});
    }

    public static void tick(Consumer<UUID> newlyBlocked) {
        // Poll completed futures instead of enqueuing unbounded client-thread tasks.
        if (requests.isEmpty()) return;
        for (Request request : List.copyOf(requests.values())) {
            Work work = request.work;
            if (!work.result.isDone() || !requests.remove(work.id, request)) continue;
            Boolean result = work.result.getNow(null);
            if (Boolean.TRUE.equals(result)) newlyBlocked.accept(work.id);
            for (var listener : List.copyOf(request.listeners)) listener.accept(result);
            request.listeners.clear();
        }
    }
}
