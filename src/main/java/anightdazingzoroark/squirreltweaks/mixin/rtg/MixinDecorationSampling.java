package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;
import rtg.api.world.RTGWorld;

import java.util.Random;

@Pseudo
@Mixin(targets = {
        "rtg.api.world.deco.DecoDeadBush",
        "rtg.api.world.deco.DecoDoubleGrass",
        "rtg.api.world.deco.DecoFlowersRTG",
        "rtg.api.world.deco.DecoGrass",
        "rtg.api.world.deco.DecoJungleCacti",
        "rtg.api.world.deco.DecoMushrooms",
        "rtg.api.world.deco.DecoPumpkin",
        "rtg.api.world.deco.DecoReed"
}, remap = false)
public class MixinDecorationSampling {
    // Only the first nextInt after reading maxY picks a height. Keep X/Z and chance rolls unchanged.
    @WrapOperation(
            method = "generate",
            slice = @Slice(from = @At(value = "FIELD", target = "maxY:I", ordinal = 0)),
            at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 0)
    )
    private int squirrelTweaks$sampleHeight(
            @NotNull Random rand, int bound, @NotNull Operation<Integer> original,
            @Local(argsOnly = true) @NotNull RTGWorld world
    ) {
        int floor = RTGTerrain.decorationFloor(0, bound, world.world().getSeaLevel());
        return floor + original.call(rand, bound - floor);
    }

    // DecoFlowersRTG also supports an inclusive interval starting at Y=1.
    @WrapOperation(
            method = "generate", require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lrtg/api/world/deco/DecoFlowersRTG;getRangedRandom(Ljava/util/Random;II)I"
            )
    )
    private int squirrelTweaks$sampleFlowers(
            @NotNull Random rand, int min, int max, @NotNull Operation<Integer> original,
            @Local(argsOnly = true) @NotNull RTGWorld world
    ) {
        return original.call(rand, RTGTerrain.decorationFloor(min, max, world.world().getSeaLevel()), max);
    }
}
