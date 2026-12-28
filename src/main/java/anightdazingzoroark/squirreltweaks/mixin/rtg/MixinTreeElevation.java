package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import rtg.api.world.RTGWorld;

@Pseudo
@Mixin(targets = {
        "rtg.api.world.deco.DecoTree",
        "rtg.api.world.deco.DecoVariableTree",
        "rtg.api.world.deco.DecoVariableAcacia",
        "rtg.api.world.deco.DecoVariableMaterialTree",
        "rtg.api.world.deco.DecoVariableTaigaTree"
}, remap = false)
public class MixinTreeElevation {
    @ModifyExpressionValue(
            method = "generate",
            at = {
                    @At(value = "FIELD", target = "minY:I"),
                    @At(value = "FIELD", target = "maxY:I")
            },
            require = 2
    )
    private int squirrelTweaks$treeLimit(int limit, @Local(argsOnly = true) @NotNull RTGWorld world) {
        return RTGTerrain.atSeaLevel(limit, world.world().getSeaLevel());
    }
}
