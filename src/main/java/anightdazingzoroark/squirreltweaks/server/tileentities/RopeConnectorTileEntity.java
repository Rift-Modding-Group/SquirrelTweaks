package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.riftlib.model.AnimatedLocator;
import anightdazingzoroark.riftlib.nbtStorageUser.tileEntity.RiftTileEntity;
import anightdazingzoroark.riftlib.core.IAnimatable;
import anightdazingzoroark.riftlib.core.manager.AnimationDataTileEntity;
import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.ObjectPropertyValue;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.squirreltweaks.server.blocks.RopeConnectorBlock;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeForce;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeSimulation;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;
import valkyrienwarfare.api.IPhysicsEntity;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.TransformType;

import java.util.UUID;
import java.util.Arrays;
import java.util.List;

public class RopeConnectorTileEntity extends RiftTileEntity implements ITickable, IAnimatable<AnimationDataTileEntity> {
    public static final String HELD_ROPE = "squirreltweaks:held_rope";

    @NotNull
    private final AnimationDataTileEntity animationData = new AnimationDataTileEntity(this);
    public boolean relocating;
    private final RopeForce force = new RopeForce();
    public final RopeSimulation simulation = new RopeSimulation();
    @Nullable
    private IPhysicsEntity firstShip;
    @Nullable
    private IPhysicsEntity secondShip;

    @Override
    public void update() {
        if (this.world.isRemote || this.relocating) return;
        NBTTagCompound rope = this.getRope();
        if (rope.isEmpty()) {
            this.stopForces();
            return;
        }

        RopeForce.Endpoint start = endpoint(this.world, this.pos);
        RopeForce.Endpoint end;
        EntityPlayer holder = null;
        double maximumForce = Double.MAX_VALUE;
        if (rope.hasUniqueId("Holder")) {
            holder = this.world.getPlayerEntityByUUID(rope.getUniqueId("Holder"));
            if (holder == null || !holder.isEntityAlive() || holder.isSpectator() || getHeldConnector(holder) != this) {
                this.disconnect(true);
                return;
            }

            Vec3d position = holder.getPositionVector().add(0, holder.getEyeHeight() * 0.7, 0);
            end = new RopeForce.Endpoint(null, position, position, new Vec3d(holder.motionX, holder.motionY, holder.motionZ).scale(20), 0);
            maximumForce = SquirrelTweaksConfig.ropes.handForce;
        }
        else if (rope.hasKey("Target")) {
            BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
            if (!this.world.isBlockLoaded(target)) {
                this.stopForces();
                return;
            }
            if (!(this.world.getTileEntity(target) instanceof RopeConnectorTileEntity other)
                || !other.getRope().hasKey("Target") || other.getRope().getLong("Target") != this.pos.toLong()
                || !other.getRope().getUniqueId("Link").equals(rope.getUniqueId("Link"))
            ) {
                this.disconnect(true);
                return;
            }
            if (!rope.getBoolean("Owner")) return;
            end = endpoint(this.world, target);
        }
        else {
            this.disconnect(true);
            return;
        }
        if (start == null || end == null) {
            this.stopForces();
            return;
        }
        if (SquirrelTweaksConfig.ropes.stiffness > 0) {
            double maxPullDistance = rope.getDouble("Length") + (SquirrelTweaksConfig.ropes.handForce / SquirrelTweaksConfig.ropes.stiffness) * SquirrelTweaksConfig.ropes.pullBreakMultiplier;
            if (start.position().squareDistanceTo(end.position()) > maxPullDistance * maxPullDistance) {
                this.disconnect(true);
                this.world.playSound(null, this.pos, SoundEvents.BLOCK_CLOTH_BREAK, SoundCategory.BLOCKS, 1f, 1f);
                return;
            }
        }
        if (holder != null && start.ship() != null && RiftedValkyriumAPI.getActiveShipOfEntity(holder)
            .map(ship -> ship.getUuid().equals(start.ship().getShipData().getUuid())).orElse(false)
        ) {
            this.stopForces();
            return;
        }
        Vector3dc worldGravity = RiftedValkyriumAPI.getWorldGravity();
        Vec3d gravity = new Vec3d(worldGravity.x(), worldGravity.y(), worldGravity.z());
        this.simulation.advance(rope.getUniqueId("Link"), this.world, start.position(), end.position(), rope.getDouble("Length"), gravity);
        boolean sync = this.simulation.sent.length != this.simulation.positions.length;
        if (!sync) {
            for (int point = 0; point < this.simulation.positions.length; point++) {
                if (this.simulation.positions[point].squareDistanceTo(this.simulation.sent[point]) > 0.0000390625) {
                    sync = true;
                    break;
                }
            }
        }
        if (sync) {
            NBTTagList points = new NBTTagList();
            for (Vec3d position : this.simulation.positions) {
                NBTTagCompound point = new NBTTagCompound();
                point.setDouble("X", position.x);
                point.setDouble("Y", position.y);
                point.setDouble("Z", position.z);
                points.appendTag(point);
            }
            NBTTagCompound strand = new NBTTagCompound();
            strand.setUniqueId("Link", rope.getUniqueId("Link"));
            strand.setTag("Points", points);
            this.setStrand(strand);
            this.simulation.sent = this.simulation.positions.clone();
        }
        if (this.firstShip != start.ship() || this.secondShip != end.ship()) {
            this.stopForces();
            this.firstShip = start.ship();
            this.secondShip = end.ship();
            if (this.firstShip != null) this.firstShip.addForceInducer(this.force);
            if (this.secondShip != null && this.secondShip != this.firstShip) this.secondShip.addForceInducer(this.force);
        }
        List<Vec3d> contacts = List.of();
        if (this.simulation.touchingTerrain) {
            contacts = List.copyOf(Arrays.asList(this.simulation.positions).subList(1, this.simulation.positions.length - 1));
        }
        this.force.state = new RopeForce.State(
            start, end, rope.getDouble("Length"), SquirrelTweaksConfig.ropes.stiffness,
            maximumForce, gravity.y,
            contacts
        );
    }

    //---properties---
    @Override
    public void registerValues() {
        this.registerValue(new ObjectPropertyValue<>(
            "Rope", new NBTTagCompound(), NBTTagCompound.class,
            NBTTagCompound::copy, tag -> tag instanceof NBTTagCompound compound ? compound.copy() : new NBTTagCompound())
        );
        this.registerValue(new ObjectPropertyValue<>(
            "Strand", new NBTTagCompound(), NBTTagCompound.class,
            NBTTagCompound::copy, tag -> tag instanceof NBTTagCompound compound ? compound.copy() : new NBTTagCompound()
        ));
    }

    @NotNull
    public NBTTagCompound getRope() {
        return this.getValue("Rope");
    }

    public void setRope(@NotNull NBTTagCompound rope) {
        this.setValue("Rope", rope, true);
    }

    @NotNull
    public NBTTagCompound getStrand() {
        return this.getValue("Strand");
    }

    public void setStrand(@NotNull NBTTagCompound strand) {
        this.setValue("Strand", strand, true);
    }

    //---connections and physics---
    @Nullable
    public static RopeConnectorTileEntity getHeldConnector(@NotNull EntityPlayer player) {
        NBTTagCompound held = player.getEntityData().getCompoundTag(HELD_ROPE);
        if (!held.hasKey("Pos") || held.getInteger("Dimension") != player.dimension) return null;

        BlockPos pos = BlockPos.fromLong(held.getLong("Pos"));
        if (player.world.isBlockLoaded(pos)
            && player.world.getTileEntity(pos) instanceof RopeConnectorTileEntity connector
            && connector.getRope().hasUniqueId("Holder")
            && connector.getRope().getUniqueId("Holder").equals(player.getUniqueID())
        ) {
            return connector;
        }
        return null;
    }

    @Nullable
    public static RopeForce.Endpoint endpoint(@NotNull World world, @NotNull BlockPos pos) {
        IPhysicsEntity ship = RiftedValkyriumAPI.getPhysoManagingBlock(world, pos).orElse(null);
        if (ship == null && RiftedValkyriumAPI.isPosInShipyard(world, pos)) return null;

        Vec3d local = new Vec3d(pos).add(0.5, 0.5, 0.5);
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof RopeConnectorBlock && world.getTileEntity(pos) instanceof RopeConnectorTileEntity connector) {
            AnimatedLocator locator = connector.getAnimationData().getAnimatedLocator("tiePoint");

            Vec3d offset;
            if (locator != null) {
                offset = locator.getModelSpacePosition().scale(1 / 16D).subtract(0, 0.5, 0);
            }
            else offset = Vec3d.ZERO;

            Vec3d rotated = switch (state.getValue(RopeConnectorBlock.FACING)) {
                case NORTH -> offset;
                case SOUTH -> new Vec3d(-offset.x, offset.y, -offset.z);
                case WEST -> new Vec3d(offset.z, offset.y, -offset.x);
                case EAST -> new Vec3d(-offset.z, offset.y, offset.x);
                case UP -> new Vec3d(offset.x, -offset.z, offset.y);
                case DOWN -> new Vec3d(offset.x, offset.z, -offset.y);
            };
            local = local.add(rotated);
        }
        if (ship == null) return new RopeForce.Endpoint(null, local, local, Vec3d.ZERO, 0);

        Vec3d position = ship.transformVector(local, TransformType.SUBSPACE_TO_GLOBAL);
        double inverseMass = 0;
        if (ship.getShipData().isPhysicsEnabled() && ship.getShipData().getMass() > 0) {
            inverseMass = 1 / ship.getShipData().getMass();
        }
        return new RopeForce.Endpoint(ship, local, position, RopeForce.pointVelocity(ship, position), inverseMass);
    }

    public boolean interact(@NotNull EntityPlayer player, @NotNull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        boolean ropeItem = stack.getItem() == SquirrelTweaksItems.ROPE;
        if (!stack.isEmpty() && !ropeItem && !SquirrelTweaksUtils.isCompatibleRope(stack)) return false;
        if (this.world.isRemote) return true;
        if (player.isSpectator() || !player.canPlayerEdit(this.pos, EnumFacing.UP, stack)) return false;

        //disconnecting
        NBTTagCompound rope = this.getRope();
        if (player.isSneaking() && !rope.isEmpty()) {
            this.disconnect(true);
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_CLOTH_BREAK, SoundCategory.BLOCKS, 1f, 1f);
            return true;
        }

        //for attaching an already held rope to another connector
        RopeConnectorTileEntity held = getHeldConnector(player);
        if (held != null) {
            if (held == this || !rope.isEmpty()) return true;
            if (!player.canPlayerEdit(held.pos, EnumFacing.UP, stack)) return false;

            RopeForce.Endpoint start = endpoint(this.world, held.pos);
            RopeForce.Endpoint end = endpoint(this.world, this.pos);
            if (start == null || end == null) return true;

            NBTTagCompound connection = held.getRope().copy();
            connection.removeTag("HolderMost");
            connection.removeTag("HolderLeast");
            connection.setLong("Target", this.pos.toLong());
            connection.setDouble("Length", 1);
            held.setRope(connection);
            NBTTagCompound mirror = new NBTTagCompound();
            mirror.setUniqueId("Link", connection.getUniqueId("Link"));
            mirror.setLong("Target", held.pos.toLong());
            mirror.setDouble("Length", connection.getDouble("Length"));
            mirror.setByte("Type", connection.getByte("Type"));
            this.setRope(mirror);
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1f, 1f);
            player.getEntityData().removeTag(HELD_ROPE);
            return true;
        }

        //rope extension
        if (rope.hasKey("Target") && !stack.isEmpty()) {
            BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
            if (!this.world.isBlockLoaded(target)
                || !(this.world.getTileEntity(target) instanceof RopeConnectorTileEntity other)
                || other.getRope().getLong("Target") != this.pos.toLong()
                || !other.getRope().getUniqueId("Link").equals(rope.getUniqueId("Link"))
                || !player.canPlayerEdit(target, EnumFacing.UP, stack)
            ) {
                return true;
            }

            RopeConnectorTileEntity owner = this;
            RopeConnectorTileEntity peer = other;
            if (!rope.getBoolean("Owner")) {
                owner = other;
                peer = this;
            }
            NBTTagCompound connection = owner.getRope().copy();
            connection.setDouble("Length", connection.getDouble("Length") + 1);
            NBTTagList refunds = connection.getTagList("Refunds", 10);
            ItemStack refund = stack.copy();
            refund.setCount(1);
            boolean merged = false;
            for (int index = 0; index < refunds.tagCount(); index++) {
                ItemStack existing = new ItemStack(refunds.getCompoundTagAt(index));
                if (ItemStack.areItemsEqual(existing, refund) && ItemStack.areItemStackTagsEqual(existing, refund)
                    && existing.getCount() < existing.getMaxStackSize()
                ) {
                    existing.grow(1);
                    refunds.set(index, existing.writeToNBT(new NBTTagCompound()));
                    merged = true;
                    break;
                }
            }
            if (!merged) refunds.appendTag(refund.writeToNBT(new NBTTagCompound()));
            connection.setTag("Refunds", refunds);
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
            NBTTagCompound mirror = peer.getRope().copy();
            mirror.setDouble("Length", connection.getDouble("Length"));
            owner.setRope(connection);
            peer.setRope(mirror);
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1f, 1f);
            return true;
        }

        if (!rope.isEmpty() || stack.isEmpty()) return true;

        if (player.getEntityData().hasKey(HELD_ROPE)) return true;

        //creating connection
        NBTTagCompound connection = new NBTTagCompound();
        connection.setUniqueId("Link", UUID.randomUUID());
        connection.setUniqueId("Holder", player.getUniqueID());
        connection.setBoolean("Owner", true);
        connection.setDouble("Length", 3);
        RopeType ropeType = !ropeItem && SquirrelTweaksUtils.isBWMHempRope(stack) ? RopeType.BWM_HEMP : RopeType.DEFAULT;
        connection.setByte("Type", (byte) ropeType.ordinal());
        ItemStack refund = stack.copy();
        refund.setCount(1);
        NBTTagList refunds = new NBTTagList();
        refunds.appendTag(refund.writeToNBT(new NBTTagCompound()));
        connection.setTag("Refunds", refunds);
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        NBTTagCompound selection = new NBTTagCompound();
        selection.setLong("Pos", this.pos.toLong());
        selection.setInteger("Dimension", player.dimension);
        player.getEntityData().setTag(HELD_ROPE, selection);
        this.setRope(connection);
        this.world.playSound(null, this.pos, SoundEvents.BLOCK_CLOTH_PLACE, SoundCategory.BLOCKS, 1f, 1f);
        return true;
    }

    public void disconnect(boolean drop) {
        NBTTagCompound rope = this.getRope();
        if (rope.isEmpty()) return;
        if (rope.hasKey("Target")) {
            BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
            if (this.world.isBlockLoaded(target) && this.world.getTileEntity(target) instanceof RopeConnectorTileEntity other
                && other.getRope().hasKey("Target") && other.getRope().getLong("Target") == this.pos.toLong()
                && other.getRope().getUniqueId("Link").equals(rope.getUniqueId("Link"))
            ) {
                if (!rope.getBoolean("Owner")) {
                    other.disconnect(drop);
                    return;
                }
                other.setRope(new NBTTagCompound());
                other.stopForces();
            }
        }
        if (rope.hasUniqueId("Holder")) {
            EntityPlayer holder = this.world.getPlayerEntityByUUID(rope.getUniqueId("Holder"));
            if (holder != null && getHeldConnector(holder) == this) holder.getEntityData().removeTag(HELD_ROPE);
        }
        this.setRope(new NBTTagCompound());
        if (!this.getStrand().isEmpty()) this.setStrand(new NBTTagCompound());
        this.stopForces();
        NBTTagList refunds = rope.getTagList("Refunds", 10);
        if (drop && !refunds.isEmpty()) {
            RopeForce.Endpoint start = endpoint(this.world, this.pos);
            if (start != null && this.world.getGameRules().getBoolean("doTileDrops")) {
                Vec3d position = start.position();
                for (int index = 0; index < refunds.tagCount(); index++) {
                    this.world.spawnEntity(new EntityItem(this.world, position.x, position.y, position.z, new ItemStack(refunds.getCompoundTagAt(index))));
                }
            }
        }
    }

    public void stopForces() {
        this.force.state = null;
        if (this.firstShip != null) this.firstShip.removeForceInducer(this.force);
        if (this.secondShip != null && this.secondShip != this.firstShip) this.secondShip.removeForceInducer(this.force);
        this.firstShip = null;
        this.secondShip = null;
    }

    @Override
    public void invalidate() {
        this.stopForces();
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        this.stopForces();
        super.onChunkUnload();
    }

    //---animations---
    @Override
    @NotNull
    public AnimationDataTileEntity getAnimationData() {
        return this.animationData;
    }

    @Override
    public void initializeAnimationData(@NotNull AnimationDataTileEntity animationData) {}
}
