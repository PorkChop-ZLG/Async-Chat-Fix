package com.zonlong.asyncchatfix;

import com.zonlong.asyncchatfix.client.ChatQueryContext;
import com.zonlong.asyncchatfix.client.PendingChatQueue;
import net.minecraft.network.chat.MessageSignature;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.function.*;
import static org.junit.jupiter.api.Assertions.*;

class PendingChatQueueTest {
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    final List<Consumer<Boolean>> answers = new ArrayList<>();
    final List<String> history = new ArrayList<>();
    final Deque<BooleanSupplier> delayed = new ArrayDeque<>();
    long time;
    int cancelled;
    boolean delay;

    final PendingChatQueue queue = new PendingChatQueue((signature, callback) -> {
        if (delay || !delayed.isEmpty()) delayed.add(callback);
        else callback.getAsBoolean();
    }, () -> time, (id, callback) -> {
        answers.add(callback);
        return () -> cancelled++;
    });

    private void send(UUID sender, String name, MessageSignature signature) {
        queue.submit(sender, signature, () -> {
            boolean blocked = ChatQueryContext.check(sender, () -> {
                Boolean result = ChatQueryContext.consume(sender);
                assertNotNull(result, "No synchronous fallback");
                return result;
            });
            history.add(name + (blocked ? "-" : "+"));
            return !blocked;
        });
    }

    @Test void fifoAcrossBothQueuesAndManualDrain() {
        delay = true;
        send(a,"A",null);
        send(b,"B",null);
        answers.get(1).accept(false);
        queue.tick();
        assertTrue(delayed.isEmpty());
        answers.getFirst().accept(true);
        queue.tick();
        delay = false;
        send(new UUID(0,0),"C",null);
        queue.tick();
        assertEquals(3, delayed.size());
        delayed.forEach(BooleanSupplier::getAsBoolean);
        delayed.forEach(BooleanSupplier::getAsBoolean);
        assertEquals(List.of("A-","B+","C+"), history);
    }

    @Test void revokeWhileWaitingReadyAndAlreadyTransferred() {
        var signature = new MessageSignature(new byte[256]);
        for (int phase = 0; phase < 3; phase++) {
            delay = true;
            send(a, "B", signature);
            if (phase > 0) answers.getLast().accept(false);
            if (phase == 2) queue.tick();
            assertTrue(queue.revoke(signature));
            answers.getLast().accept(false);
            queue.tick();
            assertFalse(delayed.remove().getAsBoolean());
            assertFalse(queue.revoke(signature));
        }
        assertEquals(List.of("B-","B-","B-"), history);
    }

    @Test void deadlinesArePerMessageAndLateResultsCannotResurrect() {
        send(a,"A",null);
        time = 1_000_000_000L;
        send(a,"B",null);
        time = 15_000_000_000L;
        queue.tick();
        assertEquals(List.of("A-"), history);
        assertEquals(1, cancelled);
        answers.forEach(callback -> callback.accept(false));
        queue.tick();
        assertEquals(List.of("A-", "B+"), history);
    }

    @Test void clearFlushesHiddenButDisconnectInvalidatesBothQueues() {
        send(a,"cleared",null);
        queue.clear(false);
        delay = true;
        send(a,"old",null);
        answers.getLast().accept(false);
        queue.tick();
        send(a,"waiting",null);
        queue.clear(true);
        answers.forEach(callback -> callback.accept(false));
        delayed.remove().getAsBoolean();
        queue.tick();
        assertEquals(List.of("cleared-"), history);
    }

    @Test void boundsAndBudgetUnderLoad() {
        for (int i=0; i<257; i++) send(new UUID(0,i+1), Integer.toString(i),null);
        assertEquals(List.of("0-"),history);
        assertEquals(1,cancelled);
        answers.forEach(callback -> callback.accept(false));
        for (int tick=1; tick<=8; tick++) {
            queue.tick();
            assertEquals(tick*32+1,history.size());
        }
        for (int i=1; i<=256; i++) assertEquals(i+"+",history.get(i));
    }

    @Test void newerBlockedResultOverridesOldDelayedPermission() {
        delay = true;
        send(a,"old",null);
        answers.getFirst().accept(false);
        queue.tick();
        queue.block(a);
        assertFalse(delayed.remove().getAsBoolean());
        assertEquals(List.of("old-"), history);
    }

    @Test void replacedActionBarAndExpiredSystemMessagesStayHidden() {
        queue.submitSystem(a, true, () -> fail("old overlay"));
        queue.submitSystem(b, true, () -> history.add("new"));
        queue.submitSystem(a, false, () -> fail("stale"));
        answers.get(1).accept(false);
        answers.get(0).accept(false);
        queue.tick();
        time = 16_000_000_000L;
        answers.get(2).accept(false);
        queue.tick();
        assertEquals(List.of("new"),history);
    }
}
