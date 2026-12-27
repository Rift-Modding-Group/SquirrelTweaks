package anightdazingzoroark.squirreltweaks.mixin.rtg;

import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import rtg.api.world.RTGWorld;

@Pseudo
@Mixin(targets = {
        "rtg.api.world.surface.SurfaceVanillaOcean",
        "rtg.world.biome.realistic.vanilla.RealisticBiomeVanillaDeepOcean$SurfaceVanillaDeepOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticWarmOcean$SurfaceSubaquaticWarmOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticLukewarmOcean$SurfaceSubaquaticLukewarmOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticColdOcean$SurfaceSubaquaticColdOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticDeepLukewarmOcean$SurfaceSubaquaticDeepLukewarmOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticDeepColdOcean$SurfaceSubaquaticDeepColdOcean",
        "rtg.world.biome.realistic.subaquatic.RealisticBiomeSubaquaticDeepFrozenOcean$SurfaceSubaquaticDeepFrozenOcean"
}, remap = false)
public class MixinOceanSurface {
    //preserve RTG's offsets for the warm ocean surface and sandy shoreline around the waterline
    @ModifyConstant(method = "paintTerrain", constant = {
            @Constant(intValue = 61), @Constant(intValue = 63), @Constant(intValue = 69)
    })
    private int squirrelTweaks$oceanSurfaceHeight(int original, @Local(argsOnly = true) @NotNull RTGWorld rtgWorld) {
        return rtgWorld.world().getSeaLevel() + (original - 63);
    }
}
