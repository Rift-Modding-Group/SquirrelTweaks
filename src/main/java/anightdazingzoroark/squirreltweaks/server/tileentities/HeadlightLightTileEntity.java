package anightdazingzoroark.squirreltweaks.server.tileentities;

import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;

public class HeadlightLightTileEntity extends TileEntity implements ITickable {
    public static final int INITIAL_LIFETIME = 20;
    public static final int REFRESH_LIFETIME = 5;

    public Set<BlockPos> sources = new HashSet<>();
    public int ticksRemaining = INITIAL_LIFETIME;

    public void removeSource(@NotNull BlockPos sourcePos) {
        this.sources.remove(sourcePos);
        if (this.sources.isEmpty() && this.world != null && !this.world.isRemote) {
            this.world.setBlockState(this.pos, Blocks.AIR.getDefaultState(), 2);
        }
    }

    @Override
    public void update() {
        if (this.world == null || this.world.isRemote) return;
        this.ticksRemaining--;
        if (this.ticksRemaining <= 0) {
            this.world.setBlockState(this.pos, Blocks.AIR.getDefaultState(), 2);
        }
    }
}
