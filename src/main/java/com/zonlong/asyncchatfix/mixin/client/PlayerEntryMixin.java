package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.SocialPageState;
import com.zonlong.asyncchatfix.client.SocialPageState.Status;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(PlayerEntry.class)
abstract class PlayerEntryMixin {
    @Shadow @Final private UUID id;

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/social/PlayerSocialManager;isBlocked(Ljava/util/UUID;)Z"))
    private boolean asyncChatFix$deferButtons(PlayerSocialManager manager, UUID player) {
        var state = SocialPageState.current();
        return state != null ? state.request(player) != Status.ALLOWED : manager.isBlocked(player);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void asyncChatFix$requestStatus(CallbackInfo ci) {
        // Vanilla skips the button check for the local player and when chat is disabled.
        var state = SocialPageState.current();
        if (state != null) state.request(id);
    }

    @Inject(method = "getStatusComponent", at = @At("HEAD"), cancellable = true)
    private void asyncChatFix$pendingLabel(CallbackInfoReturnable<Component> cir) {
        var state = SocialPageState.current();
        if (state == null) return;
        Status status = state.status(id);
        if (status == Status.WAITING || status == Status.UNAVAILABLE) {
            cir.setReturnValue(Component.translatable(status.translationKey()));
        }
    }

    @Redirect(method = "getStatusComponent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/social/PlayerSocialManager;isBlocked(Ljava/util/UUID;)Z"))
    private boolean asyncChatFix$readStatus(PlayerSocialManager manager, UUID player) {
        var state = SocialPageState.current();
        return state != null ? state.status(player) == Status.BLOCKED : manager.isBlocked(player);
    }
}
