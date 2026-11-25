package anightdazingzoroark.squirreltweaks;

import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

import net.minecraftforge.common.config.ConfigManager;

public class SquirrelTweaksMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
        ConfigManager.register(SquirrelTweaksConfig.class);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("anightdazingzoroark.squirreltweaks.mixin.nopeacefulmode.")) {
            return SquirrelTweaksConfig.noPeacefulMode;
        }
        return true;
    }
}
