package anightdazingzoroark.squirreltweaks.mixin.oceans;

import anightdazingzoroark.squirreltweaks.server.oceans.OceanFishSpawns;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.passive.EntityAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public class MixinTropicalFishRenderDistance {
    @ModifyReturnValue(method = "isInRangeToRenderDist", at = @At("RETURN"))
    private boolean squirrelTweaks$showTrackedFish(boolean visible, double distanceSquared) {
        if (visible || distanceSquared >= 64 * 64) return visible;
        return (Object) this instanceof EntityAnimal fish && OceanFishSpawns.TROPICAL_FISH.equals(EntityList.getKey(fish));
    }
}
