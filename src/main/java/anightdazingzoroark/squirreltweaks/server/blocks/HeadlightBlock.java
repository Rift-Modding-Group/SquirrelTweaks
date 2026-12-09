package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.tileentities.HeadlightTileEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class HeadlightBlock extends BlockDirectional implements ITileEntityProvider {
    public static final PropertyBool LIT = PropertyBool.create("lit");

    public HeadlightBlock() {
        super(Material.GLASS);
        this.setHardness(0.5f);
        this.setSoundType(SoundType.GLASS);
        this.setDefaultState(this.blockState.getBaseState()
            .withProperty(FACING, EnumFacing.NORTH)
            .withProperty(LIT, false));
    }

    @Override
    @NotNull
    public TileEntity createNewTileEntity(@NotNull World worldIn, int meta) {
        return new HeadlightTileEntity();
    }

    @Override
    public int getLightValue(@NotNull IBlockState state) {
        return state.getValue(LIT) ? 15 : 0;
    }

    @Override
    public int getLightValue(@NotNull IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        return state.getValue(LIT) ? 15 : 0;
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
        if (worldIn.getTileEntity(pos) instanceof HeadlightTileEntity headlight) {
            int minRange = SquirrelTweaksConfig.headlight.headlightRange[0];
            int maxRange = SquirrelTweaksConfig.headlight.headlightRange[1];
            int current = Math.clamp(headlight.getLightRange(), minRange, maxRange);
            int next;
            float pitch;
            if (playerIn.isSneaking()) {
                next = minRange;
                pitch = 0.5F;
            }
            else {
                next = current >= maxRange ? minRange : current + 1;
                pitch = 0.6F;
            }
            headlight.setLightRange(next);
            worldIn.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.3F, pitch);
            return true;
        }
        return false;
    }

    @Override
    public void onBlockAdded(@NotNull World worldIn, @NotNull BlockPos pos, @NotNull IBlockState state) {
        if (!worldIn.isRemote) {
            boolean shouldLight = SquirrelTweaksConfig.headlight.lightingBehavior.shouldLight(worldIn.isBlockPowered(pos));
            if (state.getValue(LIT) != shouldLight) {
                worldIn.setBlockState(pos, state.withProperty(LIT, shouldLight), 3);
            }
        }
        super.onBlockAdded(worldIn, pos, state);
    }

    @Override
    public void neighborChanged(
        @NotNull IBlockState state, @NotNull World worldIn, @NotNull BlockPos pos,
        @NotNull Block blockIn, @NotNull BlockPos fromPos
    ) {
        if (!worldIn.isRemote) {
            boolean shouldLight = SquirrelTweaksConfig.headlight.lightingBehavior.shouldLight(worldIn.isBlockPowered(pos));
            if (state.getValue(LIT) != shouldLight) {
                worldIn.setBlockState(pos, state.withProperty(LIT, shouldLight), 3);
                if (!shouldLight && worldIn.getTileEntity(pos) instanceof HeadlightTileEntity headlight) {
                    headlight.clearLights();
                }
            }
        }
        super.neighborChanged(state, worldIn, pos, blockIn, fromPos);
    }

    @Override
    public void breakBlock(@NotNull World worldIn, @NotNull BlockPos pos, @NotNull IBlockState state) {
        if (!worldIn.isRemote && worldIn.getTileEntity(pos) instanceof HeadlightTileEntity headlight) {
            headlight.clearLights();
        }
        super.breakBlock(worldIn, pos, state);
    }

    @Override
    @NotNull
    public IBlockState getStateForPlacement(
        @NotNull World worldIn, @NotNull BlockPos pos, @NotNull EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, @NotNull EntityLivingBase placer
    ) {
        boolean lit = SquirrelTweaksConfig.headlight.lightingBehavior.shouldLight(worldIn.isBlockPowered(pos));
        return this.getDefaultState()
            .withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer))
            .withProperty(LIT, lit);
    }

    @Override
    @NotNull
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState()
            .withProperty(FACING, EnumFacing.byIndex(meta & 7))
            .withProperty(LIT, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(@NotNull IBlockState state) {
        return state.getValue(FACING).getIndex() | (state.getValue(LIT) ? 8 : 0);
    }

    @Override
    @NotNull
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, LIT);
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

    public enum LightingBehavior {
        //needs redstone to activate
        REDSTONE,
        //always active unless given redstone
        REDSTONE_INVERTED,
        //always active
        ALWAYS;

        public boolean shouldLight(boolean hasSignal) {
            return switch (this) {
                case REDSTONE -> hasSignal;
                case REDSTONE_INVERTED -> !hasSignal;
                case ALWAYS -> true;
            };
        }
    }
}
