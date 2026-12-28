package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(World.class)
public class MixinWorldSnow {
    @ModifyArg(
            method = {"canSnowAtBody", "canBlockFreezeBody"}, remap = false, require = 2,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/Biome;getTemperature(Lnet/minecraft/util/math/BlockPos;)F", remap = true)
    )
    @NotNull
    private BlockPos squirrelTweaks$weatherTemperature(@NotNull BlockPos pos) {
        World world = (World) (Object) this;
        if (!RTGTerrain.isRTGOverworld(world)) return pos;
        return RTGTerrain.temperaturePosition(world, pos);
    }
}
