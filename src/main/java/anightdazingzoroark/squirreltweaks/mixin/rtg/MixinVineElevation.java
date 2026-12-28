package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import rtg.api.world.RTGWorld;

@Pseudo
@Mixin(targets = {"rtg.api.world.deco.DecoVines", "rtg.api.world.deco.DecoLeafVines"}, remap = false)
public class MixinVineElevation {
    // Only the ChunkPos overload searches for leaves starting at Y=65.
    @ModifyConstant(
            method = "generate(Lrtg/api/world/biome/IRealisticBiome;Lrtg/api/world/RTGWorld;Ljava/util/Random;"
                    + "Lnet/minecraft/util/math/ChunkPos;FZLrtg/api/util/ChunkInfo;)V",
            constant = @Constant(intValue = 65)
    )
    private int squirrelTweaks$vineSearchStart(int height, @Local(argsOnly = true) @NotNull RTGWorld world) {
        return RTGTerrain.decorationHeight(height, world.world().getSeaLevel());
    }

    @ModifyConstant(method = "findVinePlacement", constant = @Constant(intValue = 200))
    private int squirrelTweaks$vineSearchEnd(int height, @Local(argsOnly = true) @NotNull World world) {
        return RTGTerrain.decorationHeight(height, world.getSeaLevel());
    }
}
