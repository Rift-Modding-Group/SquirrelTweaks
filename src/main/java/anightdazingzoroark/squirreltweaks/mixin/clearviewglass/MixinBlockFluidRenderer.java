package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewFluidFaceFilter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockFluidRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Applies ClearviewFluidFaceFilter during fluid rendering to split top faces
 * from side/bottom faces.
 */
@Mixin(BlockFluidRenderer.class)
public class MixinBlockFluidRenderer {
    @WrapOperation(
        method = "renderFluid",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/state/IBlockState;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z"
        )
    )
    private boolean squirrelTweaks$filterClearviewFluidFace(
        @NotNull IBlockState state,
        @NotNull IBlockAccess blockAccess,
        @NotNull BlockPos pos,
        @NotNull EnumFacing side,
        @NotNull Operation<Boolean> original
    ) {
        if (blockAccess instanceof ClearviewFluidFaceFilter filter) {
            if (filter.topOnly() != (side == EnumFacing.UP)) {
                return false;
            }
            return original.call(state, filter.delegate(), pos, side);
        }
        return original.call(state, blockAccess, pos, side);
    }
}
