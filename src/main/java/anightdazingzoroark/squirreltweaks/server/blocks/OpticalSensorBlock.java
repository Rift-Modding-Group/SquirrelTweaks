package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.server.tileentities.OpticalSensorTileEntity;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class OpticalSensorBlock extends BlockDirectional implements ITileEntityProvider {
    public static final PropertyBool POWERED = PropertyBool.create("powered");

    public OpticalSensorBlock() {
        super(Material.ROCK);
        this.setHardness(3.5f);
        this.setDefaultState(this.blockState.getBaseState()
            .withProperty(FACING, EnumFacing.NORTH)
            .withProperty(POWERED, false));
    }

    @Override
    @NotNull
    public TileEntity createNewTileEntity(@NotNull World worldIn, int meta) {
        return new OpticalSensorTileEntity();
    }

    @Override
    public boolean onBlockActivated(
        @NotNull World worldIn, @NotNull BlockPos pos, @NotNull IBlockState state,
        @NotNull EntityPlayer playerIn, @NotNull EnumHand hand, @NotNull EnumFacing facing,
        float hitX, float hitY, float hitZ
    ) {
        if (hand != EnumHand.MAIN_HAND) return false;
        if (worldIn.isRemote) return true;
        if (playerIn.isSpectator() || !playerIn.canPlayerEdit(pos, facing, playerIn.getHeldItem(hand))) return false;
        if (worldIn.getTileEntity(pos) instanceof OpticalSensorTileEntity sensor) {
            sensor.adjustLength(playerIn);
            return true;
        }
        return false;
    }

    @Override
    public void breakBlock(@NotNull World worldIn, @NotNull BlockPos pos, @NotNull IBlockState state) {
        if (state.getValue(POWERED)) this.notifyNeighbors(worldIn, pos);
        super.breakBlock(worldIn, pos, state);
    }

    @Override
    public int getWeakPower(
        @NotNull IBlockState blockState, @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos, @NotNull EnumFacing side
    ) {
        return blockState.getValue(POWERED) ? 15 : 0;
    }

    @Override
    public int getStrongPower(
        @NotNull IBlockState blockState, @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos, @NotNull EnumFacing side
    ) {
        return blockState.getValue(POWERED) ? 15 : 0;
    }

    @Override
    public boolean canProvidePower(@NotNull IBlockState state) {
        return true;
    }

    public void notifyNeighbors(@NotNull World worldIn, @NotNull BlockPos pos) {
        worldIn.notifyNeighborsOfStateChange(pos, this, false);
        for (EnumFacing facing : EnumFacing.values()) {
            worldIn.notifyNeighborsOfStateChange(pos.offset(facing), this, false);
        }
    }

    @Override
    @NotNull
    public IBlockState getStateForPlacement(
        @NotNull World worldIn, @NotNull BlockPos pos, @NotNull EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, @NotNull EntityLivingBase placer
    ) {
        return this.getDefaultState()
            .withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer))
            .withProperty(POWERED, false);
    }

    @Override
    @NotNull
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState()
            .withProperty(FACING, EnumFacing.byIndex(meta & 7))
            .withProperty(POWERED, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(@NotNull IBlockState state) {
        return state.getValue(FACING).getIndex() | (state.getValue(POWERED) ? 8 : 0);
    }

    @Override
    @NotNull
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, POWERED);
    }

    @Override
    @NotNull
    public IBlockState withRotation(@NotNull IBlockState state, @NotNull Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @NotNull
    public IBlockState withMirror(@NotNull IBlockState state, @NotNull Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }
}
