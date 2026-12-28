package anightdazingzoroark.squirreltweaks;

import java.util.List;
import java.util.Set;

import net.minecraftforge.fml.common.Loader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.minecraftforge.common.config.ConfigManager;

public class SquirrelTweaksMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
        ConfigManager.register(SquirrelTweaksConfig.class);
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.nopeacefulmode.")) {
            return SquirrelTweaksConfig.modules.noPeacefulMode;
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.spartantwohandedexception.")) {
            return SquirrelTweaksConfig.modules.spartanTwoHandedException && Loader.isModLoaded("spartanweaponry");
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.betterbwmelevators.")) {
            return SquirrelTweaksConfig.modules.betterBWMElevators
                && Loader.isModLoaded("betterwithmods")
                && Loader.isModLoaded("valkyrienskies");
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.clearviewglass.")) {
            return SquirrelTweaksConfig.modules.clearviewGlass
                && (!mixinClassName.contains(".MixinNothirium") || Loader.isModLoaded("nothirium"));
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.headlight.")) {
            return SquirrelTweaksConfig.modules.headlight;
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.nopotioneffectparticles.")) {
            return SquirrelTweaksConfig.modules.noPotionEffectParticles;
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.rtg.")) {
            if (!SquirrelTweaksConfig.modules.rtgTerrain) return false;
            if (targetClassName.startsWith("net.minecraft.")) return true;
            return Loader.isModLoaded("rtg")
                    && (!mixinClassName.endsWith(".MixinGeographiCraftSpawn") || Loader.isModLoaded("geographicraft"));
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.oceans.")) {
            if (!SquirrelTweaksConfig.modules.oceanBiomes) return false;
            if (mixinClassName.endsWith(".MixinTropicalFishRenderDistance")) return true;
            if (mixinClassName.endsWith(".MixinWorldEntitySpawner")) return SquirrelTweaksConfig.oceanFishSpawning.enabled;
            if (mixinClassName.endsWith(".MixinTropicalFish")) {
                return SquirrelTweaksConfig.oceanFishSpawning.enabled && SquirrelTweaksConfig.oceanFishSpawning.preferReefs;
            }
            if (mixinClassName.endsWith(".MixinAbstractFish")) {
                return SquirrelTweaksConfig.oceanFishSpawning.enabled && SquirrelTweaksConfig.oceanFishSpawning.ignoreIceAndCoral;
            }
            return Loader.isModLoaded("oe") && (!mixinClassName.endsWith(".MixinRealisticBiomeBase") || Loader.isModLoaded("rtg"));
        }
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.biometemperature.")) {
            return SquirrelTweaksConfig.modules.biomeTemperature;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
