package anightdazingzoroark.squirreltweaks.server.blocks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;
import org.jetbrains.annotations.NotNull;

public class FluidDrainBlock extends BlockDirectional {
    public static final PropertyBool ABSORBED = PropertyBool.create("absorbed");
    public static final PropertyBool POWERED = PropertyBool.create("powered");

    public FluidDrainBlock() {
        super(Material.ROCK);
        this.setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(ABSORBED, false));
    }

    @Override
    public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
        worldIn.markBlockRangeForRenderUpdate(pos, pos);
        EnumFacing facing = state.getValue(FACING);
        SquirrelTweaksConfig.FluidDrain fluidDrainConfig = SquirrelTweaksConfig.fluidDrain;

        //make sure front pos is loaded
        BlockPos frontPos = pos.offset(facing);
        if (!worldIn.isBlockLoaded(frontPos)) return;

        //make sure whitelist fluid is in front
        List<String> whitelist = Arrays.asList(fluidDrainConfig.drainableFluidWhitelist);
        Block front = worldIn.getBlockState(frontPos).getBlock();
        Fluid frontFluid = front instanceof IFluidBlock fluidBlock ? fluidBlock.getFluid() : FluidRegistry.lookupFluidForBlock(front);
        if (frontFluid == null || !whitelist.contains(frontFluid.getName())) return;

        //get range
        int[] configuredRange = fluidDrainConfig.drainRange;
        int horizontal = configuredRange[0];
        if (horizontal % 2 == 0) horizontal += 1;
        int vertical = configuredRange[1];

        int horizontalRadius = horizontal / 2;
        int below = vertical / 2;
        int above = vertical - below - 1;
        AxisAlignedBB frontBlock = new AxisAlignedBB(frontPos);
        AxisAlignedBB range = frontBlock.grow(horizontalRadius, 0, horizontalRadius)
            .expand(0, -below, 0).expand(0, above, 0);
        range = switch (facing) {
            case EAST -> range.offset(horizontalRadius, 0, 0);
            case WEST -> range.offset(-horizontalRadius, 0, 0);
            case UP -> range.offset(0, below, 0);
            case DOWN -> range.offset(0, -above, 0);
            case SOUTH -> range.offset(0, 0, horizontalRadius);
            case NORTH -> range.offset(0, 0, -horizontalRadius);
        };

        //get redstone
        boolean hasSignal = worldIn.getRedstonePowerFromNeighbors(pos) > 0;

        //now drain
        DrainBehavior.valueOf(fluidDrainConfig.drainBehavior).drainBehaviorInterface.run(hasSignal, worldIn, pos, state, range);
        super.neighborChanged(state, worldIn, pos, blockIn, fromPos);
    }

    private static boolean drain(@NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state, @NotNull AxisAlignedBB coveredRange) {
        //set positions to drain
        List<BlockPos> drainedPositions = new ArrayList<>();
        SoundEvent pickupSound = null;
        for (BlockPos target : BlockPos.getAllInBoxMutable(
            new BlockPos(coveredRange.minX, coveredRange.minY, coveredRange.minZ),
            new BlockPos(coveredRange.maxX - 1, coveredRange.maxY - 1, coveredRange.maxZ - 1))
        ) {
            if (!world.isBlockLoaded(target)) continue;

            Block block = world.getBlockState(target).getBlock();
            Fluid fluid = block instanceof IFluidBlock fluidBlock ? fluidBlock.getFluid() : FluidRegistry.lookupFluidForBlock(block);
            List<String> whitelist = Arrays.asList(SquirrelTweaksConfig.fluidDrain.drainableFluidWhitelist);
            if (fluid != null && whitelist.contains(fluid.getName()) && world.setBlockState(target, Blocks.AIR.getDefaultState(), 2)) {
                drainedPositions.add(target.toImmutable());
                if (pickupSound == null) {
                    pickupSound = fluid.getFillSound();
                }
            }
        }

        //drain whole area
        for (BlockPos drainedPos : drainedPositions) {
            world.notifyNeighborsOfStateChange(drainedPos, Blocks.AIR, false);
        }

        //play sound
        if (!world.isRemote && pickupSound != null) {
            world.playSound(null, pos, pickupSound, SoundCategory.BLOCKS, 1f, 1f);
        }

        return !drainedPositions.isEmpty();
    }

    //-----block facing-----
    @Override
    public @NotNull IBlockState getStateForPlacement(
        World worldIn, BlockPos pos, EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta,
        EntityLivingBase placer
    ) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer));
    }

    @Override
    public @NotNull IBlockState getStateFromMeta(int meta) {
        EnumFacing facing = EnumFacing.byIndex(meta & 7);
        return this.getDefaultState().withProperty(FACING, facing).withProperty(ABSORBED, (meta & 8) != 0);
    }

    @Override
    public @NotNull IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
        for (EnumFacing side : EnumFacing.values()) {
            BlockPos neighborPos = pos.offset(side);
            IBlockState neighbor = worldIn.getBlockState(neighborPos);
            if (neighbor.getBlock().shouldCheckWeakPower(neighbor, worldIn, neighborPos, side)) {
                for (EnumFacing powerSide : EnumFacing.values()) {
                    if (worldIn.getStrongPower(neighborPos.offset(powerSide), powerSide) > 0) {
                        return state.withProperty(POWERED, true);
                    }
                }
            } else if (neighbor.getWeakPower(worldIn, neighborPos, side) > 0) {
                return state.withProperty(POWERED, true);
            }
        }
        return state.withProperty(POWERED, false);
    }

    @Override
    @NotNull
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, ABSORBED, POWERED);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getIndex() | (state.getValue(ABSORBED) ? 8 : 0);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }
    //-----block facing stuff-----

    public enum DrainBehavior {
        //always drains fluids, is blocked when has redstone signal
        ALWAYS(((hasSignal, world, pos, state, coveredRange) -> {
            if (hasSignal) return;
            drain(world, pos, state, coveredRange);
        })),
        //needs redstone signal to always drain fluids
        ALWAYS_INVERTED(((hasSignal, world, pos, state, coveredRange) -> {
            if (!hasSignal) return;
            drain(world, pos, state, coveredRange);
        })),
        //needs a one-time redstone signal to drain fluids
        NEED_SIGNAL(((hasSignal, world, pos, state, coveredRange) -> {
            if (hasSignal == state.getValue(ABSORBED)) return;
            world.setBlockState(pos, state.withProperty(ABSORBED, hasSignal), 2);
            if (hasSignal) {
                drain(world, pos, state, coveredRange);
            }
        })),
        //can drain fluids once, needs redstone signal to reset
        NEED_SIGNAL_RESET(((hasSignal, world, pos, state, coveredRange) -> {
            if (hasSignal) {
                if (state.getValue(ABSORBED)) {
                    world.setBlockState(pos, state.withProperty(ABSORBED, false), 2);
                }
                return;
            }
            if (!state.getValue(ABSORBED) && drain(world, pos, state, coveredRange)) {
                world.setBlockState(pos, state.withProperty(ABSORBED, true), 2);
            }
        }));

        @NotNull
        private final DrainBehaviorInterface drainBehaviorInterface;

        DrainBehavior(@NotNull DrainBehaviorInterface drainBehaviorInterface) {
            this.drainBehaviorInterface = drainBehaviorInterface;
        }
    }

    @FunctionalInterface
    private interface DrainBehaviorInterface {
        void run(boolean hasSignal, @NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state, @NotNull AxisAlignedBB coveredRange);
    }
}
