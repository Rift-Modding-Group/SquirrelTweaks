package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewRenderLayer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tracks ship-to-world layer transitions, includes diverted translucent liquids
 * in transparency sorting, and renders Clearview liquid layers.
 */
@Mixin(RenderGlobal.class)
public class MixinRenderGlobal {
    @Inject(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At("HEAD")
    )
    private void squirrelTweaks$onWorldBlockLayerStart(
        @NotNull BlockRenderLayer blockLayerIn,
        double partialTicks,
        int pass,
        @NotNull Entity entityIn,
        @NotNull CallbackInfoReturnable<Integer> cir
    ) {
        ClearviewPassState state = ClearviewPassState.get(entityIn.world);
        if (state == null) return;
        if (blockLayerIn == BlockRenderLayer.TRANSLUCENT) {
            state.inShipTranslucentPass = false;
        }
        else {
            state.inShipSolidPass = false;
        }
    }

    @WrapOperation(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/CompiledChunk;isLayerStarted(Lnet/minecraft/util/BlockRenderLayer;)Z"
        )
    )
    private boolean squirrelTweaks$includeTranslucentLiquidsInSort(
        @NotNull CompiledChunk compiledChunk,
        @NotNull BlockRenderLayer layer,
        @NotNull Operation<Boolean> original
    ) {
        if (original.call(compiledChunk, layer)) return true;
        if (layer != BlockRenderLayer.TRANSLUCENT) return false;
        ClearviewPassState state = ClearviewPassState.get(Minecraft.getMinecraft().world);
        if (state == null) return false;
        ClearviewPassState.CompiledChunkData data = state.getCompiledData(compiledChunk);
        return data != null && data.isLayerStarted(ClearviewRenderLayer.TRANSLUCENT_LIQUID);
    }

    @Inject(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At("RETURN")
    )
    private void squirrelTweaks$renderLiquidsInsideWorldBlockLayer(
        @NotNull BlockRenderLayer blockLayerIn,
        double partialTicks,
        int pass,
        @NotNull Entity entityIn,
        @NotNull CallbackInfoReturnable<Integer> cir
    ) {
        ClearviewPassState state = ClearviewPassState.get(entityIn.world);
        if (state == null || state.inUnderwaterVisionPass) return;
        if (blockLayerIn == BlockRenderLayer.CUTOUT) {
            ClearviewGlassRenderer.renderOpaqueLiquids(entityIn, pass, (float) partialTicks, state);
        }
        else if (blockLayerIn == BlockRenderLayer.TRANSLUCENT) {
            ClearviewGlassRenderer.renderTranslucentLiquids(entityIn, (float) partialTicks, state);
        }
    }
}
