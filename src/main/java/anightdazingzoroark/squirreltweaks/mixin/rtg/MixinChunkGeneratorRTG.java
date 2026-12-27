package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
}
