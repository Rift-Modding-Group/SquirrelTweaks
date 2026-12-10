package anightdazingzoroark.squirreltweaks.mixin.headlight;

import anightdazingzoroark.squirreltweaks.client.headlight.HeadlightLighting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityRenderer.class, priority = 1500)
public class MixinEntityRenderer {
    @WrapOperation(method = "renderWorldPass", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/RenderGlobal;renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I"))
    private int squirrelTweaks$lightTerrain(@NotNull RenderGlobal renderer, @NotNull BlockRenderLayer layer,
                                           double partialTicks, int pass, @NotNull Entity camera,
                                           @NotNull Operation<Integer> original) {
        HeadlightLighting.begin((float) partialTicks);
        int rendered = original.call(renderer, layer, partialTicks, pass, camera);
        HeadlightLighting.end();
        return rendered;
    }

    @WrapOperation(method = "renderWorldPass", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/RenderGlobal;renderEntities(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;F)V"))
    private void squirrelTweaks$lightEntities(@NotNull RenderGlobal renderer, @NotNull Entity entity,
                                            @NotNull ICamera camera, float partialTicks,
                                            @NotNull Operation<Void> original) {
        HeadlightLighting.begin(partialTicks);
        original.call(renderer, entity, camera, partialTicks);
        HeadlightLighting.end();
    }
}
