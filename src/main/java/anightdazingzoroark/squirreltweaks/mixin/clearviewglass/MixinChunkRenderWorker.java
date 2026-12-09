package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewRenderLayer;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.ChunkRenderWorker;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Skips empty vanilla translucent chunk uploads and queues GPU uploads for
 * Clearview's custom chunk layers.
 */
@Mixin(ChunkRenderWorker.class)
public class MixinChunkRenderWorker {
    @WrapOperation(
        method = "processTask",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/ChunkRenderDispatcher;uploadChunk(Lnet/minecraft/util/BlockRenderLayer;Lnet/minecraft/client/renderer/BufferBuilder;Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/client/renderer/chunk/CompiledChunk;D)Lcom/google/common/util/concurrent/ListenableFuture;",
            ordinal = 1
        )
    )
    @NotNull
    private ListenableFuture<Object> squirrelTweaks$skipEmptyVanillaTranslucentUpload(
        @NotNull ChunkRenderDispatcher dispatcher,
        @NotNull BlockRenderLayer layer,
        @NotNull BufferBuilder buffer,
        @NotNull RenderChunk renderChunk,
        @NotNull CompiledChunk compiledChunk,
        double distanceSq,
        @NotNull Operation<ListenableFuture<Object>> original
    ) {
        if (compiledChunk.getState() == null || compiledChunk.isLayerEmpty(layer)) {
            return Futures.immediateFuture(null);
        }
        return original.call(dispatcher, layer, buffer, renderChunk, compiledChunk, distanceSq);
    }

    @Inject(
        method = "processTask",
        at = @At(
            value = "INVOKE",
            target = "Lcom/google/common/util/concurrent/Futures;allAsList(Ljava/lang/Iterable;)Lcom/google/common/util/concurrent/ListenableFuture;",
            remap = false
        )
    )
    private void squirrelTweaks$uploadClearviewLayers(
        @NotNull ChunkCompileTaskGenerator generator,
        @NotNull CallbackInfo ci,
        @Local @NotNull ChunkCompileTaskGenerator.Type taskType,
        @Local @NotNull CompiledChunk compiledChunk,
        @Local @NotNull List<ListenableFuture<Object>> uploadFutures
    ) {
        ClearviewPassState clearviewState = ClearviewPassState.get(generator.getRenderChunk().getWorld());
        if (clearviewState == null) return;
        ClearviewPassState.CompiledChunkData compiledData = clearviewState.getCompiledData(compiledChunk);
        if (compiledData == null) return;

        ChunkRenderWorker thisWorker = (ChunkRenderWorker) (Object) this;
        if (taskType == ChunkCompileTaskGenerator.Type.REBUILD_CHUNK) {
            for (ClearviewRenderLayer layer : ClearviewRenderLayer.values()) {
                if (compiledData.isLayerStarted(layer)) {
                    uploadFutures.add(ClearviewGlassRenderer.uploadClearviewChunk(
                        thisWorker.chunkRenderDispatcher,
                        layer,
                        clearviewState.getClearviewBuffer(generator.getRegionRenderCacheBuilder(), layer),
                        generator.getRenderChunk(),
                        generator.getDistanceSq()
                    ));
                }
            }
        }
        else if (taskType == ChunkCompileTaskGenerator.Type.RESORT_TRANSPARENCY) {
            if (!compiledData.isLayerEmpty(ClearviewRenderLayer.TRANSLUCENT_LIQUID)) {
                uploadFutures.add(ClearviewGlassRenderer.uploadClearviewChunk(
                    thisWorker.chunkRenderDispatcher,
                    ClearviewRenderLayer.TRANSLUCENT_LIQUID,
                    clearviewState.getClearviewBuffer(generator.getRegionRenderCacheBuilder(), ClearviewRenderLayer.TRANSLUCENT_LIQUID),
                    generator.getRenderChunk(),
                    generator.getDistanceSq()
                ));
            }
        }
    }
}
