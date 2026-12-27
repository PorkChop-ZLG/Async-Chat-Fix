package com.zonlong.asyncchatfix;

import com.zonlong.asyncchatfix.client.ChatQueryContext;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatQueryContextTest {
    @Test void resultIsConsumedOnceAndNestedExceptionsRestoreOuterScope() {
        UUID id = UUID.randomUUID();
        ChatQueryContext.run(id,true,false, () -> {
            assertNull(ChatQueryContext.consume(id));
            assertThrows(IllegalArgumentException.class, () ->
                    ChatQueryContext.run(id,false,false, () -> { throw new IllegalArgumentException(); }));
            assertTrue(ChatQueryContext.check(id, () -> {
                assertNull(ChatQueryContext.consume(UUID.randomUUID()));
                assertEquals(Boolean.TRUE, ChatQueryContext.consume(id));
                assertNull(ChatQueryContext.consume(id));
                return true;
            }));
            return false;
        });
        assertNull(ChatQueryContext.consume(id));
    }

    @Test void nullMeansHiddenEvenIfVanillaWouldExemptLocalUser() {
        UUID id = UUID.randomUUID();
        assertTrue(ChatQueryContext.run(id,null,false, () ->
                ChatQueryContext.check(id, () -> fail("exemption should not override timeout"))));
    }
}
