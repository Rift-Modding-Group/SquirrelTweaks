package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewRenderLayer;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.ForgeHooksClient;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import java.util.Arrays;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Diverts liquid geometry into Clearview chunk buffers, emits Clearview Glass
 * mask geometry, and manages chunk buffer sorting and cleanup.
 */
@Mixin(RenderChunk.class)
public class MixinRenderChunk {
    @WrapOperation(
        method = "rebuildChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;canRenderInLayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockRenderLayer;)Z",
            remap = false
        )
    )
    private boolean squirrelTweaks$divertLiquidsAndEmitMask(
        @NotNull Block block,
        @NotNull IBlockState state,
        @NotNull BlockRenderLayer layer,
        @NotNull Operation<Boolean> original,
        float x,
        float y,
        float z,
        @NotNull ChunkCompileTaskGenerator generator,
        @Local @NotNull CompiledChunk compiledChunk,
        @Local @NotNull boolean[] usedLayers,
        @Local @NotNull BlockPos.MutableBlockPos mutablePos,
        @Local @NotNull BlockRendererDispatcher blockRendererDispatcher,
        @Share("squirrelTweaks$build") @NotNull LocalRef<ClearviewPassState.ChunkBuild> buildRef
    ) {
        boolean canRender = original.call(block, state, layer);
        if (!canRender) return false;

        RenderChunk thisChunk = (RenderChunk) (Object) this;
        ClearviewPassState clearviewState = ClearviewPassState.get(thisChunk.getWorld());
        if (clearviewState == null) return true;

        if (ClearviewGlassRenderer.isLiquid(state)) {
            if (block.getDefaultState().getRenderType() != EnumBlockRenderType.INVISIBLE) {
                boolean openTopSurface = ClearviewGlassRenderer.isOpenLiquidSurface(state, thisChunk.worldView, mutablePos);
                if (openTopSurface && !ClearviewGlassRenderer.hasNonTopLiquidFace(state, thisChunk.worldView, mutablePos)) {
                    return true;
                }
                ClearviewRenderLayer clearviewLayer;
                if (layer == BlockRenderLayer.TRANSLUCENT) {
                    clearviewLayer = ClearviewRenderLayer.TRANSLUCENT_LIQUID;
                }
                else {
                    clearviewLayer = ClearviewRenderLayer.OPAQUE_LIQUID;
                }
                ClearviewPassState.ChunkBuild build = squirrelTweaks$getBuild(buildRef, clearviewState, generator);
                ClearviewPassState.CompiledChunkData compiledData = build.data();
                BufferBuilder liquidBuffer = build.buffer(clearviewLayer);
                boolean splitOpenTop = openTopSurface && block instanceof BlockLiquid;
                ForgeHooksClient.setRenderLayer(layer);
                if (splitOpenTop) {
                    // Split emitted quads because Fluidlogged API replaces vanilla fluid face checks.
                    BufferBuilder scratch = clearviewState.getClearviewScratchBuffer(generator.getRegionRenderCacheBuilder());
                    scratch.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
                    scratch.setTranslation(-thisChunk.position.getX(), -thisChunk.position.getY(), -thisChunk.position.getZ());
                    boolean rendered = blockRendererDispatcher.renderBlock(state, mutablePos, thisChunk.worldView, scratch);
                    if (rendered && scratch.getVertexCount() > 0) {
                        int[] vertices = scratch.getVertexState().getRawBuffer();
                        int stride = DefaultVertexFormats.BLOCK.getIntegerSize();
                        double blockY = mutablePos.getY() - thisChunk.position.getY();
                        for (int offset = 0; offset < vertices.length; offset += stride * 4) {
                            int[] quad = Arrays.copyOfRange(vertices, offset, offset + stride * 4);
                            if (ClearviewGlassRenderer.isTopLiquidQuad(vertices, offset, stride, blockY)) {
                                BufferBuilder vanillaBuffer = generator.getRegionRenderCacheBuilder().getWorldRendererByLayerId(layer.ordinal());
                                if (!compiledChunk.isLayerStarted(layer)) {
                                    compiledChunk.setLayerStarted(layer);
                                    thisChunk.preRenderBlocks(vanillaBuffer, thisChunk.position);
                                }
                                vanillaBuffer.addVertexData(quad);
                                usedLayers[layer.ordinal()] = true;
                            }
                            else {
                                if (!compiledData.isLayerStarted(clearviewLayer)) {
                                    compiledData.setLayerStarted(clearviewLayer);
                                    thisChunk.preRenderBlocks(liquidBuffer, thisChunk.position);
                                }
                                liquidBuffer.addVertexData(quad);
                                compiledChunk.empty = false;
                                compiledData.setLayerUsed(clearviewLayer);
                            }
                        }
                    }
                    scratch.finishDrawing();
                    scratch.reset();
                }
                else {
                    if (!compiledData.isLayerStarted(clearviewLayer)) {
                        compiledData.setLayerStarted(clearviewLayer);
                        thisChunk.preRenderBlocks(liquidBuffer, thisChunk.position);
                    }
                    boolean rendered = blockRendererDispatcher.renderBlock(state, mutablePos, thisChunk.worldView, liquidBuffer);
                    if (rendered) {
                        compiledChunk.empty = false;
                        compiledData.setLayerUsed(clearviewLayer);
                    }
                }
                ForgeHooksClient.setRenderLayer(null);
            }
            return false;
        }

        if (block == SquirrelTweaksBlocks.CLEARVIEW_GLASS && layer == BlockRenderLayer.CUTOUT) {
            ClearviewPassState.ChunkBuild build = squirrelTweaks$getBuild(buildRef, clearviewState, generator);
            ClearviewPassState.CompiledChunkData compiledData = build.data();
            BufferBuilder maskBuffer = build.buffer(ClearviewRenderLayer.CLEARVIEW_MASK);
            if (!compiledData.isLayerStarted(ClearviewRenderLayer.CLEARVIEW_MASK)) {
                compiledData.setLayerStarted(ClearviewRenderLayer.CLEARVIEW_MASK);
                maskBuffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
                maskBuffer.setTranslation(-thisChunk.position.getX(), -thisChunk.position.getY(), -thisChunk.position.getZ());
            }
            if (ClearviewGlassRenderer.emitBlockMaskFaces(
                state,
                thisChunk.worldView,
                mutablePos,
                maskBuffer,
                mutablePos.getX(),
                mutablePos.getY(),
                mutablePos.getZ()
            )) {
                compiledChunk.empty = false;
                compiledData.setLayerUsed(ClearviewRenderLayer.CLEARVIEW_MASK);
            }

            if (SquirrelTweaksConfig.clearviewGlass.underwaterVision) {
                if (ClearviewGlassRenderer.getWorldGlassWaterFaceMask(state, thisChunk.worldView, mutablePos) != 0) {
                    BufferBuilder waterMaskBuffer = build.buffer(ClearviewRenderLayer.CLEARVIEW_WATER_MASK);
                    if (!compiledData.isLayerStarted(ClearviewRenderLayer.CLEARVIEW_WATER_MASK)) {
                        compiledData.setLayerStarted(ClearviewRenderLayer.CLEARVIEW_WATER_MASK);
                        waterMaskBuffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
                        waterMaskBuffer.setTranslation(-thisChunk.position.getX(), -thisChunk.position.getY(), -thisChunk.position.getZ());
                    }
                    if (ClearviewGlassRenderer.emitWorldGlassWaterMaskFaces(
                        state,
                        thisChunk.worldView,
                        mutablePos,
                        waterMaskBuffer,
                        mutablePos.getX(),
                        mutablePos.getY(),
                        mutablePos.getZ()
                    )) {
                        compiledChunk.empty = false;
                        compiledData.setLayerUsed(ClearviewRenderLayer.CLEARVIEW_WATER_MASK);
                    }
                }
            }
        }

        return true;
    }

    @Inject(
        method = "rebuildChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/CompiledChunk;setVisibility(Lnet/minecraft/client/renderer/chunk/SetVisibility;)V"
        )
    )
    private void squirrelTweaks$finishClearviewBuffers(
        float x,
        float y,
        float z,
        @NotNull ChunkCompileTaskGenerator generator,
        @NotNull CallbackInfo ci,
        @Local @NotNull CompiledChunk compiledChunk,
        @Share("squirrelTweaks$build") @NotNull LocalRef<ClearviewPassState.ChunkBuild> buildRef
    ) {
        ClearviewPassState.ChunkBuild build = buildRef.get();
        if (build == null || build.data().startedMask == 0) return;
        ClearviewPassState.CompiledChunkData compiledData = build.data();

        build.finish(x, y, z);
        RenderChunk thisChunk = (RenderChunk) (Object) this;
        ClearviewPassState clearviewState = ClearviewPassState.get(thisChunk.getWorld());
        if (clearviewState != null) {
            clearviewState.compiledChunks.put(compiledChunk, compiledData);
        }
    }

    @Inject(method = "resortTransparency", at = @At("RETURN"))
    private void squirrelTweaks$resortTranslucentLiquids(
        float x,
        float y,
        float z,
        @NotNull ChunkCompileTaskGenerator generator,
        @NotNull CallbackInfo ci
    ) {
        RenderChunk thisChunk = (RenderChunk) (Object) this;
        ClearviewPassState clearviewState = ClearviewPassState.get(thisChunk.getWorld());
        if (clearviewState == null) return;
        CompiledChunk compiledChunk = generator.getCompiledChunk();
        ClearviewPassState.CompiledChunkData compiledData = clearviewState.getCompiledData(compiledChunk);
        if (compiledData != null
            && compiledData.translucentLiquidState != null
            && !compiledData.isLayerEmpty(ClearviewRenderLayer.TRANSLUCENT_LIQUID)) {
            BufferBuilder buffer = clearviewState.getClearviewBuffer(
                generator.getRegionRenderCacheBuilder(),
                ClearviewRenderLayer.TRANSLUCENT_LIQUID
            );
            thisChunk.preRenderBlocks(buffer, thisChunk.position);
            buffer.setVertexState(compiledData.translucentLiquidState);
            buffer.sortVertexData(x, y, z);
            compiledData.translucentLiquidState = buffer.getVertexState();
            buffer.finishDrawing();
        }
    }

    @Inject(method = "setCompiledChunk", at = @At("HEAD"))
    private void squirrelTweaks$releasePreviousCompiledChunk(@NotNull CompiledChunk compiledChunkIn, @NotNull CallbackInfo ci) {
        RenderChunk thisChunk = (RenderChunk) (Object) this;
        ClearviewPassState clearviewState = ClearviewPassState.get(thisChunk.getWorld());
        if (clearviewState == null) return;
        CompiledChunk previous = thisChunk.getCompiledChunk();
        if (previous != null && previous != CompiledChunk.DUMMY && previous != compiledChunkIn) {
            clearviewState.compiledChunks.remove(previous);
        }
    }

    @Inject(method = "deleteGlResources", at = @At("HEAD"))
    private void squirrelTweaks$deleteClearviewGlResources(@NotNull CallbackInfo ci) {
        RenderChunk thisChunk = (RenderChunk) (Object) this;
        ClearviewPassState clearviewState = ClearviewPassState.get(thisChunk.getWorld());
        if (clearviewState != null) {
            clearviewState.deleteChunkBuffers(thisChunk);
        }
    }

    @Unique
    @NotNull
    private static ClearviewPassState.ChunkBuild squirrelTweaks$getBuild(
        @NotNull LocalRef<ClearviewPassState.ChunkBuild> buildRef,
        @NotNull ClearviewPassState state,
        @NotNull ChunkCompileTaskGenerator generator
    ) {
        ClearviewPassState.ChunkBuild build = buildRef.get();
        if (build == null) {
            build = state.beginChunkBuild(generator.getRegionRenderCacheBuilder());
            buildRef.set(build);
        }
        return build;
    }
}
