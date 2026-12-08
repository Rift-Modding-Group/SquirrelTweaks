package anightdazingzoroark.squirreltweaks.mixin.betterbwmelevators;

import anightdazingzoroark.squirreltweaks.server.elevators.PulleyElevatorController;
import betterwithmods.common.blocks.mechanical.tile.TileEntityPulley;
import betterwithmods.common.entity.EntityExtendingRope;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TileEntityPulley.class)
public class MixinTileEntityPulley {
    @Shadow(remap = false)
    private EntityExtendingRope rope;

    @Shadow(remap = false)
    private boolean activeOperation() {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private boolean takeRope(boolean flag) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private boolean putRope(boolean flag) {
        throw new AssertionError();
    }

    @Inject(
        method = "tryNextOperation",
        at = @At(
            value = "FIELD",
            target = "Lbetterwithmods/common/blocks/mechanical/tile/TileEntityPulley;power:I",
            opcode = Opcodes.PUTFIELD,
            shift = At.Shift.AFTER,
            remap = false
        ),
        cancellable = true,
        remap = false
    )
    private void squirrelTweaks$tickElevator(@NotNull CallbackInfo ci) {
        TileEntityPulley pulley = (TileEntityPulley) (Object) this;
        if (pulley.isInvalid()) {
            ci.cancel();
            return;
        }
        PulleyElevatorController controller = PulleyElevatorController.get(pulley);
        if (controller != null && controller.tickPulley(
            pulley.getWorld(), pulley.getPos(),
            pulley.isRaising(), pulley.isLowering(), this.activeOperation(),
            this::takeRope, this::putRope
        )) {
            ci.cancel();
        }
    }

    @Inject(method = "onJobCompleted", at = @At("HEAD"), cancellable = true, remap = false)
    private void squirrelTweaks$attachBareRopeToShip(
        boolean up, int targetY, @NotNull EntityExtendingRope theRope,
        @NotNull CallbackInfoReturnable<Boolean> cir
    ) {
        TileEntityPulley pulley = (TileEntityPulley) (Object) this;
        PulleyElevatorController controller = PulleyElevatorController.get(pulley);
        if (controller != null && (controller.shipUuid != null
            || controller.handleBareRopeStep(pulley.getWorld(), pulley.getPos(), up, targetY, this::takeRope))
        ) {
            theRope.setDead();
            this.rope = null;
            cir.setReturnValue(false);
        }
    }
}
