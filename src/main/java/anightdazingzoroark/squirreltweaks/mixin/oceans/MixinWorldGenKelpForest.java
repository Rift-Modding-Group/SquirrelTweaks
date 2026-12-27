package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Pseudo
@Mixin(targets = "com.sirsquidly.oe.world.feature.WorldGenKelpForest", remap = false)
public class MixinWorldGenKelpForest {
    @ModifyConstant(method = "spawnKelpForest", constant = {@Constant(doubleValue = 0.6D), @Constant(doubleValue = 0.95D)}, require = 2)
    private double squirrelTweaks$ignoreClimateMasks(double threshold) {
        return Double.MAX_VALUE;
    }

    @Inject(method = "growKelpStalk", at = @At("HEAD"), cancellable = true)
    private void squirrelTweaks$checkKelpBiome(
            @NotNull World world, @NotNull Random random, @NotNull BlockPos pos, @NotNull CallbackInfo ci
    ) {
        Biome biome = world.getBiome(pos);
        if (biome == OceanBiomes.WARM || biome == Biomes.FROZEN_OCEAN || biome == OceanBiomes.DEEP_FROZEN) ci.cancel();
    }
}
