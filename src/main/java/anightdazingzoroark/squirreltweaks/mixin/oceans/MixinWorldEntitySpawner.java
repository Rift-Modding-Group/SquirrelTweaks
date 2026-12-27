package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanFishSpawns;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldEntitySpawner.class)
public class MixinWorldEntitySpawner {
    @ModifyReturnValue(method = "findChunksForSpawning", at = @At("TAIL"))
    private int squirrelTweaks$warmOceanSchools(int count, @NotNull WorldServer world, boolean hostile, boolean peaceful, boolean animals) {
        int interval = SquirrelTweaksConfig.oceanFishSpawning.schoolInterval;
        if (!peaceful || interval == 0 || world.getTotalWorldTime() % interval != 0) return count;
        EntityEntry fish = ForgeRegistries.ENTITIES.getValue(OceanFishSpawns.TROPICAL_FISH);
        if (fish == null) return count;

        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || Math.abs(player.posY - world.getSeaLevel()) > 48) continue;
            count += OceanFishSpawns.spawnSchool(world, player.getPosition(), pos -> world.getBiome(pos) == OceanBiomes.WARM, fish, world.rand);
        }
        return count;
    }
}
