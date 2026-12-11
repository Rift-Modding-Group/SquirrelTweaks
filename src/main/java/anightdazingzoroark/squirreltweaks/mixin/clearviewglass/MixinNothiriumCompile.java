package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewRenderLayer;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.MinecraftForgeClient;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

@Pseudo
@Mixin(targets = "meldexun.nothirium.mc.renderer.chunk.RenderChunkTaskCompile", remap = false)
public class MixinNothiriumCompile {
    @Unique
    @Nullable
    private ClearviewPassState squirrelTweaks$state;
    @Unique
    @Nullable
    private BlockPos squirrelTweaks$origin;
    @Unique
    private BufferBuilder[] squirrelTweaks$buffers = new BufferBuilder[ClearviewRenderLayer.values().length];
    @Unique
    @Nullable
    private BufferBuilder squirrelTweaks$scratch;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$captureWorld(@NotNull CallbackInfo ci) {
        this.squirrelTweaks$state = ClearviewPassState.get(Minecraft.getMinecraft().world);
    }

    @WrapOperation(
            method = "renderBlockState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/BlockRendererDispatcher;renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/BufferBuilder;)Z",
                    remap = true
            )
    )
    private boolean squirrelTweaks$compileClearview(@NotNull BlockRendererDispatcher dispatcher,
        @NotNull IBlockState state, @NotNull BlockPos pos, @NotNull IBlockAccess access,
        @NotNull BufferBuilder vanillaBuffer, @NotNull Operation<Boolean> original) {
        if (this.squirrelTweaks$state == null) return original.call(dispatcher, state, pos, access, vanillaBuffer);
        BlockPos origin = new BlockPos(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
        this.squirrelTweaks$origin = origin;
        BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
        if (ClearviewGlassRenderer.isLiquid(state) && layer != BlockRenderLayer.TRANSLUCENT) {
            if (this.squirrelTweaks$scratch == null) this.squirrelTweaks$scratch = new BufferBuilder(4096);
            BufferBuilder scratch = this.squirrelTweaks$scratch;
            scratch.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
            scratch.setTranslation(-origin.getX(), -origin.getY(), -origin.getZ());
            boolean rendered = original.call(dispatcher, state, pos, access, scratch);
            // Split emitted quads because Fluidlogged API replaces vanilla fluid face checks.
            int[] vertices = scratch.getVertexState().getRawBuffer();
            int stride = DefaultVertexFormats.BLOCK.getIntegerSize();
            boolean openTop = ClearviewGlassRenderer.isOpenLiquidSurface(state, access, pos);
            for (int offset = 0; offset < vertices.length; offset += stride * 4) {
                BufferBuilder target = vanillaBuffer;
                if (!openTop || !ClearviewGlassRenderer.isTopLiquidQuad(vertices, offset, stride, pos.getY() - origin.getY())) {
                    int index = ClearviewRenderLayer.OPAQUE_LIQUID.ordinal();
                    if (this.squirrelTweaks$buffers[index] == null) {
                        this.squirrelTweaks$buffers[index] = new BufferBuilder(131072);
                        this.squirrelTweaks$buffers[index].begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
                    }
                    target = this.squirrelTweaks$buffers[index];
                }
                target.addVertexData(Arrays.copyOfRange(vertices, offset, offset + stride * 4));
            }
            scratch.finishDrawing();
            scratch.reset();
            return rendered;
        }
        if (state.getBlock() == SquirrelTweaksBlocks.CLEARVIEW_GLASS && layer == BlockRenderLayer.CUTOUT) {
            for (ClearviewRenderLayer mask : new ClearviewRenderLayer[]{ClearviewRenderLayer.CLEARVIEW_MASK, ClearviewRenderLayer.CLEARVIEW_WATER_MASK}) {
                if (mask == ClearviewRenderLayer.CLEARVIEW_WATER_MASK && !SquirrelTweaksConfig.clearviewGlass.underwaterVision) continue;
                int index = mask.ordinal();
                if (this.squirrelTweaks$buffers[index] == null) {
                    this.squirrelTweaks$buffers[index] = new BufferBuilder(32768);
                    this.squirrelTweaks$buffers[index].begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
                    this.squirrelTweaks$buffers[index].setTranslation(-origin.getX(), -origin.getY(), -origin.getZ());
                }
                if (mask == ClearviewRenderLayer.CLEARVIEW_MASK) {
                    ClearviewGlassRenderer.emitBlockMaskFaces(state, access, pos, this.squirrelTweaks$buffers[index], pos.getX(), pos.getY(), pos.getZ());
                }
                else {
                    ClearviewGlassRenderer.emitWorldGlassWaterMaskFaces(state, access, pos, this.squirrelTweaks$buffers[index], pos.getX(), pos.getY(), pos.getZ());
                }
            }
        }
        return original.call(dispatcher, state, pos, access, vanillaBuffer);
    }

    // This upload runs only after Nothirium has checked that the task was not cancelled.
    @WrapOperation(
            method = "lambda$compileSection$2",
            at = @At(
                    value = "INVOKE",
                    target = "Lmeldexun/nothirium/mc/renderer/chunk/RenderChunk;setVisibility(Lmeldexun/nothirium/util/VisibilitySet;)V"
            )
    )
    private void squirrelTweaks$uploadClearview(@Coerce @NotNull Object chunk, @Coerce @NotNull Object visibility,
        @NotNull Operation<Void> original) {
        original.call(chunk, visibility);
        ClearviewPassState state = this.squirrelTweaks$state;
        if (state == null || state != ClearviewPassState.get(Minecraft.getMinecraft().world)) return;
        ClearviewPassState.RenderChunkEntry previous = state.nothiriumChunks.remove(chunk);
        if (previous != null) previous.buffers().deleteAll();
        if (this.squirrelTweaks$origin == null) return;
        ClearviewPassState.ChunkGlBuffers buffers = new ClearviewPassState.ChunkGlBuffers();
        boolean used = false;
        for (ClearviewRenderLayer layer : ClearviewRenderLayer.values()) {
            BufferBuilder buffer = this.squirrelTweaks$buffers[layer.ordinal()];
            if (buffer == null) continue;
            int count = buffer.getVertexCount();
            buffer.finishDrawing();
            if (count == 0) continue;
            used = true;
            if (OpenGlHelper.useVbo()) {
                buffers.getOrCreateVertexBuffer(layer).bufferData(buffer.getByteBuffer());
            }
            else {
                GlStateManager.glNewList(buffers.getOrCreateDisplayList(layer), GL11.GL_COMPILE);
                new WorldVertexBufferUploader().draw(buffer);
                GlStateManager.glEndList();
            }
        }
        if (used) state.nothiriumChunks.put(chunk, new ClearviewPassState.RenderChunkEntry(this.squirrelTweaks$origin, null, buffers));
        this.squirrelTweaks$buffers = new BufferBuilder[ClearviewRenderLayer.values().length];
        this.squirrelTweaks$scratch = null;
    }
}
