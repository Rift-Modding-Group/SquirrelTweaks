package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "rtg.api.world.gen.feature.tree.rtg.TreeRTGCeibaRosea", remap = false)
public class MixinCeibaRosea {
    @ModifyConstant(method = {"generate", "func_180709_b"}, constant = @Constant(intValue = 60))
    private int squirrelTweaks$minimumGround(int limit, @Local(argsOnly = true) @NotNull World world) {
        return RTGTerrain.atSeaLevel(limit, world.getSeaLevel());
    }
}
