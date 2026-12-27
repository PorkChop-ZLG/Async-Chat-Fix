package com.zonlong.asyncchatfix;

import com.mojang.authlib.minecraft.UserApiService;
import com.zonlong.asyncchatfix.client.BlockListCoordinator;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class BlockListCoordinatorTest {
    final Thread main = Thread.currentThread();
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    final CountDownLatch release = new CountDownLatch(1);
    final CountDownLatch started = new CountDownLatch(1);
    final List<String> calls = new CopyOnWriteArrayList<>();
    final List<Boolean> answers = new ArrayList<>();
    volatile boolean fail;
    final UserApiService service = (UserApiService) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class[]{UserApiService.class}, (proxy,method,args) -> {
        assertNotSame(main,Thread.currentThread());
        calls.add(args == null ? "refresh" : args[0].equals(a) ? "A" : "B");
        if (fail) throw new IllegalStateException();
        if (args == null) return null;
        started.countDown();
        assertTrue(release.await(5,TimeUnit.SECONDS));
        return args[0].equals(a);
    });

    @AfterEach void stop() { release.countDown(); BlockListCoordinator.stop(); }

    private void poll(int count) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (answers.size() < count && System.nanoTime() < deadline) {
            BlockListCoordinator.tick();
            Thread.sleep(1);
        }
        assertEquals(count,answers.size());
    }

    @Test void cancelQueuedAndShareRunningEvenWhenOldWaiterLeft() throws Exception {
        BlockListCoordinator.start(service);
        Runnable cancel = BlockListCoordinator.query(a, ignored -> fail());
        assertTrue(started.await(3, TimeUnit.SECONDS));
        cancel.run();
        BlockListCoordinator.query(b, ignored -> fail()).run();
        BlockListCoordinator.query(a, answers::add);
        BlockListCoordinator.query(a, answers::add);
        release.countDown();
        poll(2);
        assertEquals(List.of(true,true),answers);
        assertEquals(List.of("refresh","A"),calls);
    }

    @Test void reconnectCannotRaceOldRequestOrPublishOldResult() throws Exception {
        BlockListCoordinator.start(service);
        BlockListCoordinator.query(a, ignored -> fail());
        assertTrue(started.await(3, TimeUnit.SECONDS));
        var next = BlockListCoordinator.start(service);
        BlockListCoordinator.query(b,answers::add);
        assertFalse(next.isDone());
        release.countDown();
        poll(1);
        assertEquals(List.of(false),answers);
        assertEquals(List.of("refresh","A","refresh","B"),calls);
    }

    @Test void exceptionsDoNotPoisonWorker() throws Exception {
        fail = true;
        BlockListCoordinator.start(service);
        BlockListCoordinator.query(a, answers::add);
        poll(1);
        assertNull(answers.getFirst());
        fail = false;
        release.countDown();
        BlockListCoordinator.query(b,answers::add);
        poll(2);
        assertEquals(Boolean.FALSE,answers.getLast());
        BlockListCoordinator.start(UserApiService.OFFLINE);
        assertFalse(BlockListCoordinator.online());
    }
}
