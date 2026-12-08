package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.BooleanPropertyValue;
import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.IntegerPropertyValue;
import anightdazingzoroark.riftlib.nbtStorageUser.tileEntity.RiftTileEntity;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.OpticalSensorBlock;
import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.TransformType;

import java.util.ArrayList;
import java.util.List;

public class OpticalSensorTileEntity extends RiftTileEntity implements ITickable {
    public static final int SINGLE_PULSE_TICKS = 20;

    //-----properties-----
    @Override
    public void registerValues() {
        this.registerValue(new IntegerPropertyValue("DetectionLength", SquirrelTweaksConfig.opticalSensor.detectionRange[0]));
        this.registerValue(new BooleanPropertyValue("WasDetecting", false));
        this.registerValue(new IntegerPropertyValue("PulseTicks", 0));
    }

    public int getDetectionLength() {
        return this.getValue("DetectionLength");
    }

    public void setDetectionLength(int detectionLength) {
        this.setValue("DetectionLength", detectionLength, true);
    }

    public boolean getWasDetecting() {
        return this.getValue("WasDetecting");
    }

    public void setWasDetecting(boolean wasDetecting) {
        this.setValue("WasDetecting", wasDetecting, false);
    }

    public int getPulseTicks() {
        return this.getValue("PulseTicks");
    }

    public void setPulseTicks(int pulseTicks) {
        this.setValue("PulseTicks", pulseTicks, false);
    }

    //-----other-----
    public void adjustLength(@NotNull EntityPlayer player) {
        int minLength = SquirrelTweaksConfig.opticalSensor.detectionRange[0];
        int maxLength = SquirrelTweaksConfig.opticalSensor.detectionRange[1];
        int current = Math.clamp(this.getDetectionLength(), minLength, maxLength);
        int next;
        float pitch;
        if (player.isSneaking()) {
            next = minLength;
            pitch = 0.5F;
        }
        else {
            next = current >= maxLength ? minLength : current + 1;
            pitch = 0.6F;
        }
        this.setDetectionLength(next);
        if (this.world != null) {
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.3f, pitch);
        }
    }

    @Override
    public void update() {
        if (this.world == null || this.world.isRemote) return;
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof OpticalSensorBlock sensorBlock)) return;

        LaserResult result = this.traceLaser(state.getValue(OpticalSensorBlock.FACING), 1.0F);
        boolean detected = result.detected();
        boolean wasDetecting = this.getWasDetecting();
        if (detected && !wasDetecting) {
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, SoundCategory.BLOCKS, 0.3f, 0.6f);
        }

        boolean shouldPower;
        if (SquirrelTweaksConfig.opticalSensor.singlePulse) {
            int pulseTicks = this.getPulseTicks();
            if (detected && !wasDetecting) {
                pulseTicks = SINGLE_PULSE_TICKS;
            }
            else if (pulseTicks > 0) {
                pulseTicks--;
            }
            if (pulseTicks != this.getPulseTicks()) {
                this.setPulseTicks(pulseTicks);
            }
            shouldPower = pulseTicks > 0;
        }
        else {
            if (this.getPulseTicks() != 0) {
                this.setPulseTicks(0);
            }
            shouldPower = detected;
        }

        if (detected != wasDetecting) {
            this.setWasDetecting(detected);
        }

        if (state.getValue(OpticalSensorBlock.POWERED) != shouldPower) {
            this.world.setBlockState(this.pos, state.withProperty(OpticalSensorBlock.POWERED, shouldPower), 3);
            sensorBlock.notifyNeighbors(this.world, this.pos);
        }
    }

    @NotNull
    public LaserResult traceLaser(@NotNull EnumFacing facing, float partialTicks) {
        int minLength = SquirrelTweaksConfig.opticalSensor.detectionRange[0];
        int maxLength = SquirrelTweaksConfig.opticalSensor.detectionRange[1];
        int configuredLength = Math.clamp(this.getDetectionLength(), minLength, maxLength);
        if (this.world == null || configuredLength <= 0) {
            return new LaserResult(false, Math.max(0, configuredLength));
        }

        IPhysicsEntity hostShip = RiftedValkyriumAPI.getPhysoManagingBlock(this.world, this.pos).orElse(null);
        if (hostShip == null && RiftedValkyriumAPI.isPosInShipyard(this.world, this.pos)) {
            return new LaserResult(false, configuredLength);
        }

        Vec3d localDir = new Vec3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        Vec3d localStart = new Vec3d(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5)
            .add(localDir.scale(0.5));
        Vec3d worldStart;
        Vec3d worldDir;
        if (hostShip != null) {
            worldStart = hostShip.transformVector(localStart, TransformType.SUBSPACE_TO_GLOBAL);
            worldDir = hostShip.rotateVector(localDir, TransformType.SUBSPACE_TO_GLOBAL).normalize();
        }
        else {
            worldStart = localStart;
            worldDir = localDir;
        }

        double epsilon = 0.001;
        Vec3d worldProbe = worldStart.add(worldDir.scale(epsilon));
        BlockPos localFrontPos = this.pos.offset(facing);
        Vec3d localProbe = localStart.add(localDir.scale(epsilon));
        if (isPointInSolidBlock(this.world, localFrontPos, localProbe)) {
            return new LaserResult(true, configuredLength);
        }
        if (hostShip != null) {
            BlockPos worldProbePos = new BlockPos(worldProbe);
            if (isPointInSolidBlock(this.world, worldProbePos, worldProbe)) {
                return new LaserResult(true, configuredLength);
            }
        }
        for (IShipData shipData : RiftedValkyriumAPI.getAllShips(this.world)) {
            if (hostShip != null && hostShip.getShipData() != null && shipData.getUuid().equals(hostShip.getShipData().getUuid())) {
                continue;
            }
            if (!shipData.getShipBB().grow(0.05).contains(worldProbe)) continue;
            IPhysicsEntity otherShip = RiftedValkyriumAPI.getPhysicsEntity(this.world, shipData).orElse(null);
            if (otherShip == null) continue;
            Vec3d otherProbe = otherShip.transformVector(worldProbe, TransformType.GLOBAL_TO_SUBSPACE);
            if (isPointInSolidBlock(this.world, new BlockPos(otherProbe), otherProbe)) {
                return new LaserResult(true, configuredLength);
            }
        }

        double traceLimit = configuredLength - epsilon;
        double segmentStart = epsilon;
        while (segmentStart < traceLimit) {
            double segmentEnd = Math.min(traceLimit, segmentStart + 128.0);
            Vec3d segStartVec = worldStart.add(worldDir.scale(segmentStart));
            Vec3d segEndVec = worldStart.add(worldDir.scale(segmentEnd));
            RayTraceResult blockHit = this.world.rayTraceBlocks(segStartVec, segEndVec, false, true, false);
            if (blockHit != null && blockHit.typeOfHit == RayTraceResult.Type.BLOCK && blockHit.hitVec != null) {
                return new LaserResult(true, configuredLength);
            }
            segmentStart = segmentEnd;
        }

        Vec3d rayEnd = worldStart.add(worldDir.scale(configuredLength));
        AxisAlignedBB searchBox = new AxisAlignedBB(
            worldStart.x, worldStart.y, worldStart.z,
            rayEnd.x, rayEnd.y, rayEnd.z
        ).grow(0.25);
        List<Entity> entities = this.world.getEntitiesInAABBexcluding(
            null, searchBox,
            entity -> entity != null
                && entity.isEntityAlive()
                && !(entity instanceof EntityPlayer player && player.isSpectator())
                && !(entity instanceof CushionSeatEntity)
        );
        for (Entity entity : entities) {
            AxisAlignedBB entityBox = entity.getEntityBoundingBox();
            if (this.world.isRemote && partialTicks < 1.0F) {
                double dx = (entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks) - entity.posX;
                double dy = (entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks) - entity.posY;
                double dz = (entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks) - entity.posZ;
                entityBox = entityBox.offset(dx, dy, dz);
            }
            if (entityBox.contains(worldStart)) {
                return new LaserResult(true, configuredLength);
            }
            RayTraceResult entityHit = entityBox.calculateIntercept(worldStart, rayEnd);
            if (entityHit != null && entityHit.hitVec != null) {
                return new LaserResult(true, configuredLength);
            }
        }

        return new LaserResult(false, configuredLength);
    }

    private static boolean isPointInSolidBlock(@NotNull World world, @NotNull BlockPos blockPos, @NotNull Vec3d point) {
        if (!world.isBlockLoaded(blockPos)) return false;
        IBlockState state = world.getBlockState(blockPos);
        if (!state.getBlock().canCollideCheck(state, false)) return false;
        if (state.getCollisionBoundingBox(world, blockPos) == Block.NULL_AABB) return false;
        AxisAlignedBB probeBox = new AxisAlignedBB(
            point.x - 0.0001, point.y - 0.0001, point.z - 0.0001,
            point.x + 0.0001, point.y + 0.0001, point.z + 0.0001
        );
        List<AxisAlignedBB> boxes = new ArrayList<>();
        state.addCollisionBoxToList(world, blockPos, probeBox, boxes, null, false);
        for (AxisAlignedBB box : boxes) {
            if (box.intersects(probeBox)) return true;
        }
        return false;
    }

    @Override
    public boolean shouldRefresh(
        @NotNull World world, @NotNull BlockPos pos,
        @NotNull IBlockState oldState, @NotNull IBlockState newState
    ) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    @Override
    @NotNull
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        if (this.world == null) return super.getRenderBoundingBox();
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof OpticalSensorBlock)) return super.getRenderBoundingBox();
        EnumFacing facing = state.getValue(OpticalSensorBlock.FACING);
        int minLength = SquirrelTweaksConfig.opticalSensor.detectionRange[0];
        int maxLength = SquirrelTweaksConfig.opticalSensor.detectionRange[1];
        int configuredLength = Math.clamp(this.getDetectionLength(), minLength, maxLength);
        Vec3d localDir = new Vec3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        Vec3d localStart = new Vec3d(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5);
        Vec3d localEnd = localStart.add(localDir.scale(0.5 + configuredLength));
        IPhysicsEntity hostShip = RiftedValkyriumAPI.getPhysoManagingBlock(this.world, this.pos).orElse(null);
        Vec3d worldStart;
        Vec3d worldEnd;
        if (hostShip != null) {
            worldStart = hostShip.transformVector(localStart, TransformType.SUBSPACE_TO_GLOBAL);
            worldEnd = hostShip.transformVector(localEnd, TransformType.SUBSPACE_TO_GLOBAL);
        }
        else {
            worldStart = localStart;
            worldEnd = localEnd;
        }
        return new AxisAlignedBB(worldStart.x, worldStart.y, worldStart.z, worldEnd.x, worldEnd.y, worldEnd.z).grow(0.5);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return 65536D;
    }

    public record LaserResult(boolean detected, double length) {}
}
