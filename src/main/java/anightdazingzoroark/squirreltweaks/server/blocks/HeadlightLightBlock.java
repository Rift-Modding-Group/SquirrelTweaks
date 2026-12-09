package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.server.tileentities.HeadlightLightTileEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * main way to create lights to be used by headlight blocks
 * */
public class HeadlightLightBlock extends Block implements ITileEntityProvider {
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");

    public HeadlightLightBlock() {
        super(Material.AIR);
        this.setLightLevel(1f);
        this.setLightOpacity(0);
        this.setDefaultState(this.blockState.getBaseState().withProperty(WATERLOGGED, false).withProperty(BlockLiquid.LEVEL, 0));
    }

    @Override
    @NotNull
    public TileEntity createNewTileEntity(@NotNull World worldIn, int meta) {
        return new HeadlightLightTileEntity();
    }

    @Override
    @NotNull
    public Material getMaterial(@NotNull IBlockState state) {
        return state.getValue(WATERLOGGED) ? Material.WATER : Material.AIR;
    }

    @Override
    @NotNull
    public EnumBlockRenderType getRenderType(@NotNull IBlockState state) {
        return EnumBlockRenderType.INVISIBLE;
    }

    @Override
    @Nullable
    public AxisAlignedBB getCollisionBoundingBox(@NotNull IBlockState blockState, @NotNull IBlockAccess worldIn, @NotNull BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isOpaqueCube(@NotNull IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(@NotNull IBlockState state) {
        return false;
    }

    @Override
    public boolean canCollideCheck(@NotNull IBlockState state, boolean hitIfLiquid) {
        return false;
    }

    @Override
    public boolean isReplaceable(@NotNull IBlockAccess worldIn, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    public boolean isAir(@NotNull IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        return !state.getValue(WATERLOGGED);
    }

    @Override
    @Nullable
    public Boolean isEntityInsideMaterial(
        @NotNull IBlockAccess world,
        @NotNull BlockPos blockpos,
        @NotNull IBlockState iblockstate,
        @NotNull Entity entity,
        double yToTest,
        @NotNull Material materialIn,
        boolean testingHead
    ) {
        if (iblockstate.getValue(WATERLOGGED) && materialIn == Material.WATER) {
            return Boolean.TRUE;
        }
        return Boolean.FALSE;
    }

    @Override
    @NotNull
    public BlockFaceShape getBlockFaceShape(@NotNull IBlockAccess worldIn, @NotNull IBlockState state, @NotNull BlockPos pos, @NotNull EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public void dropBlockAsItemWithChance(@NotNull World worldIn, @NotNull BlockPos pos, @NotNull IBlockState state, float chance, int fortune) {}

    @Override
    @NotNull
    public EnumPushReaction getPushReaction(@NotNull IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    @Override
    public int getLightValue(@NotNull IBlockState state) {
        return 15;
    }

    @Override
    public int getLightValue(@NotNull IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        return 15;
    }

    @Override
    @NotNull
    public IBlockState getStateFromMeta(int meta) {
        if (meta == 0) {
            return this.getDefaultState();
        }
        return this.getDefaultState()
            .withProperty(WATERLOGGED, true)
            .withProperty(BlockLiquid.LEVEL, Math.clamp(meta - 1, 0, 14));
    }

    @Override
    public int getMetaFromState(@NotNull IBlockState state) {
        if (!state.getValue(WATERLOGGED)) {
            return 0;
        }
        return Math.clamp(state.getValue(BlockLiquid.LEVEL), 0, 14) + 1;
    }

    @Override
    @NotNull
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, WATERLOGGED, BlockLiquid.LEVEL);
    }
}
