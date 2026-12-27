package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"com.sirsquidly.oe.world.feature.WorldGenOceanPatch", "com.sirsquidly.oe.world.feature.WorldGenPrismarinePot"}, remap = false)
public class MixinOceanPatches {
    @Shadow(remap = false) private Biome[] biomes;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$includeOceanVariants(@NotNull CallbackInfo ci) {
        if (this.biomes.length != 1) return;
        if (this.biomes[0] == Biomes.OCEAN) {
            this.biomes = new Biome[]{Biomes.OCEAN, OceanBiomes.WARM, OceanBiomes.LUKEWARM, OceanBiomes.COLD, Biomes.FROZEN_OCEAN};
        }
        else if (this.biomes[0] == Biomes.DEEP_OCEAN) {
            this.biomes = new Biome[]{Biomes.DEEP_OCEAN, OceanBiomes.DEEP_LUKEWARM, OceanBiomes.DEEP_COLD, OceanBiomes.DEEP_FROZEN};
        }
    }
}
