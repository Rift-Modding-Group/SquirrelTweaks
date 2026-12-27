package anightdazingzoroark.squirreltweaks.server.oceans;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeOcean;
import net.minecraft.world.gen.structure.StructureOceanMonument;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;

//le ocean biomes, cause yes
public class OceanBiomes {
    public static final Biome WARM = ocean("warm_ocean", "Warm Ocean", false, 1f, 0x43D5EE);
    public static final Biome LUKEWARM = ocean("lukewarm_ocean", "Lukewarm Ocean", false, 0.8f, 0x45ADF2);
    public static final Biome COLD = ocean("cold_ocean", "Cold Ocean", false, 0.25f, 0x3D57D6);
    public static final Biome DEEP_LUKEWARM = ocean("deep_lukewarm_ocean", "Deep Lukewarm Ocean", true, 0.8f, 0x45ADF2);
    public static final Biome DEEP_COLD = ocean("deep_cold_ocean", "Deep Cold Ocean", true, 0.25f, 0x3D57D6);
    public static final Biome DEEP_FROZEN = ocean("deep_frozen_ocean", "Deep Frozen Ocean", true, 0.5f, 0x3938C9);

    @NotNull
    private static Biome ocean(@NotNull String id, @NotNull String name, boolean deep, float temperature, int color) {
        Biome biome = new BiomeOcean(new Biome.BiomeProperties(name)
                .setBaseHeight(deep ? -1.8f : -1f).setHeightVariation(0.1f)
                .setTemperature(temperature).setRainfall(0.5f).setWaterColor(color));
        biome.setRegistryName(SquirrelTweaks.MODID, id);
        biome.topBlock = temperature >= 0.8f ? Blocks.SAND.getDefaultState() : Blocks.GRAVEL.getDefaultState();
        biome.fillerBlock = biome.topBlock;
        return biome;
    }

    public static void register() {
        StructureOceanMonument.WATER_BIOMES = new ArrayList<>(StructureOceanMonument.WATER_BIOMES);
        StructureOceanMonument.SPAWN_BIOMES = new ArrayList<>(StructureOceanMonument.SPAWN_BIOMES);
        for (Biome biome : new Biome[]{WARM, LUKEWARM, COLD, DEEP_LUKEWARM, DEEP_COLD, DEEP_FROZEN}) {
            ForgeRegistries.BIOMES.register(biome);
            BiomeDictionary.addTypes(biome, Type.OCEAN);
            BiomeManager.oceanBiomes.add(biome);
            StructureOceanMonument.WATER_BIOMES.add(biome);
            if (biome == DEEP_LUKEWARM || biome == DEEP_COLD || biome == DEEP_FROZEN) {
                StructureOceanMonument.SPAWN_BIOMES.add(biome);
            }
        }
        BiomeDictionary.addTypes(WARM, Type.HOT);
        BiomeDictionary.addTypes(COLD, Type.COLD);
        BiomeDictionary.addTypes(DEEP_COLD, Type.COLD);
        BiomeDictionary.addTypes(DEEP_FROZEN, Type.COLD, Type.SNOWY);
    }
}
