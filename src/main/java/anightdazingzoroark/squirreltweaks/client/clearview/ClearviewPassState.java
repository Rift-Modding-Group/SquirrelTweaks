package anightdazingzoroark.squirreltweaks.client.clearview;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side world capability for Clearview Glass rendering, holding per-frame pass flags,
 * chunk buffers, tracked ship glass positions, and the night-vision lightmap.
 */
@SideOnly(Side.CLIENT)
public class ClearviewPassState {
    @CapabilityInject(ClearviewPassState.class)
    @Nullable
    public static Capability<ClearviewPassState> CAPABILITY = null;

    private volatile boolean unloaded;
    public boolean hasVisibleClearviewGlass;
    public boolean hasVisibleWaterClearviewGlass;
    public boolean hasStencilMask;
    public boolean hasUnderwaterVisionMask;
    public boolean inShipSolidPass;
    public boolean inShipTranslucentPass;
    public boolean inUnderwaterVisionPass;
    public boolean maskOutUnderwaterVisionTranslucent;
    public boolean shipGlassDirty;
    @Nullable
    public ICamera currentCamera;
    @Nullable
    public DynamicTexture nightVisionLightmapTexture;
    @Nullable
    public ResourceLocation nightVisionLightmapLocation;
    @NotNull
    public Map<RegionRenderCacheBuilder, BufferBuilder[]> clearviewBuilders = new ConcurrentHashMap<>();
    @NotNull
    public Map<RegionRenderCacheBuilder, BufferBuilder> scratchBuilders = new ConcurrentHashMap<>();
    @NotNull
    public Map<CompiledChunk, CompiledChunkData> compiledChunks = new ConcurrentHashMap<>();
    @NotNull
    public Map<RenderChunk, ChunkGlBuffers> chunkBuffers = new IdentityHashMap<>();
    @NotNull
    public Map<Object, RenderChunkEntry> nothiriumChunks = new IdentityHashMap<>();
    @NotNull
    public Set<BlockPos> trackedShipGlassPositions = ConcurrentHashMap.newKeySet();
    @NotNull
    public List<ShipMaskBatch> visibleShipMasks = new ArrayList<>();
    @NotNull
    public List<ShipWaterMaskBatch> visibleShipWaterMasks = new ArrayList<>();
    @NotNull
    public List<RenderChunkEntry> worldMaskChunks = new ArrayList<>();
    @NotNull
    public List<RenderChunkEntry> worldWaterMaskChunks = new ArrayList<>();
    @NotNull
    public List<RenderChunkEntry> opaqueLiquidChunks = new ArrayList<>();
    @NotNull
    public List<RenderChunkEntry> translucentLiquidChunks = new ArrayList<>();
    @NotNull
    public FloatBuffer matrixBuffer = GLAllocation.createDirectFloatBuffer(16);

    @Nullable
    public static ClearviewPassState get(@Nullable World world) {
        Capability<ClearviewPassState> capability = CAPABILITY;
        if (world == null || capability == null) return null;
        ClearviewPassState state = world.getCapability(capability, null);
        return state != null && !state.unloaded ? state : null;
    }

    @NotNull
    public BufferBuilder getClearviewBuffer(@NotNull RegionRenderCacheBuilder builder, @NotNull ClearviewRenderLayer layer) {
        return this.getClearviewBuffers(builder)[layer.ordinal()];
    }

    @NotNull
    public BufferBuilder getClearviewScratchBuffer(@NotNull RegionRenderCacheBuilder builder) {
        return this.scratchBuilders.computeIfAbsent(builder, key -> new BufferBuilder(4096));
    }

    @Nullable
    public CompiledChunkData getCompiledData(@NotNull CompiledChunk compiledChunk) {
        return this.compiledChunks.get(compiledChunk);
    }

    @NotNull
    public ChunkGlBuffers getOrCreateChunkBuffers(@NotNull RenderChunk renderChunk) {
        return this.chunkBuffers.computeIfAbsent(renderChunk, key -> new ChunkGlBuffers());
    }

    public void deleteChunkBuffers(@NotNull RenderChunk renderChunk) {
        ChunkGlBuffers buffers = this.chunkBuffers.remove(renderChunk);
        if (buffers != null) {
            buffers.deleteAll();
        }
        CompiledChunk compiled = renderChunk.getCompiledChunk();
        if (compiled != null && compiled != CompiledChunk.DUMMY) {
            this.compiledChunks.remove(compiled);
        }
    }

    public void clearWorldState() {
        this.unloaded = true;
        for (ChunkGlBuffers buffers : this.chunkBuffers.values()) {
            buffers.deleteAll();
        }
        if (this.nightVisionLightmapTexture != null) {
            this.nightVisionLightmapTexture.deleteGlTexture();
            this.nightVisionLightmapTexture = null;
        }
        this.nightVisionLightmapLocation = null;
        for (RenderChunkEntry entry : this.nothiriumChunks.values()) {
            entry.buffers().deleteAll();
        }
        this.nothiriumChunks.clear();
        this.chunkBuffers.clear();
        this.compiledChunks.clear();
        this.clearviewBuilders.clear();
        this.scratchBuilders.clear();
        this.trackedShipGlassPositions.clear();
        this.visibleShipMasks.clear();
        this.visibleShipWaterMasks.clear();
        this.worldMaskChunks.clear();
        this.worldWaterMaskChunks.clear();
        this.opaqueLiquidChunks.clear();
        this.translucentLiquidChunks.clear();
        this.inShipSolidPass = false;
        this.inShipTranslucentPass = false;
        this.inUnderwaterVisionPass = false;
        this.maskOutUnderwaterVisionTranslucent = false;
        this.hasStencilMask = false;
        this.hasUnderwaterVisionMask = false;
        this.hasVisibleClearviewGlass = false;
        this.hasVisibleWaterClearviewGlass = false;
        this.shipGlassDirty = false;
        this.currentCamera = null;
    }

    public static class CompiledChunkData {
        public int usedMask;
        public int startedMask;
        @Nullable
        public BufferBuilder.State translucentLiquidState;

        public boolean isLayerEmpty(@NotNull ClearviewRenderLayer layer) {
            return (this.usedMask & (1 << layer.ordinal())) == 0;
        }

        public void setLayerUsed(@NotNull ClearviewRenderLayer layer) {
            this.usedMask |= 1 << layer.ordinal();
        }

        public boolean isLayerStarted(@NotNull ClearviewRenderLayer layer) {
            return (this.startedMask & (1 << layer.ordinal())) != 0;
        }

        public void setLayerStarted(@NotNull ClearviewRenderLayer layer) {
            this.startedMask |= 1 << layer.ordinal();
        }
    }

    public static class ChunkGlBuffers {
        @NotNull
        public VertexBuffer[] vertexBuffers = new VertexBuffer[ClearviewRenderLayer.values().length];
        @NotNull
        public int[] displayLists = new int[]{-1, -1, -1, -1};

        @NotNull
        public VertexBuffer getOrCreateVertexBuffer(@NotNull ClearviewRenderLayer layer) {
            int index = layer.ordinal();
            VertexBuffer existing = this.vertexBuffers[index];
            if (existing == null) {
                boolean isMaskLayer = layer == ClearviewRenderLayer.CLEARVIEW_MASK || layer == ClearviewRenderLayer.CLEARVIEW_WATER_MASK;
                VertexFormat format = isMaskLayer ? DefaultVertexFormats.POSITION : DefaultVertexFormats.BLOCK;
                existing = new VertexBuffer(format);
                this.vertexBuffers[index] = existing;
            }
            return existing;
        }

        public int getOrCreateDisplayList(@NotNull ClearviewRenderLayer layer) {
            int index = layer.ordinal();
            int existing = this.displayLists[index];
            if (existing < 0) {
                existing = GLAllocation.generateDisplayLists(1);
                this.displayLists[index] = existing;
            }
            return existing;
        }

        public void deleteAll() {
            for (int index = 0; index < this.vertexBuffers.length; index++) {
                VertexBuffer buffer = this.vertexBuffers[index];
                if (buffer != null) {
                    buffer.deleteGlBuffers();
                    this.vertexBuffers[index] = null;
                }
            }
            for (int index = 0; index < this.displayLists.length; index++) {
                int list = this.displayLists[index];
                if (list >= 0) {
                    GLAllocation.deleteDisplayLists(list, 1);
                    this.displayLists[index] = -1;
                }
            }
        }
    }

    public record RenderChunkEntry(@NotNull BlockPos position, @Nullable RenderChunk renderChunk, @NotNull ChunkGlBuffers buffers) {}

    public record ShipMaskBlock(int dx, int dy, int dz, int faceMask) {}

    public record ShipMaskBatch(@NotNull BlockPos anchor, @NotNull float[] matrix, @NotNull List<ShipMaskBlock> blocks) {}

    public record ShipMaskQuad(
        double x0, double y0, double z0,
        double x1, double y1, double z1,
        double x2, double y2, double z2,
        double x3, double y3, double z3
    ) {}

    public record ShipWaterMaskBatch(@NotNull BlockPos anchor, @NotNull float[] matrix, @NotNull List<ShipMaskQuad> quads) {}

    @NotNull
    private BufferBuilder[] getClearviewBuffers(@NotNull RegionRenderCacheBuilder builder) {
        return this.clearviewBuilders.computeIfAbsent(builder, key -> new BufferBuilder[]{
            new BufferBuilder(131072),
            new BufferBuilder(262144),
            new BufferBuilder(32768),
            new BufferBuilder(32768)
        });
    }

    @NotNull
    public ChunkBuild beginChunkBuild(@NotNull RegionRenderCacheBuilder builder) {
        return new ChunkBuild(this.getClearviewBuffers(builder), new CompiledChunkData());
    }

    // Keep the layer flags and the exact buffers they describe together until rebuildChunk finishes,
    // even if the client unloads the world and clears its builder pool mid-rebuild.
    public record ChunkBuild(@NotNull BufferBuilder[] buffers, @NotNull CompiledChunkData data) {
        @NotNull
        public BufferBuilder buffer(@NotNull ClearviewRenderLayer layer) {
            return this.buffers[layer.ordinal()];
        }

        public void finish(float x, float y, float z) {
            for (ClearviewRenderLayer layer : ClearviewRenderLayer.values()) {
                if (!this.data.isLayerStarted(layer)) continue;
                BufferBuilder buffer = this.buffer(layer);
                if (layer == ClearviewRenderLayer.TRANSLUCENT_LIQUID && !this.data.isLayerEmpty(layer)) {
                    buffer.sortVertexData(x, y, z);
                    this.data.translucentLiquidState = buffer.getVertexState();
                }
                buffer.finishDrawing();
            }
        }
    }
}
