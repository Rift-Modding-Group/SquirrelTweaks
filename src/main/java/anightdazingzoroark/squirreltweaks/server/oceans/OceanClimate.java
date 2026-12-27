package anightdazingzoroark.squirreltweaks.server.oceans;

import net.minecraft.world.gen.NoiseGeneratorSimplex;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

public class OceanClimate {
    private final NoiseGeneratorSimplex temperature;
    private final NoiseGeneratorSimplex variation;
    private final Palette shallow;
    private final Palette deep;

    public OceanClimate(long seed, @NotNull Palette shallow, @NotNull Palette deep) {
        Random random = new Random(seed ^ 0x6F6365616EL);
        this.temperature = new NoiseGeneratorSimplex(random);
        this.variation = new NoiseGeneratorSimplex(random);
        this.shallow = shallow;
        this.deep = deep;
    }

    public int @NotNull [] apply(int @NotNull [] ids, int x, int z, int width, int height, int scale) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int index = row * width + column;
                Palette palette;
                if (ids[index] == this.shallow.temperate()) palette = this.shallow;
                else if (ids[index] == this.deep.temperate()) palette = this.deep;
                else continue;

                int blockX = (x + column) * scale;
                int blockZ = (z + row) * scale;
                double climate = this.temperature.getValue(blockX / 640D + this.temperature.xo, blockZ / 640D + this.temperature.yo);
                double detail = this.variation.getValue(blockX / 128D + this.variation.xo, blockZ / 128D + this.variation.yo);
                double value = climate * 0.85 + detail * 0.15;
                if (value < -0.48) ids[index] = palette.frozen();
                else if (value < -0.18) ids[index] = palette.cold();
                else if (value < 0.18) ids[index] = palette.temperate();
                else if (value < 0.48) ids[index] = palette.lukewarm();
                else ids[index] = palette.warm();
            }
        }
        return ids;
    }

    public record Palette(int frozen, int cold, int temperate, int lukewarm, int warm) {}
}
