package anightdazingzoroark.squirreltweaks.server.entities;

import anightdazingzoroark.squirreltweaks.server.blocks.CushionSeatBlock;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class CushionSeatEntity extends Entity {
    public CushionSeatEntity(@NotNull World world) {
        super(world);
        this.setSize(0.01F, 0.01F);
        this.setNoGravity(true);
        this.setEntityInvulnerable(true);
        this.noClip = true;
    }

    @Override
    protected void entityInit() {}

    @Override
    protected void readEntityFromNBT(@NotNull NBTTagCompound compound) {}

    @Override
    protected void writeEntityToNBT(@NotNull NBTTagCompound compound) {}

    @Override
    public boolean writeToNBTOptional(@NotNull NBTTagCompound compound) {
        return false;
    }

    @Override
    public double getMountedYOffset() {
        return 0D;
    }

    @Override
    public void onUpdate() {
        if (!this.world.isRemote && (!this.isBeingRidden() || !(this.world.getBlockState(new BlockPos(this)).getBlock() instanceof CushionSeatBlock))) {
            this.removePassengers();
            this.setDead();
        }
    }
}
