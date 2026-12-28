package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import rtg.api.world.gen.feature.tree.rtg.TreeRTG;
import rtg.api.world.gen.feature.tree.rtg.TreeRTGCeibaPentandra;
import rtg.api.world.gen.feature.tree.rtg.TreeRTGCeibaRosea;

@Pseudo
@Mixin(targets = "rtg.api.world.gen.feature.tree.rtg.TreeRTG", remap = false)
public class MixinTreeRTG {
    @ModifyConstant(method = "dropToGround", constant = @Constant(intValue = 50))
    private int squirrelTweaks$rootSearchFloor(int limit, @Local(argsOnly = true) @NotNull World world) {
        return Math.max(0, RTGTerrain.atSeaLevel(limit, world.getSeaLevel()));
    }

    @ModifyArg(
            method = "setTreeSize",
            at = @At(value = "INVOKE", target = "Lrtg/api/world/gen/feature/tree/rtg/TreeRTG;setCrownSize(I)Lrtg/api/world/gen/feature/tree/rtg/TreeRTG;")
    )
    private int squirrelTweaks$keepMangroveCrownAboveRoots(int crown) {
        TreeRTG tree = (TreeRTG) (Object) this;
        if (tree instanceof TreeRTGCeibaPentandra || tree instanceof TreeRTGCeibaRosea) {
            return Math.max(crown, tree.getTrunkSize() + 1);
        }
        return crown;
    }
}
