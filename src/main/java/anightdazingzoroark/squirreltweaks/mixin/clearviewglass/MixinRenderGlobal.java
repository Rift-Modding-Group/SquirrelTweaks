package anightdazingzoroark.squirreltweaks.mixin.clearviewglass;

import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewGlassRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewRenderLayer;
import anightdazingzoroark.squirreltweaks.client.headlight.HeadlightLighting;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tracks ship-to-world layer transitions, includes diverted translucent liquids
 * in transparency sorting, and renders Clearview liquid layers.
 */
@Mixin(RenderGlobal.class)
public class MixinRenderGlobal {
    @Unique
    private int squirrelTweaks$liquidProgram = -1;
    @Unique
    private int squirrelTweaks$volumeTexture;
    @Unique
    private int squirrelTweaks$fluidTexture;

    @Inject(method = "notifyBlockUpdate", at = @At("HEAD"))
    private void squirrelTweaks$invalidateHullBlock(@NotNull World world, @NotNull BlockPos pos,
        @NotNull IBlockState oldState, @NotNull IBlockState newState, int flags, @NotNull CallbackInfo callback) {
        HeadlightLighting.invalidateHullShadows(world, pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
    }

    @Inject(method = "markBlockRangeForRenderUpdate", at = @At("HEAD"))
    private void squirrelTweaks$invalidateHullRange(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
        @NotNull CallbackInfo callback) {
        HeadlightLighting.invalidateHullShadows(Minecraft.getMinecraft().world, minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Inject(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At("HEAD")
    )
    private void squirrelTweaks$onWorldBlockLayerStart(
        @NotNull BlockRenderLayer blockLayerIn,
        double partialTicks,
        int pass,
        @NotNull Entity entityIn,
        @NotNull CallbackInfoReturnable<Integer> cir
    ) {
        this.squirrelTweaks$liquidProgram = -1;
        ClearviewPassState state = ClearviewPassState.get(entityIn.world);
        if (state == null) return;
        if (blockLayerIn == BlockRenderLayer.TRANSLUCENT) {
            state.inShipTranslucentPass = false;
        }
        else {
            state.inShipSolidPass = false;
        }
        if (state.inUnderwaterVisionPass
            || (blockLayerIn != BlockRenderLayer.CUTOUT && blockLayerIn != BlockRenderLayer.TRANSLUCENT)) return;
        this.squirrelTweaks$liquidProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        if (this.squirrelTweaks$liquidProgram == 0) return;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        this.squirrelTweaks$volumeTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE3);
        this.squirrelTweaks$fluidTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(activeTexture);
    }

    @WrapOperation(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/CompiledChunk;isLayerStarted(Lnet/minecraft/util/BlockRenderLayer;)Z"
        )
    )
    private boolean squirrelTweaks$includeTranslucentLiquidsInSort(
        @NotNull CompiledChunk compiledChunk,
        @NotNull BlockRenderLayer layer,
        @NotNull Operation<Boolean> original
    ) {
        if (original.call(compiledChunk, layer)) return true;
        if (layer != BlockRenderLayer.TRANSLUCENT) return false;
        ClearviewPassState state = ClearviewPassState.get(Minecraft.getMinecraft().world);
        if (state == null) return false;
        ClearviewPassState.CompiledChunkData data = state.getCompiledData(compiledChunk);
        return data != null && data.isLayerStarted(ClearviewRenderLayer.TRANSLUCENT_LIQUID);
    }

    @Inject(
        method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I",
        at = @At("RETURN")
    )
    private void squirrelTweaks$renderLiquidsInsideWorldBlockLayer(
        @NotNull BlockRenderLayer blockLayerIn,
        double partialTicks,
        int pass,
        @NotNull Entity entityIn,
        @NotNull CallbackInfoReturnable<Integer> cir
    ) {
        ClearviewPassState state = ClearviewPassState.get(entityIn.world);
        if (state == null || state.inUnderwaterVisionPass) return;
        if (this.squirrelTweaks$liquidProgram >= 0) {
            // Diverted liquids use the shader and auxiliary textures from the enclosing world pass.
            if (this.squirrelTweaks$liquidProgram != 0) {
                int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
                GL13.glActiveTexture(GL13.GL_TEXTURE2);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.squirrelTweaks$volumeTexture);
                GL13.glActiveTexture(GL13.GL_TEXTURE3);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.squirrelTweaks$fluidTexture);
                GL13.glActiveTexture(activeTexture);
            }
            GL20.glUseProgram(this.squirrelTweaks$liquidProgram);
            this.squirrelTweaks$liquidProgram = -1;
        }
        if (blockLayerIn == BlockRenderLayer.CUTOUT) {
            ClearviewGlassRenderer.renderOpaqueLiquids(entityIn, pass, (float) partialTicks, state);
        }
        else if (blockLayerIn == BlockRenderLayer.TRANSLUCENT) {
            ClearviewGlassRenderer.renderTranslucentLiquids(entityIn, (float) partialTicks, state);
        }
    }
}
