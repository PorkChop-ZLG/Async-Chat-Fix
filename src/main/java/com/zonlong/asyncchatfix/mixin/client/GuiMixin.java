package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.ChatSessionState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
    @Shadow @Final private Minecraft minecraft;

    // /title actionbar and record notifications bypass ChatListener.
    @Inject(method = "setOverlayMessage", at = @At("HEAD"))
    private void acf$replaceOverlay(CallbackInfo ci) {
        if (minecraft.getChatListener() instanceof ChatSessionState state) state.acf$replaceOverlay();
    }
}
