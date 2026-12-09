package anightdazingzoroark.squirreltweaks.server.blocks;

import net.minecraft.block.BlockGlass;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

public class ClearviewGlassBlock extends BlockGlass {
    public ClearviewGlassBlock() {
        super(Material.GLASS, false);
        this.setHardness(0.3F);
        this.setSoundType(SoundType.GLASS);
        this.setLightOpacity(0);
    }
}
