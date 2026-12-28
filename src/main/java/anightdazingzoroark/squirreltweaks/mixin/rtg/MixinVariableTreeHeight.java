package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import rtg.api.util.ChunkInfo;

@Pseudo
@Mixin(targets = {
        "rtg.api.world.deco.DecoVariableTree",
        "rtg.api.world.gen.feature.tree.rtg.TreeRTGResizable"
}, remap = false)
public class MixinVariableTreeHeight {
    @ModifyConstant(method = "doVariableGenerate", constant = @Constant(intValue = 70), require = 2)
    private int squirrelTweaks$treeHeightThreshold(int threshold, @Local(argsOnly = true) @NotNull ChunkInfo chunk) {
        return RTGTerrain.atSeaLevel(threshold, chunk.world().getSeaLevel());
    }
}
