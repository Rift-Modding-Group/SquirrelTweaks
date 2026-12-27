package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanFishSpawns;
import anightdazingzoroark.squirreltweaks.server.oceans.TropicalFishReefWander;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.EntityCreature;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.sirsquidly.oe.entity.EntityTropicalFish", remap = false)
public class MixinTropicalFish {
    // Try reef navigation before ordinary wandering, below OE's player avoidance priority.
    @Inject(method = {"initEntityAI", "func_184651_r"}, at = @At("HEAD"))
    private void squirrelTweaks$swimToReefs(@NotNull CallbackInfo ci) {
        EntityCreature fish = (EntityCreature) (Object) this;
        fish.tasks.addTask(2, new TropicalFishReefWander(fish));
    }

    @ModifyExpressionValue(
            method = {"getCanSpawnHere", "func_70601_bi"},
            at = @At(value = "INVOKE", target = "Lcom/sirsquidly/oe/entity/EntityTropicalFish;checkHeight(ILnet/minecraft/world/World;)Z")
    )
    private boolean squirrelTweaks$allowReefDepth(boolean allowed) {
        if (allowed) return true;
        EntityCreature fish = (EntityCreature) (Object) this;
        BlockPos pos = fish.getPosition();
        return pos.getY() < fish.world.getSeaLevel() && fish.world.getBiome(pos) == OceanBiomes.WARM
                && OceanFishSpawns.reefBelow(fish.world, pos, 4) != null;
    }
}
