package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class RopeConnectorBlock extends Block implements ITileEntityProvider {
    public static final PropertyDirection FACING = BlockDirectional.FACING;

    public RopeConnectorBlock() {
        super(Material.IRON);
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
        this.setHardness(2);
        this.setSoundType(SoundType.METAL);
        this.setLightOpacity(0);
    }

    @Override
    @NotNull
    public TileEntity createNewTileEntity(@NotNull World world, int meta) {
        return new RopeConnectorTileEntity();
    }

    @Override
    @NotNull
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    @NotNull
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.byIndex(meta));
    }

    @Override
    public int getMetaFromState(@NotNull IBlockState state) {
        return state.getValue(FACING).getIndex();
    }

    @Override
    @NotNull
    public IBlockState getStateForPlacement(
        @NotNull World world, @NotNull BlockPos pos, @NotNull EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, @NotNull EntityLivingBase placer
    ) {
        return this.getDefaultState().withProperty(FACING, facing);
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

    @Override
    @NotNull
    public BlockFaceShape getBlockFaceShape(
        @NotNull IBlockAccess world, @NotNull IBlockState state,
        @NotNull BlockPos pos, @NotNull EnumFacing face
    ) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @NotNull
    public AxisAlignedBB getBoundingBox(@NotNull IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        return switch (state.getValue(FACING)) {
            case UP -> new AxisAlignedBB(0.125, 0, 0.25, 0.875, 0.5, 0.75);
            case DOWN -> new AxisAlignedBB(0.125, 0.5, 0.25, 0.875, 1, 0.75);
            case NORTH -> new AxisAlignedBB(0.125, 0.25, 0.5, 0.875, 0.75, 1);
            case SOUTH -> new AxisAlignedBB(0.125, 0.25, 0, 0.875, 0.75, 0.5);
            case WEST -> new AxisAlignedBB(0.5, 0.25, 0.125, 1, 0.75, 0.875);
            case EAST -> new AxisAlignedBB(0, 0.25, 0.125, 0.5, 0.75, 0.875);
        };
    }

    @Override
    public boolean onBlockActivated(
        @NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state,
        @NotNull EntityPlayer player, @NotNull EnumHand hand, @NotNull EnumFacing facing,
        float hitX, float hitY, float hitZ
    ) {
        return world.getTileEntity(pos) instanceof RopeConnectorTileEntity connector && connector.interact(player, hand);
    }

    @Override
    public void breakBlock(@NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof RopeConnectorTileEntity connector && !connector.relocating) {
            connector.disconnect(true);
        }
        super.breakBlock(world, pos, state);
    }
}
