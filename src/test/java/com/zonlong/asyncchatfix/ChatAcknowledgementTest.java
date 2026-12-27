package com.zonlong.asyncchatfix;

import io.netty.buffer.Unpooled;
import net.minecraft.commands.arguments.ArgumentSignatures;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.LastSeenMessagesTracker;
import net.minecraft.network.chat.LastSeenMessagesValidator;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ServerboundChatAckPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Protocol boundary tests using Minecraft's actual client tracker and server validator.
 * The synthetic signatures are distinct identifiers. No account or key is involved.
 */
class ChatAcknowledgementTest {
    private static final int WINDOW = LastSeenMessages.LAST_SEEN_MESSAGES_MAX_LENGTH;
    private final LastSeenMessagesTracker client = new LastSeenMessagesTracker(WINDOW);
    private final LastSeenMessagesValidator server = new LastSeenMessagesValidator(WINDOW);

    private static MessageSignature signature(int sequence) {
        return new MessageSignature(ByteBuffer.allocate(MessageSignature.BYTES).putInt(sequence).array());
    }

    private void broadcast(int... sequences) {
        for (int sequence : sequences) {
            server.addPending(signature(sequence));
        }
    }

    private void process(int sequence, boolean shown) {
        assertTrue(client.addPending(signature(sequence), shown));
    }

    private static <T> T roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T packet) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buffer, packet);
            T decoded = codec.decode(buffer);
            assertEquals(0, buffer.readableBytes());
            return decoded;
        } finally {
            buffer.release();
        }
    }

    // Both chat and signed commands use generateAndApplyUpdate. Acceptance of the
    // offset and bit set alone is insufficient: both sides must identify the same messages.
    private BitSet sendUpdate(int expectedOffset, int... expectedSeen) {
        var update = client.generateAndApplyUpdate();
        assertEquals(expectedOffset, update.update().offset());
        assertEquals(0, client.offset());
        var chat = new ServerboundChatPacket("test", Instant.EPOCH, 1, signature(101), update.update());
        var arguments = new ArgumentSignatures(List.of(new ArgumentSignatures.Entry("message", signature(102))));
        var command = new ServerboundChatCommandSignedPacket("say test", Instant.EPOCH, 2, arguments, update.update());
        var chatSeen = roundTrip(ServerboundChatPacket.STREAM_CODEC, chat).lastSeenMessages();
        var commandSeen = roundTrip(ServerboundChatCommandSignedPacket.STREAM_CODEC, command).lastSeenMessages();
        assertEquals(update.update(), chatSeen);
        assertEquals(chatSeen, commandSeen);
        var reconstructed = server.applyUpdate(chatSeen).orElseThrow();
        assertEquals(update.lastSeen(), reconstructed);
        assertEquals(IntStream.of(expectedSeen).mapToObj(ChatAcknowledgementTest::signature).toList(),
                reconstructed.entries());
        return update.update().acknowledged();
    }

    @Test
    void normalMessagesPreserveAllThreePositions() {
        broadcast(1, 2, 3);
        process(1, true);
        process(2, true);
        process(3, true);
        assertEquals(3, sendUpdate(3, 1, 2, 3).cardinality());
    }

    @Test
    void hiddenOrEventCancelledMessageLeavesAnUnseenPosition() {
        broadcast(1, 2, 3);
        process(1, true);
        process(2, false);
        process(3, true);
        var seen = sendUpdate(3, 1, 3);
        assertTrue(seen.get(WINDOW - 3));
        assertFalse(seen.get(WINDOW - 2));
        assertTrue(seen.get(WINDOW - 1));
    }

    @Test
    void unsignedMiddleMessageHasNoPositionOnEitherSide() {
        broadcast(1, 3);
        process(1, true);
        process(3, true);
        assertEquals(2, sendUpdate(2, 1, 3).cardinality());
    }

    @Test
    void removingAnUnprocessedSignedMessageShiftsTheServerViewEvenWhenUpdateIsAccepted() {
        broadcast(1, 2, 3);
        process(1, true);
        client.ignorePending(signature(2));
        // Control: removing the delayed callback entirely skips position 2.
        process(3, true);
        var update = client.generateAndApplyUpdate();
        var reconstructed = server.applyUpdate(update.update()).orElseThrow();
        assertEquals(List.of(signature(1), signature(3)), update.lastSeen().entries());
        assertEquals(List.of(signature(1), signature(2)), reconstructed.entries());
        assertEquals(WINDOW + 1, server.trackedMessagesCount());
    }

    @Test
    void retractionWhileQueryOrVanillaDelayPendingMustKeepItsPlace() {
        broadcast(1, 2, 3);
        process(1, true);
        sendUpdate(1, 1);
        client.ignorePending(signature(2));
        sendUpdate(0, 1);
        // Resolve at the original queue position, never ahead of the first message.
        process(2, false);
        process(3, true);
        sendUpdate(2, 1, 3);
        sendUpdate(0, 1, 3);
        assertEquals(WINDOW, server.trackedMessagesCount());
    }

    @Test
    void retractionBeforeFirstCallbackDoesNotAdvanceOffsetEarly() {
        broadcast(1, 2, 3);
        client.ignorePending(signature(2));
        sendUpdate(0);
        process(1, true);
        process(2, false);
        sendUpdate(2, 1);
        process(3, true);
        sendUpdate(1, 1, 3);
    }

    @Test
    void alreadyDisplayedButUnacknowledgedRetractionClearsOnlyItsBit() {
        broadcast(1, 2, 3);
        process(1, true);
        process(2, true);
        client.ignorePending(signature(2));
        process(3, true);
        assertFalse(sendUpdate(3, 1, 3).get(WINDOW - 2));
    }

    @Test
    void retractionAfterAcknowledgementDoesNotRewriteHistory() {
        broadcast(1, 2, 3);
        process(1, true);
        process(2, true);
        sendUpdate(2, 1, 2);
        client.ignorePending(signature(2));
        process(3, true);
        sendUpdate(1, 1, 2, 3);
    }

    @Test
    void twentyFirstMessageEvictsOnlyTheOldestPosition() {
        for (int i = 1; i <= WINDOW; i++) {
            broadcast(i);
            process(i, true);
        }
        sendUpdate(WINDOW, IntStream.rangeClosed(1, WINDOW).toArray());
        broadcast(WINDOW + 1);
        process(WINDOW + 1, true);
        sendUpdate(1, IntStream.rangeClosed(2, WINDOW + 1).toArray());
    }

    @Test
    void standaloneOffsetAtSixtyFiveRetainsTheWindowForTheNextSignedSend() {
        for (int i = 1; i <= 64; i++) {
            broadcast(i);
            process(i, true);
        }
        assertEquals(64, client.offset());
        broadcast(65);
        process(65, false);
        assertEquals(65, client.offset());
        // Mirror ClientPacketListener's independent acknowledgement, with no seen bits.
        var packet = new ServerboundChatAckPacket(client.getAndClearOffset());
        assertTrue(server.applyOffset(roundTrip(ServerboundChatAckPacket.STREAM_CODEC, packet).offset()));
        assertEquals(WINDOW, server.trackedMessagesCount());
        sendUpdate(0, IntStream.rangeClosed(46, 64).toArray());
    }
}
