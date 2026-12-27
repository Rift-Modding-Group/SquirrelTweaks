package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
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
@Mixin(targets = "com.sirsquidly.oe.world.GeneratorWarmOcean", remap = false)
public class MixinGeneratorWarmOcean {
    @Shadow public Biome[] biomes;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$warmOnly(@NotNull CallbackInfo ci) {
        this.biomes = new Biome[]{OceanBiomes.WARM};
    }

    @ModifyConstant(method = "spawnWarmOcean", constant = {@Constant(floatValue = 0.6f), @Constant(floatValue = 0.96f)}, require = 2)
    private float squirrelTweaks$ignoreWarmOceanMasks(float threshold) {
        return -Float.MAX_VALUE;
    }

    @ModifyExpressionValue(
            method = "placeCoralReef",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/sirsquidly/oe/util/handlers/ConfigHandler$configBlock$configCoralBlocks;enableCoralBlock:Z"
            )
    )
    private boolean squirrelTweaks$warmReefs(boolean enabled, @Local(argsOnly = true) @NotNull World world, @Local @NotNull BlockPos origin) {
        return enabled && world.getBiome(origin) == OceanBiomes.WARM;
    }
}
