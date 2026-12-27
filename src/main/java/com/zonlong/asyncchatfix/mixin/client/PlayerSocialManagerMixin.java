package com.zonlong.asyncchatfix.mixin.client;

import com.mojang.authlib.minecraft.UserApiService;
import com.zonlong.asyncchatfix.client.BlockListCoordinator;
import com.zonlong.asyncchatfix.client.ChatQueryContext;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(PlayerSocialManager.class)
abstract class PlayerSocialManagerMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract void startOnlineMode();
    @Unique private volatile int acf$epoch;
    @Shadow @Final private UserApiService service;
    @Shadow private CompletableFuture<?> pendingBlockListRefresh;
    @Shadow private boolean onlineMode;

    @Inject(method = "startOnlineMode", at = @At("HEAD"), cancellable = true)
    private void acf$start(CallbackInfo ci) {
        // LAN publication and Realms can start this from outside the render thread.
        if (!minecraft.isSameThread()) {
            int epoch = acf$epoch;
            minecraft.execute(() -> {
                if (epoch == acf$epoch) startOnlineMode();
            });
            ci.cancel();
            return;
        }
        acf$epoch++;
        onlineMode = true;
        pendingBlockListRefresh = BlockListCoordinator.start(service);
        ci.cancel();
    }

    @Inject(method = "stopOnlineMode", at = @At("HEAD"))
    private void acf$stop(CallbackInfo ci) {
        acf$epoch++;
        BlockListCoordinator.stop();
    }

    @Inject(method = "isBlocked", at = @At("HEAD"), cancellable = true)
    private void acf$answer(UUID id, CallbackInfoReturnable<Boolean> cir) {
        Boolean result = ChatQueryContext.consume(id);
        if (result != null) cir.setReturnValue(result);
    }
}
