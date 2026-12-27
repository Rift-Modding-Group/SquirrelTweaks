package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.sirsquidly.oe.world.GeneratorFrozenOcean", remap = false)
public class MixinGeneratorFrozenOcean {
    @Shadow public Biome[] biomes;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$frozenOnly(@NotNull CallbackInfo ci) {
        this.biomes = new Biome[]{Biomes.FROZEN_OCEAN, OceanBiomes.DEEP_FROZEN};
    }

    @ModifyConstant(method = "spawnFrozenOcean", constant = @Constant(floatValue = 0.6f))
    private float squirrelTweaks$includeFrozen(float threshold) {
        return -Float.MAX_VALUE;
    }

    @ModifyConstant(method = "spawnFrozenOcean", constant = @Constant(doubleValue = 0.6D))
    private double squirrelTweaks$ignoreWarmMask(double threshold) {
        return Double.MAX_VALUE;
    }

    @ModifyExpressionValue(
            method = "spawnFrozenOcean",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/sirsquidly/oe/util/handlers/ConfigHandler$configWorldGen$configFrozenOcean;enableIceSheet:Z"
            )
    )
    private boolean squirrelTweaks$shallowIceSheets(boolean enabled, @Local @NotNull Biome biome) {
        return enabled && biome == Biomes.FROZEN_OCEAN;
    }
}
