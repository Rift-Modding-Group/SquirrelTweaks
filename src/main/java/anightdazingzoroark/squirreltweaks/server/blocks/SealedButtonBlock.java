package anightdazingzoroark.squirreltweaks.server.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Random;

public class SealedButtonBlock extends Block {
    public static final PropertyBool PRESSED = PropertyBool.create("pressed");
    private final boolean wooden;

    public SealedButtonBlock(boolean wooden) {
        super(Material.CIRCUITS);
        this.setDefaultState(this.blockState.getBaseState().withProperty(PRESSED, false));
        this.setTickRandomly(true);
        this.wooden = wooden;
    }

    @Override
    public int tickRate(World worldIn) {
        return this.wooden ? 30 : 20;
    }

    @Override
    public IBlockState getStateForPlacement(
        World worldIn, BlockPos pos, EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer
    ) {
        return this.getDefaultState().withProperty(PRESSED, false);
    }

    @Override
    public boolean onBlockActivated(
        World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
        EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ
    ) {
        if (state.getValue(PRESSED)) return true;

        worldIn.setBlockState(pos, state.withProperty(PRESSED, true), 3);
        worldIn.markBlockRangeForRenderUpdate(pos, pos);
        this.playClickSound(playerIn, worldIn, pos);
        this.notifyNeighbors(worldIn, pos);
        worldIn.scheduleUpdate(pos, this, this.tickRate(worldIn));
        return true;
    }

    @Override
    public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
        if (state.getValue(PRESSED)) this.notifyNeighbors(worldIn, pos);

        super.breakBlock(worldIn, pos, state);
    }

    @Override
    public int getWeakPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
        return blockState.getValue(PRESSED) ? 15 : 0;
    }

    @Override
    public int getStrongPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
        return blockState.getValue(PRESSED) ? 15 : 0;
    }

    @Override
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    @Override
    public void randomTick(World worldIn, BlockPos pos, IBlockState state, Random random) {}

    @Override
    public void updateTick(World worldIn, BlockPos pos, IBlockState state, Random rand) {
        if (worldIn.isRemote) return;

        if (state.getValue(PRESSED)) {
            worldIn.setBlockState(pos, state.withProperty(PRESSED, false));
            this.notifyNeighbors(worldIn, pos);
            this.playReleaseSound(worldIn, pos);
            worldIn.markBlockRangeForRenderUpdate(pos, pos);
        }
    }

    protected void playClickSound(@Nullable EntityPlayer player, World worldIn, BlockPos pos) {
        SoundEvent soundEvent = this.wooden ? SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON : SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON;
        worldIn.playSound(player, pos, soundEvent, SoundCategory.BLOCKS, 0.3f, 0.6f);
    }

    protected void playReleaseSound(World worldIn, BlockPos pos) {
        SoundEvent soundEvent = this.wooden ? SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF : SoundEvents.BLOCK_STONE_BUTTON_CLICK_OFF;
        worldIn.playSound(null, pos, soundEvent, SoundCategory.BLOCKS, 0.3f, 0.5f);
    }

    private void notifyNeighbors(World worldIn, BlockPos pos) {
        //update this
        worldIn.notifyNeighborsOfStateChange(pos, this, false);

        //update neighbors
        for (EnumFacing facing : EnumFacing.values()) {
            worldIn.notifyNeighborsOfStateChange(pos.offset(facing), this, false);
        }
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(PRESSED, meta > 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(PRESSED) ? 1 : 0;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, PRESSED);
    }
}
