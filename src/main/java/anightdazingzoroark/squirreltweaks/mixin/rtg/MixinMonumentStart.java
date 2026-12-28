package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureOceanMonument;
import net.minecraft.world.gen.structure.StructureOceanMonumentPieces.MonumentBuilding;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureOceanMonument.StartMonument.class)
public class MixinMonumentStart {
    @ModifyExpressionValue(
            method = "create",
            at = @At(value = "NEW", target = "net/minecraft/world/gen/structure/StructureOceanMonumentPieces$MonumentBuilding", remap = false)
    )
    @NotNull
    private MonumentBuilding squirrelTweaks$placeMonument(@NotNull MonumentBuilding building, @Local(argsOnly = true) @NotNull World world) {
        if (RTGTerrain.isRTGOverworld(world)) {
            StructureOceanMonument.StartMonument start = (StructureOceanMonument.StartMonument) (Object) this;
            RTGTerrain.positionMonument(building, start.getBoundingBox(), world.getSeaLevel());
        }
        return building;
    }
}
