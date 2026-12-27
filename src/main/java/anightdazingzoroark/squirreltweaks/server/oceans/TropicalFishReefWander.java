package anightdazingzoroark.squirreltweaks.server.oceans;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

//to make sure that OE tropical fish always path around corals
//to make sure that warm oceans arent empty
public class TropicalFishReefWander extends EntityAIBase {
    private final EntityCreature fish;
    private BlockPos destination;
    private int nextSearch;

    public TropicalFishReefWander(@NotNull EntityCreature fish) {
        this.fish = fish;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (this.fish.ticksExisted < this.nextSearch || !this.fish.isInWater()) return false;
        Random random = this.fish.getRNG();
        this.nextSearch = this.fish.ticksExisted + random.nextInt(15, 31);
        BlockPos current = this.fish.getPosition();
        if (this.fish.world.getBiome(current) != OceanBiomes.WARM) return false;

        int seaLevel = fish.world.getSeaLevel();
        for (int i = 0; i < 8; i++) {
            BlockPos surface = new BlockPos(
                    current.getX() + random.nextInt(-6, 7),
                    seaLevel,
                    current.getZ() + random.nextInt(-6, 7)
            );
            BlockPos spot = OceanFishSpawns.reefTarget(this.fish.world, surface, random);
            if (spot == null || this.fish.world.getBiome(spot) != OceanBiomes.WARM) continue;

            // Keep each descent within the swimmer's pathfinding range.
            int y = Math.max(current.getY() - 8, spot.getY());
            if (y > current.getY() + 5) continue;
            this.destination = new BlockPos(spot.getX(), y, spot.getZ());
            if (this.fish.world.getBlockState(this.destination).getMaterial() == Material.WATER) return true;
        }
        return false;
    }

    @Override
    public void startExecuting() {
        this.fish.getNavigator().tryMoveToXYZ(this.destination.getX() + 0.5, this.destination.getY(), this.destination.getZ() + 0.5, 1.0);
    }

    @Override
    public boolean shouldContinueExecuting() {
        return this.fish.isInWater() && !this.fish.getNavigator().noPath();
    }
}
