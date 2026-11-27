package anightdazingzoroark.squirreltweaks.server.entities;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class CushionSeatEntity extends Entity {
    private double blockPosX;
    private double blockPosY;
    private double blockPosZ;

    public CushionSeatEntity(@NotNull World world) {
        super(world);
        this.setSize(0.01f, 0.01f);
        this.setNoGravity(true);
        this.setEntityInvulnerable(true);
        this.noClip = true;
    }

    public CushionSeatEntity(@NotNull World world, double blockPosX, double blockPosY, double blockPosZ) {
        this(world);
        this.blockPosX = blockPosX;
        this.blockPosY = blockPosY;
        this.blockPosZ = blockPosZ;
        this.setPosition(blockPosX, blockPosY, blockPosZ);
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
        return 0.25D;
    }

    @Override
    public void onEntityUpdate() {
        if (this.world.isRemote) return;

        if (!this.isBeingRidden() || this.world.isAirBlock(new BlockPos(this.blockPosX, this.blockPosY, this.blockPosZ))) {
            this.setDead();
        }
    }
}
