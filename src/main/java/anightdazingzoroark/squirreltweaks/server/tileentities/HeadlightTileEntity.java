package anightdazingzoroark.squirreltweaks.server.tileentities;

import anightdazingzoroark.riftlib.nbtStorageUser.propertyValue.IntegerPropertyValue;
import anightdazingzoroark.riftlib.nbtStorageUser.tileEntity.RiftTileEntity;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightBlock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class HeadlightTileEntity extends RiftTileEntity implements ITickable {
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

    @Override
    public void update() {
        if (this.world == null || this.world.isRemote) return;
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof HeadlightBlock)) return;
        boolean lit = SquirrelTweaksConfig.headlight.lightingBehavior.shouldLight(this.world.isBlockPowered(this.pos));
        if (state.getValue(HeadlightBlock.LIT) != lit) {
            this.world.setBlockState(this.pos, state.withProperty(HeadlightBlock.LIT, lit), 3);
        }
    }

    @Override
    public boolean shouldRefresh(
        @NotNull World world, @NotNull BlockPos pos,
        @NotNull IBlockState oldState, @NotNull IBlockState newState
    ) {
        return oldState.getBlock() != newState.getBlock();
    }
}
