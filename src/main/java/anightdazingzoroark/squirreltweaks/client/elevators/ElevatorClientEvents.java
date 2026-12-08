package anightdazingzoroark.squirreltweaks.client.elevators;

import anightdazingzoroark.riftlib.geo.GeoModel;
import anightdazingzoroark.squirreltweaks.client.ropes.RopeRenderer;
import anightdazingzoroark.squirreltweaks.server.elevators.PulleyElevatorController;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeForce;
import betterwithmods.common.blocks.mechanical.tile.TileEntityPulley;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.RiftedValkyriumAPI;

import java.util.UUID;

@SideOnly(Side.CLIENT)
public class ElevatorClientEvents {
    private final PulleyElevatorRenderer renderer = new PulleyElevatorRenderer();

    @SubscribeEvent
    public void onRenderWorldLast(@NotNull RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.world;
        Entity viewer = minecraft.getRenderViewEntity();
        if (world == null || viewer == null) return;

        float partialTicks = event.getPartialTicks();
        double cameraX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double cameraY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double cameraZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;

        GeoModel geoModel = null;
        boolean lightmapEnabled = false;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (!(tile instanceof TileEntityPulley pulley) || pulley.isInvalid()) continue;
            PulleyElevatorController controller = PulleyElevatorController.get(pulley);
            if (controller == null || !controller.isAttached()) continue;

            UUID shipUuid = controller.shipUuid;
            BlockPos anchorPos = controller.anchorPos;
            if (shipUuid == null || anchorPos == null) continue;

            IShipData shipData = RiftedValkyriumAPI.getShipByUUID(world, shipUuid).orElse(null);
            if (shipData == null) continue;
            IPhysicsEntity elevatorShip = RiftedValkyriumAPI.getPhysicsEntity(world, shipData).orElse(null);
            if (elevatorShip == null) continue;

            RopeForce.Endpoint start = PulleyElevatorController.pulleyEndpoint(world, pulley.getPos());
            if (start == null) continue;
            RopeForce.Endpoint end = PulleyElevatorController.anchorEndpoint(elevatorShip, anchorPos);

            Vec3d delta = end.position().subtract(start.position());
            double distance = Math.sqrt(delta.x * delta.x + delta.y * delta.y + delta.z * delta.z);
            if (distance < 0.000001) continue;

            double ropeLength = Math.max(
                PulleyElevatorController.MIN_ROPE_LENGTH,
                controller.ropeLength + controller.reelRate * (partialTicks / 20.0)
            );
            double slack = Math.max(0, ropeLength - distance);
            double sag = Math.min(ropeLength / 2, Math.sqrt(slack * (2 * distance + slack)) / 2);
            Vec3d down = new Vec3d(0, -sag, 0);

            Vec3d[] curve;
            if (sag < 0.001) {
                curve = new Vec3d[]{Vec3d.ZERO, delta};
            }
            else {
                curve = new Vec3d[17];
                for (int point = 0; point < curve.length; point++) {
                    double t = point / (curve.length - 1D);
                    curve[point] = delta.scale(t).add(down.scale(4 * t * (1 - t)));
                }
            }

            if (geoModel == null) {
                geoModel = this.renderer.getGeoModelProvider().getModel("geometry.bwm_rope");
            }
            if (!lightmapEnabled) {
                minecraft.entityRenderer.enableLightmap();
                lightmapEnabled = true;
            }
            BlockPos lightPos = new BlockPos(start.position().x, start.position().y, start.position().z);
            int light = world.getCombinedLight(lightPos, 0);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, (light >>> 16) & 0xFFFF);

            GlStateManager.pushMatrix();
            GlStateManager.translate(
                start.position().x - cameraX,
                start.position().y - cameraY,
                start.position().z - cameraZ
            );
            RopeRenderer.renderCurve(this.renderer, geoModel, RopeRenderer.BWM_ROPE_TEXTURE, curve, ropeLength, true, 1, 1, 1, 1);
            GlStateManager.popMatrix();
        }
        if (lightmapEnabled) {
            minecraft.entityRenderer.disableLightmap();
        }
    }
}
