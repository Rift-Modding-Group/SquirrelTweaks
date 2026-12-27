package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanFishSpawns;
import net.minecraft.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.sirsquidly.oe.entity.AbstractFish", remap = false)
public class MixinAbstractFish {
    @Inject(method = "neighborsPassedSpawnCheck", at = @At("HEAD"), cancellable = true)
    private void squirrelTweaks$allowOceanSchools(@NotNull CallbackInfoReturnable<Boolean> cir) {
        Entity fish = (Entity) (Object) this;
        if (OceanFishSpawns.isManagedOcean(fish.world.getBiome(fish.getPosition()))) cir.setReturnValue(true);
    }
}
