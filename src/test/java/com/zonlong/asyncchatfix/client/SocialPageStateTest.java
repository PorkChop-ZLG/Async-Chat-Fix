package com.zonlong.asyncchatfix.client;

import com.zonlong.asyncchatfix.client.SocialPageState.Status;
import com.mojang.authlib.minecraft.UserApiService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class SocialPageStateTest {
    private final List<Consumer<Boolean>> callbacks = new ArrayList<>();
    private int cancelled;
    private final SocialPageState page = new SocialPageState((id, result) -> {
        callbacks.add(result);
        return () -> cancelled++;
    });

    @Test
    void statusReadsArePassiveAndResultsAreBatched() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        page.request(a);
        page.request(b);
        assertFalse(page.tick(0));
        assertEquals(Status.WAITING, page.incomplete());
        for (int i = 0; i < 500; i++) {
            assertEquals(Status.WAITING, page.request(a));
            assertEquals(Status.WAITING, page.status(b));
        }
        callbacks.get(0).accept(true);
        callbacks.get(1).accept(false);
        assertTrue(page.tick(1));
        assertNull(page.incomplete());
        assertEquals(Status.BLOCKED, page.status(a));
        assertEquals(Status.ALLOWED, page.status(b));
        for (int i = 0; i < 2500; i++) assertFalse(page.tick(i * 50L));
        assertEquals(2, callbacks.size());
    }

    @Test
    void staleResultCannotResolveNewSubscription() {
        UUID id = UUID.randomUUID();
        page.request(id);
        page.tick(0);
        page.remove(id);
        assertEquals(Status.LEFT, page.request(id));
        page.rejoin(id);
        page.tick(1);
        callbacks.getFirst().accept(false);
        assertEquals(Status.WAITING, page.status(id));
        page.clear();
        callbacks.getLast().accept(true);
        assertEquals(2, cancelled);
        assertFalse(page.tick(2));
        assertNull(page.incomplete());
    }

    @Test
    void unavailableDoesNotAutoRetry() {
        UUID id = UUID.randomUUID();
        page.request(id);
        page.tick(0);
        assertFalse(page.tick(14_999));
        assertTrue(page.tick(15_000));
        callbacks.getFirst().accept(false);
        assertEquals(Status.UNAVAILABLE, page.request(id));
        assertEquals(Status.UNAVAILABLE, page.incomplete());
        assertEquals(1, cancelled);
        assertFalse(page.tick(150_000));
        assertEquals(1, callbacks.size());
    }

    @Test
    void batchesLargeListsWithoutIssuingRequestsOnRender() {
        for (int i = 1; i <= 500; i++) page.request(new UUID(0, i));
        assertTrue(callbacks.isEmpty());
        page.tick(0);
        assertEquals(32, callbacks.size());
        callbacks.getFirst().accept(null);
        assertTrue(page.tick(1));
        assertEquals(33, callbacks.size());
        assertEquals(Status.UNAVAILABLE, page.status(new UUID(0, 1)));
        page.clear();
        assertEquals(32, cancelled);
        assertFalse(page.tick(2));
    }

    @Test
    void synchronousCompletionIsHandledOnce() {
        var immediate = new SocialPageState((id, callback) -> {
            callback.accept(true);
            callback.accept(false);
            return () -> fail("completed request should not be cancelled");
        });
        UUID id = UUID.randomUUID();
        immediate.request(id);
        assertTrue(immediate.tick(0));
        assertEquals(Status.BLOCKED, immediate.status(id));
        assertNull(immediate.incomplete());
        immediate.clear();
    }

    @Test
    void closingPageDoesNotCancelChatWaitingOnSameQuery() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var calls = new AtomicInteger();
        var worker = new AtomicReference<Thread>();
        UserApiService service = (UserApiService) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{UserApiService.class}, (proxy, method, args) -> {
                    if (method.getName().equals("refreshBlockList")) return null;
                    if (!method.getName().equals("isBlockedPlayer")) throw new AssertionError(method.getName());
                    calls.incrementAndGet();
                    worker.set(Thread.currentThread());
                    started.countDown();
                    return release.await(5, TimeUnit.SECONDS);
                });
        try {
            BlockListCoordinator.start(service);
            var current = SocialPageState.open(true);
            var id = UUID.randomUUID();
            current.request(id);
            current.tick(0);
            assertTrue(started.await(3, TimeUnit.SECONDS));
            assertNotSame(Thread.currentThread(), worker.get());
            assertEquals(Status.WAITING, SocialPageState.blockedTabStatus());
            var chat = new AtomicReference<Boolean>();
            BlockListCoordinator.query(id, chat::set);
            SocialPageState.reset();
            assertNull(SocialPageState.current());
            release.countDown();
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (chat.get() == null && System.nanoTime() < until) {
                BlockListCoordinator.tick();
                Thread.sleep(1);
            }
            assertEquals(Boolean.TRUE, chat.get());
            assertEquals(1, calls.get());
            assertFalse(current.tick(10));
        } finally {
            release.countDown();
            BlockListCoordinator.stop();
        }
    }
}
