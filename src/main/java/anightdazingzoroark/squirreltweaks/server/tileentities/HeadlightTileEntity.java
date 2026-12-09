package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.IntegerPropertyValue;
import anightdazingzoroark.riftlib.nbtStorageUser.tileEntity.RiftTileEntity;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightLightBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.TransformType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class HeadlightTileEntity extends RiftTileEntity implements ITickable {
    public static final double LIGHT_SPACING = 4.0;
    public static final double WATER_LIGHT_SPACING = 2.0;
    private Set<BlockPos> activeLights = new LinkedHashSet<>();

    //-----properties-----
    @Override
    public void registerValues() {
        this.registerValue(new IntegerPropertyValue("LightRange", SquirrelTweaksConfig.headlight.headlightRange[0]));
    }

    public int getLightRange() {
        return this.getValue("LightRange");
    }

    public void setLightRange(int lightRange) {
        this.setValue("LightRange", lightRange, true);
    }

    //-----other-----
    public void clearLights() {
        if (this.world == null || this.world.isRemote || this.activeLights.isEmpty()) return;
        for (BlockPos lightPos : this.activeLights) {
            if (this.world.isBlockLoaded(lightPos) && this.world.getTileEntity(lightPos) instanceof HeadlightLightTileEntity lightTile) {
                lightTile.removeSource(this.pos);
            }
        }
        this.activeLights.clear();
    }

    @Override
    public void update() {
        if (this.world == null || this.world.isRemote) return;
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof HeadlightBlock)) return;

        boolean shouldLight = SquirrelTweaksConfig.headlight.lightingBehavior.shouldLight(this.world.isBlockPowered(this.pos));
        if (state.getValue(HeadlightBlock.LIT) != shouldLight) {
            state = state.withProperty(HeadlightBlock.LIT, shouldLight);
            this.world.setBlockState(this.pos, state, 3);
        }

        if (!shouldLight) {
            this.clearLights();
            return;
        }

        int minRange = SquirrelTweaksConfig.headlight.headlightRange[0];
        int maxRange = SquirrelTweaksConfig.headlight.headlightRange[1];
        int range = Math.clamp(this.getLightRange(), minRange, maxRange);
        if (range <= 0) {
            this.clearLights();
            return;
        }

        IPhysicsEntity hostShip = RiftedValkyriumAPI.getPhysoManagingBlock(this.world, this.pos).orElse(null);
        if (hostShip == null && RiftedValkyriumAPI.isPosInShipyard(this.world, this.pos)) {
            this.clearLights();
            return;
        }

        EnumFacing facing = state.getValue(HeadlightBlock.FACING);
        EnumFacing axisU = switch (facing.getAxis()) {
            case X -> EnumFacing.UP;
            case Y, Z -> EnumFacing.EAST;
        };
        EnumFacing axisV = switch (facing.getAxis()) {
            case X, Y -> EnumFacing.SOUTH;
            case Z -> EnumFacing.UP;
        };
        int rayWidth = SquirrelTweaksConfig.headlight.headlightRayWidth;
        if (rayWidth % 2 == 0) {
            rayWidth += 1;
        }
        int rayRadius = rayWidth / 2;

        Vec3d localDir = new Vec3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        Vec3d worldDir;
        int scanLimit = range;
        if (hostShip != null) {
            worldDir = hostShip.rotateVector(localDir, TransformType.SUBSPACE_TO_GLOBAL).normalize();
            if (hostShip.getShipData() != null) {
                AxisAlignedBB shipBB = hostShip.getShipData().getShipBB();
                if (shipBB != null) {
                    double dx = shipBB.maxX - shipBB.minX;
                    double dy = shipBB.maxY - shipBB.minY;
                    double dz = shipBB.maxZ - shipBB.minZ;
                    scanLimit = Math.max(range, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz)));
                }
            }
        }
        else {
            worldDir = localDir;
        }

        List<IShipData> ships = RiftedValkyriumAPI.getAllShips(this.world);
        Set<BlockPos> targetLights = new LinkedHashSet<>();
        int maxSteps = range * 2;

        boolean[][] reachable = new boolean[rayWidth][rayWidth];
        for (int absU = 0; absU <= rayRadius; absU++) {
            for (int absV = 0; absV <= rayRadius; absV++) {
                int[] uValues = absU == 0 ? new int[]{0} : new int[]{-absU, absU};
                int[] vValues = absV == 0 ? new int[]{0} : new int[]{-absV, absV};
                for (int u : uValues) {
                    for (int v : vValues) {
                        boolean canEnter;
                        if (u == 0 && v == 0) {
                            canEnter = true;
                        }
                        else {
                            boolean fromU = u != 0 && reachable[u - Integer.signum(u) + rayRadius][v + rayRadius];
                            boolean fromV = v != 0 && reachable[u + rayRadius][v - Integer.signum(v) + rayRadius];
                            canEnter = fromU || fromV;
                        }
                        if (!canEnter) continue;

                        BlockPos frontLocalPos = this.pos.offset(facing).offset(axisU, u).offset(axisV, v);
                        boolean blocked = false;
                        if (hostShip != null && !frontLocalPos.equals(this.pos) && this.world.isBlockLoaded(frontLocalPos)) {
                            if (this.isLightBlocking(this.world.getBlockState(frontLocalPos), frontLocalPos)) {
                                blocked = true;
                            }
                        }
                        if (!blocked) {
                            Vec3d frontCellLocalCenter = new Vec3d(
                                frontLocalPos.getX() + 0.5,
                                frontLocalPos.getY() + 0.5,
                                frontLocalPos.getZ() + 0.5
                            );
                            Vec3d frontCellWorldCenter;
                            if (hostShip != null) {
                                frontCellWorldCenter = hostShip.transformVector(frontCellLocalCenter, TransformType.SUBSPACE_TO_GLOBAL);
                            }
                            else {
                                frontCellWorldCenter = frontCellLocalCenter;
                            }
                            BlockPos frontWorldPos = new BlockPos(frontCellWorldCenter);
                            if (frontWorldPos.getY() >= 0 && frontWorldPos.getY() <= 255) {
                                if (!this.world.isBlockLoaded(frontWorldPos)) {
                                    blocked = true;
                                }
                                else if (!frontWorldPos.equals(this.pos) && this.isLightBlocking(this.world.getBlockState(frontWorldPos), frontWorldPos)) {
                                    blocked = true;
                                }
                            }
                            if (!blocked) {
                                for (IShipData shipData : ships) {
                                    if (hostShip != null && hostShip.getShipData() != null && shipData.getUuid().equals(hostShip.getShipData().getUuid())) {
                                        continue;
                                    }
                                    AxisAlignedBB otherBB = shipData.getShipBB();
                                    if (otherBB == null || !otherBB.grow(0.05).contains(frontCellWorldCenter)) continue;
                                    IPhysicsEntity otherShip = RiftedValkyriumAPI.getPhysicsEntity(this.world, shipData).orElse(null);
                                    if (otherShip == null) continue;
                                    BlockPos otherFrontPos = new BlockPos(otherShip.transformVector(frontCellWorldCenter, TransformType.GLOBAL_TO_SUBSPACE));
                                    if (this.world.isBlockLoaded(otherFrontPos) && this.isLightBlocking(this.world.getBlockState(otherFrontPos), otherFrontPos)) {
                                        blocked = true;
                                        break;
                                    }
                                }
                            }
                        }
                        reachable[u + rayRadius][v + rayRadius] = !blocked;
                    }
                }
            }
        }

        for (int u = -rayRadius; u <= rayRadius; u++) {
            for (int v = -rayRadius; v <= rayRadius; v++) {
                if (!reachable[u + rayRadius][v + rayRadius]) continue;

                BlockPos rayOriginPos = this.pos.offset(axisU, u).offset(axisV, v);
                Vec3d rayLocalCenter = new Vec3d(
                    rayOriginPos.getX() + 0.5,
                    rayOriginPos.getY() + 0.5,
                    rayOriginPos.getZ() + 0.5
                );
                Vec3d rayWorldCenter;
                if (hostShip != null) {
                    rayWorldCenter = hostShip.transformVector(rayLocalCenter, TransformType.SUBSPACE_TO_GLOBAL);
                }
                else {
                    rayWorldCenter = rayLocalCenter;
                }

                int lastShipBlockDist = 0;
                if (hostShip != null) {
                    for (int d = 1; d <= scanLimit; d++) {
                        BlockPos scanPos = rayOriginPos.offset(facing, d);
                        if (scanPos.getY() < 0 || scanPos.getY() > 255 || !this.world.isBlockLoaded(scanPos)) {
                            break;
                        }
                        IBlockState scanState = this.world.getBlockState(scanPos);
                        if (!scanState.getBlock().isAir(scanState, this.world, scanPos)) {
                            lastShipBlockDist = d;
                            if (this.isLightBlocking(scanState, scanPos)) {
                                break;
                            }
                        }
                    }
                }
                int waterStartStep = (lastShipBlockDist + 1) * 2;

                List<BlockPos> beamPositions = new ArrayList<>();
                boolean hasWaterSpot = false;
                BlockPos lastCandidate = null;
                for (int step = 2; step <= maxSteps; step++) {
                    double dist = step * 0.5;
                    if (hostShip != null) {
                        Vec3d localPoint = rayLocalCenter.add(localDir.scale(dist));
                        BlockPos localPos = new BlockPos(localPoint);
                        if (!localPos.equals(this.pos) && this.world.isBlockLoaded(localPos)) {
                            if (this.isLightBlocking(this.world.getBlockState(localPos), localPos)) {
                                break;
                            }
                        }
                    }

                    Vec3d worldPoint = rayWorldCenter.add(worldDir.scale(dist));
                    BlockPos worldPos = new BlockPos(worldPoint);
                    if (worldPos.getY() < 0 || worldPos.getY() > 255) continue;
                    if (!this.world.isBlockLoaded(worldPos)) break;

                    IBlockState worldState = this.world.getBlockState(worldPos);
                    if (!worldPos.equals(this.pos) && this.isLightBlocking(worldState, worldPos)) {
                        break;
                    }

                    boolean blockedByOtherShip = false;
                    boolean occupiedByOtherShip = false;
                    for (IShipData shipData : ships) {
                        if (hostShip != null && hostShip.getShipData() != null && shipData.getUuid().equals(hostShip.getShipData().getUuid())) {
                            continue;
                        }
                        AxisAlignedBB otherBB = shipData.getShipBB();
                        if (otherBB == null || !otherBB.grow(0.05).contains(worldPoint)) continue;
                        IPhysicsEntity otherShip = RiftedValkyriumAPI.getPhysicsEntity(this.world, shipData).orElse(null);
                        if (otherShip == null) continue;
                        Vec3d otherPoint = otherShip.transformVector(worldPoint, TransformType.GLOBAL_TO_SUBSPACE);
                        BlockPos otherPos = new BlockPos(otherPoint);
                        if (this.world.isBlockLoaded(otherPos)) {
                            IBlockState otherState = this.world.getBlockState(otherPos);
                            if (this.isLightBlocking(otherState, otherPos)) {
                                blockedByOtherShip = true;
                                break;
                            }
                            if (!otherState.getBlock().isAir(otherState, this.world, otherPos)) {
                                occupiedByOtherShip = true;
                            }
                        }
                    }
                    if (blockedByOtherShip) break;

                    if (worldPos.equals(this.pos) || worldPos.equals(lastCandidate)) continue;
                    if (RiftedValkyriumAPI.isPosInShipyard(this.world, worldPos)) continue;
                    Block blockAtPos = worldState.getBlock();
                    boolean validLightSpot = false;
                    boolean isWaterSpot = false;
                    if (blockAtPos == Blocks.AIR) {
                        validLightSpot = true;
                    }
                    else if (blockAtPos == SquirrelTweaksBlocks.HEADLIGHT_LIGHT) {
                        if (!worldState.getValue(HeadlightLightBlock.WATERLOGGED)) {
                            validLightSpot = true;
                        }
                        else if (step >= waterStartStep
                            && !occupiedByOtherShip
                            && worldPos.getY() < 255
                            && this.world.getBlockState(worldPos.up()).getMaterial() == Material.WATER) {
                            validLightSpot = true;
                            isWaterSpot = true;
                        }
                    }
                    else if ((blockAtPos == Blocks.WATER || blockAtPos == Blocks.FLOWING_WATER)
                        && step >= waterStartStep
                        && !occupiedByOtherShip
                        && worldPos.getY() < 255
                        && this.world.getBlockState(worldPos.up()).getMaterial() == Material.WATER) {
                        validLightSpot = true;
                        isWaterSpot = true;
                    }
                    if (validLightSpot) {
                        beamPositions.add(worldPos);
                        if (isWaterSpot) {
                            hasWaterSpot = true;
                        }
                        lastCandidate = worldPos;
                    }
                }

                if (!beamPositions.isEmpty()) {
                    double spacing = hasWaterSpot ? WATER_LIGHT_SPACING : LIGHT_SPACING;
                    int count = Math.max(1, (int) Math.ceil(beamPositions.size() / spacing));
                    for (int k = 1; k <= count; k++) {
                        int index = Math.clamp((int) Math.round((double) k * beamPositions.size() / count) - 1, 0, beamPositions.size() - 1);
                        targetLights.add(beamPositions.get(index));
                    }
                }
            }
        }

        Iterator<BlockPos> iterator = this.activeLights.iterator();
        while (iterator.hasNext()) {
            BlockPos oldPos = iterator.next();
            if (!targetLights.contains(oldPos)) {
                if (this.world.isBlockLoaded(oldPos) && this.world.getTileEntity(oldPos) instanceof HeadlightLightTileEntity lightTile) {
                    lightTile.removeSource(this.pos);
                }
                iterator.remove();
            }
        }

        BlockPos sourcePos = this.pos.toImmutable();
        for (BlockPos targetPos : targetLights) {
            IBlockState existing = this.world.getBlockState(targetPos);
            IBlockState replacedWaterState = null;
            if (SquirrelTweaksBlocks.HEADLIGHT_LIGHT != null) {
                if (existing.getBlock() == Blocks.AIR) {
                    this.world.setBlockState(
                        targetPos,
                        SquirrelTweaksBlocks.HEADLIGHT_LIGHT.getDefaultState()
                            .withProperty(HeadlightLightBlock.WATERLOGGED, false)
                            .withProperty(BlockLiquid.LEVEL, 0),
                        2
                    );
                }
                else if (existing.getBlock() == Blocks.WATER || existing.getBlock() == Blocks.FLOWING_WATER) {
                    replacedWaterState = existing;
                    this.world.setBlockState(
                        targetPos,
                        SquirrelTweaksBlocks.HEADLIGHT_LIGHT.getDefaultState()
                            .withProperty(HeadlightLightBlock.WATERLOGGED, true)
                            .withProperty(BlockLiquid.LEVEL, existing.getValue(BlockLiquid.LEVEL)),
                        2
                    );
                }
            }
            if (this.world.getTileEntity(targetPos) instanceof HeadlightLightTileEntity lightTile) {
                if (replacedWaterState != null) {
                    lightTile.originalWaterState = replacedWaterState;
                }
                lightTile.sources.add(sourcePos);
                lightTile.ticksRemaining = HeadlightLightTileEntity.REFRESH_LIFETIME;
                this.activeLights.add(targetPos);
            }
        }
    }

    private boolean isLightBlocking(@NotNull IBlockState state, @NotNull BlockPos pos) {
        return state.isOpaqueCube() || state.getLightOpacity(this.world, pos) >= 15;
    }

    @Override
    public boolean shouldRefresh(
        @NotNull World world, @NotNull BlockPos pos,
        @NotNull IBlockState oldState, @NotNull IBlockState newState
    ) {
        return oldState.getBlock() != newState.getBlock();
    }
}
