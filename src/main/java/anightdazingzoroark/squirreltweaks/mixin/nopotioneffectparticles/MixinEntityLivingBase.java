package anightdazingzoroark.squirreltweaks.mixin.nopotioneffectparticles;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityLivingBase.class)
public class MixinEntityLivingBase {
    @Inject(
        method = "updatePotionEffects",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;spawnParticle(Lnet/minecraft/util/EnumParticleTypes;DDDDDD[I)V"
        ),
        cancellable = true
    )
    private void skipPotionEffectParticles(CallbackInfo ci) {
        ci.cancel();
    }
}
