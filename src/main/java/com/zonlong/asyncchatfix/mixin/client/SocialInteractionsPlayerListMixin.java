package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.SocialPageState;
import com.zonlong.asyncchatfix.client.SocialPageState.Status;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen.Page;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(SocialInteractionsPlayerList.class)
abstract class SocialInteractionsPlayerListMixin {
    @Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
    private void asyncChatFix$pendingSearch(CallbackInfoReturnable<Boolean> cir) {
        // Also covers the anonymous search box narrator, which calls isEmpty independently.
        if (SocialPageState.blockedTabStatus() != null) cir.setReturnValue(false);
    }

    @Inject(method = "addPlayer", at = @At("HEAD"))
    private void asyncChatFix$rejoin(PlayerInfo info, Page page, CallbackInfo ci) {
        var state = SocialPageState.current();
        if (state != null) state.rejoin(info.getProfile().getId());
    }

    @Redirect(method = "addPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/social/PlayerSocialManager;shouldHideMessageFrom(Ljava/util/UUID;)Z"))
    private boolean asyncChatFix$matchesTab(PlayerSocialManager manager, UUID id, PlayerInfo info, Page page) {
        var state = SocialPageState.current();
        if (state == null) return manager.shouldHideMessageFrom(id);
        return page == Page.HIDDEN ? manager.isHidden(id) : state.request(id) == Status.BLOCKED;
    }

    @Inject(method = "removePlayer", at = @At("HEAD"))
    private void asyncChatFix$remove(UUID id, CallbackInfo ci) {
        var state = SocialPageState.current();
        if (state != null) state.remove(id);
    }
}
