package anightdazingzoroark.squirreltweaks.server.oceans;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig.FishSpawn;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig.OceanicExpanseOceanBiomes;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.init.Biomes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public class OceanFishSpawns {
    public static final int REEF_DEPTH = 48;
    public static final ResourceLocation TROPICAL_FISH = new ResourceLocation("oe", "tropical_fish");

    public static void register() {
        OceanicExpanseOceanBiomes settings = SquirrelTweaksConfig.oceanFishSpawning;
        Class<? extends Entity> cod = EntityList.getClass(new ResourceLocation("oe", "cod"));
        Class<? extends Entity> salmon = EntityList.getClass(new ResourceLocation("oe", "salmon"));
        Class<? extends Entity> pufferfish = EntityList.getClass(new ResourceLocation("oe", "pufferfish"));
        Class<? extends Entity> tropicalFish = EntityList.getClass(TROPICAL_FISH);
        for (Biome biome : ForgeRegistries.BIOMES) {
            if (!isManagedOcean(biome)) continue;
            List<Biome.SpawnListEntry> spawns = biome.getSpawnableList(EnumCreatureType.WATER_CREATURE);
            String id = biome.getRegistryName().toString();
            apply(spawns, id, cod, settings.cod, 3, 7);
            apply(spawns, id, salmon, settings.salmon, 1, 5);
            apply(spawns, id, pufferfish, settings.pufferfish, 1, 5);
            apply(spawns, id, tropicalFish, settings.tropicalFish, settings.schoolSize, settings.schoolSize);
        }
    }

    public static boolean isManagedOcean(@NotNull Biome biome) {
        return biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN || biome == Biomes.FROZEN_OCEAN
                || biome == OceanBiomes.WARM || biome == OceanBiomes.LUKEWARM || biome == OceanBiomes.DEEP_LUKEWARM
                || biome == OceanBiomes.COLD || biome == OceanBiomes.DEEP_COLD || biome == OceanBiomes.DEEP_FROZEN;
    }

    protected static void apply(
            @NotNull List<Biome.SpawnListEntry> spawns, @NotNull String biome,
            @Nullable Class<? extends Entity> fish, @NotNull FishSpawn rule, int min, int max
    ) {
        // OE skips entity registration when a fish is disabled.
        if (fish == null) return;
        spawns.removeIf(entry -> entry.entityClass == fish);
        if (rule.weight > 0 && Arrays.asList(rule.biomes).contains(biome)) {
            spawns.add(new Biome.SpawnListEntry(fish.asSubclass(EntityLiving.class), rule.weight, min, max));
        }
    }

    public static int spawnSchool(
            @NotNull WorldServer world, @NotNull BlockPos player, @NotNull Predicate<BlockPos> inWarmOcean,
            @NotNull EntityEntry fish, @NotNull Random random
    ) {
        OceanicExpanseOceanBiomes settings = SquirrelTweaksConfig.oceanFishSpawning;
        int seaLevel = world.getSeaLevel();
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.TAU;
            int radius = random.nextInt(28, 37);
            BlockPos center = new BlockPos(
                    player.getX() + Math.cos(angle) * radius,
                    seaLevel - random.nextInt(3, 11),
                    player.getZ() + Math.sin(angle) * radius
            );
            if (!world.isAreaLoaded(center, 6) || !inWarmOcean.test(center)) continue;

            Biome.SpawnListEntry entry = world.getSpawnListEntryForTypeAt(EnumCreatureType.WATER_CREATURE, center);
            if (entry == null || entry.entityClass != fish.getEntityClass() || entry.itemWeight <= 0) continue;

            int depth = settings.preferReefs ? REEF_DEPTH : 16;
            AxisAlignedBB area = new AxisAlignedBB(
                    player.getX() - 48, seaLevel - depth, player.getZ() - 48,
                    player.getX() + 49, seaLevel + 17, player.getZ() + 49
            );
            int nearby = world.getEntitiesWithinAABB(entry.entityClass, area).size();
            int size = Math.min(settings.nearbyLimit - nearby, Math.min(settings.schoolSize, entry.maxGroupCount));
            if (size <= 0) return 0;

            List<BlockPos> reefSpots = new ArrayList<>();
            if (settings.preferReefs) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        BlockPos surface = new BlockPos(center.getX() + dx, seaLevel, center.getZ() + dz);
                        BlockPos spot = reefTarget(world, surface, random);
                        if (spot != null && inWarmOcean.test(spot)) reefSpots.add(spot);
                    }
                }
                Collections.shuffle(reefSpots, random);
            }

            int spawned = 0;
            IEntityLivingData group = null;
            for (int i = 0; i < size * 3 && spawned < size; i++) {
                BlockPos pos;
                if (i < reefSpots.size()) pos = reefSpots.get(i);
                else pos = center.add(random.nextInt(-3, 4), random.nextInt(-1, 2), random.nextInt(-3, 4));
                float x = pos.getX() + 0.5f;
                float y = pos.getY();
                float z = pos.getZ() + 0.5f;
                if (!inWarmOcean.test(pos) || world.isAnyPlayerWithinRangeAt(x, y, z, 24)
                        || world.getSpawnPoint().distanceSq(x, y, z) < 24 * 24
                        || !WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.IN_WATER, world, pos)
                        || !world.canCreatureTypeSpawnHere(EnumCreatureType.WATER_CREATURE, entry, pos)
                ) {
                    continue;
                }

                if (!(fish.newInstance(world) instanceof EntityLiving entity)) break;
                entity.setLocationAndAngles(x, y, z, random.nextFloat() * 360, 0);
                if (!ForgeEventFactory.canEntitySpawnSpawner(entity, world, x, y, z, null)) continue;
                if (!ForgeEventFactory.doSpecialSpawn(entity, world, x, y, z, null)) {
                    group = entity.onInitialSpawn(world.getDifficultyForLocation(pos), group);
                }
                if (entity.isNotColliding() && world.spawnEntity(entity)) spawned++;
            }
            return spawned;
        }
        return 0;
    }

    @Nullable
    public static BlockPos reefBelow(@NotNull World world, @NotNull BlockPos origin, int depth) {
        if (!world.isBlockLoaded(origin)) return null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(origin);
        for (int i = 0; i < depth && cursor.getY() > 0; i++) {
            cursor.move(EnumFacing.DOWN);
            IBlockState state = world.getBlockState(cursor);
            ResourceLocation id = state.getBlock().getRegistryName();
            if (id != null && id.getNamespace().equals("oe")) {
                String path = id.getPath();
                if (path.endsWith("_coral_block") || path.endsWith("_coral") || path.endsWith("_coral_fan")) {
                    return cursor.toImmutable();
                }
            }
            if (state.getMaterial() != Material.WATER) break;
        }
        return null;
    }

    @Nullable
    public static BlockPos reefTarget(@NotNull World world, @NotNull BlockPos surface, @NotNull Random random) {
        BlockPos coral = reefBelow(world, surface, REEF_DEPTH);
        if (coral == null || coral.getY() > surface.getY() - 5) return null;
        return coral.up(random.nextInt(2, 5));
    }
}
