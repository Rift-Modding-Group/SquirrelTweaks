package anightdazingzoroark.squirreltweaks.server.rtg;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;
import org.jetbrains.annotations.NotNull;

public class RTGChunkPrimer extends ChunkPrimer {
    private final int height;
    public int surfaceOffset;

    public RTGChunkPrimer(int height) {
        this.height = height;
    }

    @Override
    @NotNull
    public IBlockState getBlockState(int x, int y, int z) {
        if (surfaceOffset == 0) return super.getBlockState(x, y, z);
        int actualY = y + surfaceOffset;
        if (actualY < 0 || actualY >= height) return Blocks.AIR.getDefaultState();
        return super.getBlockState(x, actualY, z);
    }

    @Override
    public void setBlockState(int x, int y, int z, @NotNull IBlockState state) {
        if (surfaceOffset == 0) {
            super.setBlockState(x, y, z, state);
            return;
        }
        int actualY = y + surfaceOffset;
        if (actualY >= 0 && actualY < height) super.setBlockState(x, actualY, z, state);
    }

    public void setSurfaceOffset(int seaLevel, float relativeHeight) {
        int offset = seaLevel - 63;
        int ground = Math.clamp((int) (relativeHeight + offset), 0, height - 1);
        // Fit the six blocks of topsoil and two snow positions into RTG's scan even with ExpandedHeight.
        this.surfaceOffset = Math.clamp(offset, ground - 253, Math.max(0, ground - 6));
    }
}
