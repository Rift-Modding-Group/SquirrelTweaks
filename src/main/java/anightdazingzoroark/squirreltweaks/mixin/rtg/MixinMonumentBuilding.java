package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureOceanMonumentPieces.MonumentBuilding;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(MonumentBuilding.class)
public class MixinMonumentBuilding {
    @ModifyConstant(method = "addComponentParts", constant = @Constant(intValue = 64))
    private int squirrelTweaks$clearToWaterline(int height, @Local(argsOnly = true) @NotNull World world) {
        if (!RTGTerrain.isRTGOverworld(world)) return height;
        return Math.min(255, world.getSeaLevel() + 1);
    }
}
