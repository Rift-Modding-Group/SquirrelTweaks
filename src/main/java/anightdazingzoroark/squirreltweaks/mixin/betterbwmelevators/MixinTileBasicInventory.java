package anightdazingzoroark.squirreltweaks.mixin.betterbwmelevators;

import anightdazingzoroark.squirreltweaks.server.elevators.PulleyElevatorController;
import betterwithmods.common.blocks.mechanical.tile.TileEntityPulley;
import betterwithmods.common.blocks.tile.TileBasicInventory;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileBasicInventory.class)
public class MixinTileBasicInventory {
    @Inject(method = "onBreak", at = @At("HEAD"), remap = false)
    private void squirrelTweaks$onPulleyBreak(@NotNull CallbackInfo ci) {
        if ((Object) this instanceof TileEntityPulley pulley) {
            PulleyElevatorController controller = PulleyElevatorController.get(pulley);
            if (controller != null) {
                controller.onPulleyBreak(pulley.getWorld(), pulley.getPos());
            }
        }
    }
}
