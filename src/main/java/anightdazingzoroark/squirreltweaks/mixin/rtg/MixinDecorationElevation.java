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
        "rtg.api.world.deco.DecoBoulder",
        "rtg.api.world.deco.DecoCactus",
        "rtg.api.world.deco.DecoCobwebs",
        "rtg.api.world.deco.DecoCrop",
        "rtg.api.world.deco.DecoDeadBush",
        "rtg.api.world.deco.DecoDoubleGrass",
        "rtg.api.world.deco.DecoFallenTree",
        "rtg.api.world.deco.DecoFlowersRTG",
        "rtg.api.world.deco.DecoGrass",
        "rtg.api.world.deco.DecoJungleCacti",
        "rtg.api.world.deco.DecoLeafVines",
        "rtg.api.world.deco.DecoMushrooms",
        "rtg.api.world.deco.DecoPumpkin",
        "rtg.api.world.deco.DecoReed",
        "rtg.api.world.deco.DecoShrub",
        "rtg.api.world.deco.DecoSponge",
        "rtg.api.world.deco.DecoVariableFallenTree",
        "rtg.api.world.deco.DecoVines",
        "rtg.api.world.deco.DecoWorldGen"
}, remap = false)
public class MixinDecorationElevation {
    // RTG shares decorators between worlds. Adjust each read, including random placement bounds.
    // Both vine overloads read maxY. A bare method name selects only the first overload.
    @ModifyExpressionValue(method = "generate+", at = {
            @At(value = "FIELD", target = "minY:I"),
            @At(value = "FIELD", target = "maxY:I")
    })
    private int squirrelTweaks$decorationLimit(int limit, @Local(argsOnly = true) @NotNull RTGWorld world) {
        return RTGTerrain.decorationHeight(limit, world.world().getSeaLevel());
    }
}
