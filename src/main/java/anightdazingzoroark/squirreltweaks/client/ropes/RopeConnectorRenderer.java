package anightdazingzoroark.squirreltweaks.client.ropes;

import anightdazingzoroark.riftlib.block.AnimatedBlockStateHolder;
import anightdazingzoroark.riftlib.core.manager.AnimationDataBlock;
import anightdazingzoroark.riftlib.geo.GeoModel;
import anightdazingzoroark.riftlib.model.AnimatedGeoModel;
import anightdazingzoroark.riftlib.renderers.geo.GeoBlockRenderer;
import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.server.blocks.RopeConnectorBlock;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.NotNull;

public class RopeConnectorRenderer extends GeoBlockRenderer<AnimatedBlockStateHolder> {
    private final RopeRenderer ropeRenderer = new RopeRenderer();

    public RopeConnectorRenderer() {
        super(
            new AnimatedGeoModel<>() {
                @Override
                @NotNull
                public String getModId() {
                    return SquirrelTweaks.MODID;
                }

                @Override
                @NotNull
                public String getModelIdentifier(@NotNull AnimatedBlockStateHolder holder) {
                    return "geometry.rope_connector";
                }

                @Override
                @NotNull
                public String getTextureLocation(@NotNull AnimatedBlockStateHolder holder) {
                    return "blocks/rope_connector.png";
                }
            },
            (world, pos, state) -> new AnimatedBlockStateHolder(world, pos, state) {
                @Override
                public void initializeAnimationData(@NotNull AnimationDataBlock animationData) {}
            }
        );
    }

    @Override
    @NotNull
    public AxisAlignedBB getRenderBoundingBox(@NotNull IBlockState state, @NotNull BlockPos pos) {
        return TileEntity.INFINITE_EXTENT_AABB;
    }

    @Override
    public double getRenderDistanceSquared() {
        return Double.MAX_VALUE;
    }

    @Override
    public void render(@NotNull GeoModel model, @NotNull AnimatedBlockStateHolder holder, float partialTicks, float red, float green, float blue, float alpha) {
        RopeType ropeType = RopeType.fromTileEntity(holder.getTileEntity());
        model.getAllBones().get("knot").setHidden(ropeType != RopeType.DEFAULT);
        this.ropeRenderer.render(this.ropeRenderer.getGeoModelProvider().getModel(holder), holder, partialTicks, red, green, blue, alpha);

        GlStateManager.pushMatrix();
        switch (holder.getBlockState().getValue(RopeConnectorBlock.FACING)) {
            case UP -> GlStateManager.translate(0, -0.5, -0.49);
            case DOWN -> GlStateManager.translate(0, -0.5, 0.49);
            default -> GlStateManager.translate(0, -0.01, 0);
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(this.getTextureLocation(holder));
        super.render(model, holder, partialTicks, red, green, blue, alpha);
        if (ropeType == RopeType.BWM_HEMP) {
            GlStateManager.disableCull();
            GlStateManager.enableRescaleNormal();
            Minecraft.getMinecraft().getTextureManager().bindTexture(this.ropeRenderer.getTextureLocation(holder));
            this.renderModel(this.ropeRenderer.getGeoModelProvider().getModel("geometry.bwm_rope_knot"), red, green, blue, alpha);
            GlStateManager.disableRescaleNormal();
            GlStateManager.enableCull();
        }
        GlStateManager.popMatrix();
    }
}
