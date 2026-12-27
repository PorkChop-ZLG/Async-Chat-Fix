package com.zonlong.asyncchatfix.mixin.client;

import com.mojang.authlib.GameProfile;
import com.zonlong.asyncchatfix.client.*;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(ChatListener.class)
abstract class ChatListenerMixin implements ChatSessionState {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract long queueSize();
    @Shadow private void handleMessage(MessageSignature signature, BooleanSupplier handler) { throw new AssertionError(); }
    @Shadow private UUID guessChatUUID(Component component) { throw new AssertionError(); }
    @Shadow public abstract void handleSystemMessage(Component component, boolean overlay);

    @Unique private PendingChatQueue acf$queue;

    @Unique private PendingChatQueue acf$pending() {
        if (acf$queue == null) acf$queue = new PendingChatQueue(this::handleMessage);
        return acf$queue;
    }

    @Override public void acf$invalidate() {
        if (acf$queue != null) acf$queue.clear(true);
        BlockListCoordinator.resetSession();
    }

    @Override public void acf$replaceOverlay() {
        if (acf$queue != null) acf$queue.supersedeOverlay();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void acf$collect(CallbackInfo ci) {
        if (acf$queue == null) BlockListCoordinator.tick();
        else BlockListCoordinator.tick(acf$queue::block);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void acf$deliver(CallbackInfo ci) {
        if (acf$queue != null) acf$queue.tick();
    }

    @Redirect(method = "handlePlayerChatMessage", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleMessage(Lnet/minecraft/network/chat/MessageSignature;Ljava/util/function/BooleanSupplier;)V"))
    private void acf$player(ChatListener listener, MessageSignature signature, BooleanSupplier handler,
                            PlayerChatMessage message, GameProfile profile, ChatType.Bound type) {
        if (BlockListCoordinator.online()) acf$pending().submit(message.sender(), signature, handler);
        else handleMessage(signature, handler);
    }

    @Redirect(method = "handleChatMessageError", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleMessage(Lnet/minecraft/network/chat/MessageSignature;Ljava/util/function/BooleanSupplier;)V"))
    private void acf$error(ChatListener listener, MessageSignature signature, BooleanSupplier handler,
                           UUID sender, ChatType.Bound type) {
        if (BlockListCoordinator.online()) acf$pending().submit(sender, null, handler);
        else handleMessage(signature, handler);
    }

    @Inject(method = "handleSystemMessage", at = @At("HEAD"), cancellable = true)
    private void acf$system(Component message, boolean overlay, CallbackInfo ci) {
        if (ChatQueryContext.resumingSystem() || !BlockListCoordinator.online()) return;
        if (overlay) acf$replaceOverlay();
        if (!minecraft.options.hideMatchedNames().get()) return;
        UUID sender = guessChatUUID(message);
        if (sender.equals(net.minecraft.Util.NIL_UUID)) return;
        acf$pending().submitSystem(sender, overlay, () -> handleSystemMessage(message, overlay));
        ci.cancel();
    }

    @Redirect(method = "*",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isBlocked(Ljava/util/UUID;)Z"), require = 3)
    private boolean acf$check(Minecraft client, UUID sender) {
        if (BlockListCoordinator.online() && sender.equals(net.minecraft.Util.NIL_UUID)) {
            return ChatQueryContext.run(sender, false, false,
                () -> ChatQueryContext.check(sender, () -> client.isBlocked(sender)));
        }
        return ChatQueryContext.check(sender, () -> client.isBlocked(sender));
    }

    @Inject(method = "willDelayMessages", at = @At("RETURN"), cancellable = true)
    private void acf$keepOrder(CallbackInfoReturnable<Boolean> cir) {
        if (BlockListCoordinator.online() && queueSize() > 0) cir.setReturnValue(true);
    }

    @Inject(method = "removeFromDelayedMessageQueue", at = @At("HEAD"), cancellable = true)
    private void acf$revoke(MessageSignature signature, CallbackInfoReturnable<Boolean> cir) {
        if (acf$queue != null && acf$queue.revoke(signature)) cir.setReturnValue(true);
    }

    @Inject(method = "clearQueue", at = @At("RETURN"))
    private void acf$clear(CallbackInfo ci) {
        if (acf$queue != null) acf$queue.clear(false);
    }
}

