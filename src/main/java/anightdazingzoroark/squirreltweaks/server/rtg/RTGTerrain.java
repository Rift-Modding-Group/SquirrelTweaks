package anightdazingzoroark.squirreltweaks.server.rtg;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureOceanMonumentPieces;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record RTGTerrain(int seaLevel, float depthBaseSize) {
    public static final float DEFAULT_BASE_SIZE = 8.5F;
    public static final int BLOCKS_PER_UNIT = 8;

    @NotNull
    public static RTGTerrain read(@NotNull String options) {
        if (options.isEmpty()) return new RTGTerrain(63, DEFAULT_BASE_SIZE);
        JsonObject json = JsonParser.parseString(options).getAsJsonObject();
        int seaLevel = json.has("seaLevel") ? json.get("seaLevel").getAsInt() : 63;
        float baseSize = DEFAULT_BASE_SIZE;
        if (json.has("baseSize")) baseSize = json.get("baseSize").getAsFloat();
        else if (json.has("extraUndergroundDepth")) {
            // Preserve the terrain height of worlds saved with the former block-count slider.
            baseSize += json.get("extraUndergroundDepth").getAsFloat() / BLOCKS_PER_UNIT;
        }
        return new RTGTerrain(seaLevel, baseSize);
    }

    public static float snapBaseSize(float value) {
        return (float) Math.round(value * BLOCKS_PER_UNIT) / BLOCKS_PER_UNIT;
    }

    public void writeTo(@NotNull JsonObject json) {
        json.addProperty("seaLevel", seaLevel);
        json.addProperty("baseSize", depthBaseSize);
        json.remove("extraUndergroundDepth");
    }

    public float @NotNull [] applyBaseSize(float @NotNull [] heights) {
        return shiftHeights(heights, 0);
    }

    public static int atSeaLevel(int originalY, int seaLevel) {
        return originalY + seaLevel - 63;
    }

    //block spawning in ocean biomes reee
    public static boolean hasDrySpawnArea(@NotNull World world, @NotNull BlockPos center) {
        int spread = Math.clamp(world.getGameRules().getInt("spawnRadius"), 0, 16);
        if (spread == 1) spread = 2;
        int high = spread / 2;
        int low = high - Math.max(1, spread) + 1;
        for (int x = low; x <= high; x++) {
            for (int z = low; z <= high; z++) {
                BlockPos feet = world.getTopSolidOrLiquidBlock(center.add(x, 0, z));
                if (feet.getY() < world.getSeaLevel() || world.getBlockState(feet).getMaterial().isLiquid()) return false;
            }
        }
        return true;
    }

    public static int decorationHeight(int limit, int seaLevel) {
        if (limit <= 1 || limit >= 255) return limit;
        return Math.clamp(atSeaLevel(limit, seaLevel), 1, 255);
    }

    public static int decorationFloor(int min, int adjustedMax, int seaLevel) {
        if (min > 1 || adjustedMax >= 255 || seaLevel <= 63) return min;
        return Math.min(atSeaLevel(min, seaLevel), adjustedMax - 1);
    }

    public float @NotNull [] surfaceHeights(float @NotNull [] heights) {
        return shiftHeights(heights, seaLevel - 63);
    }

    private float @NotNull [] shiftHeights(float @NotNull [] heights, int seaOffset) {
        int offset = Math.round((depthBaseSize - DEFAULT_BASE_SIZE) * BLOCKS_PER_UNIT) - seaOffset;
        if (offset == 0) return heights;
        float[] adjusted = heights.clone();
        for (int i = 0; i < adjusted.length; i++) adjusted[i] += offset;
        return adjusted;
    }

    public static boolean isRTGOverworld(@NotNull World world) {
        return world.provider.getDimension() == 0 && "RTG".equals(world.getWorldType().getName());
    }

    public static void positionMonument(
            @NotNull StructureOceanMonumentPieces.MonumentBuilding building,
            @Nullable StructureBoundingBox saved, int seaLevel
    ) {
        int bottom = saved == null ? Math.max(1, seaLevel - 24) : saved.minY;
        int shift = bottom - building.getBoundingBox().minY;
        if (shift == 0) return;
        building.offset(0, shift, 0);
        for (StructureOceanMonumentPieces.Piece room : building.childPieces) room.offset(0, shift, 0);
    }

    @NotNull
    public static BlockPos temperaturePosition(@NotNull World world, @NotNull BlockPos pos) {
        if (SquirrelTweaksConfig.modules.biomeTemperature) return pos;
        return pos.down(world.getSeaLevel() - 63);
    }
}
