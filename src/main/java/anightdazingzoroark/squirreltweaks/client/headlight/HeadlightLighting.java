package anightdazingzoroark.squirreltweaks.client.headlight;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightBlock;
import anightdazingzoroark.squirreltweaks.server.tileentities.HeadlightTileEntity;
import net.minecraft.block.state.IBlockState;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBTextureFloat;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.NVFogDistance;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.TransformType;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * WARNING: AI SLOPPAGE. im not a graphics programmer smh i just let codex and gemini do this shit for me
 * */
@SideOnly(Side.CLIENT)
public class HeadlightLighting {
    private static final int SHADOW_SIZE = 32;
    @CapabilityInject(HeadlightLighting.class)
    @Nullable
    public static Capability<HeadlightLighting> CAPABILITY;

    @Nullable
    public static HeadlightLighting get(@Nullable World world) {
        if (world == null || !world.isRemote || CAPABILITY == null) return null;
        return world.getCapability(CAPABILITY, null);
    }

    private int program;
    private int atlasTexture;
    private int[] atlasTextures;
    private int atlasIndex = -1;
    private FloatBuffer uploadedAtlas;
    private int atlasHeight;
    private FloatBuffer atlasBuffer;
    private int texturedUniform;
    private int lightmappedUniform;
    private int fogUniform;
    private int radialFogUniform;
    private int litUniform;
    private int lastTextured = -1;
    private int lastLightmapped = -1;
    private int lastFog = -1;
    private int lastRadialFog = -1;
    private int lastLit = -1;
    private int volumeProgram;
    private int depthTexture;
    private int volumeFramebuffer;
    private int volumeTexture;
    private int compositeProgram;
    private int depthWidth;
    private int depthHeight;
    private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
    private int coneCount;
    private double volumeFarZ;
    private boolean prepared;
    private int[] profileQueries;
    private boolean profileRecording;
    private boolean profilePending;
    private long profileNext;
    private long profilePreparationCpu;
    private long profileDrawCpu;
    private long profileBeamCpu;
    private long profileStageStart;
    private int profileQueryCount;
    private int profileActiveQuery = -1;
    private int profileBeamQuery = -1;
    private int profileEmitters;
    private int profileGrids;
    private int shadowGeneration;
    private int hullGeneration;
    private int profileWorldInvalidations;
    private int profileHullInvalidations;
    private int profilePoseRebuilds;
    private double profilePoseDelta;
    private final Map<EmitterKey, Shadow> shadows = new HashMap<>();
    private Map<EmitterKey, Shadow> hullShadows = new HashMap<>();
    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    private final ArrayDeque<RenderState> renderStates = new ArrayDeque<>();

    public record Cone(
            @NotNull Vec3d origin, @NotNull Vec3d direction, @NotNull Vec3d horizontal,
            @NotNull Vec3d vertical, double range, double radius,
            double emitterH, double emitterV, double weight, boolean lastEmitter
    ) {
        public Cone(@NotNull Vec3d origin, @NotNull Vec3d direction, @NotNull Vec3d horizontal, @NotNull Vec3d vertical, double range, double radius) {
            this(origin, direction, horizontal, vertical, range, radius, 0, 0, 1, true);
        }

        public @NotNull AxisAlignedBB bounds() {
            Vec3d end = this.origin.add(this.direction.scale(this.range))
                .subtract(this.horizontal.scale(this.emitterH)).subtract(this.vertical.scale(this.emitterV));
            double x = this.radius * (Math.abs(this.horizontal.x) + Math.abs(this.vertical.x));
            double y = this.radius * (Math.abs(this.horizontal.y) + Math.abs(this.vertical.y));
            double z = this.radius * (Math.abs(this.horizontal.z) + Math.abs(this.vertical.z));
            return new AxisAlignedBB(Math.min(this.origin.x, end.x - x), Math.min(this.origin.y, end.y - y),
                Math.min(this.origin.z, end.z - z), Math.max(this.origin.x, end.x + x),
                Math.max(this.origin.y, end.y + y), Math.max(this.origin.z, end.z + z));
        }
    }

    private record EmitterKey(@NotNull BlockPos source, int sample) {}

    private record Shadow(@NotNull Cone cone, long tick, @NotNull FloatBuffer depths, int generation) {}

    private record TraceSpace(
            @Nullable AxisAlignedBB bounds, @NotNull Vec3d start, @NotNull Vec3d forward,
            @NotNull Vec3d horizontal, @NotNull Vec3d vertical, @Nullable IPhysicsEntity ship
    ) {}

    public record ShadowHit(@NotNull BlockPos pos, @NotNull Vec3d point, @Nullable EnumFacing face, @Nullable IBlockState state) {}

    private record RenderState(int program, int texture) {}

    private record ShadowCell(@Nullable IBlockState state, boolean opaque) {}

    /** Ignores numerical drift only when every shadow ray moves less than 1e-9 blocks. */
    public static boolean sameShadowPose(@NotNull Cone first, @NotNull Cone second) {
        if (first.range() != second.range() || first.radius() != second.radius()
            || first.emitterH() != second.emitterH() || first.emitterV() != second.emitterV()
            || first.weight() != second.weight() || first.lastEmitter() != second.lastEmitter()) return false;
        double x = first.origin().x - second.origin().x;
        double y = first.origin().y - second.origin().y;
        double z = first.origin().z - second.origin().z;
        double error = x * x + y * y + z * z;
        x = first.direction().x - second.direction().x;
        y = first.direction().y - second.direction().y;
        z = first.direction().z - second.direction().z;
        error += (x * x + y * y + z * z) * first.range() * first.range();
        x = first.horizontal().x - second.horizontal().x;
        y = first.horizontal().y - second.horizontal().y;
        z = first.horizontal().z - second.horizontal().z;
        double horizontalExtent = first.radius() + Math.abs(first.emitterH());
        error += (x * x + y * y + z * z) * horizontalExtent * horizontalExtent;
        x = first.vertical().x - second.vertical().x;
        y = first.vertical().y - second.vertical().y;
        z = first.vertical().z - second.vertical().z;
        double verticalExtent = first.radius() + Math.abs(first.emitterV());
        error += (x * x + y * y + z * z) * verticalExtent * verticalExtent;
        // Cauchy-Schwarz bounds the squared sum of all four ray displacements by four times this sum.
        return error <= 2.5E-19;
    }

    public static void prepareFrame() {
        if (SquirrelTweaksConfig.headlight.headlightBrightness == 0) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        HeadlightLighting lighting = get(minecraft.world);
        if (lighting == null) return;
        lighting.profile(0);
        lighting.prepared = false;
        Framebuffer framebuffer = minecraft.getFramebuffer();
        if (OpenGlHelper.isFramebufferEnabled() && !framebuffer.isStencilEnabled()) {
            int bound = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            boolean wasBound = bound == framebuffer.framebufferObject;
            lighting.viewport.clear();
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, lighting.viewport);
            framebuffer.enableStencil();
            if (wasBound) bound = framebuffer.framebufferObject;
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, bound);
            GL11.glViewport(lighting.viewport.get(0), lighting.viewport.get(1), lighting.viewport.get(2), lighting.viewport.get(3));
        }
    }

    public static void begin(float partialTicks) {
        if (SquirrelTweaksConfig.headlight.headlightBrightness == 0) return;
        HeadlightLighting lighting = get(Minecraft.getMinecraft().world);
        if (lighting == null) return;
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE4);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(activeTexture);
        lighting.renderStates.push(new RenderState(previousProgram, previousTexture));
        if (!lighting.prepared) {
            long started = 0;
            if (lighting.profileRecording) started = System.nanoTime();
            lighting.prepared = true;
            lighting.coneCount = 0;
            Minecraft minecraft = Minecraft.getMinecraft();
            World world = minecraft.world;
            Entity camera = minecraft.getRenderViewEntity();
            if (world == null || camera == null) return;
            Vec3d cameraOrigin = new Vec3d(camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks,
                camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks,
                camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks);
            Frustum frustum = new Frustum();
            frustum.setPosition(cameraOrigin.x, cameraOrigin.y, cameraOrigin.z);
            List<Cone> cones = new ArrayList<>();
            List<FloatBuffer> depths = new ArrayList<>();
            List<IPhysicsEntity> ships = new ArrayList<>();
            for (IShipData data : RiftedValkyriumAPI.getAllShips(world)) {
                RiftedValkyriumAPI.getPhysicsEntity(world, data).ifPresent(ships::add);
            }
            Long2ObjectMap<ShadowCell> cells = new Long2ObjectOpenHashMap<>();
            Set<EmitterKey> active = new HashSet<>();
            for (TileEntity tile : world.loadedTileEntityList) {
                if (!(tile instanceof HeadlightTileEntity headlight) || tile.isInvalid()) continue;
                BlockPos pos = tile.getPos();
                IBlockState state = world.getBlockState(pos);
                if (!(state.getBlock() instanceof HeadlightBlock) || !state.getValue(HeadlightBlock.LIT)) continue;
                IPhysicsEntity host = RiftedValkyriumAPI.getPhysoManagingBlock(world, pos).orElse(null);
                if (host == null && RiftedValkyriumAPI.isPosInShipyard(world, pos)) continue;
                EnumFacing facing = state.getValue(HeadlightBlock.FACING);
                Vec3d direction = new Vec3d(facing.getDirectionVec());
                Vec3d origin = new Vec3d(pos).add(0.5, 0.5, 0.5).add(direction.scale(0.501));
                Vec3d horizontal;
                if (facing.getAxis() == EnumFacing.Axis.Y) horizontal = new Vec3d(1, 0, 0);
                else horizontal = direction.crossProduct(new Vec3d(0, 1, 0));
                Vec3d vertical = direction.crossProduct(horizontal);
                Vec3d localOrigin = origin;
                Vec3d localDirection = direction;
                Vec3d localHorizontal = horizontal;
                Vec3d localVertical = vertical;
                if (host != null) {
                    origin = host.transformVector(origin, TransformType.SUBSPACE_TO_GLOBAL);
                    direction = host.rotateVector(direction, TransformType.SUBSPACE_TO_GLOBAL).normalize();
                    horizontal = host.rotateVector(horizontal, TransformType.SUBSPACE_TO_GLOBAL).normalize();
                    vertical = host.rotateVector(vertical, TransformType.SUBSPACE_TO_GLOBAL).normalize();
                }
                int range = Math.clamp(headlight.getLightRange(), SquirrelTweaksConfig.headlight.headlightRange[0],
                    SquirrelTweaksConfig.headlight.headlightRange[1]);
                if (range <= 0) continue;
                double radius = SquirrelTweaksConfig.headlight.headlightRayWidth;
                Vec3d end = origin.add(direction.scale(range));
                if (!frustum.isBoundingBoxInFrustum(new AxisAlignedBB(origin.x, origin.y, origin.z, end.x, end.y, end.z)
                    .grow(radius))) continue;
                // Sample the lens surface so its uncovered portion can light beyond a partial obstruction.
                for (int sample = 0; sample < 4; sample++) {
                    double emitterH = (sample & 1) == 0 ? -0.3 : 0.3;
                    double emitterV = (sample & 2) == 0 ? -0.3 : 0.3;
                    Vec3d emitterOrigin = origin.add(horizontal.scale(emitterH)).add(vertical.scale(emitterV));
                    Cone cone = new Cone(emitterOrigin, direction, horizontal, vertical, range, radius,
                        emitterH, emitterV, 0.25, sample == 3);
                    EmitterKey key = new EmitterKey(pos.toImmutable(), sample);
                    FloatBuffer hullDepths = null;
                    boolean hullChanged = false;
                    if (host != null) {
                        Cone localCone = new Cone(localOrigin.add(localHorizontal.scale(emitterH)).add(localVertical.scale(emitterV)),
                            localDirection, localHorizontal, localVertical, range, radius,
                            emitterH, emitterV, 0.25, sample == 3);
                        Shadow hull = lighting.hullShadows.get(key);
                        if (hull == null || hull.generation() != lighting.hullGeneration || !hull.cone().equals(localCone)) {
                            FloatBuffer buffer;
                            if (hull == null) buffer = BufferUtils.createFloatBuffer(SHADOW_SIZE * SHADOW_SIZE * 12);
                            else buffer = hull.depths();
                            traceShadows(world, pos, localCone, List.of(), SHADOW_SIZE, buffer, cells, null, null, true);
                            if (lighting.profileRecording) lighting.profileGrids++;
                            hull = new Shadow(localCone, world.getTotalWorldTime(), buffer, lighting.hullGeneration);
                            lighting.hullShadows.put(key, hull);
                            hullChanged = true;
                        }
                        hullDepths = hull.depths();
                    }
                    Shadow shadow = lighting.shadows.get(key);
                    if (hullChanged || shadow == null || shadow.generation() != lighting.shadowGeneration || !sameShadowPose(shadow.cone(), cone)
                        || (ships.size() > (host == null ? 0 : 1) && shadow.tick() != world.getTotalWorldTime())) {
                        if (shadow != null && !sameShadowPose(shadow.cone(), cone)) {
                            lighting.profilePoseRebuilds++;
                            double delta = shadow.cone().origin().subtract(cone.origin()).length()
                                + shadow.cone().direction().subtract(cone.direction()).length() * cone.range();
                            lighting.profilePoseDelta = Math.max(lighting.profilePoseDelta, delta);
                        }
                        FloatBuffer buffer;
                        if (shadow == null) buffer = BufferUtils.createFloatBuffer(SHADOW_SIZE * SHADOW_SIZE * 12);
                        else buffer = shadow.depths();
                        traceShadows(world, pos, cone, ships, SHADOW_SIZE, buffer, cells, hullDepths, host, false);
                        if (lighting.profileRecording) lighting.profileGrids++;
                        shadow = new Shadow(cone, world.getTotalWorldTime(), buffer, lighting.shadowGeneration);
                        lighting.shadows.put(key, shadow);
                    }
                    active.add(key);
                    cones.add(cone);
                    depths.add(shadow.depths());
                }
            }
            lighting.shadows.keySet().retainAll(active);
            lighting.hullShadows.keySet().retainAll(active);

            lighting.coneCount = cones.size();
            if (cones.isEmpty()) return;
            if (lighting.program == 0) {
                lighting.program = createProgram("headlight.vert", "headlight.frag");
                SquirrelTweaks.LOGGER.info("[HeadlightDiag] terrainShader={} emitters={}", lighting.program, cones.size());
                lighting.texturedUniform = GL20.glGetUniformLocation(lighting.program, "textured");
                lighting.lightmappedUniform = GL20.glGetUniformLocation(lighting.program, "lightmapped");
                lighting.fogUniform = GL20.glGetUniformLocation(lighting.program, "fogMode");
                lighting.radialFogUniform = GL20.glGetUniformLocation(lighting.program, "radialFog");
                lighting.litUniform = GL20.glGetUniformLocation(lighting.program, "lit");
                lighting.atlasTextures = new int[3];
                for (int texture = 0; texture < lighting.atlasTextures.length; texture++) {
                    lighting.atlasTextures[texture] = GL11.glGenTextures();
                }
            }
            // Three RGBA texels per shadow ray store depth, normal and the bounded hit face.
            int atlasFloats = SHADOW_SIZE * 3 * (SHADOW_SIZE + 1) * cones.size() * 4;
            if (lighting.atlasBuffer == null || lighting.atlasBuffer.capacity() < atlasFloats) {
                lighting.atlasBuffer = BufferUtils.createFloatBuffer(atlasFloats);
            }
            FloatBuffer atlas = lighting.atlasBuffer;
            atlas.clear();
            atlas.limit(atlasFloats);
            lighting.matrixBuffer.clear();
            GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, lighting.matrixBuffer);
            Matrix4f view = new Matrix4f(lighting.matrixBuffer);
            lighting.volumeFarZ = 0;
            AxisAlignedBB lightBounds = null;
            for (int i = 0; i < cones.size(); i++) {
                atlas.put(depths.get(i).duplicate());
                Cone cone = cones.get(i);
                lighting.volumeFarZ = Math.max(lighting.volumeFarZ, getVolumeFarZ(cone, cameraOrigin, view,
                    SquirrelTweaksConfig.headlight.headlightBrightness));
                AxisAlignedBB bounds = cone.bounds().offset(-cameraOrigin.x, -cameraOrigin.y, -cameraOrigin.z).grow(0.005);
                if (lightBounds == null) lightBounds = bounds;
                else lightBounds = lightBounds.union(bounds);
                writeShadowMetadata(cone, cameraOrigin, depths.get(i), atlas);
            }
            atlas.flip();
            uploadShadowAtlas(lighting, atlas, (SHADOW_SIZE + 1) * cones.size(), activeTexture);
            GL20.glUseProgram(lighting.program);
            GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "material"), 0);
            GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "lightmap"), 1);
            GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "lamps"), 4);
            GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "lampCount"), cones.size());
            GL20.glUniform3f(GL20.glGetUniformLocation(lighting.program, "headlightMinimum"),
                (float) lightBounds.minX, (float) lightBounds.minY, (float) lightBounds.minZ);
            GL20.glUniform3f(GL20.glGetUniformLocation(lighting.program, "headlightMaximum"),
                (float) lightBounds.maxX, (float) lightBounds.maxY, (float) lightBounds.maxZ);
            view.invert().get(lighting.matrixBuffer);
            GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(lighting.program, "inverseView"), false, lighting.matrixBuffer);
            if (lighting.profileRecording) lighting.profilePreparationCpu = System.nanoTime() - started;
        }
        if (lighting.coneCount == 0) return;
        GL13.glActiveTexture(GL13.GL_TEXTURE4);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.atlasTexture);
        GL13.glActiveTexture(activeTexture);
        GL20.glUseProgram(lighting.program);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "clipFluids"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "shipCount"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.program, "shipLightCount"), 0);
        GL20.glUniform1f(GL20.glGetUniformLocation(lighting.program, "brightness"),
            (float) SquirrelTweaksConfig.headlight.headlightBrightness);
        updateDrawState();
        if (lighting.renderStates.size() == 1) lighting.profile(1);
    }

    /** Reuses unchanged atlas contents and rotates storage while previous draws can still sample it. */
    public static void uploadShadowAtlas(@NotNull HeadlightLighting lighting, @NotNull FloatBuffer atlas,
                                         int atlasHeight, int activeTexture) {
        if (lighting.uploadedAtlas == null || lighting.uploadedAtlas.remaining() != atlas.remaining()
            || lighting.uploadedAtlas.mismatch(atlas) >= 0) {
            lighting.atlasIndex = (lighting.atlasIndex + 1) % lighting.atlasTextures.length;
            lighting.atlasTexture = lighting.atlasTextures[lighting.atlasIndex];
            GL13.glActiveTexture(GL13.GL_TEXTURE4);
            if (lighting.atlasHeight != atlasHeight) {
                for (int texture : lighting.atlasTextures) {
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, ARBTextureFloat.GL_RGBA32F_ARB, SHADOW_SIZE * 3,
                        atlasHeight, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
                }
                lighting.atlasHeight = atlasHeight;
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.atlasTexture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SHADOW_SIZE * 3, atlasHeight,
                GL11.GL_RGBA, GL11.GL_FLOAT, atlas);
            if (lighting.uploadedAtlas == null || lighting.uploadedAtlas.capacity() < atlas.remaining()) {
                lighting.uploadedAtlas = BufferUtils.createFloatBuffer(atlas.remaining());
            }
            lighting.uploadedAtlas.clear();
            lighting.uploadedAtlas.put(atlas.duplicate()).flip();
            GL13.glActiveTexture(activeTexture);
        }
    }

    public static void end() {
        if (SquirrelTweaksConfig.headlight.headlightBrightness == 0) return;
        HeadlightLighting lighting = get(Minecraft.getMinecraft().world);
        if (lighting == null) return;
        RenderState state = lighting.renderStates.pop();
        if (lighting.renderStates.isEmpty()) lighting.profile(2);
        GL20.glUseProgram(state.program());
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE4);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, state.texture());
        GL13.glActiveTexture(activeTexture);
    }

    public static void updateDrawState() {
        if (SquirrelTweaksConfig.headlight.headlightBrightness == 0) return;
        HeadlightLighting lighting = get(Minecraft.getMinecraft().world);
        if (lighting == null) return;
        if (lighting.program == 0 || lighting.coneCount == 0 || lighting.renderStates.isEmpty()) return;
        if (GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != lighting.program) return;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int textured = GL11.glIsEnabled(GL11.GL_TEXTURE_2D) ? 1 : 0;
        if (lighting.lastTextured != textured) {
            GL20.glUniform1i(lighting.texturedUniform, textured);
            lighting.lastTextured = textured;
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int lightmapped = GL11.glIsEnabled(GL11.GL_TEXTURE_2D) ? 1 : 0;
        if (lighting.lastLightmapped != lightmapped) {
            GL20.glUniform1i(lighting.lightmappedUniform, lightmapped);
            lighting.lastLightmapped = lightmapped;
        }
        GL13.glActiveTexture(activeTexture);
        int fogMode = 0;
        if (GL11.glIsEnabled(GL11.GL_FOG)) fogMode = GL11.glGetInteger(GL11.GL_FOG_MODE);
        if (lighting.lastFog != fogMode) {
            GL20.glUniform1i(lighting.fogUniform, fogMode);
            lighting.lastFog = fogMode;
        }
        boolean radialFog = GL.getCapabilities().GL_NV_fog_distance
            && GL11.glGetInteger(NVFogDistance.GL_FOG_DISTANCE_MODE_NV) == NVFogDistance.GL_EYE_RADIAL_NV;
        int radial = radialFog ? 1 : 0;
        if (lighting.lastRadialFog != radial) {
            GL20.glUniform1i(lighting.radialFogUniform, radial);
            lighting.lastRadialFog = radial;
        }
        int lit = GL11.glIsEnabled(GL11.GL_LIGHTING) ? 1 : 0;
        if (lighting.lastLit != lit) {
            GL20.glUniform1i(lighting.litUniform, lit);
            lighting.lastLit = lit;
        }
    }

    public static void renderVolume() {
        if (SquirrelTweaksConfig.headlight.headlightBrightness == 0) return;
        HeadlightLighting lighting = get(Minecraft.getMinecraft().world);
        if (lighting == null) return;
        if (!lighting.prepared || lighting.coneCount == 0 || lighting.volumeFarZ <= 0) return;
        lighting.profile(3);
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousFramebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        if (lighting.volumeProgram == 0) {
            lighting.volumeProgram = createProgram("headlight_volume.vert", "headlight_volume.frag");
            lighting.depthTexture = GL11.glGenTextures();
            lighting.volumeTexture = GL11.glGenTextures();
            lighting.volumeFramebuffer = OpenGlHelper.glGenFramebuffers();
            lighting.compositeProgram = createProgram("headlight_volume.vert", "headlight_composite.frag");
        }
        lighting.viewport.clear();
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, lighting.viewport);
        int width = lighting.viewport.get(2);
        int height = lighting.viewport.get(3);
        boolean upscale = GL11.glGetInteger(GL11.GL_STENCIL_BITS) >= 8;
        int volumeWidth = width;
        int volumeHeight = height;
        if (upscale) {
            volumeWidth = (width + 1) / 2;
            volumeHeight = (height + 1) / 2;
        }
        boolean resized = lighting.depthWidth != width || lighting.depthHeight != height;
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.depthTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        if (resized) {
            GL11.glCopyTexImage2D(
                    GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24,
                    lighting.viewport.get(0), lighting.viewport.get(1), width, height, 0
            );
            lighting.depthWidth = width;
            lighting.depthHeight = height;
        }
        else {
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, lighting.viewport.get(0), lighting.viewport.get(1), width, height);
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.volumeTexture);
        if (resized) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D, 0, ARBTextureFloat.GL_RGBA16F_ARB, (width + 1) / 2, (height + 1) / 2,
                0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null
            );
        }
        if (upscale) {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, lighting.volumeFramebuffer);
            OpenGlHelper.glFramebufferTexture2D(
                    OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, lighting.volumeTexture, 0
            );
            GL11.glViewport(0, 0, volumeWidth, volumeHeight);
        }
        GL11.glColorMask(true, true, true, true);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        if (upscale) {
            GL11.glClearColor(0, 0, 0, 0);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.depthTexture);
        GL13.glActiveTexture(GL13.GL_TEXTURE4);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.atlasTexture);
        GL20.glUseProgram(lighting.volumeProgram);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.volumeProgram, "depth"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.volumeProgram, "lamps"), 4);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.volumeProgram, "lampCount"), lighting.coneCount);
        GL20.glUniform1f(
                GL20.glGetUniformLocation(lighting.volumeProgram, "brightness"),
                (float) SquirrelTweaksConfig.headlight.headlightBrightness
        );
        GL20.glUniform4f(GL20.glGetUniformLocation(lighting.volumeProgram, "viewport"),
            upscale ? 0 : lighting.viewport.get(0), upscale ? 0 : lighting.viewport.get(1), volumeWidth, volumeHeight);
        lighting.matrixBuffer.clear();
        GL11.glGetFloatv(GL11.GL_PROJECTION_MATRIX, lighting.matrixBuffer);
        Matrix4f projection = new Matrix4f(lighting.matrixBuffer);
        float farZ = (float) lighting.volumeFarZ;
        float volumeFarDepth = Math.clamp(0.5F + 0.5F * (projection.m32() - projection.m22() * farZ) / (projection.m33() - projection.m23() * farZ), 0F, 1F);
        Matrix4f inverseProjection = new Matrix4f(projection).invert();
        inverseProjection.get(lighting.matrixBuffer);
        GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(lighting.volumeProgram, "inverseProjection"), false, lighting.matrixBuffer);
        lighting.matrixBuffer.clear();
        GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, lighting.matrixBuffer);
        new Matrix4f(lighting.matrixBuffer).invert().get(lighting.matrixBuffer);
        GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(lighting.volumeProgram, "inverseView"), false, lighting.matrixBuffer);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_BLEND);
        if (!upscale) {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColorMask(true, true, true, false);
        }
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        if (!upscale) {
            GL20.glUseProgram(previousProgram);
            GL11.glPopAttrib();
            GL13.glActiveTexture(previousActiveTexture);
            lighting.profile(4);
            return;
        }
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFramebuffer);
        GL11.glViewport(lighting.viewport.get(0), lighting.viewport.get(1), width, height);
        // Reserve the high stencil bit for pixels without a usable low-resolution beam sample.
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0x80);
        GL11.glClearStencil(0x80);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0x80);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_ZERO);
        GL20.glUseProgram(lighting.compositeProgram);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.volumeTexture);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.depthTexture);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.compositeProgram, "volume"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(lighting.compositeProgram, "depth"), 1);
        GL20.glUniform1f(GL20.glGetUniformLocation(lighting.compositeProgram, "volumeFarDepth"), volumeFarDepth);
        GL20.glUniform2f(GL20.glGetUniformLocation(lighting.compositeProgram, "volumeSize"), volumeWidth, volumeHeight);
        GL20.glUniform4f(
                GL20.glGetUniformLocation(lighting.compositeProgram, "viewport"),
                lighting.viewport.get(0), lighting.viewport.get(1), width, height
        );
        inverseProjection.get(lighting.matrixBuffer);
        GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(lighting.compositeProgram, "inverseProjection"), false, lighting.matrixBuffer);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColorMask(true, true, true, false);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        GL20.glUseProgram(lighting.volumeProgram);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lighting.depthTexture);
        GL20.glUniform4f(
                GL20.glGetUniformLocation(lighting.volumeProgram, "viewport"),
                lighting.viewport.get(0), lighting.viewport.get(1), width, height
        );
        GL11.glStencilFunc(GL11.GL_EQUAL, 0x80, 0x80);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        GL11.glClearStencil(0);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL20.glUseProgram(previousProgram);
        GL11.glPopAttrib();
        GL13.glActiveTexture(previousActiveTexture);
        lighting.profile(4);
    }

    /** Samples one frame per second and reads GPU timestamps only after their results are available. */
    public void profile(int stage) {
        long now = System.nanoTime();
        if (stage == 0) {
            this.profileRecording = false;
            if (this.profilePending) {
                if (this.profileQueryCount > 0 && GL15.glGetQueryObjecti(
                    this.profileQueries[this.profileQueryCount - 1], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) return;
                long draw = 0;
                long beam = 0;
                for (int query = 0; query < this.profileQueryCount; query += 2) {
                    long elapsed = ARBTimerQuery.glGetQueryObjectui64(this.profileQueries[query + 1], GL15.GL_QUERY_RESULT)
                        - ARBTimerQuery.glGetQueryObjectui64(this.profileQueries[query], GL15.GL_QUERY_RESULT);
                    if (query == this.profileBeamQuery) beam = elapsed;
                    else draw += elapsed;
                }
                String drawGpu = "unavailable";
                String beamGpu = "unavailable";
                if (this.profileQueryCount > 0) drawGpu = Double.toString(draw / 1_000_000D);
                if (this.profileBeamQuery >= 0) beamGpu = Double.toString(beam / 1_000_000D);
                SquirrelTweaks.LOGGER.info("[HeadlightPerf] fps={} emitters={} grids={} CPU-ms(prep/draw/beam)={}/{}/{} GPU-ms(draw/beam)={}/{}",
                    Minecraft.getDebugFPS(), this.profileEmitters, this.profileGrids,
                    this.profilePreparationCpu / 1_000_000D, this.profileDrawCpu / 1_000_000D,
                    this.profileBeamCpu / 1_000_000D, drawGpu, beamGpu);
                SquirrelTweaks.LOGGER.info("[HeadlightCache] invalidations(world/hull/pose)={}/{}/{} maxPoseDelta={}",
                    this.profileWorldInvalidations, this.profileHullInvalidations, this.profilePoseRebuilds, this.profilePoseDelta);
                this.profileWorldInvalidations = 0;
                this.profileHullInvalidations = 0;
                this.profilePoseRebuilds = 0;
                this.profilePoseDelta = 0;
                this.profilePending = false;
            }
            if (now < this.profileNext) return;
            this.profileNext = now + 1_000_000_000L;
            this.profileRecording = true;
            this.profilePreparationCpu = 0;
            this.profileDrawCpu = 0;
            this.profileBeamCpu = 0;
            this.profileStageStart = 0;
            this.profileQueryCount = 0;
            this.profileActiveQuery = -1;
            this.profileBeamQuery = -1;
            this.profileGrids = 0;
            return;
        }
        if (!this.profileRecording) return;
        if (stage == 1 || stage == 3) {
            this.profileStageStart = now;
            if (this.profileQueries == null && (GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_timer_query)) {
                this.profileQueries = new int[64];
                for (int query = 0; query < this.profileQueries.length; query++) this.profileQueries[query] = GL15.glGenQueries();
            }
            if (this.profileQueries != null && this.profileQueryCount + 2 <= this.profileQueries.length) {
                this.profileActiveQuery = this.profileQueryCount;
                this.profileQueryCount += 2;
                ARBTimerQuery.glQueryCounter(this.profileQueries[this.profileActiveQuery], ARBTimerQuery.GL_TIMESTAMP);
            }
            if (stage == 3) this.profileBeamQuery = this.profileActiveQuery;
        } else if (this.profileStageStart != 0) {
            long elapsed = now - this.profileStageStart;
            if (stage == 2) this.profileDrawCpu += elapsed;
            else this.profileBeamCpu = elapsed;
            this.profileStageStart = 0;
            if (this.profileActiveQuery >= 0) {
                ARBTimerQuery.glQueryCounter(this.profileQueries[this.profileActiveQuery + 1], ARBTimerQuery.GL_TIMESTAMP);
                this.profileActiveQuery = -1;
            }
            if (stage == 4) {
                this.profileEmitters = this.coneCount;
                this.profileRecording = false;
                this.profilePending = true;
            }
        }
    }

    public static void unload(@NotNull World world) {
        HeadlightLighting lighting = get(world);
        if (lighting == null) return;
        lighting.shadows.clear();
        lighting.hullShadows.clear();
        lighting.prepared = false;
        lighting.coneCount = 0;
        lighting.volumeFarZ = 0;
        if (lighting.profileQueries != null) {
            for (int query : lighting.profileQueries) GL15.glDeleteQueries(query);
            lighting.profileQueries = null;
        }
        lighting.profileRecording = false;
        lighting.profilePending = false;
        lighting.profileQueryCount = 0;
        lighting.profileNext = 0;
        if (lighting.program == 0) return;
        GL20.glDeleteProgram(lighting.program);
        for (int texture : lighting.atlasTextures) GL11.glDeleteTextures(texture);
        lighting.atlasTextures = null;
        lighting.atlasIndex = -1;
        lighting.uploadedAtlas = null;
        GL20.glDeleteProgram(lighting.volumeProgram);
        GL11.glDeleteTextures(lighting.depthTexture);
        GL11.glDeleteTextures(lighting.volumeTexture);
        GL20.glDeleteProgram(lighting.compositeProgram);
        OpenGlHelper.glDeleteFramebuffers(lighting.volumeFramebuffer);
        lighting.compositeProgram = 0;
        lighting.program = 0;
        lighting.volumeProgram = 0;
        lighting.depthWidth = 0;
        lighting.depthHeight = 0;
        lighting.atlasHeight = 0;
        lighting.atlasBuffer = null;
        lighting.lastTextured = -1;
        lighting.lastLightmapped = -1;
        lighting.lastFog = -1;
        lighting.lastRadialFog = -1;
        lighting.lastLit = -1;
    }

    private static int createProgram(@NotNull String vertexFile, @NotNull String fragmentFile) {
        int vertex = compileShader(GL20.GL_VERTEX_SHADER, vertexFile);
        int fragment = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentFile);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertex);
        GL20.glAttachShader(program, fragment);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String message = GL20.glGetProgramInfoLog(program, 8192);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("Could not link headlight shader: " + message);
        }
        return program;
    }

    private static int compileShader(int type, @NotNull String file) {
        String source;
        try (InputStream stream = HeadlightLighting.class.getResourceAsStream("/assets/squirreltweaks/shaders/" + file);
             InputStream cone = HeadlightLighting.class.getResourceAsStream("/assets/squirreltweaks/shaders/headlight_cone.glsl")) {
            if (stream == null) throw new IllegalStateException("Missing headlight shader " + file);
            if (cone == null) throw new IllegalStateException("Missing headlight cone shader");
            source = new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace(
                "#include \"headlight_cone.glsl\"", new String(cone.readAllBytes(), StandardCharsets.UTF_8));
        }
        catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (source.contains("#include \"ship_water.glsl\"")) {
            String fileName = "ship_water_fragment.glsl";
            String shared = "void clipShipFluids(vec2 uv, vec3 eye) {}\nvec2 applyShipLights(vec3 eye, vec2 uv) { return uv; }";
            if (type == GL20.GL_VERTEX_SHADER) {
                fileName = "ship_water_vertex.glsl";
                shared = "void prepareShipWater(vec3 eye) {}";
            }
            try (InputStream stream = HeadlightLighting.class.getResourceAsStream("/assets/valkyrienskies/shaders/" + fileName)) {
                if (stream != null) shared = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            source = source.replace("#include \"ship_water.glsl\"", shared);
        }
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String message = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Could not compile " + file + ": " + message);
        }
        return shader;
    }

    /** Conservative eye-space depth bound for the cone, area emitters and visible lens halo. */
    public static double getVolumeFarZ(@NotNull Cone cone, @NotNull Vec3d cameraOrigin,
                                       @NotNull Matrix4f view, double brightness) {
        Vec3d center = cone.origin().subtract(cameraOrigin)
            .subtract(cone.horizontal().scale(cone.emitterH())).subtract(cone.vertical().scale(cone.emitterV()));
        double originZ = view.m02() * center.x + view.m12() * center.y + view.m22() * center.z + view.m32();
        double directionZ = view.m02() * cone.direction().x + view.m12() * cone.direction().y
            + view.m22() * cone.direction().z;
        double horizontalZ = view.m02() * cone.horizontal().x + view.m12() * cone.horizontal().y
            + view.m22() * cone.horizontal().z;
        double verticalZ = view.m02() * cone.vertical().x + view.m12() * cone.vertical().y
            + view.m22() * cone.vertical().z;
        // The halo is discarded below opacity 0.0001; its Gaussian radius can exceed a narrow beam.
        double radius = Math.max(cone.radius(), Math.sqrt(Math.log1p(250 * brightness) / 5));
        return -originZ + Math.max(0, -directionZ * cone.range()) + radius * Math.hypot(horizontalZ, verticalZ);
    }

    /** Writes the emitter and conservative shadow regions into the atlas's existing metadata row. */
    public static void writeShadowMetadata(@NotNull Cone cone, @NotNull Vec3d cameraOrigin,
                                           @NotNull FloatBuffer shadows, @NotNull FloatBuffer atlas) {
        Vec3d relative = cone.origin().subtract(cameraOrigin);
        atlas.put((float) relative.x).put((float) relative.y).put((float) relative.z).put((float) cone.range());
        atlas.put((float) cone.direction().x).put((float) cone.direction().y).put((float) cone.direction().z).put((float) cone.radius());
        atlas.put((float) cone.horizontal().x).put((float) cone.horizontal().y).put((float) cone.horizontal().z).put(0);
        atlas.put((float) cone.vertical().x).put((float) cone.vertical().y).put((float) cone.vertical().z).put(0);
        atlas.put((float) cone.emitterH()).put((float) cone.emitterV()).put((float) cone.weight())
            .put(cone.lastEmitter() ? 1 : 0);
        float[] lowerBounds = new float[SHADOW_SIZE * SHADOW_SIZE];
        for (int cell = 0; cell < lowerBounds.length; cell++) {
            int offset = cell * 12;
            float lower = shadows.get(offset);
            float nx = shadows.get(offset + 1);
            float ny = shadows.get(offset + 2);
            float nz = shadows.get(offset + 3);
            if (nx * nx + ny * ny + nz * nz > 0.5F) {
                float tangentZ = shadows.get(offset + 10);
                float bitangentZ = nx * shadows.get(offset + 9) - ny * shadows.get(offset + 8);
                lower = Math.min(lower, shadows.get(offset + 6)
                    - Math.abs(tangentZ) * shadows.get(offset + 7) - Math.abs(bitangentZ) * shadows.get(offset + 11));
            }
            lowerBounds[cell] = lower;
        }
        for (int regionY = 0; regionY < 8; regionY++) {
            for (int regionX = 0; regionX < 8; regionX++) {
                int reference = (regionY * 4 * SHADOW_SIZE + regionX * 4) * 12;
                float nx = shadows.get(reference + 1);
                float ny = shadows.get(reference + 2);
                float nz = shadows.get(reference + 3);
                boolean hasFace = nx * nx + ny * ny + nz * nz > 0.5F;
                boolean same = true;
                // An axis-aligned plane makes the shader's signed-distance calculation identical for every face.
                boolean samePlane = Math.abs(nx) + Math.abs(ny) + Math.abs(nz) == 1F
                    && (Math.abs(nx) == 1F || Math.abs(ny) == 1F || Math.abs(nz) == 1F);
                float plane = nx * shadows.get(reference + 4) + ny * shadows.get(reference + 5)
                    + nz * shadows.get(reference + 6);
                float lower = Float.MAX_VALUE;
                // Include adjacent cells so bilinear shadow footprints remain inside the region.
                for (int y = regionY * 4 - 1; y < regionY * 4 + 5; y++) {
                    for (int x = regionX * 4 - 1; x < regionX * 4 + 5; x++) {
                        int cell = Math.clamp(y, 0, SHADOW_SIZE - 1) * SHADOW_SIZE + Math.clamp(x, 0, SHADOW_SIZE - 1);
                        lower = Math.min(lower, lowerBounds[cell]);
                        if (samePlane && (shadows.get(cell * 12 + 1) != nx || shadows.get(cell * 12 + 2) != ny
                            || shadows.get(cell * 12 + 3) != nz || nx * shadows.get(cell * 12 + 4)
                            + ny * shadows.get(cell * 12 + 5) + nz * shadows.get(cell * 12 + 6) != plane)) samePlane = false;
                        if (!same) continue;
                        int component = hasFace ? 1 : 0;
                        int end = hasFace ? 12 : 4;
                        for (; component < end; component++) {
                            if (shadows.get(cell * 12 + component) != shadows.get(reference + component)) {
                                same = false;
                                break;
                            }
                        }
                    }
                }
                atlas.put(lower);
                if (same && hasFace) atlas.put(regionX * 4).put(regionY * 4).put(1);
                else if (same) atlas.put(shadows.get(reference)).put(0).put(2);
                else if (samePlane) atlas.put(regionX * 4).put(regionY * 4).put(-1);
                else atlas.put(0).put(0).put(0);
            }
        }
        for (int pixel = 69; pixel < SHADOW_SIZE * 3; pixel++) atlas.put(0).put(0).put(0).put(0);
    }

    public static void invalidateHullShadows(@Nullable World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        HeadlightLighting lighting = get(world);
        if (lighting == null) return;
        if (!lighting.shadows.isEmpty()) lighting.profileWorldInvalidations++;
        lighting.shadowGeneration++;
        if (!RiftedValkyriumAPI.isPosInShipyard(world, new BlockPos(minX, minY, minZ))
            && !RiftedValkyriumAPI.isPosInShipyard(world, new BlockPos(maxX, maxY, maxZ))) return;
        if (!lighting.hullShadows.isEmpty()) lighting.profileHullInvalidations++;
        lighting.hullGeneration++;
    }

    public static void invalidateWorldShadows(@Nullable World world) {
        HeadlightLighting lighting = get(world);
        if (lighting != null) lighting.shadowGeneration++;
    }

    /** Twelve floats per ray: depth/normal, face center/half width and tangent/half height in the cone basis. */
    public static void traceShadows(@NotNull World world, @NotNull BlockPos source, @NotNull Cone cone,
                                    @NotNull List<IPhysicsEntity> ships, int size, @NotNull FloatBuffer depths) {
        traceShadows(world, source, cone, ships, size, depths, null, null);
    }

    public static void traceShadows(@NotNull World world, @NotNull BlockPos source, @NotNull Cone cone,
                                    @NotNull List<IPhysicsEntity> ships, int size, @NotNull FloatBuffer depths,
                                    @Nullable FloatBuffer hullDepths, @Nullable IPhysicsEntity host) {
        traceShadows(world, source, cone, ships, size, depths, new Long2ObjectOpenHashMap<>(), hullDepths, host, false);
    }

    private static void traceShadows(@NotNull World world, @NotNull BlockPos source, @NotNull Cone cone,
                                     @NotNull List<IPhysicsEntity> ships, int size, @NotNull FloatBuffer depths,
                                     @NotNull Long2ObjectMap<ShadowCell> cells,
                                     @Nullable FloatBuffer hullDepths, @Nullable IPhysicsEntity host, boolean localHull) {
        depths.clear();
        List<TraceSpace> spaces = new ArrayList<>();
        AxisAlignedBB coneBounds = cone.bounds().grow(1);
        for (IPhysicsEntity ship : ships) {
            if (ship == host) continue;
            AxisAlignedBB bounds = ship.getShipData().getShipBB();
            if (!bounds.intersects(coneBounds)) continue;
            spaces.add(new TraceSpace(bounds.grow(1),
                ship.transformVector(cone.origin(), TransformType.GLOBAL_TO_SUBSPACE),
                ship.rotateVector(cone.direction(), TransformType.GLOBAL_TO_SUBSPACE),
                ship.rotateVector(cone.horizontal(), TransformType.GLOBAL_TO_SUBSPACE),
                ship.rotateVector(cone.vertical(), TransformType.GLOBAL_TO_SUBSPACE), ship));
        }
        // Hull hits bound the world ray, avoiding terrain checks behind the ship's own shadow.
        spaces.add(new TraceSpace(null, cone.origin(), cone.direction(), cone.horizontal(), cone.vertical(), null));
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double u = ((x + 0.5) * 2 / size - 1) * cone.radius() - cone.emitterH();
                double v = ((y + 0.5) * 2 / size - 1) * cone.radius() - cone.emitterV();
                Vec3d end = new Vec3d(
                    cone.origin().x + cone.direction().x * cone.range() + cone.horizontal().x * u + cone.vertical().x * v,
                    cone.origin().y + cone.direction().y * cone.range() + cone.horizontal().y * u + cone.vertical().y * v,
                    cone.origin().z + cone.direction().z * cone.range() + cone.horizontal().z * u + cone.vertical().z * v);
                int offset = (y * size + x) * 12;
                double distance = cone.range();
                if (hullDepths != null) distance = hullDepths.get(offset);
                Vec3d hitNormal = Vec3d.ZERO;
                Vec3d faceCenter = Vec3d.ZERO;
                Vec3d faceTangent = Vec3d.ZERO;
                double halfWidth = 0;
                double halfHeight = 0;
                ShadowHit nearest = null;
                TraceSpace nearestSpace = null;
                for (TraceSpace space : spaces) {
                    if (space.bounds() != null && !space.bounds().contains(cone.origin())
                        && space.bounds().calculateIntercept(cone.origin(), end) == null) continue;
                    Vec3d localEnd = end;
                    if (space.ship() != null) {
                        localEnd = new Vec3d(
                            space.start().x + space.forward().x * cone.range() + space.horizontal().x * u + space.vertical().x * v,
                            space.start().y + space.forward().y * cone.range() + space.horizontal().y * u + space.vertical().y * v,
                            space.start().z + space.forward().z * cone.range() + space.horizontal().z * u + space.vertical().z * v);
                    }
                    if (distance < cone.range()) {
                        double fraction = distance / cone.range();
                        localEnd = new Vec3d(
                            space.start().x + (localEnd.x - space.start().x) * fraction,
                            space.start().y + (localEnd.y - space.start().y) * fraction,
                            space.start().z + (localEnd.z - space.start().z) * fraction);
                    }
                    ShadowHit candidate = traceOpaque(world, source, space.start(), localEnd, space.ship() == null && !localHull, cells);
                    if (candidate == null) continue;
                    double along = (candidate.point().x - space.start().x) * space.forward().x
                        + (candidate.point().y - space.start().y) * space.forward().y
                        + (candidate.point().z - space.start().z) * space.forward().z;
                    if (along < distance) {
                        distance = along;
                        nearest = candidate;
                        nearestSpace = space;
                    }
                }
                if (nearest == null && hullDepths != null) {
                    for (int component = 0; component < 12; component++) depths.put(hullDepths.get(offset + component));
                    continue;
                }
                if (nearest != null && nearest.face() != null && nearest.state() != null) {
                    IBlockState state = nearest.state();
                    BlockPos local = nearest.pos();
                    AxisAlignedBB box = state.getBoundingBox(world, local);
                    Vec3d center = new Vec3d(local.getX() + (box.minX + box.maxX) * 0.5,
                        local.getY() + (box.minY + box.maxY) * 0.5, local.getZ() + (box.minZ + box.maxZ) * 0.5);
                    Vec3d tangent = switch (nearest.face().getAxis()) {
                        case X -> new Vec3d(0, 1, 0);
                        case Y, Z -> new Vec3d(1, 0, 0);
                    };
                    switch (nearest.face().getAxis()) {
                        case X -> {
                            center = new Vec3d(nearest.point().x, center.y, center.z);
                            halfWidth = (box.maxY - box.minY) * 0.5;
                            halfHeight = (box.maxZ - box.minZ) * 0.5;
                        }
                        case Y -> {
                            center = new Vec3d(center.x, nearest.point().y, center.z);
                            halfWidth = (box.maxX - box.minX) * 0.5;
                            halfHeight = (box.maxZ - box.minZ) * 0.5;
                        }
                        case Z -> {
                            center = new Vec3d(center.x, center.y, nearest.point().z);
                            halfWidth = (box.maxX - box.minX) * 0.5;
                            halfHeight = (box.maxY - box.minY) * 0.5;
                        }
                    }
                    Vec3d normal = new Vec3d(nearest.face().getDirectionVec());
                    // Dot products are rotation invariant; keep hits in their trace space.
                    hitNormal = new Vec3d(
                            normal.dotProduct(nearestSpace.horizontal()),
                            normal.dotProduct(nearestSpace.vertical()),
                            normal.dotProduct(nearestSpace.forward())
                    );
                    Vec3d relativeCenter = center.subtract(nearestSpace.start());
                    faceCenter = new Vec3d(
                            relativeCenter.dotProduct(nearestSpace.horizontal()),
                            relativeCenter.dotProduct(nearestSpace.vertical()),
                            relativeCenter.dotProduct(nearestSpace.forward())
                    );
                    faceTangent = new Vec3d(
                            tangent.dotProduct(nearestSpace.horizontal()),
                            tangent.dotProduct(nearestSpace.vertical()),
                            tangent.dotProduct(nearestSpace.forward())
                    );
                }
                depths.put((float) distance).put((float) hitNormal.x).put((float) hitNormal.y).put((float) hitNormal.z);
                depths.put((float) faceCenter.x).put((float) faceCenter.y).put((float) faceCenter.z).put((float) halfWidth);
                depths.put((float) faceTangent.x).put((float) faceTangent.y).put((float) faceTangent.z).put((float) halfHeight);
            }
        }
        depths.flip();
    }

    /**
     * Visits each intersected voxel once, including short corner intersections missed by fixed-distance sampling.
     * */
    @Nullable
    public static ShadowHit traceOpaque(
            @NotNull World world, @NotNull BlockPos source,
            @NotNull Vec3d start, @NotNull Vec3d end, boolean stopAtUnloaded
    ) {
        return traceOpaque(world, source, start, end, stopAtUnloaded, new Long2ObjectOpenHashMap<>());
    }

    @Nullable
    private static ShadowHit traceOpaque(
            @NotNull World world, @NotNull BlockPos source,
            @NotNull Vec3d start, @NotNull Vec3d end, boolean stopAtUnloaded, @NotNull Long2ObjectMap<ShadowCell> cells
    ) {
        double dx = end.x - start.x;
        double dy = end.y - start.y;
        double dz = end.z - start.z;
        int x = (int) Math.floor(start.x);
        int y = (int) Math.floor(start.y);
        int z = (int) Math.floor(start.z);
        int sx = (int) Math.signum(dx);
        int sy = (int) Math.signum(dy);
        int sz = (int) Math.signum(dz);
        double stepX = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx);
        double stepY = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy);
        double stepZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double nextX = Double.MAX_VALUE;
        double nextY = Double.MAX_VALUE;
        double nextZ = Double.MAX_VALUE;
        if (sx != 0) nextX = (x + (sx > 0 ? 1 : 0) - start.x) / dx;
        if (sy != 0) nextY = (y + (sy > 0 ? 1 : 0) - start.y) / dy;
        if (sz != 0) nextZ = (z + (sz > 0 ? 1 : 0) - start.z) / dz;
        double progress = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (true) {
            pos.setPos(x, y, z);
            long key = pos.toLong();
            ShadowCell cell = cells.get(key);
            if (cell == null) {
                if (world.isBlockLoaded(pos)) {
                    IBlockState state = world.getBlockState(pos);
                    cell = new ShadowCell(state, state.isOpaqueCube() || state.getLightOpacity(world, pos) >= 15);
                } else {
                    cell = new ShadowCell(null, false);
                }
                cells.put(key, cell);
            }
            if (cell.state() == null) {
                if (stopAtUnloaded) {
                    return new ShadowHit(pos.toImmutable(), start.add(dx * progress, dy * progress, dz * progress), null, null);
                }
            }
            else if (!pos.equals(source) && cell.opaque()) {
                RayTraceResult hit = cell.state().collisionRayTrace(world, pos, start, end);
                if (hit != null) return new ShadowHit(pos.toImmutable(), hit.hitVec, hit.sideHit, cell.state());
            }
            progress = Math.min(nextX, Math.min(nextY, nextZ));
            if (progress > 1) break;
            if (nextX <= progress) {
                x += sx;
                nextX += stepX;
            }
            if (nextY <= progress) {
                y += sy;
                nextY += stepY;
            }
            if (nextZ <= progress) {
                z += sz;
                nextZ += stepZ;
            }
        }
        return null;
    }
}
