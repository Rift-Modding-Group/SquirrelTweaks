package anightdazingzoroark.squirreltweaks.client.ropes;

import anightdazingzoroark.riftlib.block.AnimatedBlockStateHolder;
import anightdazingzoroark.riftlib.geo.GeoBone;
import anightdazingzoroark.riftlib.geo.GeoCube;
import anightdazingzoroark.riftlib.geo.GeoModel;
import anightdazingzoroark.riftlib.geo.GeoQuad;
import anightdazingzoroark.riftlib.geo.GeoVertex;
import anightdazingzoroark.riftlib.model.AnimatedGeoModel;
import anightdazingzoroark.riftlib.renderers.geo.IGeoRenderer;
import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.server.blocks.RopeConnectorBlock;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeForce;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeSimulation;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeType;
import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import valkyrienwarfare.api.TransformType;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public class RopeRenderer implements IGeoRenderer<AnimatedBlockStateHolder> {
    public static final ResourceLocation BWM_ROPE_TEXTURE = new ResourceLocation("betterwithmods", "textures/blocks/rope.png");

    private final AnimatedGeoModel<AnimatedBlockStateHolder> model = new AnimatedGeoModel<>() {
        @Override
        @NotNull
        public String getModId() {
            return SquirrelTweaks.MODID;
        }

        @Override
        @NotNull
        public String getModelIdentifier(@NotNull AnimatedBlockStateHolder holder) {
            if (RopeType.fromTileEntity(holder.getTileEntity()) == RopeType.BWM_HEMP) {
                return "geometry.bwm_rope";
            }
            return "geometry.rope";
        }

        @Override
        @NotNull
        public String getTextureLocation(@NotNull AnimatedBlockStateHolder holder) {
            if (RopeType.fromTileEntity(holder.getTileEntity()) == RopeType.BWM_HEMP) {
                return "blocks/rope.png";
            }
            return "items/rope_world.png";
        }
    };

    @Override
    @NotNull
    public AnimatedGeoModel<AnimatedBlockStateHolder> getGeoModelProvider() {
        return this.model;
    }

    @Override
    @NotNull
    public ResourceLocation getTextureLocation(@NotNull AnimatedBlockStateHolder holder) {
        if (RopeType.fromTileEntity(holder.getTileEntity()) == RopeType.BWM_HEMP) {
            return BWM_ROPE_TEXTURE;
        }
        return IGeoRenderer.super.getTextureLocation(holder);
    }

    @Override
    public void render(
        @NotNull GeoModel model, @NotNull AnimatedBlockStateHolder holder, float partialTicks,
        float red, float green, float blue, float alpha
    ) {
        if (!(holder.getTileEntity() instanceof RopeConnectorTileEntity connector)) return;

        NBTTagCompound rope = connector.getRope();
        if (!rope.getBoolean("Owner")) return;

        World world = holder.getWorld();
        RopeForce.Endpoint start = RopeConnectorTileEntity.endpoint(world, holder.getPos());
        if (start == null) return;

        Vec3d end;
        if (rope.hasUniqueId("Holder")) {
            EntityPlayer player = world.getPlayerEntityByUUID(rope.getUniqueId("Holder"));
            if (player == null) return;
            end = new Vec3d(
                player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks,
                player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks + player.getEyeHeight() * 0.7,
                player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks
            );

            Minecraft minecraft = Minecraft.getMinecraft();
            if (player == minecraft.getRenderViewEntity() && minecraft.gameSettings.thirdPersonView == 0) {
                int side = player.getPrimaryHand() == EnumHandSide.RIGHT ? 1 : -1;
                float pitch = (player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks) * (float) (Math.PI / 180);
                float yaw = (player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks) * (float) (Math.PI / 180);
                Vec3d hand = new Vec3d(-side * 0.35, -0.25, 0.45).rotatePitch(-pitch).rotateYaw(-yaw);
                end = end.add(0, player.getEyeHeight() * 0.3, 0).add(hand);
            }
        }
        else if (rope.hasKey("Target")) {
            BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
            if (!world.isBlockLoaded(target) || !(world.getTileEntity(target) instanceof RopeConnectorTileEntity)) return;
            RopeForce.Endpoint endpoint = RopeConnectorTileEntity.endpoint(world, target);
            if (endpoint == null) return;
            end = endpoint.position();
        }
        else return;

        // Keep both endpoints and gravity in the same pose as the rendered ships.
        Vec3d delta = end.subtract(start.position());
        double distance = delta.length();
        double ropeLength = rope.getDouble("Length");
        double slack = Math.max(0, ropeLength - distance);
        double sag = Math.min(ropeLength / 2, Math.sqrt(slack * (2 * distance + slack)) / 2);
        Vec3d down = new Vec3d(0, -sag, 0);
        if (start.ship() != null) {
            delta = start.ship().rotateVector(delta, TransformType.GLOBAL_TO_SUBSPACE);
            down = start.ship().rotateVector(down, TransformType.GLOBAL_TO_SUBSPACE);
        }
        if (distance < 0.000001) return;

        //convert ship-local points into the facing already applied by GeoBlockRenderer
        UnaryOperator<Vec3d> toModel = switch (holder.getBlockState().getValue(RopeConnectorBlock.FACING)) {
            case NORTH -> point -> point;
            case SOUTH -> point -> new Vec3d(-point.x, point.y, -point.z);
            case WEST -> point -> new Vec3d(-point.z, point.y, point.x);
            case EAST -> point -> new Vec3d(point.z, point.y, -point.x);
            case UP -> point -> new Vec3d(point.x, point.z, -point.y);
            case DOWN -> point -> new Vec3d(point.x, -point.z, point.y);
        };
        Vec3d origin = toModel.apply(start.localPosition().subtract(new Vec3d(holder.getPos()).add(0.5, 0.01, 0.5)));
        delta = toModel.apply(delta);
        down = toModel.apply(down);

        Vec3d[] curve;
        NBTTagCompound snapshot = connector.getStrand();
        NBTTagList pointTags = snapshot.getTagList("Points", 10);
        if (snapshot.hasUniqueId("Link") && snapshot.getUniqueId("Link").equals(rope.getUniqueId("Link")) && pointTags.tagCount() >= 2) {
            RopeSimulation simulation = connector.simulation;
            if (simulation.received != snapshot) {
                Vec3d[] previous = simulation.positions;
                simulation.positions = new Vec3d[pointTags.tagCount()];
                for (int point = 0; point < simulation.positions.length; point++) {
                    NBTTagCompound tag = pointTags.getCompoundTagAt(point);
                    simulation.positions[point] = new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
                }
                if (!rope.getUniqueId("Link").equals(simulation.link) || previous.length != simulation.positions.length) previous = simulation.positions.clone();
                simulation.previous = previous;
                simulation.link = rope.getUniqueId("Link");
                simulation.received = snapshot;
                simulation.receivedTick = world.getTotalWorldTime();
            }
            float blend = world.getTotalWorldTime() == simulation.receivedTick ? partialTicks : 1;
            curve = new Vec3d[simulation.positions.length];
            for (int point = 0; point < curve.length; point++) {
                Vec3d position;
                if (point == 0) position = start.position();
                else if (point == curve.length - 1) position = end;
                else position = simulation.previous[point].add(simulation.positions[point].subtract(simulation.previous[point]).scale(blend));
                Vec3d offset = position.subtract(start.position());
                if (start.ship() != null) offset = start.ship().rotateVector(offset, TransformType.GLOBAL_TO_SUBSPACE);
                curve[point] = origin.add(toModel.apply(offset));
            }
        }
        else {
            curve = new Vec3d[25];
            for (int point = 0; point < curve.length; point++) {
                double t = point / (curve.length - 1D);
                curve[point] = origin.add(delta.scale(t)).add(down.scale(4 * t * (1 - t)));
            }
        }
        renderCurve(this, model, this.getTextureLocation(holder), curve, ropeLength, false, red, green, blue, alpha);
    }

    public static void renderCurve(
        @NotNull IGeoRenderer<?> renderer, @NotNull GeoModel model, @NotNull ResourceLocation texture,
        @NotNull Vec3d[] curve, double ropeLength, boolean lockVerticalTwist,
        float red, float green, float blue, float alpha
    ) {
        if (curve.length < 2) return;
        double curveLength = 0;
        for (int point = 1; point < curve.length; point++) curveLength += curve[point].distanceTo(curve[point - 1]);
        if (curveLength < 0.000001) return;

        //keep a fixed amount of texture attached to the rope as its shape and stretch change
        double textureScale = Math.max(0.0001, ropeLength / curveLength);

        //preserve each face's UV origin and change per block along the model's lengthwise axis
        Map<GeoVertex, float[]> textureCoordinates = new IdentityHashMap<>();
        for (GeoBone bone : model.getAllBones().values()) {
            for (GeoCube cube : bone.childCubes) {
                boolean vertical = cube.getSize().y > cube.getSize().z;
                for (GeoQuad quad : cube.getGeoQuads()) {
                    int alongNormal = vertical ? quad.getNormal().getY() : quad.getNormal().getZ();
                    if (alongNormal != 0) continue;
                    GeoVertex first = quad.geoVertices()[0];
                    for (GeoVertex along : quad.geoVertices()) {
                        float span;
                        if (vertical) {
                            if (along.position.x != first.position.x || along.position.z != first.position.z || along.position.y == first.position.y) continue;
                            span = along.position.y - first.position.y;
                        }
                        else {
                            if (along.position.x != first.position.x || along.position.y != first.position.y || along.position.z == first.position.z) continue;
                            span = along.position.z - first.position.z;
                        }
                        float uPerBlock = (along.textureU - first.textureU) / span;
                        float vPerBlock = (along.textureV - first.textureV) / span;
                        for (GeoVertex vertex : quad.geoVertices()) {
                            float coord = vertical ? vertex.position.y - 1.5F / 16 : vertex.position.z;
                            textureCoordinates.put(vertex, new float[]{vertex.textureU, vertex.textureV, uPerBlock, vPerBlock, coord});
                        }
                        break;
                    }
                }
            }
        }

        GlStateManager.pushMatrix();
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1, 1, 1, 1);

        //transform every span into the same buffer so a rope needs only one draw
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        List<GeoBone> bones = model.getTopLevelBones();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        double textureDistance = 0;
        for (int segment = 0; segment < curve.length - 1; segment++) {
            Vec3d a = curve[segment];
            Vec3d b = curve[segment + 1];
            Vec3d direction = b.subtract(a);
            double length = direction.length();
            if (length < 0.000001) continue;
            double segmentTextureLength = length * textureScale;
            double segmentEnd = textureDistance + segmentTextureLength;

            //split at texture repeats so UVs stay inside their original atlas faces
            for (int repeat = (int) Math.floor(textureDistance); repeat < Math.ceil(segmentEnd); repeat++) {
                double spanStart = Math.max(textureDistance, repeat);
                double spanEnd = Math.min(segmentEnd, repeat + 1D);
                double textureSpan = spanEnd - spanStart;
                double spanLength = textureSpan / textureScale;
                if (spanLength < 0.000001) continue;
                double textureStart = spanStart - repeat;
                for (Map.Entry<GeoVertex, float[]> entry : textureCoordinates.entrySet()) {
                    GeoVertex vertex = entry.getKey();
                    float[] uv = entry.getValue();
                    float shift = (float) (textureStart + (uv[4] + 0.5) * textureSpan - uv[4] - 0.5);
                    vertex.textureU = uv[0] + uv[2] * shift;
                    vertex.textureV = uv[1] + uv[3] * shift;
                }
                Vec3d midpoint = a.add(direction.scale((spanStart - textureDistance + textureSpan / 2) / segmentTextureLength));
                double horizontal = Math.hypot(direction.x, direction.z);
                float yaw = horizontal < 0.000001 ? 0 : (float) Math.atan2(direction.x, direction.z);
                float pitch = (float) -Math.atan2(direction.y, horizontal);
                MATRIX_STACK.push();
                MATRIX_STACK.translate((float) midpoint.x, (float) midpoint.y, (float) midpoint.z);
                MATRIX_STACK.rotateY(yaw);
                MATRIX_STACK.rotateX(pitch);
                if (lockVerticalTwist) {
                    MATRIX_STACK.rotateZ(yaw);
                }
                MATRIX_STACK.scale(1, 1, (float) spanLength);
                MATRIX_STACK.translate(0, -1.5F / 16, 0);
                for (GeoBone bone : bones) renderer.renderRecursively(buffer, bone, red, green, blue, alpha);
                MATRIX_STACK.pop();
            }
            textureDistance = segmentEnd;
        }
        tessellator.draw();
        for (Map.Entry<GeoVertex, float[]> entry : textureCoordinates.entrySet()) {
            entry.getKey().textureU = entry.getValue()[0];
            entry.getKey().textureV = entry.getValue()[1];
        }
        GlStateManager.disableRescaleNormal();
        GlStateManager.enableLighting();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }
}
