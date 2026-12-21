package anightdazingzoroark.squirreltweaks.client.clearview;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import com.google.common.util.concurrent.Futures;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListenableFutureTask;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.util.List;

/**
 * Coordinates Clearview Glass stencil masking, diverted liquid rendering,
 * and underwater vision re-render passes.
 */
@SideOnly(Side.CLIENT)
public class ClearviewGlassRenderer {
    public static final float UNDERWATER_VISION_FOG_DENSITY = 0.01F;
    public static final float UNDERWATER_SKY_TINT_ALPHA = 0.85F;

    public static boolean isLiquid(@NotNull IBlockState state) {
        Block block = state.getBlock();
        return block instanceof BlockLiquid || block instanceof IFluidBlock;
    }

    public static boolean isTopLiquidQuad(int @NotNull[] vertices, int offset, int stride, double blockY) {
        for (int vertex = 0; vertex < 4; vertex++) {
            if (Float.intBitsToFloat(vertices[offset + vertex * stride + 1]) <= blockY + 0.01) return false;
        }
        float x0 = Float.intBitsToFloat(vertices[offset]);
        float z0 = Float.intBitsToFloat(vertices[offset + 2]);
        float x1 = Float.intBitsToFloat(vertices[offset + stride]);
        float z1 = Float.intBitsToFloat(vertices[offset + stride + 2]);
        float x2 = Float.intBitsToFloat(vertices[offset + stride * 2]);
        float z2 = Float.intBitsToFloat(vertices[offset + stride * 2 + 2]);
        return (x1 - x0) * (z2 - z0) != (z1 - z0) * (x2 - x0);
    }

    public static boolean isOpenLiquidSurface(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos
    ) {
        if (!state.shouldSideBeRendered(blockAccess, pos, EnumFacing.UP)) return false;
        BlockPos abovePos = pos.up();
        IBlockState aboveState = blockAccess.getBlockState(abovePos);
        return aboveState.getBlock() != SquirrelTweaksBlocks.CLEARVIEW_GLASS
            && !aboveState.isOpaqueCube();
    }

    public static boolean hasNonTopLiquidFace(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos
    ) {
        return state.shouldSideBeRendered(blockAccess, pos, EnumFacing.DOWN)
            || state.shouldSideBeRendered(blockAccess, pos, EnumFacing.NORTH)
            || state.shouldSideBeRendered(blockAccess, pos, EnumFacing.SOUTH)
            || state.shouldSideBeRendered(blockAccess, pos, EnumFacing.WEST)
            || state.shouldSideBeRendered(blockAccess, pos, EnumFacing.EAST);
    }

    public static boolean emitBlockMaskFaces(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos,
        @NotNull BufferBuilder buffer,
        double x0,
        double y0,
        double z0
    ) {
        int faceMask = 0;
        for (EnumFacing side : EnumFacing.VALUES) {
            if (state.shouldSideBeRendered(blockAccess, pos, side)) {
                faceMask |= 1 << side.ordinal();
            }
        }
        if (faceMask == 0) return false;
        emitMaskFaces(buffer, x0, y0, z0, 1.0, faceMask);
        return true;
    }

    public static double getWorldWaterTopHeight(@NotNull IBlockAccess blockAccess, @NotNull BlockPos waterPos) {
        IBlockState waterState = blockAccess.getBlockState(waterPos);
        if (waterState.getMaterial() != Material.WATER) return waterPos.getY();
        if (waterPos.getY() < 255 && blockAccess.getBlockState(waterPos.up()).getMaterial() == Material.WATER) {
            return waterPos.getY() + 1.0;
        }
        Block block = waterState.getBlock();
        if (block instanceof BlockLiquid) {
            return waterPos.getY() + 1.0 - BlockLiquid.getLiquidHeightPercent(waterState.getValue(BlockLiquid.LEVEL));
        }
        if (block instanceof IFluidBlock fluidBlock && blockAccess instanceof World world) {
            return waterPos.getY() + Math.clamp(Math.abs(fluidBlock.getFilledPercentage(world, waterPos)), 0.0, 1.0);
        }
        return waterPos.getY() + 1.0;
    }

    public static boolean emitWorldGlassWaterMaskFaces(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos,
        @NotNull BufferBuilder buffer,
        double x0,
        double y0,
        double z0
    ) {
        boolean emitted = false;
        for (EnumFacing side : EnumFacing.VALUES) {
            if (!state.shouldSideBeRendered(blockAccess, pos, side)) continue;
            BlockPos adjPos = pos.offset(side);
            if (blockAccess.getBlockState(adjPos).getMaterial() != Material.WATER) continue;
            double topOffset = side.getAxis().isHorizontal()
                ? Math.clamp(getWorldWaterTopHeight(blockAccess, adjPos) - adjPos.getY(), 0.0, 1.0)
                : 1.0;
            if (topOffset <= 0.0) continue;
            emitMaskFaces(buffer, x0, y0, z0, topOffset, 1 << side.ordinal());
            emitted = true;
        }
        return emitted;
    }

    public static int getWorldGlassWaterFaceMask(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos
    ) {
        int waterFaceMask = 0;
        for (EnumFacing side : EnumFacing.VALUES) {
            if (state.shouldSideBeRendered(blockAccess, pos, side)
                && blockAccess.getBlockState(pos.offset(side)).getMaterial() == Material.WATER) {
                waterFaceMask |= 1 << side.ordinal();
            }
        }
        return waterFaceMask;
    }

    public static float @NotNull [] buildShipTransformMatrix(
        @NotNull Vec3d origin,
        @NotNull Vec3d axisX,
        @NotNull Vec3d axisY,
        @NotNull Vec3d axisZ
    ) {
        return new float[]{
            (float) axisX.x, (float) axisX.y, (float) axisX.z, 0.0F,
            (float) axisY.x, (float) axisY.y, (float) axisY.z, 0.0F,
            (float) axisZ.x, (float) axisZ.y, (float) axisZ.z, 0.0F,
            (float) origin.x, (float) origin.y, (float) origin.z, 1.0F
        };
    }

    public static float @NotNull [] computeUnderwaterFogColor(
        @NotNull Entity viewEntity,
        float bossColorModifier,
        float bossColorModifierPrev,
        float partialTicks,
        boolean anaglyph
    ) {
        float respirationBoost = 0.0F;
        if (viewEntity instanceof EntityLivingBase living) {
            respirationBoost = EnchantmentHelper.getRespirationModifier(living) * 0.2F;
        }
        float waterBreathingBoost = respirationBoost * 0.3F + 0.6F;
        float fogR = 0.02F + waterBreathingBoost;
        float fogG = 0.02F + waterBreathingBoost;
        float fogB = 0.2F + waterBreathingBoost;

        if (bossColorModifier > 0.0F) {
            float boss = bossColorModifierPrev + (bossColorModifier - bossColorModifierPrev) * partialTicks;
            fogR = fogR * (1.0F - boss) + fogR * 0.7F * boss;
            fogG = fogG * (1.0F - boss) + fogG * 0.6F * boss;
            fogB = fogB * (1.0F - boss) + fogB * 0.6F * boss;
        }

        float maxChannel = Math.max(fogR, Math.max(fogG, fogB));
        if (maxChannel > 0.0F) {
            float scale = 1.0F / maxChannel;
            fogR *= scale;
            fogG *= scale;
            fogB *= scale;
        }

        if (anaglyph) {
            float anaR = (fogR * 30.0F + fogG * 59.0F + fogB * 11.0F) / 100.0F;
            float anaG = (fogR * 30.0F + fogG * 70.0F) / 100.0F;
            float anaB = (fogR * 30.0F + fogB * 70.0F) / 100.0F;
            fogR = anaR;
            fogG = anaG;
            fogB = anaB;
        }

        return new float[]{
            Math.clamp(fogR, 0.0F, 1.0F),
            Math.clamp(fogG, 0.0F, 1.0F),
            Math.clamp(fogB, 0.0F, 1.0F)
        };
    }

    public static void fillNightVisionLightmapColors(
        @NotNull World world,
        float torchFlickerX,
        float bossColorModifier,
        float bossColorModifierPrev,
        float gammaSetting,
        float partialTicks,
        int @NotNull [] targetColors
    ) {
        float sunBrightness = world.getSunBrightness(1.0F);
        float skyFactor = sunBrightness * 0.95F + 0.05F;
        float[] brightnessTable = world.provider.getLightBrightnessTable();
        boolean lightningActive = world.getLastLightningBolt() > 0;
        boolean isEnd = world.provider.getDimensionType().getId() == 1;

        for (int index = 0; index < 256; index++) {
            float skyLight = lightningActive ? brightnessTable[index / 16] : brightnessTable[index / 16] * skyFactor;
            float blockLight = brightnessTable[index % 16] * (torchFlickerX * 0.1F + 1.5F);
            float skyRed = skyLight * (sunBrightness * 0.65F + 0.35F);
            float skyGreen = skyLight * (sunBrightness * 0.65F + 0.35F);
            float blockGreen = blockLight * ((blockLight * 0.6F + 0.4F) * 0.6F + 0.4F);
            float blockBlue = blockLight * (blockLight * blockLight * 0.6F + 0.4F);
            float red = (skyRed + blockLight) * 0.96F + 0.03F;
            float green = (skyGreen + blockGreen) * 0.96F + 0.03F;
            float blue = (skyLight + blockBlue) * 0.96F + 0.03F;

            if (bossColorModifier > 0.0F) {
                float boss = bossColorModifierPrev + (bossColorModifier - bossColorModifierPrev) * partialTicks;
                red = red * (1.0F - boss) + red * 0.7F * boss;
                green = green * (1.0F - boss) + green * 0.6F * boss;
                blue = blue * (1.0F - boss) + blue * 0.6F * boss;
            }

            if (isEnd) {
                red = 0.22F + blockLight * 0.75F;
                green = 0.28F + blockGreen * 0.75F;
                blue = 0.25F + blockBlue * 0.75F;
            }

            float[] colors = new float[]{red, green, blue};
            world.provider.getLightmapColors(partialTicks, sunBrightness, skyLight, blockLight, colors);
            red = Math.clamp(colors[0], 0.0F, 1.0F);
            green = Math.clamp(colors[1], 0.0F, 1.0F);
            blue = Math.clamp(colors[2], 0.0F, 1.0F);

            float maxChannel = Math.max(red, Math.max(green, blue));
            if (maxChannel > 0.0F) {
                float scale = 1.0F / maxChannel;
                red = Math.clamp(red * scale, 0.0F, 1.0F);
                green = Math.clamp(green * scale, 0.0F, 1.0F);
                blue = Math.clamp(blue * scale, 0.0F, 1.0F);
            }

            float invR = 1.0F - red;
            float invG = 1.0F - green;
            float invB = 1.0F - blue;
            invR = 1.0F - invR * invR * invR * invR;
            invG = 1.0F - invG * invG * invG * invG;
            invB = 1.0F - invB * invB * invB * invB;
            red = Math.clamp((red * (1.0F - gammaSetting) + invR * gammaSetting) * 0.96F + 0.03F, 0.0F, 1.0F);
            green = Math.clamp((green * (1.0F - gammaSetting) + invG * gammaSetting) * 0.96F + 0.03F, 0.0F, 1.0F);
            blue = Math.clamp((blue * (1.0F - gammaSetting) + invB * gammaSetting) * 0.96F + 0.03F, 0.0F, 1.0F);

            int rByte = (int) (red * 255.0F);
            int gByte = (int) (green * 255.0F);
            int bByte = (int) (blue * 255.0F);
            targetColors[index] = 0xFF000000 | rByte << 16 | gByte << 8 | bByte;
        }
    }

    @NotNull
    public static ListenableFuture<Object> uploadClearviewChunk(
        @NotNull ChunkRenderDispatcher dispatcher,
        @NotNull ClearviewRenderLayer layer,
        @NotNull BufferBuilder buffer,
        @NotNull RenderChunk renderChunk,
        double distanceSq
    ) {
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) {
            ClearviewPassState state = ClearviewPassState.get(renderChunk.getWorld());
            if (state != null) {
                ClearviewPassState.ChunkGlBuffers chunkBuffers = state.getOrCreateChunkBuffers(renderChunk);
                if (OpenGlHelper.useVbo()) {
                    dispatcher.vertexUploader.setVertexBuffer(chunkBuffers.getOrCreateVertexBuffer(layer));
                    dispatcher.vertexUploader.draw(buffer);
                }
                else {
                    int list = chunkBuffers.getOrCreateDisplayList(layer);
                    GlStateManager.glNewList(list, GL11.GL_COMPILE);
                    GlStateManager.pushMatrix();
                    renderChunk.multModelviewMatrix();
                    dispatcher.worldVertexUploader.draw(buffer);
                    GlStateManager.popMatrix();
                    GlStateManager.glEndList();
                }
            }
            buffer.setTranslation(0.0, 0.0, 0.0);
            return Futures.immediateFuture(null);
        }
        ListenableFutureTask<Object> task = ListenableFutureTask.create(
            () -> uploadClearviewChunk(dispatcher, layer, buffer, renderChunk, distanceSq),
            null
        );
        synchronized (dispatcher.queueChunkUploads) {
            dispatcher.queueChunkUploads.add(dispatcher.new PendingUpload(task, distanceSq));
            return task;
        }
    }

    public static void prepareSolidPass(
        @NotNull RenderGlobal renderGlobal,
        @NotNull Entity viewEntity,
        @NotNull ICamera camera,
        int pass,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        state.currentCamera = camera;
        state.inShipSolidPass = false;
        state.inShipTranslucentPass = false;
        state.inUnderwaterVisionPass = false;
        state.maskOutUnderwaterVisionTranslucent = false;
        state.hasVisibleClearviewGlass = false;
        state.hasVisibleWaterClearviewGlass = false;
        state.hasStencilMask = false;
        state.hasUnderwaterVisionMask = false;
        state.visibleShipMasks.clear();
        state.visibleShipWaterMasks.clear();
        state.worldMaskChunks.clear();
        state.worldWaterMaskChunks.clear();
        state.opaqueLiquidChunks.clear();
        state.translucentLiquidChunks.clear();
        if (world == null) return;

        boolean underwaterVision = SquirrelTweaksConfig.clearviewGlass.underwaterVision;
        for (RenderGlobal.ContainerLocalRenderInformation info : renderGlobal.renderInfos) {
            RenderChunk renderChunk = info.renderChunk;
            CompiledChunk compiled = renderChunk.getCompiledChunk();
            ClearviewPassState.CompiledChunkData compiledData = state.getCompiledData(compiled);
            if (compiledData == null || compiledData.usedMask == 0) continue;
            ClearviewPassState.ChunkGlBuffers buffers = state.chunkBuffers.get(renderChunk);
            if (buffers == null) continue;
            ClearviewPassState.RenderChunkEntry entry = new ClearviewPassState.RenderChunkEntry(renderChunk.getPosition(), renderChunk, buffers);
            if (!compiledData.isLayerEmpty(ClearviewRenderLayer.CLEARVIEW_MASK)) {
                state.worldMaskChunks.add(entry);
            }
            if (underwaterVision && !compiledData.isLayerEmpty(ClearviewRenderLayer.CLEARVIEW_WATER_MASK)) {
                state.worldWaterMaskChunks.add(entry);
            }
            if (!compiledData.isLayerEmpty(ClearviewRenderLayer.OPAQUE_LIQUID)) {
                state.opaqueLiquidChunks.add(entry);
            }
            if (!compiledData.isLayerEmpty(ClearviewRenderLayer.TRANSLUCENT_LIQUID)) {
                state.translucentLiquidChunks.add(entry);
            }
        }

        for (ClearviewPassState.RenderChunkEntry entry : state.nothiriumChunks.values()) {
            BlockPos pos = entry.position();
            if (!world.isBlockLoaded(pos) || !camera.isBoundingBoxInFrustum(new AxisAlignedBB(pos, pos.add(16, 16, 16)))) continue;
            ClearviewPassState.ChunkGlBuffers buffers = entry.buffers();
            if (buffers.vertexBuffers[ClearviewRenderLayer.CLEARVIEW_MASK.ordinal()] != null
                || buffers.displayLists[ClearviewRenderLayer.CLEARVIEW_MASK.ordinal()] >= 0) {
                state.worldMaskChunks.add(entry);
            }
            if (underwaterVision && (buffers.vertexBuffers[ClearviewRenderLayer.CLEARVIEW_WATER_MASK.ordinal()] != null
                || buffers.displayLists[ClearviewRenderLayer.CLEARVIEW_WATER_MASK.ordinal()] >= 0)) {
                state.worldWaterMaskChunks.add(entry);
            }
            if (buffers.vertexBuffers[ClearviewRenderLayer.OPAQUE_LIQUID.ordinal()] != null
                || buffers.displayLists[ClearviewRenderLayer.OPAQUE_LIQUID.ordinal()] >= 0) {
                state.opaqueLiquidChunks.add(entry);
            }
        }

        if (Loader.isModLoaded("valkyrienskies") && !state.trackedShipGlassPositions.isEmpty()) {
            double viewX = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
            double viewY = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
            double viewZ = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;
            ClearviewShipMaskRenderer.collectVisibleShipMasks(world, camera, viewX, viewY, viewZ, state);
        }

        state.hasVisibleClearviewGlass = !state.worldMaskChunks.isEmpty() || !state.visibleShipMasks.isEmpty();
        state.hasVisibleWaterClearviewGlass = underwaterVision
            && (!state.worldWaterMaskChunks.isEmpty() || !state.visibleShipWaterMasks.isEmpty());
        if (state.visibleShipMasks.isEmpty() || state.opaqueLiquidChunks.isEmpty() || !hasStencilAvailable(mc)) {
            return;
        }

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xFF);
        GL11.glClearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);

        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        renderShipMasks(state.visibleShipMasks, state);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.depthMask(true);
        restoreColorMask(mc, pass);
        GL11.glDisable(GL11.GL_STENCIL_TEST);

        state.inShipSolidPass = true;
    }

    public static void renderOpaqueLiquids(
        @NotNull Entity viewEntity,
        int pass,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null) return;

        double viewX = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
        double viewY = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
        double viewZ = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;

        if (state.shipGlassDirty && Loader.isModLoaded("valkyrienskies")) {
            ClearviewShipMaskRenderer.collectVisibleShipMasks(world, state.currentCamera, viewX, viewY, viewZ, state);
            state.hasVisibleClearviewGlass = !state.worldMaskChunks.isEmpty() || !state.visibleShipMasks.isEmpty();
            state.hasVisibleWaterClearviewGlass = SquirrelTweaksConfig.clearviewGlass.underwaterVision
                && (!state.worldWaterMaskChunks.isEmpty() || !state.visibleShipWaterMasks.isEmpty());
        }

        if (state.opaqueLiquidChunks.isEmpty()) return;

        if (!state.hasVisibleClearviewGlass || !hasStencilAvailable(mc)) {
            renderWorldChunksForLayer(state.opaqueLiquidChunks, ClearviewRenderLayer.OPAQUE_LIQUID, viewX, viewY, viewZ, false);
            return;
        }

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xFF);
        GL11.glClearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);

        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1.0F, -1.0F);
        renderMaskGeometry(
            state.worldMaskChunks,
            ClearviewRenderLayer.CLEARVIEW_MASK,
            state.visibleShipMasks,
            null,
            state,
            viewX,
            viewY,
            viewZ,
            true
        );
        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        restoreColorMask(mc, pass);

        GL11.glStencilMask(0x00);
        GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        renderWorldChunksForLayer(state.opaqueLiquidChunks, ClearviewRenderLayer.OPAQUE_LIQUID, viewX, viewY, viewZ, false);

        GL11.glStencilMask(0xFF);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    public static void renderUnderwaterVisionOpaquePass(
        @NotNull EntityRenderer entityRenderer,
        @NotNull RenderGlobal renderGlobal,
        @NotNull Entity viewEntity,
        @NotNull ICamera camera,
        int pass,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        if (!SquirrelTweaksConfig.clearviewGlass.underwaterVision) return;
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null) return;

        double viewX = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
        double viewY = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
        double viewZ = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;

        if (state.shipGlassDirty && Loader.isModLoaded("valkyrienskies")) {
            ClearviewShipMaskRenderer.collectVisibleShipMasks(world, camera, viewX, viewY, viewZ, state);
            state.hasVisibleClearviewGlass = !state.worldMaskChunks.isEmpty() || !state.visibleShipMasks.isEmpty();
            state.hasVisibleWaterClearviewGlass = !state.worldWaterMaskChunks.isEmpty() || !state.visibleShipWaterMasks.isEmpty();
        }
        if (!state.hasVisibleWaterClearviewGlass || !hasStencilAvailable(mc)) return;

        updateNightVisionLightmap(entityRenderer, partialTicks, state);

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xFF);
        GL11.glClearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);

        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LESS);
        GlStateManager.disableAlpha();
        GlStateManager.enableCull();
        GlStateManager.cullFace(GlStateManager.CullFace.FRONT);
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(1.0F, 1.0F);
        renderMaskGeometry(
            state.worldWaterMaskChunks,
            ClearviewRenderLayer.CLEARVIEW_WATER_MASK,
            null,
            state.visibleShipWaterMasks,
            state,
            viewX,
            viewY,
            viewZ,
            true
        );
        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.cullFace(GlStateManager.CullFace.BACK);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.enableAlpha();
        restoreColorMask(mc, pass);

        GL11.glStencilMask(0x00);
        GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);

        float[] fogColor = applyUnderwaterVisionFog(entityRenderer, viewEntity, partialTicks, mc.gameSettings.anaglyph);

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO
        );
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.color(fogColor[0], fogColor[1], fogColor[2], UNDERWATER_SKY_TINT_ALPHA);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder skyBuffer = tessellator.getBuffer();
        skyBuffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        skyBuffer.pos(-1.0, -1.0, 0.999999).endVertex();
        skyBuffer.pos(1.0, -1.0, 0.999999).endVertex();
        skyBuffer.pos(1.0, 1.0, 0.999999).endVertex();
        skyBuffer.pos(-1.0, 1.0, 0.999999).endVertex();
        tessellator.draw();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);

        ResourceLocation originalLightmap = entityRenderer.locationLightMap;
        entityRenderer.locationLightMap = state.nightVisionLightmapLocation;
        state.inUnderwaterVisionPass = true;

        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        RenderHelper.disableStandardItemLighting();

        GlStateManager.pushMatrix();
        GlStateManager.disableAlpha();
        renderGlobal.renderBlockLayer(BlockRenderLayer.SOLID, partialTicks, pass, viewEntity);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).setBlurMipmap(false, mc.gameSettings.mipmapLevels > 0);
        renderGlobal.renderBlockLayer(BlockRenderLayer.CUTOUT_MIPPED, partialTicks, pass, viewEntity);
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).restoreLastBlurMipmap();
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).setBlurMipmap(false, false);
        renderGlobal.renderBlockLayer(BlockRenderLayer.CUTOUT, partialTicks, pass, viewEntity);
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).restoreLastBlurMipmap();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.popMatrix();

        if (!entityRenderer.debugView && renderGlobal.renderEntitiesStartupCounter <= 0) {
            GlStateManager.pushMatrix();
            RenderHelper.enableStandardItemLighting();
            ForgeHooksClient.setRenderPass(0);
            renderGlobal.renderEntities(viewEntity, camera, partialTicks);
            ForgeHooksClient.setRenderPass(0);
            RenderHelper.disableStandardItemLighting();
            entityRenderer.disableLightmap();
            GlStateManager.popMatrix();
        }

        state.inUnderwaterVisionPass = false;
        entityRenderer.locationLightMap = originalLightmap;
        entityRenderer.setupFog(0, partialTicks);
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GL11.glStencilMask(0xFF);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    public static void prepareTranslucentPass(
        @NotNull Entity viewEntity,
        int pass,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        state.hasStencilMask = false;
        state.hasUnderwaterVisionMask = false;
        state.inShipTranslucentPass = false;
        state.maskOutUnderwaterVisionTranslucent = false;
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null || !state.hasVisibleClearviewGlass) return;
        boolean needWaterMask = SquirrelTweaksConfig.clearviewGlass.underwaterVision && state.hasVisibleWaterClearviewGlass;
        if (state.translucentLiquidChunks.isEmpty() && state.visibleShipMasks.isEmpty() && !needWaterMask) return;
        if (!hasStencilAvailable(mc)) return;

        double viewX = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
        double viewY = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
        double viewZ = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xFF);
        GL11.glClearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glStencilMask(0x01);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 0x01, 0x01);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);

        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableAlpha();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1.0F, -1.0F);
        renderMaskGeometry(
            state.worldMaskChunks,
            ClearviewRenderLayer.CLEARVIEW_MASK,
            state.visibleShipMasks,
            null,
            state,
            viewX,
            viewY,
            viewZ,
            false
        );

        if (needWaterMask) {
            GL11.glStencilMask(0x02);
            GL11.glStencilFunc(GL11.GL_ALWAYS, 0x02, 0x02);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
            GlStateManager.depthFunc(GL11.GL_LESS);
            GlStateManager.enableCull();
            GlStateManager.cullFace(GlStateManager.CullFace.FRONT);
            GlStateManager.doPolygonOffset(1.0F, 1.0F);
            renderMaskGeometry(
                state.worldWaterMaskChunks,
                ClearviewRenderLayer.CLEARVIEW_WATER_MASK,
                null,
                state.visibleShipWaterMasks,
                state,
                viewX,
                viewY,
                viewZ,
                false
            );
            GlStateManager.cullFace(GlStateManager.CullFace.BACK);
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            state.hasUnderwaterVisionMask = true;
        }

        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        if (!mc.gameSettings.fancyGraphics) {
            GlStateManager.depthMask(true);
        }
        restoreColorMask(mc, pass);
        if (state.hasUnderwaterVisionMask) {
            state.maskOutUnderwaterVisionTranslucent = true;
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            GL11.glStencilMask(0x00);
            GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x02);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        }
        else {
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }

        state.hasStencilMask = true;
        if (Loader.isModLoaded("valkyrienskies")) {
            state.inShipTranslucentPass = true;
        }
    }

    public static void renderTranslucentLiquids(
        @NotNull Entity viewEntity,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || state.translucentLiquidChunks.isEmpty()) return;

        double viewX = viewEntity.lastTickPosX + (viewEntity.posX - viewEntity.lastTickPosX) * partialTicks;
        double viewY = viewEntity.lastTickPosY + (viewEntity.posY - viewEntity.lastTickPosY) * partialTicks;
        double viewZ = viewEntity.lastTickPosZ + (viewEntity.posZ - viewEntity.lastTickPosZ) * partialTicks;

        if (!state.hasVisibleClearviewGlass || !state.hasStencilMask) {
            renderWorldChunksForLayer(state.translucentLiquidChunks, ClearviewRenderLayer.TRANSLUCENT_LIQUID, viewX, viewY, viewZ, true);
            return;
        }

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0x00);
        GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x01);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        renderWorldChunksForLayer(state.translucentLiquidChunks, ClearviewRenderLayer.TRANSLUCENT_LIQUID, viewX, viewY, viewZ, true);
        if (state.maskOutUnderwaterVisionTranslucent) {
            GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x02);
        }
        else {
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
    }

    public static void renderUnderwaterVisionTranslucentBlocks(
        @NotNull EntityRenderer entityRenderer,
        @NotNull RenderGlobal renderGlobal,
        @NotNull Entity viewEntity,
        int pass,
        float partialTicks,
        @NotNull Operation<Integer> translucentOperation,
        @NotNull ClearviewPassState state
    ) {
        if (!state.hasUnderwaterVisionMask) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;

        if (state.nightVisionLightmapLocation == null) {
            updateNightVisionLightmap(entityRenderer, partialTicks, state);
        }

        ResourceLocation originalLightmap = entityRenderer.locationLightMap;
        entityRenderer.locationLightMap = state.nightVisionLightmapLocation;
        state.inUnderwaterVisionPass = true;
        if (Loader.isModLoaded("valkyrienskies")) {
            state.inShipTranslucentPass = true;
        }

        applyUnderwaterVisionFog(entityRenderer, viewEntity, partialTicks, mc.gameSettings.anaglyph);

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0x00);
        GL11.glStencilFunc(GL11.GL_EQUAL, 0x02, 0x02);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO
        );
        GlStateManager.depthMask(false);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        translucentOperation.call(renderGlobal, BlockRenderLayer.TRANSLUCENT, (double) partialTicks, pass, viewEntity);

        state.inShipTranslucentPass = false;
        state.inUnderwaterVisionPass = false;
        entityRenderer.locationLightMap = originalLightmap;
        entityRenderer.setupFog(0, partialTicks);
        GL11.glStencilFunc(GL11.GL_EQUAL, 0, 0x02);
    }

    public static void renderUnderwaterVisionTranslucentEntities(
        @NotNull EntityRenderer entityRenderer,
        @NotNull RenderGlobal renderGlobal,
        @NotNull Entity viewEntity,
        @NotNull ICamera camera,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        if (!state.hasUnderwaterVisionMask) {
            if (state.maskOutUnderwaterVisionTranslucent) {
                state.maskOutUnderwaterVisionTranslucent = false;
                GL11.glStencilMask(0xFF);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            state.maskOutUnderwaterVisionTranslucent = false;
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            return;
        }

        state.maskOutUnderwaterVisionTranslucent = false;
        if (entityRenderer.debugView || renderGlobal.renderEntitiesStartupCounter > 0) {
            GL11.glStencilMask(0xFF);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            return;
        }
        if (state.nightVisionLightmapLocation == null) {
            updateNightVisionLightmap(entityRenderer, partialTicks, state);
        }

        ResourceLocation originalLightmap = entityRenderer.locationLightMap;
        entityRenderer.locationLightMap = state.nightVisionLightmapLocation;
        state.inUnderwaterVisionPass = true;

        applyUnderwaterVisionFog(entityRenderer, viewEntity, partialTicks, mc.gameSettings.anaglyph);

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0x00);
        GL11.glStencilFunc(GL11.GL_EQUAL, 0x02, 0x02);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);

        RenderHelper.enableStandardItemLighting();
        ForgeHooksClient.setRenderPass(1);
        renderGlobal.renderEntities(viewEntity, camera, partialTicks);
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO
        );
        ForgeHooksClient.setRenderPass(-1);
        RenderHelper.disableStandardItemLighting();

        state.inUnderwaterVisionPass = false;
        entityRenderer.locationLightMap = originalLightmap;
        entityRenderer.setupFog(0, partialTicks);
        GL11.glStencilMask(0xFF);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    public static void emitMaskFaces(@NotNull BufferBuilder buffer, double x0, double y0, double z0, double topOffset, int faceMask) {
        double x1 = x0 + 1.0;
        double y1 = y0 + topOffset;
        double z1 = z0 + 1.0;
        if ((faceMask & (1 << EnumFacing.DOWN.ordinal())) != 0) {
            buffer.pos(x0, y0, z1).endVertex();
            buffer.pos(x0, y0, z0).endVertex();
            buffer.pos(x1, y0, z0).endVertex();
            buffer.pos(x1, y0, z1).endVertex();
        }
        if ((faceMask & (1 << EnumFacing.UP.ordinal())) != 0) {
            buffer.pos(x0, y1, z0).endVertex();
            buffer.pos(x0, y1, z1).endVertex();
            buffer.pos(x1, y1, z1).endVertex();
            buffer.pos(x1, y1, z0).endVertex();
        }
        if ((faceMask & (1 << EnumFacing.NORTH.ordinal())) != 0) {
            buffer.pos(x1, y1, z0).endVertex();
            buffer.pos(x1, y0, z0).endVertex();
            buffer.pos(x0, y0, z0).endVertex();
            buffer.pos(x0, y1, z0).endVertex();
        }
        if ((faceMask & (1 << EnumFacing.SOUTH.ordinal())) != 0) {
            buffer.pos(x0, y1, z1).endVertex();
            buffer.pos(x0, y0, z1).endVertex();
            buffer.pos(x1, y0, z1).endVertex();
            buffer.pos(x1, y1, z1).endVertex();
        }
        if ((faceMask & (1 << EnumFacing.WEST.ordinal())) != 0) {
            buffer.pos(x0, y1, z0).endVertex();
            buffer.pos(x0, y0, z0).endVertex();
            buffer.pos(x0, y0, z1).endVertex();
            buffer.pos(x0, y1, z1).endVertex();
        }
        if ((faceMask & (1 << EnumFacing.EAST.ordinal())) != 0) {
            buffer.pos(x1, y1, z1).endVertex();
            buffer.pos(x1, y0, z1).endVertex();
            buffer.pos(x1, y0, z0).endVertex();
            buffer.pos(x1, y1, z0).endVertex();
        }
    }

    private static void updateNightVisionLightmap(
        @NotNull EntityRenderer entityRenderer,
        float partialTicks,
        @NotNull ClearviewPassState state
    ) {
        Minecraft mc = entityRenderer.mc;
        World world = mc.world;
        if (world == null) return;
        if (state.nightVisionLightmapTexture == null || state.nightVisionLightmapLocation == null) {
            state.nightVisionLightmapTexture = new DynamicTexture(16, 16);
            state.nightVisionLightmapLocation = mc.getTextureManager().getDynamicTextureLocation(
                "squirreltweaks_clearview_night_vision",
                state.nightVisionLightmapTexture
            );
        }
        fillNightVisionLightmapColors(
            world,
            entityRenderer.torchFlickerX,
            entityRenderer.bossColorModifier,
            entityRenderer.bossColorModifierPrev,
            mc.gameSettings.gammaSetting,
            partialTicks,
            state.nightVisionLightmapTexture.getTextureData()
        );
        state.nightVisionLightmapTexture.updateDynamicTexture();
    }

    private static float @NotNull [] applyUnderwaterVisionFog(
        @NotNull EntityRenderer entityRenderer,
        @NotNull Entity viewEntity,
        float partialTicks,
        boolean anaglyph
    ) {
        float[] fogColor = computeUnderwaterFogColor(
            viewEntity,
            entityRenderer.bossColorModifier,
            entityRenderer.bossColorModifierPrev,
            partialTicks,
            anaglyph
        );
        GlStateManager.glFog(GL11.GL_FOG_COLOR, entityRenderer.setFogColorBuffer(fogColor[0], fogColor[1], fogColor[2], 1.0F));
        GlStateManager.setFog(GlStateManager.FogMode.EXP);
        GlStateManager.setFogDensity(UNDERWATER_VISION_FOG_DENSITY);
        GlStateManager.enableFog();
        return fogColor;
    }

    private static boolean hasStencilAvailable(@NotNull Minecraft mc) {
        Framebuffer mainFbo = mc.getFramebuffer();
        if (OpenGlHelper.isFramebufferEnabled()) {
            if (!mainFbo.isStencilEnabled()) {
                mainFbo.enableStencil();
                mainFbo.bindFramebuffer(true);
            }
            return mainFbo.isStencilEnabled();
        }
        return GL11.glGetInteger(GL11.GL_STENCIL_BITS) > 0;
    }

    private static void renderMaskGeometry(
        @NotNull List<ClearviewPassState.RenderChunkEntry> worldChunks,
        @NotNull ClearviewRenderLayer worldLayer,
        @Nullable List<ClearviewPassState.ShipMaskBatch> shipBatches,
        @Nullable List<ClearviewPassState.ShipWaterMaskBatch> shipWaterBatches,
        @NotNull ClearviewPassState state,
        double viewX,
        double viewY,
        double viewZ,
        boolean saveShaderProgram
    ) {
        int savedProgram = 0;
        if (saveShaderProgram && Loader.isModLoaded("valkyrienskies") && GLContext.getCapabilities().OpenGL20) {
            savedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            if (savedProgram != 0) {
                GL20.glUseProgram(0);
            }
        }

        GlStateManager.disableTexture2D();
        if (!worldChunks.isEmpty()) {
            renderWorldChunksForLayer(worldChunks, worldLayer, viewX, viewY, viewZ, false);
        }
        if (shipBatches != null && !shipBatches.isEmpty()) {
            renderShipMasks(shipBatches, state);
        }
        if (shipWaterBatches != null && !shipWaterBatches.isEmpty()) {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            for (ClearviewPassState.ShipWaterMaskBatch batch : shipWaterBatches) {
                state.matrixBuffer.clear();
                state.matrixBuffer.put(batch.matrix());
                state.matrixBuffer.flip();
                GlStateManager.pushMatrix();
                GlStateManager.multMatrix(state.matrixBuffer);
                buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
                for (ClearviewPassState.ShipMaskQuad quad : batch.quads()) {
                    buffer.pos(quad.x0(), quad.y0(), quad.z0()).endVertex();
                    buffer.pos(quad.x1(), quad.y1(), quad.z1()).endVertex();
                    buffer.pos(quad.x2(), quad.y2(), quad.z2()).endVertex();
                    buffer.pos(quad.x3(), quad.y3(), quad.z3()).endVertex();
                }
                tessellator.draw();
                GlStateManager.popMatrix();
            }
        }
        GlStateManager.enableTexture2D();

        if (savedProgram != 0) {
            GL20.glUseProgram(savedProgram);
        }
    }

    private static void renderShipMasks(
        @NotNull List<ClearviewPassState.ShipMaskBatch> batches,
        @NotNull ClearviewPassState state
    ) {
        if (batches.isEmpty()) return;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        for (ClearviewPassState.ShipMaskBatch batch : batches) {
            state.matrixBuffer.clear();
            state.matrixBuffer.put(batch.matrix());
            state.matrixBuffer.flip();

            GlStateManager.pushMatrix();
            GlStateManager.multMatrix(state.matrixBuffer);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
            for (ClearviewPassState.ShipMaskBlock maskBlock : batch.blocks()) {
                emitMaskFaces(buffer, maskBlock.dx(), maskBlock.dy(), maskBlock.dz(), 1.0, maskBlock.faceMask());
            }
            tessellator.draw();
            GlStateManager.popMatrix();
        }
    }

    private static void renderWorldChunksForLayer(
        @NotNull List<ClearviewPassState.RenderChunkEntry> chunks,
        @NotNull ClearviewRenderLayer layer,
        double viewX,
        double viewY,
        double viewZ,
        boolean reverse
    ) {
        if (chunks.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        boolean isMask = layer == ClearviewRenderLayer.CLEARVIEW_MASK || layer == ClearviewRenderLayer.CLEARVIEW_WATER_MASK;
        if (!isMask) {
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            mc.entityRenderer.enableLightmap();
        }

        boolean useVbo = OpenGlHelper.useVbo();
        if (useVbo) {
            GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            if (!isMask) {
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
                GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                GlStateManager.glEnableClientState(GL11.GL_COLOR_ARRAY);
            }
        }

        int layerIndex = layer.ordinal();
        int start = reverse ? chunks.size() - 1 : 0;
        int end = reverse ? -1 : chunks.size();
        int step = reverse ? -1 : 1;

        for (int index = start; index != end; index += step) {
            ClearviewPassState.RenderChunkEntry entry = chunks.get(index);
            RenderChunk renderChunk = entry.renderChunk();
            ClearviewPassState.ChunkGlBuffers buffers = entry.buffers();
            BlockPos pos = entry.position();
            if (useVbo) {
                VertexBuffer vertexBuffer = buffers.vertexBuffers[layerIndex];
                if (vertexBuffer == null) continue;
                GlStateManager.pushMatrix();
                GlStateManager.translate((float) (pos.getX() - viewX), (float) (pos.getY() - viewY), (float) (pos.getZ() - viewZ));
                if (renderChunk != null) renderChunk.multModelviewMatrix();
                vertexBuffer.bindBuffer();
                if (isMask) {
                    GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, 12, 0);
                }
                else {
                    GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, 28, 0);
                    GlStateManager.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, 28, 12);
                    GlStateManager.glTexCoordPointer(2, GL11.GL_FLOAT, 28, 16);
                    OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
                    GlStateManager.glTexCoordPointer(2, GL11.GL_SHORT, 28, 24);
                    OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                }
                vertexBuffer.drawArrays(GL11.GL_QUADS);
                GlStateManager.popMatrix();
            }
            else {
                int displayList = buffers.displayLists[layerIndex];
                if (displayList < 0) continue;
                GlStateManager.pushMatrix();
                GlStateManager.translate((float) (pos.getX() - viewX), (float) (pos.getY() - viewY), (float) (pos.getZ() - viewZ));
                GlStateManager.callList(displayList);
                GlStateManager.popMatrix();
            }
        }

        if (useVbo) {
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
            GlStateManager.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            if (!isMask) {
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                GlStateManager.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
                GlStateManager.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                GlStateManager.glDisableClientState(GL11.GL_COLOR_ARRAY);
            }
        }

        if (!isMask) {
            GlStateManager.resetColor();
            mc.entityRenderer.disableLightmap();
        }
    }

    private static void restoreColorMask(@NotNull Minecraft mc, int pass) {
        boolean maskRed = !mc.gameSettings.anaglyph || pass == 1;
        boolean maskGreenBlue = !mc.gameSettings.anaglyph || pass == 0;
        boolean maskAlpha = !mc.gameSettings.anaglyph;
        GlStateManager.colorMask(maskRed, maskGreenBlue, maskGreenBlue, maskAlpha);
    }
}
