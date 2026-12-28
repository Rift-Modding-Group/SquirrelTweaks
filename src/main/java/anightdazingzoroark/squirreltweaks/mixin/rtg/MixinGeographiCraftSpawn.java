package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeOcean;
import net.minecraftforge.common.BiomeManager;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "climateControl.DimensionManager", remap = false)
public class MixinGeographiCraftSpawn {
    @ModifyArg(
            method = "salvageSpawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/World;getBiomeForCoordsBody(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"
            ),
            require = 2
    )
    @NotNull
    private BlockPos squirrelTweaks$captureCandidate(@NotNull BlockPos pos, @Share("candidate") @NotNull LocalRef<BlockPos> candidate) {
        candidate.set(pos);
        return pos;
    }

    @ModifyExpressionValue(
            method = "salvageSpawn",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/HashSet;contains(Ljava/lang/Object;)Z"
            )
    )
    private boolean squirrelTweaks$rejectWetSpawn(
            boolean forbidden, @Local(argsOnly = true) @NotNull World world,
            @Local @NotNull Biome biome, @Share("candidate") @NotNull LocalRef<BlockPos> candidate,
            @Share("landChecks") @NotNull LocalIntRef landChecks
    ) {
        if (forbidden || !"RTG".equals(world.getWorldType().getName())) return forbidden;
        // GeographiCraft tests the same rejected biome many times between successive position probes.
        BlockPos pos = candidate.get();
        if (pos == null) return true;
        candidate.set(null);
        if (biome instanceof BiomeOcean || BiomeManager.oceanBiomes.contains(biome)) return true;

        // Limit extra chunk generation in worlds deliberately flooded by the sea level slider.
        if (landChecks.get() >= 32) return false;
        landChecks.set(landChecks.get() + 1);
        return !RTGTerrain.hasDrySpawnArea(world, pos);
    }
}
