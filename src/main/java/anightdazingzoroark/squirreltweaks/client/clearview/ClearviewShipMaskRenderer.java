package anightdazingzoroark.squirreltweaks.client.clearview;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.TransformType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Collects visible Clearview Glass stencil and waterline-clipped underwater-vision
 * masks for Rifted Valkyrium ships.
 */
@SideOnly(Side.CLIENT)
public class ClearviewShipMaskRenderer {
    public static void collectVisibleShipMasks(
        @NotNull World world,
        @Nullable ICamera camera,
        double viewX,
        double viewY,
        double viewZ,
        @NotNull ClearviewPassState state
    ) {
        state.visibleShipMasks.clear();
        state.visibleShipWaterMasks.clear();
        state.shipGlassDirty = false;
        if (SquirrelTweaksBlocks.CLEARVIEW_GLASS == null || state.trackedShipGlassPositions.isEmpty()) return;

        Map<UUID, List<BlockPos>> positionsByShip = new HashMap<>();
        Map<UUID, IPhysicsEntity> shipsByUuid = new HashMap<>();
        Iterator<BlockPos> iterator = state.trackedShipGlassPositions.iterator();
        while (iterator.hasNext()) {
            BlockPos pos = iterator.next();
            if (!world.isBlockLoaded(pos) || world.getBlockState(pos).getBlock() != SquirrelTweaksBlocks.CLEARVIEW_GLASS) {
                iterator.remove();
                continue;
            }
            IPhysicsEntity ship = RiftedValkyriumAPI.getPhysoManagingBlock(world, pos).orElse(null);
            if (ship == null) {
                iterator.remove();
                continue;
            }
            UUID uuid = ship.getShipData().getUuid();
            shipsByUuid.putIfAbsent(uuid, ship);
            positionsByShip.computeIfAbsent(uuid, key -> new ArrayList<>()).add(pos);
        }

        boolean collectWaterMasks = SquirrelTweaksConfig.clearviewGlass.underwaterVision;
        for (Map.Entry<UUID, List<BlockPos>> entry : positionsByShip.entrySet()) {
            IPhysicsEntity ship = shipsByUuid.get(entry.getKey());
            AxisAlignedBB shipBB = ship.getShipData().getShipBB();
            if (camera != null && shipBB != null && shipBB.maxX > shipBB.minX && !camera.isBoundingBoxInFrustum(shipBB.grow(1.0))) {
                continue;
            }

            int maxScan = 32;
            if (shipBB != null && shipBB.maxX > shipBB.minX) {
                double spanX = shipBB.maxX - shipBB.minX;
                double spanY = shipBB.maxY - shipBB.minY;
                double spanZ = shipBB.maxZ - shipBB.minZ;
                maxScan = Math.clamp((int) Math.ceil(Math.sqrt(spanX * spanX + spanY * spanY + spanZ * spanZ)), 1, 64);
            }

            List<BlockPos> glassPositions = entry.getValue();
            BlockPos anchor = glassPositions.get(0);
            List<ClearviewPassState.ShipMaskBlock> maskBlocks = new ArrayList<>(glassPositions.size());
            List<ClearviewPassState.ShipMaskQuad> waterMaskQuads = collectWaterMasks ? new ArrayList<>(glassPositions.size()) : null;
            for (BlockPos glassPos : glassPositions) {
                IBlockState glassState = world.getBlockState(glassPos);
                if (glassState.getBlock() != SquirrelTweaksBlocks.CLEARVIEW_GLASS) continue;
                int faceMask = 0;
                for (EnumFacing side : EnumFacing.VALUES) {
                    if (glassState.shouldSideBeRendered(world, glassPos, side)) {
                        faceMask |= 1 << side.ordinal();
                    }
                }
                if (faceMask == 0) continue;

                int dx = glassPos.getX() - anchor.getX();
                int dy = glassPos.getY() - anchor.getY();
                int dz = glassPos.getZ() - anchor.getZ();
                maskBlocks.add(new ClearviewPassState.ShipMaskBlock(dx, dy, dz, faceMask));
                if (waterMaskQuads == null) continue;

                double gx0 = glassPos.getX();
                double gy0 = glassPos.getY();
                double gz0 = glassPos.getZ();
                for (EnumFacing side : EnumFacing.VALUES) {
                    if ((faceMask & (1 << side.ordinal())) == 0) continue;

                    BlockPos adjLocal = glassPos.offset(side);
                    if (world.isBlockLoaded(adjLocal) && world.getBlockState(adjLocal).getMaterial() == Material.WATER) {
                        double topOffset = 1.0;
                        if (side.getAxis().isHorizontal()) {
                            topOffset = Math.clamp(
                                ClearviewGlassRenderer.getWorldWaterTopHeight(world, adjLocal) - adjLocal.getY(),
                                0.0,
                                1.0
                            );
                        }
                        if (topOffset > 0.0) {
                            Vec3d[] localQuad = buildFaceCorners(dx, dy, dz, topOffset, side);
                            waterMaskQuads.add(new ClearviewPassState.ShipMaskQuad(
                                localQuad[0].x, localQuad[0].y, localQuad[0].z,
                                localQuad[1].x, localQuad[1].y, localQuad[1].z,
                                localQuad[2].x, localQuad[2].y, localQuad[2].z,
                                localQuad[3].x, localQuad[3].y, localQuad[3].z
                            ));
                        }
                        continue;
                    }

                    // Determine if adjLocal lies inside an enclosed ship hull/cabin (skip interior glass faces)
                    boolean[] hitWall = new boolean[6];
                    for (EnumFacing dir : EnumFacing.VALUES) {
                        for (int step = 1; step <= maxScan; step++) {
                            BlockPos cursor = adjLocal.offset(dir, step);
                            if (cursor.getY() < 0 || cursor.getY() > 255 || !world.isBlockLoaded(cursor)) {
                                break;
                            }
                            IBlockState wallState = world.getBlockState(cursor);
                            if (!wallState.getBlock().isAir(wallState, world, cursor)) {
                                hitWall[dir.ordinal()] = true;
                                break;
                            }
                        }
                    }
                    boolean interiorCabinFace;
                    if (side == EnumFacing.UP) {
                        interiorCabinFace = hitWall[EnumFacing.NORTH.ordinal()]
                            && hitWall[EnumFacing.SOUTH.ordinal()]
                            && hitWall[EnumFacing.WEST.ordinal()]
                            && hitWall[EnumFacing.EAST.ordinal()];
                    }
                    else {
                        int perpendicularHits = 0;
                        for (EnumFacing dir : EnumFacing.VALUES) {
                            if (dir != side && dir != side.getOpposite() && hitWall[dir.ordinal()]) {
                                perpendicularHits++;
                            }
                        }
                        interiorCabinFace = hitWall[side.ordinal()] && perpendicularHits >= 3;
                    }
                    if (interiorCabinFace) continue;

                    Vec3d[] anchorQuad = buildFaceCorners(dx, dy, dz, 1.0, side);
                    Vec3d[] worldCorners = new Vec3d[4];
                    double nudgeX = side.getXOffset() * 0.05;
                    double nudgeY = side.getYOffset() * 0.05;
                    double nudgeZ = side.getZOffset() * 0.05;
                    double minWY = Double.MAX_VALUE;
                    double maxWY = -Double.MAX_VALUE;
                    double avgWX = 0.0;
                    double avgWZ = 0.0;
                    for (int corner = 0; corner < 4; corner++) {
                        Vec3d localSample = new Vec3d(
                            gx0 + (anchorQuad[corner].x - dx) + nudgeX,
                            gy0 + (anchorQuad[corner].y - dy) + nudgeY,
                            gz0 + (anchorQuad[corner].z - dz) + nudgeZ
                        );
                        Vec3d worldCorner = ship.transformVector(localSample, TransformType.SUBSPACE_TO_GLOBAL);
                        worldCorners[corner] = worldCorner;
                        if (worldCorner.y < minWY) minWY = worldCorner.y;
                        if (worldCorner.y > maxWY) maxWY = worldCorner.y;
                        avgWX += worldCorner.x * 0.25;
                        avgWZ += worldCorner.z * 0.25;
                    }

                    boolean foundWater = false;
                    double waterTopY = -Double.MAX_VALUE;
                    int minBlockY = Math.clamp((int) Math.floor(minWY), 0, 255);
                    int maxBlockY = Math.clamp((int) Math.floor(maxWY), 0, 255);
                    int centerX = (int) Math.floor(avgWX);
                    int centerZ = (int) Math.floor(avgWZ);
                    for (int wy = maxBlockY; wy >= minBlockY; wy--) {
                        BlockPos checkPos = new BlockPos(centerX, wy, centerZ);
                        if (world.isBlockLoaded(checkPos) && world.getBlockState(checkPos).getMaterial() == Material.WATER) {
                            waterTopY = ClearviewGlassRenderer.getWorldWaterTopHeight(world, checkPos);
                            foundWater = true;
                            break;
                        }
                    }
                    if (!foundWater) {
                        for (int corner = 0; corner < 4; corner++) {
                            int cx = (int) Math.floor(worldCorners[corner].x);
                            int cy = (int) Math.floor(worldCorners[corner].y);
                            int cz = (int) Math.floor(worldCorners[corner].z);
                            if (cy < 0 || cy > 255) continue;
                            BlockPos cornerPos = new BlockPos(cx, cy, cz);
                            if (world.isBlockLoaded(cornerPos) && world.getBlockState(cornerPos).getMaterial() == Material.WATER) {
                                double candidateY = ClearviewGlassRenderer.getWorldWaterTopHeight(world, cornerPos);
                                if (!foundWater || candidateY > waterTopY) {
                                    waterTopY = candidateY;
                                    foundWater = true;
                                }
                            }
                        }
                    }
                    if (!foundWater || minWY >= waterTopY) continue;

                    if (maxWY <= waterTopY) {
                        waterMaskQuads.add(new ClearviewPassState.ShipMaskQuad(
                            anchorQuad[0].x, anchorQuad[0].y, anchorQuad[0].z,
                            anchorQuad[1].x, anchorQuad[1].y, anchorQuad[1].z,
                            anchorQuad[2].x, anchorQuad[2].y, anchorQuad[2].z,
                            anchorQuad[3].x, anchorQuad[3].y, anchorQuad[3].z
                        ));
                    }
                    else {
                        List<Vec3d> clipped = new ArrayList<>(5);
                        for (int i = 0; i < 4; i++) {
                            int next = (i + 1) % 4;
                            Vec3d pA = anchorQuad[i];
                            Vec3d pB = anchorQuad[next];
                            double yA = worldCorners[i].y;
                            double yB = worldCorners[next].y;
                            boolean inA = yA <= waterTopY;
                            boolean inB = yB <= waterTopY;
                            if (inA) {
                                clipped.add(pA);
                            }
                            if (inA != inB) {
                                double t = (waterTopY - yA) / (yB - yA);
                                clipped.add(new Vec3d(
                                    pA.x + (pB.x - pA.x) * t,
                                    pA.y + (pB.y - pA.y) * t,
                                    pA.z + (pB.z - pA.z) * t
                                ));
                            }
                        }
                        if (clipped.size() >= 3) {
                            Vec3d v0 = clipped.get(0);
                            Vec3d v1 = clipped.get(1);
                            Vec3d v2 = clipped.get(2);
                            Vec3d v3 = clipped.size() >= 4 ? clipped.get(3) : v2;
                            waterMaskQuads.add(new ClearviewPassState.ShipMaskQuad(
                                v0.x, v0.y, v0.z,
                                v1.x, v1.y, v1.z,
                                v2.x, v2.y, v2.z,
                                v3.x, v3.y, v3.z
                            ));
                            if (clipped.size() == 5) {
                                Vec3d v4 = clipped.get(4);
                                waterMaskQuads.add(new ClearviewPassState.ShipMaskQuad(
                                    v0.x, v0.y, v0.z,
                                    v3.x, v3.y, v3.z,
                                    v4.x, v4.y, v4.z,
                                    v4.x, v4.y, v4.z
                                ));
                            }
                        }
                    }
                }
            }
            if (maskBlocks.isEmpty()) continue;

            Vec3d anchorLocal = new Vec3d(anchor.getX(), anchor.getY(), anchor.getZ());
            Vec3d origin = ship.transformVector(anchorLocal, TransformType.SUBSPACE_TO_GLOBAL).subtract(viewX, viewY, viewZ);
            Vec3d axisX = ship.rotateVector(new Vec3d(1.0, 0.0, 0.0), TransformType.SUBSPACE_TO_GLOBAL);
            Vec3d axisY = ship.rotateVector(new Vec3d(0.0, 1.0, 0.0), TransformType.SUBSPACE_TO_GLOBAL);
            Vec3d axisZ = ship.rotateVector(new Vec3d(0.0, 0.0, 1.0), TransformType.SUBSPACE_TO_GLOBAL);
            float[] matrix = ClearviewGlassRenderer.buildShipTransformMatrix(origin, axisX, axisY, axisZ);
            state.visibleShipMasks.add(new ClearviewPassState.ShipMaskBatch(anchor, matrix, maskBlocks));
            if (waterMaskQuads != null && !waterMaskQuads.isEmpty()) {
                state.visibleShipWaterMasks.add(new ClearviewPassState.ShipWaterMaskBatch(anchor, matrix, waterMaskQuads));
            }
        }
    }

    @NotNull
    private static Vec3d[] buildFaceCorners(double x0, double y0, double z0, double topOffset, @NotNull EnumFacing side) {
        double x1 = x0 + 1.0;
        double y1 = y0 + topOffset;
        double z1 = z0 + 1.0;
        return switch (side) {
            case DOWN -> new Vec3d[]{
                new Vec3d(x0, y0, z1),
                new Vec3d(x0, y0, z0),
                new Vec3d(x1, y0, z0),
                new Vec3d(x1, y0, z1)
            };
            case UP -> new Vec3d[]{
                new Vec3d(x0, y1, z0),
                new Vec3d(x0, y1, z1),
                new Vec3d(x1, y1, z1),
                new Vec3d(x1, y1, z0)
            };
            case NORTH -> new Vec3d[]{
                new Vec3d(x1, y1, z0),
                new Vec3d(x1, y0, z0),
                new Vec3d(x0, y0, z0),
                new Vec3d(x0, y1, z0)
            };
            case SOUTH -> new Vec3d[]{
                new Vec3d(x0, y1, z1),
                new Vec3d(x0, y0, z1),
                new Vec3d(x1, y0, z1),
                new Vec3d(x1, y1, z1)
            };
            case WEST -> new Vec3d[]{
                new Vec3d(x0, y1, z0),
                new Vec3d(x0, y0, z0),
                new Vec3d(x0, y0, z1),
                new Vec3d(x0, y1, z1)
            };
            case EAST -> new Vec3d[]{
                new Vec3d(x1, y1, z1),
                new Vec3d(x1, y0, z1),
                new Vec3d(x1, y0, z0),
                new Vec3d(x1, y1, z0)
            };
        };
    }
}
