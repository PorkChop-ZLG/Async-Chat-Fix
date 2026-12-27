package com.zonlong.asyncchatfix.client;

import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Scope a single answer to the Minecraft.isBlocked call inside one vanilla callback. */
public final class ChatQueryContext {
    private static final ThreadLocal<ChatQueryContext> CURRENT = new ThreadLocal<>();
    private final UUID sender;
    private final Boolean blocked;
    private boolean enteringSystem;
    private boolean checking;
    private boolean used;

    private ChatQueryContext(UUID sender, Boolean blocked, boolean system) {
        this.sender = sender;
        this.blocked = blocked;
        enteringSystem = system;
    }

    public static boolean run(UUID id, Boolean blocked, boolean system, BooleanSupplier handler) {
        var previous = CURRENT.get();
        CURRENT.set(new ChatQueryContext(id, blocked, system));
        try {
            return handler.getAsBoolean();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static boolean resumingSystem() {
        var ctx = CURRENT.get();
        if (ctx == null || !ctx.enteringSystem) return false;
        ctx.enteringSystem = false;
        return true;
    }

    public static boolean check(UUID id, BooleanSupplier original) {
        var ctx = CURRENT.get();
        if (ctx == null || ctx.used) return original.getAsBoolean();
        ctx.used = true;
        // A forced hide also applies when vanilla would exempt the local player.
        if (ctx.blocked == null || !ctx.sender.equals(id)) return true;
        ctx.checking = true;
        try {
            return original.getAsBoolean();
        } finally {
            ctx.checking = false;
        }
    }

    public static Boolean consume(UUID id) {
        var ctx = CURRENT.get();
        if (ctx == null || !ctx.checking || !ctx.sender.equals(id)) return null;
        ctx.checking = false;
        return ctx.blocked;
    }
}
