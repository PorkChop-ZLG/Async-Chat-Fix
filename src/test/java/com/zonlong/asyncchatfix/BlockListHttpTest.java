package com.zonlong.asyncchatfix;

import com.mojang.authlib.Environment;
import com.mojang.authlib.yggdrasil.YggdrasilUserApiService;
import com.sun.net.httpserver.HttpServer;
import com.zonlong.asyncchatfix.client.BlockListCoordinator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise Authlib itself against loopback. No launcher accounts or external HTTP. */
class BlockListHttpTest {
    private HttpServer server;
    private final UUID sender = UUID.randomUUID();
    private final List<Boolean> results = new ArrayList<>();
    private final AtomicInteger hits = new AtomicInteger();
    private final CountDownLatch release = new CountDownLatch(1);

    private YggdrasilUserApiService fixture(int code, String content, boolean stall) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/privacy/blocklist", exchange -> {
            try (exchange) {
                hits.incrementAndGet();
                if (stall) {
                    try { release.await(10, TimeUnit.SECONDS); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    return;
                }
                byte[] data = content.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(code, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        return new YggdrasilUserApiService("test-only", Proxy.NO_PROXY, new Environment(base, base, "TEST"));
    }

    @AfterEach void close() {
        release.countDown();
        BlockListCoordinator.stop();
        if (server != null) server.stop(0);
    }

    private int collect() throws Exception {
        int ticks = 0;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(9);
        BlockListCoordinator.query(sender, results::add);
        BlockListCoordinator.query(UUID.randomUUID(), results::add);
        while (results.size() < 2 && System.nanoTime() < deadline) {
            BlockListCoordinator.tick();
            ticks++;
            Thread.sleep(10);
        }
        assertEquals(2, results.size());
        return ticks;
    }

    @Test void realReadTimeoutKeepsClientAdvancing() throws Exception {
        var service = fixture(200, "", true);
        BlockListCoordinator.start(service);
        assertTrue(collect() > 20);
        assertEquals(List.of(false, false), results);
        assertEquals(1, hits.get());
    }

    @Test void refusedConnectionUsesAuthlibResult() throws Exception {
        var service = fixture(200, "", false);
        server.stop(0);
        server = null;
        BlockListCoordinator.start(service);
        collect();
        assertEquals(List.of(false, false), results);
    }

    @Test void validEmptyListIsCached() throws Exception {
        var service = fixture(200, "{\"blockedProfiles\":[]}", false);
        BlockListCoordinator.start(service);
        collect();
        assertEquals(List.of(false, false), results);
        assertEquals(1, hits.get());
    }

    @Test void onlyTheListedPlayerIsBlocked() throws Exception {
        var service = fixture(200, "{\"blockedProfiles\":[\"" + sender + "\"]}", false);
        BlockListCoordinator.start(service);
        collect();
        assertEquals(List.of(true, false), results);
        assertEquals(1, hits.get());
    }

    @Test void cooldownSuppressesQueriesButNotAnotherLoginAfter401() throws Exception {
        var service = fixture(401, "{}", false);
        BlockListCoordinator.start(service);
        collect();
        assertEquals(1, hits.get());
        results.clear();
        BlockListCoordinator.start(service);
        collect();
        assertEquals(List.of(false, false), results);
        assertEquals(2, hits.get());
    }
}
