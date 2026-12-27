package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.ChatSessionState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.ChatListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow public abstract ChatListener getChatListener();

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
    private void acf$disconnect(CallbackInfo ci) {
        ((ChatSessionState) getChatListener()).acf$invalidate();
    }
}
