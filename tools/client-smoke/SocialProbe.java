package lab.asyncchat.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import lab.asyncchat.Smoke;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerSocialManager.class)
abstract class SocialProbe {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static UserApiService useSimulatedService(UserApiService ignored) {
        return Smoke.testService();
    }
}
