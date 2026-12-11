package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "meldexun.nothirium.renderer.chunk.AbstractRenderChunk", remap = false)
public class MixinNothiriumRenderChunk {
    @Inject(method = "releaseBuffers", at = @At("HEAD"))
    private void squirrelTweaks$releaseClearview(@NotNull CallbackInfo ci) {
        ClearviewPassState state = ClearviewPassState.get(Minecraft.getMinecraft().world);
        if (state == null) return;
        ClearviewPassState.RenderChunkEntry entry = state.nothiriumChunks.remove(this);
        if (entry != null) entry.buffers().deleteAll();
    }
}
