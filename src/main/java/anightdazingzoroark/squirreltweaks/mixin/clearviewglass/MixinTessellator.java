package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Applies Clearview Glass stencil masking to Rifted Valkyrium's immediate-mode
 * ship fluid boundary draws.
 */
@Mixin(Tessellator.class)
public class MixinTessellator {
    @WrapOperation(
        method = "draw",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/WorldVertexBufferUploader;draw(Lnet/minecraft/client/renderer/BufferBuilder;)V"
        )
    )
    private void squirrelTweaks$maskShipFluidBoundary(
        @NotNull WorldVertexBufferUploader uploader,
        @NotNull BufferBuilder buffer,
        @NotNull Operation<Void> original
    ) {
        Minecraft mc = Minecraft.getMinecraft();
        ClearviewPassState state = mc != null ? ClearviewPassState.get(mc.world) : null;
        if (state != null
            && (state.inShipSolidPass || state.inShipTranslucentPass)
            && GL11.glGetInteger(GL11.GL_LIST_INDEX) == 0) {
            if (state.inUnderwaterVisionPass) {
                GL11.glStencilFunc(GL11.GL_NEVER, 0, 0xFF);
                original.call(uploader, buffer);
                if (state.inShipSolidPass) {
                    GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
                }
                else {
                    GL11.glStencilFunc(GL11.GL_EQUAL, 0x02, 0x02);
                }
                return;
            }
            if (state.inShipTranslucentPass && state.maskOutUnderwaterVisionTranslucent) {
                GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x03);
                original.call(uploader, buffer);
                GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x02);
                return;
            }
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            GL11.glStencilMask(0x00);
            GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x01);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            original.call(uploader, buffer);
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            return;
        }
        original.call(uploader, buffer);
    }
}
