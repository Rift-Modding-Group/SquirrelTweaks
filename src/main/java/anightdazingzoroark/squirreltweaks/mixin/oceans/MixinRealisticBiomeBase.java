package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rtg.api.RTGAPI;

import java.io.File;

@Pseudo
@Mixin(targets = "rtg.api.world.biome.RealisticBiomeBase", remap = false)
public class MixinRealisticBiomeBase {
    @Shadow @Final private ResourceLocation baseBiomeResLoc;

    @Inject(method = "getConfigFile", at = @At("HEAD"), cancellable = true)
    private void squirrelTweaks$oceanConfig(@NotNull CallbackInfoReturnable<File> cir) {
        if (SquirrelTweaks.MODID.equals(this.baseBiomeResLoc.getNamespace())) {
            cir.setReturnValue(RTGAPI.getBiomeConfigPath().resolve(SquirrelTweaks.MODID).resolve(this.baseBiomeResLoc.getPath() + ".cfg").toFile());
        }
    }
}
