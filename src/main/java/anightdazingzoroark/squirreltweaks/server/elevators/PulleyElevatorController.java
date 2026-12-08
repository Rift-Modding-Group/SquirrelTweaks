package anightdazingzoroark.squirreltweaks.server.elevators;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeForce;
import betterwithmods.api.tile.IRopeConnector;
import betterwithmods.common.BWMBlocks;
import betterwithmods.common.blocks.BlockRope;
import betterwithmods.common.blocks.mechanical.BlockMechMachines;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.IShipData;
import valkyrienwarfare.api.IShipMaintenanceProvider;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.ShipBuildOptions;
import valkyrienwarfare.api.TransformType;

import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public class PulleyElevatorController {
    @CapabilityInject(PulleyElevatorController.class)
    @Nullable
    public static Capability<PulleyElevatorController> CAPABILITY = null;

    public static final String NBT_TAG = "SquirrelTweaksElevator";
    public static final double ANCHOR_TOP_HEIGHT = 0.375;
    public static final double MIN_ROPE_LENGTH = 1.0 - ANCHOR_TOP_HEIGHT;
    public static final double REEL_SPEED_PER_TICK = 0.12;
    public static final double REEL_SPEED_PER_SECOND = REEL_SPEED_PER_TICK * 20.0;
    public static final double SLACK_STOP_MARGIN = 0.5;
    public static final double STALL_STOP_MARGIN = 0.75;
    public static final double STIFFNESS_PER_KG = 200.0;
    public static final int PENDING_SPAWN_TICKS = 5;

    @Nullable
    private final TileEntity owner;
    @Nullable
    public UUID shipUuid;
    @Nullable
    public BlockPos anchorPos;
    public double ropeLength;
    public double reelRate;
    public double restYaw;
    public int deployedRope;
    private double syncedLength;
    private double syncedReelRate;
    private int pendingSpawnTicks;
    public boolean relocating;

    private final ElevatorRopeForce force = new ElevatorRopeForce();
    private final IShipMaintenanceProvider maintenanceProvider;
    @Nullable
    private IPhysicsEntity pulleyShip;
    @Nullable
    private IPhysicsEntity elevatorShip;

    public PulleyElevatorController() {
        this(null);
    }

    public PulleyElevatorController(@Nullable TileEntity owner) {
        this.owner = owner;
        this.force.invalid = () -> this.owner != null && this.owner.isInvalid();
        this.maintenanceProvider = () -> this.shipUuid != null  && !this.relocating && (this.owner == null || !this.owner.isInvalid());
    }

    public static void registerCapability() {
        CapabilityManager.INSTANCE.register(
            PulleyElevatorController.class,
            new Capability.IStorage<>() {
                @Override
                @NotNull
                public NBTBase writeNBT(
                    @NotNull Capability<PulleyElevatorController> capability,
                    @NotNull PulleyElevatorController instance,
                    @Nullable EnumFacing side
                ) {
                    NBTTagCompound tag = new NBTTagCompound();
                    instance.writeToNBT(tag);
                    return tag;
                }

                @Override
                public void readNBT(
                    @NotNull Capability<PulleyElevatorController> capability,
                    @NotNull PulleyElevatorController instance,
                    @Nullable EnumFacing side,
                    @Nullable NBTBase nbt
                ) {
                    if (nbt instanceof NBTTagCompound tag) {
                        instance.readFromNBT(tag);
                    }
                }
            },
            PulleyElevatorController::new
        );
    }

    @Nullable
    public static PulleyElevatorController get(@Nullable TileEntity tile) {
        Capability<PulleyElevatorController> capability = CAPABILITY;
        if (tile == null || capability == null) return null;
        return tile.getCapability(capability, null);
    }

    public static boolean isUpwardRopeConnector(@NotNull World world, @NotNull BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof IRopeConnector connector && connector.getFacing(state) == EnumFacing.UP;
    }

    @Nullable
    public static RopeForce.Endpoint pulleyEndpoint(@NotNull World world, @NotNull BlockPos pos) {
        IPhysicsEntity ship = RiftedValkyriumAPI.getPhysoManagingBlock(world, pos).orElse(null);
        if (ship == null && RiftedValkyriumAPI.isPosInShipyard(world, pos)) return null;

        Vec3d local = new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (ship == null) return new RopeForce.Endpoint(null, local, local, Vec3d.ZERO, 0);

        Vec3d position = ship.transformVector(local, TransformType.SUBSPACE_TO_GLOBAL);
        double inverseMass = 0;
        if (ship.getShipData().isPhysicsEnabled() && ship.getShipData().getMass() > 0) {
            inverseMass = 1 / ship.getShipData().getMass();
        }
        return new RopeForce.Endpoint(ship, local, position, RopeForce.pointVelocity(ship, position), inverseMass);
    }

    @NotNull
    public static RopeForce.Endpoint anchorEndpoint(@NotNull IPhysicsEntity ship, @NotNull BlockPos anchorPos) {
        Vec3d local = new Vec3d(anchorPos.getX() + 0.5, anchorPos.getY() + ANCHOR_TOP_HEIGHT, anchorPos.getZ() + 0.5);
        Vec3d position = ship.transformVector(local, TransformType.SUBSPACE_TO_GLOBAL);
        double inverseMass = 0;
        if (ship.getShipData().isPhysicsEnabled() && ship.getShipData().getMass() > 0) {
            inverseMass = 1 / ship.getShipData().getMass();
        }
        return new RopeForce.Endpoint(ship, local, position, RopeForce.pointVelocity(ship, position), inverseMass);
    }

    @Nullable
    public static ShipAnchorMatch findShipAnchorAt(
        @NotNull World world, @NotNull BlockPos probePos, @Nullable IPhysicsEntity excludeShip
    ) {
        Vec3d probeCenter = new Vec3d(probePos.getX() + 0.5, probePos.getY() + 0.5, probePos.getZ() + 0.5);
        Vec3d probeWorld;
        if (excludeShip != null) {
            probeWorld = excludeShip.transformVector(probeCenter, TransformType.SUBSPACE_TO_GLOBAL);
        }
        else {
            probeWorld = probeCenter;
        }

        AxisAlignedBB queryBox = new AxisAlignedBB(
            probeWorld.x - 0.65, probeWorld.y - 0.9, probeWorld.z - 0.65,
            probeWorld.x + 0.65, probeWorld.y + 0.9, probeWorld.z + 0.65
        );
        ShipAnchorMatch best = null;
        double bestDistanceSq = Double.MAX_VALUE;
        for (IShipData candidate : RiftedValkyriumAPI.getAllShips(world)) {
            if (excludeShip != null && candidate.getUuid().equals(excludeShip.getShipData().getUuid())) continue;
            if (!candidate.getShipBB().grow(0.5).intersects(queryBox)) continue;
            IPhysicsEntity physo = RiftedValkyriumAPI.getPhysicsEntity(world, candidate).orElse(null);
            if (physo == null) continue;

            Vec3d local = physo.transformVector(probeWorld, TransformType.GLOBAL_TO_SUBSPACE);
            BlockPos base = new BlockPos(Math.floor(local.x), Math.floor(local.y), Math.floor(local.z));
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos check = base.add(dx, dy, dz);
                        if (!world.isBlockLoaded(check) || !isUpwardRopeConnector(world, check)) continue;
                        Vec3d anchorTop = physo.transformVector(
                            new Vec3d(check.getX() + 0.5, check.getY() + ANCHOR_TOP_HEIGHT, check.getZ() + 0.5),
                            TransformType.SUBSPACE_TO_GLOBAL
                        );
                        double horizontal = Math.hypot(anchorTop.x - probeWorld.x, anchorTop.z - probeWorld.z);
                        double vertical = Math.abs(anchorTop.y - (probeWorld.y - 0.5 + ANCHOR_TOP_HEIGHT));
                        if (horizontal > 0.65 || vertical > 0.85) continue;
                        double distanceSq = anchorTop.squareDistanceTo(probeWorld);
                        if (distanceSq < bestDistanceSq) {
                            bestDistanceSq = distanceSq;
                            best = new ShipAnchorMatch(candidate, physo, check.toImmutable());
                        }
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos findAnchorInShip(
        @NotNull World world, @NotNull IShipData shipData,
        @Nullable IPhysicsEntity physo, @Nullable BlockPos worldAnchorHint
    ) {
        Set<BlockPos> blocks = shipData.getBlockPositionSet();
        for (BlockPos shipPos : blocks) {
            if (world.isBlockLoaded(shipPos) && isUpwardRopeConnector(world, shipPos)) {
                return shipPos.toImmutable();
            }
        }
        if (blocks.size() == 1) {
            return blocks.iterator().next().toImmutable();
        }
        if (physo != null && worldAnchorHint != null) {
            Vec3d localAnchor = physo.transformVector(
                new Vec3d(worldAnchorHint.getX() + 0.5, worldAnchorHint.getY() + 0.5, worldAnchorHint.getZ() + 0.5),
                TransformType.GLOBAL_TO_SUBSPACE
            );
            BlockPos base = new BlockPos(Math.floor(localAnchor.x), Math.floor(localAnchor.y), Math.floor(localAnchor.z));
            if (world.isBlockLoaded(base) && isUpwardRopeConnector(world, base)) {
                return base.toImmutable();
            }
            BlockPos best = null;
            double bestDistSq = Double.MAX_VALUE;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos check = base.add(dx, dy, dz);
                        if (!world.isBlockLoaded(check) || !isUpwardRopeConnector(world, check)) continue;
                        double distSq = new Vec3d(check.getX() + 0.5, check.getY() + 0.5, check.getZ() + 0.5).squareDistanceTo(localAnchor);
                        if (distSq < bestDistSq) {
                            bestDistSq = distSq;
                            best = check.toImmutable();
                        }
                    }
                }
            }
            return best;
        }
        return null;
    }

    public boolean isAttached() {
        return this.shipUuid != null && this.anchorPos != null;
    }

    public boolean assembleFromWorldAnchor(
        @NotNull WorldServer world, @NotNull BlockPos pulleyPos,
        @NotNull BlockPos anchorPos, @NotNull BlockPos lowestRopePos
    ) {
        if (this.shipUuid != null || this.relocating) return false;
        if (!isUpwardRopeConnector(world, anchorPos) || RiftedValkyriumAPI.isPosInShipyard(world, anchorPos)) return false;

        BlockPos targetAnchor = anchorPos.toImmutable();
        ShipBuildOptions options = new ShipBuildOptions()
            .setPhysicsEnabled(true)
            .setShipBlockBlacklist((_, pos, _) -> !pos.equals(targetAnchor));
        IShipData created = RiftedValkyriumAPI.createNewShip(world, targetAnchor, options);
        if (created == null) return false;

        IPhysicsEntity createdPhyso = RiftedValkyriumAPI.getPhysicsEntity(world, created).orElse(null);
        BlockPos shipAnchor = findAnchorInShip(world, created, createdPhyso, targetAnchor);
        RopeForce.Endpoint pulley = pulleyEndpoint(world, pulleyPos);

        int removedRope = this.clearStaticRopeColumn(world, pulleyPos, lowestRopePos);
        this.shipUuid = created.getUuid();
        this.anchorPos = shipAnchor;
        this.ropeLength = Math.max(MIN_ROPE_LENGTH, removedRope + MIN_ROPE_LENGTH);
        this.reelRate = 0;
        this.deployedRope = Math.max(0, removedRope);
        this.restYaw = 0;
        if (pulley != null && pulley.ship() != null) {
            Vec3d pulleyForward = pulley.ship().rotateVector(new Vec3d(0, 0, 1), TransformType.SUBSPACE_TO_GLOBAL);
            if (Math.hypot(pulleyForward.x, pulleyForward.z) >= 0.000001) {
                this.restYaw = Math.atan2(pulleyForward.x, pulleyForward.z);
            }
        }
        this.force.twistInitialized = false;
        this.force.twistAngle = 0;
        if (createdPhyso == null || RiftedValkyriumAPI.getShipByUUID(world, created.getUuid()).isEmpty()) {
            this.pendingSpawnTicks = PENDING_SPAWN_TICKS;
        }
        else {
            this.pendingSpawnTicks = 0;
        }
        this.syncPulley(world, pulleyPos);

        if (createdPhyso != null && shipAnchor != null && pulley != null && pulley.ship() != createdPhyso) {
            this.applyForcesState(pulley, created, createdPhyso, anchorEndpoint(createdPhyso, shipAnchor), this.ropeLength);
        }
        return true;
    }

    public boolean tickPulley(
        @NotNull World world, @NotNull BlockPos pulleyPos,
        boolean raising, boolean lowering, boolean activeRopeOperation,
        @NotNull Predicate<Boolean> takeRope, @NotNull Predicate<Boolean> putRope
    ) {
        if (this.relocating) return true;

        if (this.shipUuid == null) {
            if (activeRopeOperation) return false;
            if (!(world.getBlockState(pulleyPos).getBlock() instanceof BlockMechMachines)) return false;

            BlockPos lowest = BlockRope.getLowestRopeBlock(world, pulleyPos);
            if (lowest == null) return false;
            BlockPos below = lowest.down();
            RopeForce.Endpoint pulley = pulleyEndpoint(world, pulleyPos);
            if (pulley == null) return false;

            if (isUpwardRopeConnector(world, below) && !RiftedValkyriumAPI.isPosInShipyard(world, below)) {
                if (!(world instanceof WorldServer worldServer)) return true;
                if (!this.assembleFromWorldAnchor(worldServer, pulleyPos, below, lowest)) return true;
            }
            else if (raising || lowering) {
                ShipAnchorMatch match = findShipAnchorAt(world, below, pulley.ship());
                if (match == null) return false;
                boolean wantsDown = lowering && takeRope.test(false);
                boolean wantsUp = raising && putRope.test(false) && !lowest.equals(pulleyPos);
                if (!wantsDown && !wantsUp) return true;

                int removedRope = this.clearStaticRopeColumn(world, pulleyPos, lowest);
                RopeForce.Endpoint anchor = anchorEndpoint(match.ship(), match.anchorPos());
                double initialLength = Math.max(MIN_ROPE_LENGTH, pulley.position().distanceTo(anchor.position()));
                this.attachToShip(world, pulleyPos, pulley, match.shipData().getUuid(), match.ship(), match.anchorPos(), initialLength, removedRope);
            }
            else {
                return false;
            }
        }

        UUID shipUuid = this.shipUuid;
        if (shipUuid == null) return false;

        IShipData shipData = RiftedValkyriumAPI.getShipByUUID(world, shipUuid).orElse(null);
        if (shipData == null) {
            if (this.pendingSpawnTicks > 0) {
                this.pendingSpawnTicks--;
                return true;
            }
            this.detach(world, pulleyPos);
            return true;
        }
        this.pendingSpawnTicks = 0;
        IPhysicsEntity elevator = RiftedValkyriumAPI.getPhysicsEntity(world, shipData).orElse(null);
        if (elevator == null) {
            this.stopForces();
            return true;
        }

        BlockPos anchorPos = this.anchorPos;
        if (anchorPos == null) {
            anchorPos = findAnchorInShip(world, shipData, elevator, null);
            if (anchorPos == null) return true;
            this.anchorPos = anchorPos;
            this.syncPulley(world, pulleyPos);
        }
        if (world.isBlockLoaded(anchorPos) && !isUpwardRopeConnector(world, anchorPos)) {
            this.detach(world, pulleyPos);
            return true;
        }

        RopeForce.Endpoint pulley = pulleyEndpoint(world, pulleyPos);
        if (pulley == null) {
            this.stopForces();
            return true;
        }
        if (pulley.ship() == elevator) {
            this.detach(world, pulleyPos);
            return true;
        }

        RopeForce.Endpoint anchor = anchorEndpoint(elevator, anchorPos);
        double actualDistance = pulley.position().distanceTo(anchor.position());
        double previousLength = this.ropeLength;
        if (lowering) {
            if (this.ropeLength <= actualDistance + SLACK_STOP_MARGIN
                && (anchor.position().y > 1.0 || this.ropeLength < actualDistance)
            ) {
                double candidateLength = this.ropeLength + REEL_SPEED_PER_TICK;
                int neededRope = Math.max(0, (int) Math.ceil(candidateLength - MIN_ROPE_LENGTH - 0.0001));
                if (neededRope > this.deployedRope) {
                    if (takeRope.test(true)) {
                        this.deployedRope++;
                        this.ropeLength = candidateLength;
                        world.playSound(null, pulleyPos.down(), SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 0.4F, 1.0F);
                    }
                    else {
                        double maxLength = this.deployedRope + MIN_ROPE_LENGTH;
                        if (this.ropeLength < maxLength) {
                            this.ropeLength = Math.min(candidateLength, maxLength);
                        }
                    }
                }
                else {
                    this.ropeLength = candidateLength;
                }
            }
        }
        else if (raising) {
            if (this.ropeLength <= MIN_ROPE_LENGTH + 0.0001) {
                this.ropeLength = MIN_ROPE_LENGTH;
                if (this.deployedRope > 0 && putRope.test(true)) {
                    this.deployedRope--;
                    world.playSound(
                        null, pulleyPos.down(), SoundEvents.BLOCK_GRASS_BREAK,
                        SoundCategory.BLOCKS, 0.4F + world.rand.nextFloat() * 0.1F, 1.0F
                    );
                }
            }
            else if (actualDistance - this.ropeLength <= STALL_STOP_MARGIN) {
                double candidateLength = Math.max(MIN_ROPE_LENGTH, this.ropeLength - REEL_SPEED_PER_TICK);
                int neededRope = Math.max(0, (int) Math.ceil(candidateLength - MIN_ROPE_LENGTH - 0.0001));
                if (neededRope < this.deployedRope) {
                    if (putRope.test(true)) {
                        this.deployedRope--;
                        this.ropeLength = candidateLength;
                        world.playSound(
                            null, pulleyPos.down(), SoundEvents.BLOCK_GRASS_BREAK,
                            SoundCategory.BLOCKS, 0.4F + world.rand.nextFloat() * 0.1F, 1.0F
                        );
                    }
                    else {
                        double boundary = Math.max(MIN_ROPE_LENGTH, this.deployedRope - 1 + MIN_ROPE_LENGTH + 0.0001);
                        if (this.ropeLength > boundary) {
                            this.ropeLength = boundary;
                        }
                    }
                }
                else {
                    this.ropeLength = candidateLength;
                }
            }
        }

        this.reelRate = (this.ropeLength - previousLength) * 20.0;
        this.applyForcesState(pulley, shipData, elevator, anchor, previousLength);

        if (Math.abs(this.ropeLength - this.syncedLength) >= 0.05 || Math.abs(this.reelRate - this.syncedReelRate) >= 0.01) {
            this.syncPulley(world, pulleyPos);
        }
        return true;
    }

    private void applyForcesState(
        @NotNull RopeForce.Endpoint pulley, @NotNull IShipData shipData,
        @NotNull IPhysicsEntity elevator, @NotNull RopeForce.Endpoint anchor,
        double startLength
    ) {
        if (this.pulleyShip != pulley.ship() || this.elevatorShip != elevator) {
            this.stopForces();
            this.pulleyShip = pulley.ship();
            this.elevatorShip = elevator;
            this.elevatorShip.addForceInducer(this.force);
            this.elevatorShip.addMaintenanceProvider(this.maintenanceProvider);
            if (this.pulleyShip != null && this.pulleyShip != this.elevatorShip) {
                this.pulleyShip.addForceInducer(this.force);
            }
        }

        double mass = Math.max(0, shipData.getMass());
        double stiffness = Math.max(SquirrelTweaksConfig.ropes.stiffness, mass * STIFFNESS_PER_KG);
        double gravityY = RiftedValkyriumAPI.getWorldGravity().y();
        AxisAlignedBB bb = shipData.getShipBB();
        double width = Math.max(1.0, bb.maxX - bb.minX);
        double height = Math.max(1.0, bb.maxY - bb.minY);
        double depth = Math.max(1.0, bb.maxZ - bb.minZ);
        double yawInertia = mass * (width * width + depth * depth) / 12.0;
        double levelInertia = mass * (height * height + (width * width + depth * depth) * 0.5) / 12.0;
        Vec3d restForward = new Vec3d(Math.sin(this.restYaw), 0, Math.cos(this.restYaw));
        this.force.state = new ElevatorRopeForce.State(
            pulley, anchor, startLength, MIN_ROPE_LENGTH, this.reelRate, stiffness, gravityY, restForward, yawInertia, levelInertia
        );
    }

    public boolean handleBareRopeStep(
        @NotNull World world, @NotNull BlockPos pulleyPos, boolean up, int targetY,
        @NotNull Predicate<Boolean> takeRope
    ) {
        if (up || this.shipUuid != null) return false;
        RopeForce.Endpoint pulley = pulleyEndpoint(world, pulleyPos);
        if (pulley == null) return false;

        BlockPos ropePos = new BlockPos(pulleyPos.getX(), targetY, pulleyPos.getZ());
        ShipAnchorMatch directMatch = findShipAnchorAt(world, ropePos, pulley.ship());
        if (directMatch != null) {
            BlockPos lowest = BlockRope.getLowestRopeBlock(world, pulleyPos);
            int removedRope = 0;
            if (lowest != null) {
                removedRope = this.clearStaticRopeColumn(world, pulleyPos, lowest);
            }
            RopeForce.Endpoint anchor = anchorEndpoint(directMatch.ship(), directMatch.anchorPos());
            double initialLength = Math.max(MIN_ROPE_LENGTH, pulley.position().distanceTo(anchor.position()));
            this.attachToShip(
                world, pulleyPos, pulley, directMatch.shipData().getUuid(), directMatch.ship(),
                directMatch.anchorPos(), initialLength, removedRope
            );
            return true;
        }

        ShipAnchorMatch belowMatch = findShipAnchorAt(world, ropePos.down(), pulley.ship());
        if (belowMatch != null) {
            int extraRope = 0;
            IBlockState state = world.getBlockState(ropePos);
            if ((world.isAirBlock(ropePos) || state.getBlock().isReplaceable(world, ropePos))
                && BWMBlocks.ROPE.canPlaceBlockAt(world, ropePos)
                && takeRope.test(true)
            ) {
                world.playSound(null, pulleyPos.down(), SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 0.4F, 1.0F);
                extraRope = 1;
            }
            BlockPos lowest = BlockRope.getLowestRopeBlock(world, pulleyPos);
            int removedRope = 0;
            if (lowest != null) {
                removedRope = this.clearStaticRopeColumn(world, pulleyPos, lowest);
            }
            RopeForce.Endpoint anchor = anchorEndpoint(belowMatch.ship(), belowMatch.anchorPos());
            double initialLength = Math.max(MIN_ROPE_LENGTH, pulley.position().distanceTo(anchor.position()));
            this.attachToShip(
                world, pulleyPos, pulley, belowMatch.shipData().getUuid(), belowMatch.ship(),
                belowMatch.anchorPos(), initialLength, removedRope + extraRope
            );
            return true;
        }
        return false;
    }

    private void attachToShip(
        @NotNull World world, @NotNull BlockPos pulleyPos, @NotNull RopeForce.Endpoint pulley,
        @NotNull UUID shipUuid, @NotNull IPhysicsEntity elevator, @NotNull BlockPos anchorPos,
        double ropeLength, int deployedRope
    ) {
        this.shipUuid = shipUuid;
        this.anchorPos = anchorPos.toImmutable();
        this.ropeLength = Math.max(MIN_ROPE_LENGTH, ropeLength);
        this.reelRate = 0;
        this.deployedRope = Math.max(0, deployedRope);
        this.pendingSpawnTicks = 0;

        Vec3d pulleyForward;
        if (pulley.ship() != null) {
            pulleyForward = pulley.ship().rotateVector(new Vec3d(0, 0, 1), TransformType.SUBSPACE_TO_GLOBAL);
        }
        else {
            pulleyForward = new Vec3d(0, 0, 1);
        }
        Vec3d localForward = elevator.rotateVector(pulleyForward, TransformType.GLOBAL_TO_SUBSPACE);
        if (Math.hypot(localForward.x, localForward.z) >= 0.000001) {
            this.restYaw = Math.atan2(localForward.x, localForward.z);
        }
        else {
            this.restYaw = 0;
        }
        this.force.twistInitialized = false;
        this.force.twistAngle = 0;
        this.syncPulley(world, pulleyPos);
    }

    private void detach(@NotNull World world, @NotNull BlockPos pulleyPos) {
        int toDrop = this.deployedRope;
        this.stopForces();
        this.shipUuid = null;
        this.anchorPos = null;
        this.ropeLength = 0;
        this.reelRate = 0;
        this.restYaw = 0;
        this.deployedRope = 0;
        this.pendingSpawnTicks = 0;
        if (!world.isRemote && toDrop > 0 && world.getGameRules().getBoolean("doTileDrops")) {
            RopeForce.Endpoint pulley = pulleyEndpoint(world, pulleyPos);
            Vec3d dropPos;
            if (pulley != null) {
                dropPos = pulley.position();
            }
            else {
                dropPos = new Vec3d(pulleyPos.getX() + 0.5, pulleyPos.getY(), pulleyPos.getZ() + 0.5);
            }
            int remaining = toDrop;
            while (remaining > 0) {
                int count = Math.min(64, remaining);
                world.spawnEntity(new EntityItem(world, dropPos.x, dropPos.y, dropPos.z, new ItemStack(BWMBlocks.ROPE, count)));
                remaining -= count;
            }
        }
        if (!world.isRemote) {
            this.syncPulley(world, pulleyPos);
        }
    }

    private int clearStaticRopeColumn(@NotNull World world, @NotNull BlockPos pulleyPos, @NotNull BlockPos lowestRopePos) {
        int removed = 0;
        for (int y = lowestRopePos.getY(); y < pulleyPos.getY(); y++) {
            BlockPos ropePos = new BlockPos(pulleyPos.getX(), y, pulleyPos.getZ());
            if (world.getBlockState(ropePos).getBlock() == BWMBlocks.ROPE) {
                world.setBlockToAir(ropePos);
                removed++;
            }
        }
        return removed;
    }

    private void syncPulley(@NotNull World world, @NotNull BlockPos pos) {
        this.syncedLength = this.ropeLength;
        this.syncedReelRate = this.reelRate;
        if (!world.isRemote) {
            if (this.owner != null) {
                this.owner.markDirty();
            }
            if (world.isBlockLoaded(pos)) {
                IBlockState state = world.getBlockState(pos);
                world.notifyBlockUpdate(pos, state, state, 3);
            }
        }
    }

    public void onPulleyBreak(@NotNull World world, @NotNull BlockPos pos) {
        if (this.relocating) {
            this.stopForces();
            return;
        }
        if (this.shipUuid != null) {
            this.detach(world, pos);
        }
    }

    public void stopForces() {
        this.force.state = null;
        this.force.twistInitialized = false;
        this.force.twistAngle = 0;
        if (this.elevatorShip != null) {
            this.elevatorShip.removeForceInducer(this.force);
            this.elevatorShip.removeMaintenanceProvider(this.maintenanceProvider);
        }
        if (this.pulleyShip != null && this.pulleyShip != this.elevatorShip) {
            this.pulleyShip.removeForceInducer(this.force);
        }
        this.pulleyShip = null;
        this.elevatorShip = null;
    }

    public void writeToNBT(@NotNull NBTTagCompound tag) {
        UUID shipUuid = this.shipUuid;
        BlockPos anchorPos = this.anchorPos;
        if (shipUuid == null || anchorPos == null) return;
        NBTTagCompound elevatorTag = new NBTTagCompound();
        elevatorTag.setUniqueId("Ship", shipUuid);
        elevatorTag.setLong("Anchor", anchorPos.toLong());
        elevatorTag.setDouble("Length", this.ropeLength);
        elevatorTag.setDouble("ReelRate", this.reelRate);
        elevatorTag.setDouble("RestYaw", this.restYaw);
        elevatorTag.setInteger("DeployedRope", this.deployedRope);
        tag.setTag(NBT_TAG, elevatorTag);
    }

    public void readFromNBT(@NotNull NBTTagCompound tag) {
        this.pendingSpawnTicks = 0;
        if (!tag.hasKey(NBT_TAG)) {
            this.shipUuid = null;
            this.anchorPos = null;
            this.ropeLength = 0;
            this.reelRate = 0;
            this.restYaw = 0;
            this.deployedRope = 0;
            return;
        }
        NBTTagCompound elevatorTag = tag.getCompoundTag(NBT_TAG);
        if (!elevatorTag.hasUniqueId("Ship") || !elevatorTag.hasKey("Anchor")) {
            this.shipUuid = null;
            this.anchorPos = null;
            this.ropeLength = 0;
            this.reelRate = 0;
            this.restYaw = 0;
            this.deployedRope = 0;
            return;
        }
        this.shipUuid = elevatorTag.getUniqueId("Ship");
        this.anchorPos = BlockPos.fromLong(elevatorTag.getLong("Anchor"));
        this.ropeLength = Math.max(MIN_ROPE_LENGTH, elevatorTag.getDouble("Length"));
        this.reelRate = elevatorTag.getDouble("ReelRate");
        this.restYaw = elevatorTag.getDouble("RestYaw");
        this.deployedRope = Math.max(0, elevatorTag.getInteger("DeployedRope"));
    }

    public record ShipAnchorMatch(@NotNull IShipData shipData, @NotNull IPhysicsEntity ship, @NotNull BlockPos anchorPos) {}
}
