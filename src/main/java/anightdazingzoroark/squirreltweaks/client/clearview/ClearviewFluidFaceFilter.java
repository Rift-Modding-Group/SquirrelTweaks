package anightdazingzoroark.squirreltweaks.client.clearview;

import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * IBlockAccess wrapper that filters liquid faces during chunk compilation so open
 * top surfaces stay in vanilla layers while side/bottom faces go to Clearview layers.
 */
@SideOnly(Side.CLIENT)
public record ClearviewFluidFaceFilter(@NotNull IBlockAccess delegate, boolean topOnly) implements IBlockAccess {
    @Override
    @Nullable
    public TileEntity getTileEntity(@NotNull BlockPos pos) {
        return this.delegate.getTileEntity(pos);
    }

    @Override
    public int getCombinedLight(@NotNull BlockPos pos, int lightValue) {
        return this.delegate.getCombinedLight(pos, lightValue);
    }

    @Override
    @NotNull
    public IBlockState getBlockState(@NotNull BlockPos pos) {
        return this.delegate.getBlockState(pos);
    }

    @Override
    public boolean isAirBlock(@NotNull BlockPos pos) {
        return this.delegate.isAirBlock(pos);
    }

    @Override
    @NotNull
    public Biome getBiome(@NotNull BlockPos pos) {
        return this.delegate.getBiome(pos);
    }

    @Override
    public int getStrongPower(@NotNull BlockPos pos, @NotNull EnumFacing direction) {
        return this.delegate.getStrongPower(pos, direction);
    }

    @Override
    @NotNull
    public WorldType getWorldType() {
        return this.delegate.getWorldType();
    }

    @Override
    public boolean isSideSolid(@NotNull BlockPos pos, @NotNull EnumFacing side, boolean _default) {
        return this.delegate.isSideSolid(pos, side, _default);
    }
}
