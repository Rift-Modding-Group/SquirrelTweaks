package anightdazingzoroark.squirreltweaks.mixin.biometemperature;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Biome.class)
public class MixinBiome {
    @ModifyConstant(method = "getTemperature", constant = @Constant(intValue = 64))
    private int squirrelTweaks$coolingThreshold(int original) {
        return SquirrelTweaksConfig.biomeTemperature.referenceAltitude;
    }

    @ModifyConstant(method = "getTemperature", constant = @Constant(floatValue = 64.0F))
    private float squirrelTweaks$coolingBaseline(float original) {
        return SquirrelTweaksConfig.biomeTemperature.referenceAltitude;
    }
}
