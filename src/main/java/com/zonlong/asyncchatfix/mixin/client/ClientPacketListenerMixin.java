package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.ChatSessionState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    // At RETURN packets have already been moved off the network thread.
    @Inject(method = {"handleLogin", "handleConfigurationStart"}, at = @At("RETURN"))
    private void acf$newSession(CallbackInfo ci) {
        ((ChatSessionState) Minecraft.getInstance().getChatListener()).acf$invalidate();
    }
}
