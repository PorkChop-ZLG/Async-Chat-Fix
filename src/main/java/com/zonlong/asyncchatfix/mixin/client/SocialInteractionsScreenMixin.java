package com.zonlong.asyncchatfix.mixin.client;

import com.zonlong.asyncchatfix.client.SocialPageState;
import com.zonlong.asyncchatfix.client.SocialPageState.Status;
import net.minecraft.Util;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen.Page;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;
import java.util.function.Predicate;

@Mixin(SocialInteractionsScreen.class)
abstract class SocialInteractionsScreenMixin extends Screen {
    @Shadow private Page page;
    @Shadow SocialInteractionsPlayerList socialInteractionsPlayerList;
    @Shadow private void showPage(Page page) { throw new AssertionError(); }
    @Shadow private int listEnd() { throw new AssertionError(); }

    @Unique private SocialPageState asyncChatFix$state;
    @Unique private Status asyncChatFix$spoken;
    @Unique private boolean asyncChatFix$refresh;

    protected SocialInteractionsScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "showPage", at = @At("HEAD"))
    private void asyncChatFix$open(Page next, CallbackInfo ci) {
        if (page != next || asyncChatFix$state == null || asyncChatFix$state != SocialPageState.current()) {
            asyncChatFix$state = SocialPageState.open(next == Page.BLOCKED);
            asyncChatFix$spoken = null;
        }
    }

    @ModifyArg(method = "showPage", at = @At(value = "INVOKE", remap = false,
            target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"), index = 0)
    private Predicate<UUID> asyncChatFix$filter(Predicate<UUID> original) {
        var state = asyncChatFix$state;
        return state == null ? original : id -> state.request(id) == Status.BLOCKED;
    }

    @Redirect(method = "showPage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/GameNarrator;sayNow(Lnet/minecraft/network/chat/Component;)V"))
    private void asyncChatFix$narrate(GameNarrator narrator, Component label) {
        if (asyncChatFix$refresh && page != Page.BLOCKED) return;
        var status = SocialPageState.blockedTabStatus();
        if (status == null) narrator.sayNow(label);
        else if (status != asyncChatFix$spoken) narrator.sayNow(Component.translatable(status.translationKey()));
        asyncChatFix$spoken = status;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void asyncChatFix$pendingList(GuiGraphics graphics, int x, int y, float delta, CallbackInfo ci) {
        var status = SocialPageState.blockedTabStatus();
        if (status != null && socialInteractionsPlayerList.children().isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(status.translationKey()),
                    width / 2, (72 + listEnd()) / 2, 0xffaaaaaa);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (asyncChatFix$state != null && asyncChatFix$state == SocialPageState.current()
                && minecraft.screen == this && minecraft.player != null && asyncChatFix$state.tick(Util.getMillis())) {
            // Vanilla rebuilds the buttons and reuses the current search filter and scroll amount.
            asyncChatFix$refresh = true;
            try {
                showPage(page);
            } finally {
                asyncChatFix$refresh = false;
            }
        }
    }

    @Override
    public void removed() {
        if (asyncChatFix$state == SocialPageState.current()) SocialPageState.reset();
        asyncChatFix$state = null;
        super.removed();
    }
}
