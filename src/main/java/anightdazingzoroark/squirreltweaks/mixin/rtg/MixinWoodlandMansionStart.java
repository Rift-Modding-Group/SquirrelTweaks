package anightdazingzoroark.squirreltweaks.mixin.rtg;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "rtg.world.gen.structure.WoodlandMansionRTG$Start", remap = false)
public class MixinWoodlandMansionStart {
    @ModifyExpressionValue(method = "create", at = @At(value = "CONSTANT", args = "intValue=63"))
    private int squirrelTweaks$minimumGroundHeight(int original, @Local(argsOnly = true) @NotNull World world) {
        return world.getSeaLevel();
    }
}
