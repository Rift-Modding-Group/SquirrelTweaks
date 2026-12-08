package anightdazingzoroark.squirreltweaks.client;

import anightdazingzoroark.squirreltweaks.server.blocks.OpticalSensorBlock;
import anightdazingzoroark.squirreltweaks.server.tileentities.OpticalSensorTileEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntityBeaconRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public class OpticalSensorRenderer extends TileEntitySpecialRenderer<OpticalSensorTileEntity> {
    @Override
    public boolean isGlobalRenderer(@NotNull OpticalSensorTileEntity te) {
        return true;
    }

    @Override
    public void render(
        @NotNull OpticalSensorTileEntity te, double x, double y, double z,
        float partialTicks, int destroyStage, float alpha
    ) {
        World world = te.getWorld();
        if (world == null) return;

        IBlockState state = world.getBlockState(te.getPos());
        if (!(state.getBlock() instanceof OpticalSensorBlock)) return;

        EnumFacing facing = state.getValue(OpticalSensorBlock.FACING);
        OpticalSensorTileEntity.LaserResult result = te.traceLaser(facing, partialTicks);
        double length = result.length();
        if (length <= 0.001) return;

        float red;
        float green;
        float blue;
        if (result.detected()) {
            red = 1.0F;
            green = 0.15F;
            blue = 0.15F;
        }
        else {
            red = 1.0F;
            green = 1.0F;
            blue = 1.0F;
        }

        double beamRadius = 0.2;
        double glowRadius = 0.25;
        double time = world.getTotalWorldTime() + partialTicks;
        double scroll = MathHelper.frac(-time * 0.2 - MathHelper.floor(-time * 0.1));
        double angle = time * 0.025 * -1.5;

        double coreX0 = Math.cos(angle + Math.PI * 3.0 / 4.0) * beamRadius;
        double coreZ0 = Math.sin(angle + Math.PI * 3.0 / 4.0) * beamRadius;
        double coreX1 = Math.cos(angle + Math.PI / 4.0) * beamRadius;
        double coreZ1 = Math.sin(angle + Math.PI / 4.0) * beamRadius;
        double coreX2 = Math.cos(angle + Math.PI * 7.0 / 4.0) * beamRadius;
        double coreZ2 = Math.sin(angle + Math.PI * 7.0 / 4.0) * beamRadius;
        double coreX3 = Math.cos(angle + Math.PI * 5.0 / 4.0) * beamRadius;
        double coreZ3 = Math.sin(angle + Math.PI * 5.0 / 4.0) * beamRadius;

        double y0 = 0.5;
        double y1 = 0.5 + length;
        double vStart = -1.0 + scroll;
        double coreVEnd = length * (0.5 / beamRadius) + vStart;
        double glowVEnd = length + vStart;

        float prevLightmapX = OpenGlHelper.lastBrightnessX;
        float prevLightmapY = OpenGlHelper.lastBrightnessY;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
        switch (facing) {
            case UP -> {}
            case DOWN -> GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
            case NORTH -> GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            case SOUTH -> GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
            case WEST -> GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
            case EAST -> GlStateManager.rotate(-90.0F, 0.0F, 0.0F, 1.0F);
        }

        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TileEntityBeaconRenderer.TEXTURE_BEACON_BEAM);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO
        );
        GlStateManager.depthMask(false);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        drawBeaconLayer(
            buffer,
            coreX0, coreZ0, coreX1, coreZ1, coreX2, coreZ2, coreX3, coreZ3,
            y0, y1, vStart, coreVEnd,
            red, green, blue, 0.6F
        );
        drawBeaconLayer(
            buffer,
            -glowRadius, -glowRadius, glowRadius, -glowRadius,
            glowRadius, glowRadius, -glowRadius, glowRadius,
            y0, y1, vStart, glowVEnd,
            red, green, blue, 0.125F
        );
        tessellator.draw();

        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLightmapX, prevLightmapY);
        GlStateManager.enableLighting();
        GlStateManager.enableFog();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    private static void drawBeaconLayer(
        @NotNull BufferBuilder buffer,
        double x0, double z0, double x1, double z1,
        double x2, double z2, double x3, double z3,
        double y0, double y1, double v0, double v1,
        float red, float green, float blue, float alpha
    ) {
        buffer.pos(x0, y1, z0).tex(1.0, v1).color(red, green, blue, alpha).endVertex();
        buffer.pos(x0, y0, z0).tex(1.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x1, y0, z1).tex(0.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x1, y1, z1).tex(0.0, v1).color(red, green, blue, alpha).endVertex();

        buffer.pos(x2, y1, z2).tex(1.0, v1).color(red, green, blue, alpha).endVertex();
        buffer.pos(x2, y0, z2).tex(1.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x3, y0, z3).tex(0.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x3, y1, z3).tex(0.0, v1).color(red, green, blue, alpha).endVertex();

        buffer.pos(x1, y1, z1).tex(1.0, v1).color(red, green, blue, alpha).endVertex();
        buffer.pos(x1, y0, z1).tex(1.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x2, y0, z2).tex(0.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x2, y1, z2).tex(0.0, v1).color(red, green, blue, alpha).endVertex();

        buffer.pos(x3, y1, z3).tex(1.0, v1).color(red, green, blue, alpha).endVertex();
        buffer.pos(x3, y0, z3).tex(1.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x0, y0, z0).tex(0.0, v0).color(red, green, blue, alpha).endVertex();
        buffer.pos(x0, y1, z0).tex(0.0, v1).color(red, green, blue, alpha).endVertex();
    }
}
