package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGChunkPrimer;
import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rtg.api.world.RTGWorld;
import rtg.api.world.biome.IRealisticBiome;
import rtg.world.biome.BiomeAnalyzer;
import rtg.world.gen.ChunkLandscape;

@Pseudo
@Mixin(targets = "rtg.world.gen.ChunkGeneratorRTG", remap = false)
public class MixinChunkGeneratorRTG {
    @Shadow @Final private World world;
    @Unique private RTGTerrain squirrelTweaks$terrain;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$readTerrain(@NotNull CallbackInfo ci) {
        this.squirrelTweaks$terrain = RTGTerrain.read(this.world.getWorldInfo().getGeneratorOptions());
    }

    // Both chunks and mansion previews use generateTerrain. Let RTG fill water at its own sea level.
    @ModifyVariable(method = "generateTerrain", at = @At("HEAD"), argsOnly = true)
    private float @NotNull [] squirrelTweaks$applyBaseSize(float @NotNull [] heights) {
        return this.squirrelTweaks$terrain.applyBaseSize(heights);
    }

    // BiomeAnalyzer chooses beaches, rivers and ocean edges before the landscape is cached.
    @WrapOperation(
            method = "generateLandscape",
            at = @At(value = "INVOKE", target = "Lrtg/world/biome/BiomeAnalyzer;newRepair("
                    + "[Lnet/minecraft/world/biome/Biome;[ILrtg/world/gen/ChunkLandscape;)V")
    )
    private void squirrelTweaks$shoreBiomes(
            @NotNull BiomeAnalyzer analyzer, Biome @NotNull [] biomes, int @NotNull [] neighborhood,
            @NotNull ChunkLandscape landscape, @NotNull Operation<Void> original
    ) {
        float[] raw = landscape.noise;
        landscape.noise = this.squirrelTweaks$terrain.surfaceHeights(raw);
        original.call(analyzer, biomes, neighborhood, landscape);
        landscape.noise = raw;
    }

    @Redirect(
            method = {"generateChunk", "func_185932_a"},
            at = @At(value = "NEW", target = "net/minecraft/world/chunk/ChunkPrimer")
    )
    @NotNull
    private ChunkPrimer squirrelTweaks$createPrimer() {
        int height = this.world.getActualHeight();
        if (height == 256 && this.squirrelTweaks$terrain.seaLevel() == 63) return new ChunkPrimer();
        return new RTGChunkPrimer(height);
    }

    @ModifyVariable(method = "replaceBiomeBlocks", at = @At("HEAD"), argsOnly = true)
    private float @NotNull [] squirrelTweaks$cliffHeights(float @NotNull [] heights) {
        return this.squirrelTweaks$terrain.surfaceHeights(heights);
    }

    @WrapOperation(
            method = "replaceBiomeBlocks",
            at = @At(value = "INVOKE", target = "Lrtg/api/world/biome/IRealisticBiome;rReplace("
                    + "Lnet/minecraft/world/chunk/ChunkPrimer;Lnet/minecraft/util/math/BlockPos;IIILrtg/api/world/RTGWorld;"
                    + "[FF[Lnet/minecraft/world/biome/Biome;)V")
    )
    private void squirrelTweaks$paintSurface(
            @NotNull IRealisticBiome biome, @NotNull ChunkPrimer primer, @NotNull BlockPos pos, int x, int z, int depth,
            @NotNull RTGWorld world, float @NotNull [] heights, float river, Biome @NotNull [] base, @NotNull Operation<Void> original
    ) {
        if (primer instanceof RTGChunkPrimer surface) {
            surface.setSurfaceOffset(this.squirrelTweaks$terrain.seaLevel(), heights[x * 16 + z]);
        }
        original.call(biome, primer, pos, x, z, depth, world, heights, river, base);
        if (primer instanceof RTGChunkPrimer surface) surface.surfaceOffset = 0;
    }

    @ModifyArg(
            method = {"populate", "func_185931_b"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/Biome;getTemperature(Lnet/minecraft/util/math/BlockPos;)F", remap = true)
    )
    @NotNull
    private BlockPos squirrelTweaks$snowTemperature(@NotNull BlockPos pos) {
        return RTGTerrain.temperaturePosition(this.world, pos);
    }
}
