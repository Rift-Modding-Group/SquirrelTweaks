package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanClimate;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.init.Biomes;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.layer.GenLayer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeProvider.class)
public class MixinBiomeProvider {
    @Unique private OceanClimate squirrelTweaks$climate;

    // BOP skips the WorldInfo constructor. Vanilla, BOP and RTG all set up their layers through Forge here.
    @Inject(method = "getModdedBiomeGenerators", at = @At("RETURN"), remap = false)
    private void squirrelTweaks$initOceans(
            @NotNull WorldType type, long seed, GenLayer @NotNull [] layers, @NotNull CallbackInfoReturnable<GenLayer[]> cir
    ) {
        if (this.squirrelTweaks$climate != null || ((BiomeProvider) (Object) this).isFixedBiome()) return;
        int deepLukewarm = Biome.getIdForBiome(OceanBiomes.DEEP_LUKEWARM);
        this.squirrelTweaks$climate = new OceanClimate(seed,
                new OceanClimate.Palette(
                        Biome.getIdForBiome(Biomes.FROZEN_OCEAN), Biome.getIdForBiome(OceanBiomes.COLD),
                        Biome.getIdForBiome(Biomes.OCEAN), Biome.getIdForBiome(OceanBiomes.LUKEWARM),
                        Biome.getIdForBiome(OceanBiomes.WARM)
                ),
                new OceanClimate.Palette(
                        Biome.getIdForBiome(OceanBiomes.DEEP_FROZEN), Biome.getIdForBiome(OceanBiomes.DEEP_COLD),
                        Biome.getIdForBiome(Biomes.DEEP_OCEAN), deepLukewarm, deepLukewarm
                )
        );
    }

    @WrapOperation(
            method = {"getBiomesForGeneration", "areBiomesViable", "findBiomePosition"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/layer/GenLayer;getInts(IIII)[I")
    )
    private int @NotNull [] squirrelTweaks$generationOceans(
            @NotNull GenLayer layer, int x, int z, int width, int height, @NotNull Operation<int[]> original
    ) {
        int[] ids = original.call(layer, x, z, width, height);
        if (this.squirrelTweaks$climate == null) return ids;
        return this.squirrelTweaks$climate.apply(ids, x, z, width, height, 4);
    }

    @WrapOperation(
            method = "getBiomes([Lnet/minecraft/world/biome/Biome;IIIIZ)[Lnet/minecraft/world/biome/Biome;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/layer/GenLayer;getInts(IIII)[I")
    )
    private int @NotNull [] squirrelTweaks$blockOceans(
            @NotNull GenLayer layer, int x, int z, int width, int height, @NotNull Operation<int[]> original
    ) {
        int[] ids = original.call(layer, x, z, width, height);
        if (this.squirrelTweaks$climate == null) return ids;
        return this.squirrelTweaks$climate.apply(ids, x, z, width, height, 1);
    }
}
