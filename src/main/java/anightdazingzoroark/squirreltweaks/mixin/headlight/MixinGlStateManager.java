package anightdazingzoroark.squirreltweaks.mixin.headlight;

import anightdazingzoroark.squirreltweaks.client.headlight.HeadlightLighting;
import net.minecraft.client.renderer.GlStateManager;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlStateManager.class)
public class MixinGlStateManager {
    @Inject(method = {"glDrawArrays", "callList"}, at = @At("HEAD"))
    private static void squirrelTweaks$updateLightingState(@NotNull CallbackInfo callback) {
        HeadlightLighting.updateDrawState();
    }
}
