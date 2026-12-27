package anightdazingzoroark.squirreltweaks.server.rtg;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.NotNull;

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
        // RTG supplies absolute block heights. Keep its relief and change only the vertical baseline.
        int offset = Math.round((depthBaseSize - DEFAULT_BASE_SIZE) * BLOCKS_PER_UNIT);
        if (offset == 0) return heights;
        float[] adjusted = heights.clone();
        for (int i = 0; i < adjusted.length; i++) adjusted[i] += offset;
        return adjusted;
    }
}
