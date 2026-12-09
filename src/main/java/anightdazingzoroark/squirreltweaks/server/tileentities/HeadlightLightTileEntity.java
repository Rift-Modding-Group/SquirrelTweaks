package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightLightBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public class HeadlightLightTileEntity extends TileEntity implements ITickable {
    public static final int INITIAL_LIFETIME = 20;
    public static final int REFRESH_LIFETIME = 5;

    public Set<BlockPos> sources = new HashSet<>();
    public int ticksRemaining = INITIAL_LIFETIME;
    @Nullable
    public IBlockState originalWaterState;

    public void removeSource(@NotNull BlockPos sourcePos) {
        this.sources.remove(sourcePos);
        if (this.sources.isEmpty()) {
            this.restoreBlock();
        }
    }

    @Override
    public void update() {
        if (this.world == null || this.world.isRemote) return;
        this.ticksRemaining--;
        if (this.ticksRemaining <= 0) {
            this.restoreBlock();
        }
    }

    @Override
    public void readFromNBT(@NotNull NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.ticksRemaining = compound.hasKey("TicksRemaining") ? compound.getInteger("TicksRemaining") : INITIAL_LIFETIME;
        if (compound.hasKey("WaterMeta")) {
            Block waterBlock = compound.getBoolean("FlowingWater") ? Blocks.FLOWING_WATER : Blocks.WATER;
            this.originalWaterState = waterBlock.getDefaultState().withProperty(
                BlockLiquid.LEVEL,
                Math.clamp(compound.getInteger("WaterMeta"), 0, 15)
            );
        }
    }

    @Override
    @NotNull
    public NBTTagCompound writeToNBT(@NotNull NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setInteger("TicksRemaining", this.ticksRemaining);
        if (this.originalWaterState != null
            && (this.originalWaterState.getBlock() == Blocks.WATER || this.originalWaterState.getBlock() == Blocks.FLOWING_WATER)) {
            compound.setBoolean("FlowingWater", this.originalWaterState.getBlock() == Blocks.FLOWING_WATER);
            compound.setInteger("WaterMeta", this.originalWaterState.getValue(BlockLiquid.LEVEL));
        }
        return compound;
    }

    private void restoreBlock() {
        if (this.world == null || this.world.isRemote) return;
        IBlockState currentState = this.world.getBlockState(this.pos);
        if (currentState.getBlock() instanceof HeadlightLightBlock) {
            IBlockState restoredState;
            if (currentState.getValue(HeadlightLightBlock.WATERLOGGED)) {
                restoredState = this.originalWaterState != null ? this.originalWaterState : Blocks.WATER.getDefaultState();
            }
            else {
                restoredState = Blocks.AIR.getDefaultState();
            }
            this.world.setBlockState(this.pos, restoredState, 2);
        }
    }
}
