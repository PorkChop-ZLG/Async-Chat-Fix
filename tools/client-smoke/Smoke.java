package lab.asyncchat;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Test-only client. This source set is never included in the release. */
@Mod("async_chat_smoke")
public final class Smoke {
    private static final long BASE = System.nanoTime();
    private static final AtomicInteger inService = new AtomicInteger(), peak = new AtomicInteger();
    private static final AtomicBoolean slow = new AtomicBoolean();
    private static final AtomicInteger calls = new AtomicInteger();
    private static volatile int waitMillis = 2000;
    private int panelCalls;
    private long panelStart;
    private Object oldConnection;
    private boolean configScreen;
    private static volatile long slowStart, slowEnd, prefetch;
    private static volatile boolean block;
    private long connected, warmupStart, sent, frame, previous, maxFrame, maxTick;
    private int drawing, total, framesDuringDelay;
    private boolean opened, closed, sentBlocked, sentLast, replay;
    private int phase;
    private final List<String> extras = new ArrayList<>();
    private final List<String> delivered = new ArrayList<>();

    public Smoke() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        NeoForge.EVENT_BUS.addListener(this::receive);
        log("probe-installed");
    }

    private static long now() { return (System.nanoTime() - BASE) / 1_000_000L; }
    private static void log(String msg) {
        System.out.println("ACF-LAB " + now() + " " + Thread.currentThread().getName() + " " + msg);
    }

    public static UserApiService testService() {
        return (UserApiService) Proxy.newProxyInstance(UserApiService.class.getClassLoader(),
                new Class<?>[] { UserApiService.class }, (proxy, method, args) -> {
            switch (method.getName()) {
                case "refreshBlockList" -> { prefetch = now(); log("prefetch"); return null; }
                case "isBlockedPlayer" -> {
                    if (new UUID(0L, 0L).equals(args[0])) return false;
                    calls.incrementAndGet();
                    peak.accumulateAndGet(inService.incrementAndGet(), Math::max);
                    try {
                        if (slow.compareAndSet(true, false)) {
                            slowStart = now();
                            log("slow-query-start");
                            Thread.sleep(waitMillis);
                            slowEnd = now();
                            log("slow-query-end");
                        }
                        return block;
                    } finally {
                        inService.decrementAndGet();
                    }
                }
                case "equals" -> { return proxy == args[0]; }
                case "hashCode" -> { return System.identityHashCode(proxy); }
                default -> { return method.invoke(UserApiService.OFFLINE, args); }
            }
        });
    }

    private void receive(ClientChatReceivedEvent.Player event) {
        String token = event.getPlayerChatMessage().signedContent();
        if (token.startsWith("extra_") || token.equals("acf_reconfigure")) extras.add(token);
        if (List.of("acf_one","acf_two","acf_blocked","acf_last").contains(token)) {
            delivered.add(token);
            log("delivered=" + token + " elapsed=" + (now()-sent));
        }
    }

    private void render(RenderFrameEvent.Post event) {
        long time = now();
        // A modpack can stall during login after the first world tick.
        // Wait for rendered frames before starting the chat measurement.
        if (connected != 0 && sent == 0 && (warmupStart == 0 || time - frame > 500)) {
            warmupStart = time;
        }
        if (sent != 0) {
            total++;
            if (frame != 0) maxFrame = Math.max(maxFrame, time-frame);
            if (slowStart > 0 && slowEnd == 0) framesDuringDelay++;
            if (Minecraft.getInstance().screen instanceof SocialInteractionsScreen) drawing++;
        }
        frame = time;
    }

    private void send(Minecraft mc, String token) {
        if (!replay) {
            mc.getConnection().sendChat(token);
            return;
        }
        var player = new GameProfile(new UUID(0, 17), "LabPeer");
        var display = ChatType.DEFAULT_CHAT_DECORATION;
        var type = new ChatType.Bound(Holder.direct(new ChatType(display, display)),
                Component.literal(player.getName()), Optional.empty());
        mc.getChatListener().handlePlayerChatMessage(
                PlayerChatMessage.unsigned(player.getId(), token), player, type);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        long time = now();
        if (phase >= 10) {
            lifecycle(mc,time);
            return;
        }
        if (!replay && (mc.player == null || mc.level == null || mc.getConnection() == null)) {
            if (Boolean.getBoolean("acf.lab.allowReplay") && prefetch > 0 &&
                    time-prefetch > 15000 && connected == 0 && mc.getConnection() == null) {
                log("PACK-DISCONNECTED switching-to-local-chat-replay screen=" + mc.screen);
                replay = true;
                mc.getPlayerSocialManager().startOnlineMode();
            } else if (time > 200000 || connected > 0) {
                log("no-connection screen=" + mc.screen);
                mc.stop();
            }
            return;
        }
        if (connected == 0) {
            connected = time;
            log(replay ? "local-chat-replay" : "world-connected");
        }
        if (sent == 0) {
            if (time - connected > 60000) {
                log("render-warmup-timeout");
                mc.stop();
                return;
            }
            if (warmupStart == 0 || time - frame > 500 || time - warmupStart < 5000 ||
                    (mc.screen != null && time - connected < 11000)) return;
            log("render-warmup ms=" + (time - warmupStart));
            sent = time;
            frame = time; // Exclude time before the first send, including a partial frame.
            previous = time;
            slow.set(true);
            log("send-first");
            send(mc, "acf_one");
            send(mc, "acf_two");
            return;
        }
        maxTick = Math.max(maxTick, time-previous);
        previous = time;
        long elapsed = time - sent;
        if (!replay && !opened && elapsed > 400 && slowStart > 0) {
            opened = true;
            mc.setScreen(new SocialInteractionsScreen());
            log("social-open ms=" + (now()-time));
        }
        if (!replay && !closed && elapsed > 3200) {
            closed = true;
            mc.setScreen(null);
            log("social-close");
        }
        if (!sentBlocked && elapsed > 3700) {
            sentBlocked = true;
            block = true;
            send(mc, "acf_blocked");
        }
        if (!sentLast && elapsed > 4800) {
            sentLast = true;
            block = false;
            send(mc, "acf_last");
        }
        if (elapsed > 6500) {
            if (phase != 0) {
                extended(mc, elapsed);
                return;
            }
            log("summary frames=" + total + " maxFrameMs=" + maxFrame + " maxTickMs=" + maxTick +
                    " framesDuringSlow=" + framesDuringDelay + " panelFrames=" + drawing + " peak=" + peak.get() +
                    " queryMs=" + (slowEnd-slowStart) + " messages=" + delivered);
            if (Boolean.getBoolean("acf.lab.lifecycle")) {
                phase = 10;
                oldConnection = mc.getConnection();
                slow.set(true);
                mc.getConnection().sendChat("acf_reconfigure");
            } else if (!Boolean.getBoolean("acf.lab.extended")) mc.stop();
            else {
                phase = 1;
                mc.setScreen(new SocialInteractionsScreen());
            }
        }
    }

    private void lifecycle(Minecraft mc, long time) {
        if (time-sent > 180000) {
            log("lifecycle-timeout phase=" + phase);
            mc.stop();
            return;
        }
        if (phase == 10) {
            if (mc.player == null || mc.getConnection() == null) configScreen = true;
            if (mc.getConnection() == null || mc.getConnection() == oldConnection || mc.player == null ||
                mc.screen != null || time-sent < 10500) return;
            log("rejoined configScreen=" + configScreen + " oldMessages=" + extras);
            mc.getConnection().sendChat("extra_after_config");
            phase++;
        } else if (phase == 11 && time-sent > 12500) {
            mc.setScreen(new SocialInteractionsScreen());
            panelStart = time;
            phase++;
        } else if (phase == 12 && time-panelStart > 1500) {
            panelCalls = calls.get();
            log("panel-idle-start calls=" + panelCalls);
            phase++;
        } else if (phase == 13 && time-panelStart > 122500) {
            log("panel-idle-end calls=" + calls.get() + " gap=" + (time-panelStart));
            if (!(mc.screen instanceof SocialInteractionsScreen) || panelCalls != calls.get()) {
                log("panel-idle-failed");
                mc.stop();
                return;
            }
            mc.setScreen(null);
            waitMillis = 16500;
            slow.set(true);
            mc.getConnection().sendChat("extra_timeout");
            phase++;
        } else if (phase == 14 && time-panelStart > 140500) {
            mc.getConnection().sendChat("extra_recovery");
            phase++;
        } else if (phase == 15 && time-panelStart > 142000) {
            boolean ok = extras.equals(List.of("extra_after_config", "extra_recovery")) && peak.get() == 1;
            log((ok ? "lifecycle-pass " : "lifecycle-fail ") + extras + " peak=" + peak.get());
            mc.stop();
            phase++;
        }
    }

    private static void tab(Minecraft mc, int index) {
        List<Button> buttons = mc.screen.children().stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(b -> b.getY() == 45)
            .sorted(java.util.Comparator.comparingInt(Button::getX)).toList();
        buttons.get(index).onPress();
        log("tab=" + index);
    }

    private void extended(Minecraft mc, long elapsed) {
        var chat = mc.getChatListener();
        if (phase == 1 && elapsed > 7200) {
            tab(mc, 2);
            for (var widget : mc.screen.children()) if (widget instanceof EditBox edit) edit.setValue("Async");
            phase++;
        } else if (phase == 2 && elapsed > 7900) {
            tab(mc, 0);
            phase++;
        } else if (phase == 3 && elapsed > 8500) {
            mc.setScreen(null);
            replay = true; // inject unsigned fixtures into the real ChatListener only
            send(mc, "extra_clear");
            mc.gui.getChat().clearMessages(false);
            send(mc, "extra_initial");
            phase++;
        } else if (phase == 4 && elapsed > 9100) {
            chat.setMessageDelay(6);
            send(mc, "extra_first");
            send(mc, "extra_second");
            phase++;
        } else if (phase == 5 && elapsed > 9750) {
            if (chat.queueSize() == 2) chat.acceptNextDelayedMessage();
            log("after-click=" + extras + " remaining=" + chat.queueSize());
            boolean ok = extras.equals(List.of("extra_initial","extra_first")) && chat.queueSize() == 1;
            chat.setMessageDelay(0);
            ok &= extras.equals(List.of("extra_initial","extra_first","extra_second"));
            log((ok ? "extended-pass " : "extended-fail ") + extras);
            mc.stop();
            phase++;
        }
    }
}
