package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks renderWorldPass to run Clearview Glass stencil passes, underwater vision
 * re-renders, and per-frame state cleanup.
 */
@Mixin(value = EntityRenderer.class, priority = 1100)
public class MixinEntityRenderer {
    @WrapOperation(
        method = "renderWorldPass",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderGlobal;renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I"
        )
    )
    private int squirrelTweaks$wrapClearviewBlockLayer(
        @NotNull RenderGlobal renderGlobal,
        @NotNull BlockRenderLayer blockLayer,
        double partialTicks,
        int pass,
        @NotNull Entity viewEntity,
        @NotNull Operation<Integer> original,
        @Local @NotNull ICamera camera
    ) {
        EntityRenderer thisRenderer = (EntityRenderer) (Object) this;
        ClearviewPassState state = ClearviewPassState.get(thisRenderer.mc.world);
        if (state == null) {
            return original.call(renderGlobal, blockLayer, partialTicks, pass, viewEntity);
        }
        if (blockLayer == BlockRenderLayer.SOLID) {
            ClearviewGlassRenderer.prepareSolidPass(renderGlobal, viewEntity, camera, pass, (float) partialTicks, state);
        }
        else if (blockLayer == BlockRenderLayer.TRANSLUCENT) {
            ClearviewGlassRenderer.prepareTranslucentPass(viewEntity, pass, (float) partialTicks, state);
            int rendered = original.call(renderGlobal, blockLayer, partialTicks, pass, viewEntity);
            if (state.hasUnderwaterVisionMask) {
                ClearviewGlassRenderer.renderUnderwaterVisionTranslucentBlocks(
                    thisRenderer,
                    renderGlobal,
                    viewEntity,
                    pass,
                    (float) partialTicks,
                    original,
                    state
                );
            }
            return rendered;
        }
        return original.call(renderGlobal, blockLayer, partialTicks, pass, viewEntity);
    }

    @Inject(
        method = "renderWorldPass",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V",
            ordinal = 1,
            shift = At.Shift.AFTER
        )
    )
    private void squirrelTweaks$renderUnderwaterVisionOpaquePass(
        int pass,
        float partialTicks,
        long finishTimeNano,
        @NotNull CallbackInfo ci,
        @Local @NotNull Entity viewEntity,
        @Local @NotNull ICamera camera
    ) {
        EntityRenderer thisRenderer = (EntityRenderer) (Object) this;
        ClearviewPassState state = ClearviewPassState.get(thisRenderer.mc.world);
        if (state == null) return;
        ClearviewGlassRenderer.renderUnderwaterVisionOpaquePass(
            thisRenderer,
            thisRenderer.mc.renderGlobal,
            viewEntity,
            camera,
            pass,
            partialTicks,
            state
        );
    }

    @Inject(
        method = "renderWorldPass",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;shadeModel(I)V",
            ordinal = 3,
            shift = At.Shift.BEFORE
        )
    )
    private void squirrelTweaks$renderUnderwaterVisionTranslucentEntities(
        int pass,
        float partialTicks,
        long finishTimeNano,
        @NotNull CallbackInfo ci,
        @Local @NotNull Entity viewEntity,
        @Local @NotNull ICamera camera
    ) {
        EntityRenderer thisRenderer = (EntityRenderer) (Object) this;
        ClearviewPassState state = ClearviewPassState.get(thisRenderer.mc.world);
        if (state == null) return;
        ClearviewGlassRenderer.renderUnderwaterVisionTranslucentEntities(
            thisRenderer,
            thisRenderer.mc.renderGlobal,
            viewEntity,
            camera,
            partialTicks,
            state
        );
    }

    @Inject(method = "renderWorldPass", at = @At("RETURN"))
    private void squirrelTweaks$cleanupClearviewPass(
        int pass,
        float partialTicks,
        long finishTimeNano,
        @NotNull CallbackInfo ci
    ) {
        EntityRenderer thisRenderer = (EntityRenderer) (Object) this;
        ClearviewPassState state = ClearviewPassState.get(thisRenderer.mc.world);
        if (state == null) return;
        if (state.maskOutUnderwaterVisionTranslucent) {
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
        state.inShipSolidPass = false;
        state.inShipTranslucentPass = false;
        state.inUnderwaterVisionPass = false;
        state.maskOutUnderwaterVisionTranslucent = false;
        state.hasStencilMask = false;
        state.hasUnderwaterVisionMask = false;
        state.hasVisibleClearviewGlass = false;
        state.hasVisibleWaterClearviewGlass = false;
        state.currentCamera = null;
        state.visibleShipMasks.clear();
        state.visibleShipWaterMasks.clear();
        state.worldMaskChunks.clear();
        state.worldWaterMaskChunks.clear();
        state.opaqueLiquidChunks.clear();
        state.translucentLiquidChunks.clear();
    }
}
