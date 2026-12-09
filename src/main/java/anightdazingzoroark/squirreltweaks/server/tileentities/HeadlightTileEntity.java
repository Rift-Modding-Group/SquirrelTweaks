package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.IntegerPropertyValue;
import anightdazingzoroark.riftlib.nbtStorageUser.tileEntity.RiftTileEntity;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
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
    private final Set<BlockPos> activeLights = new LinkedHashSet<>();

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
        Vec3d localDir = new Vec3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        Vec3d localCenter = new Vec3d(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5);
        Vec3d worldCenter;
        Vec3d worldDir;
        if (hostShip != null) {
            worldCenter = hostShip.transformVector(localCenter, TransformType.SUBSPACE_TO_GLOBAL);
            worldDir = hostShip.rotateVector(localDir, TransformType.SUBSPACE_TO_GLOBAL).normalize();
        }
        else {
            worldCenter = localCenter;
            worldDir = localDir;
        }

        List<IShipData> ships = RiftedValkyriumAPI.getAllShips(this.world);
        List<BlockPos> airPositions = new ArrayList<>();
        BlockPos lastCandidate = null;
        int maxSteps = range * 2;
        for (int step = 2; step <= maxSteps; step++) {
            double dist = step * 0.5;
            if (hostShip != null) {
                Vec3d localPoint = localCenter.add(localDir.scale(dist));
                BlockPos localPos = new BlockPos(localPoint);
                if (!localPos.equals(this.pos) && this.world.isBlockLoaded(localPos)) {
                    if (this.isLightBlocking(this.world.getBlockState(localPos), localPos)) {
                        break;
                    }
                }
            }

            Vec3d worldPoint = worldCenter.add(worldDir.scale(dist));
            BlockPos worldPos = new BlockPos(worldPoint);
            if (worldPos.getY() < 0 || worldPos.getY() > 255) continue;
            if (!this.world.isBlockLoaded(worldPos)) break;

            IBlockState worldState = this.world.getBlockState(worldPos);
            if (!worldPos.equals(this.pos) && this.isLightBlocking(worldState, worldPos)) {
                break;
            }

            boolean blockedByOtherShip = false;
            for (IShipData shipData : ships) {
                if (hostShip != null && hostShip.getShipData() != null && shipData.getUuid().equals(hostShip.getShipData().getUuid())) {
                    continue;
                }
                if (!shipData.getShipBB().grow(0.05).contains(worldPoint)) continue;
                IPhysicsEntity otherShip = RiftedValkyriumAPI.getPhysicsEntity(this.world, shipData).orElse(null);
                if (otherShip == null) continue;
                Vec3d otherPoint = otherShip.transformVector(worldPoint, TransformType.GLOBAL_TO_SUBSPACE);
                BlockPos otherPos = new BlockPos(otherPoint);
                if (this.world.isBlockLoaded(otherPos) && this.isLightBlocking(this.world.getBlockState(otherPos), otherPos)) {
                    blockedByOtherShip = true;
                    break;
                }
            }
            if (blockedByOtherShip) break;

            if (worldPos.equals(this.pos) || worldPos.equals(lastCandidate)) continue;
            if (RiftedValkyriumAPI.isPosInShipyard(this.world, worldPos)) continue;
            Block blockAtPos = worldState.getBlock();
            if (blockAtPos == Blocks.AIR || blockAtPos == SquirrelTweaksBlocks.HEADLIGHT_LIGHT) {
                airPositions.add(worldPos);
                lastCandidate = worldPos;
            }
        }

        Set<BlockPos> targetLights = new LinkedHashSet<>();
        if (!airPositions.isEmpty()) {
            int count = Math.max(1, (int) Math.ceil(airPositions.size() / LIGHT_SPACING));
            for (int k = 1; k <= count; k++) {
                int index = Math.clamp((int) Math.round((double) k * airPositions.size() / count) - 1, 0, airPositions.size() - 1);
                targetLights.add(airPositions.get(index));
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
            if (existing.getBlock() == Blocks.AIR && SquirrelTweaksBlocks.HEADLIGHT_LIGHT != null) {
                this.world.setBlockState(targetPos, SquirrelTweaksBlocks.HEADLIGHT_LIGHT.getDefaultState(), 2);
            }
            if (this.world.getTileEntity(targetPos) instanceof HeadlightLightTileEntity lightTile) {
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
