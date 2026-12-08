package anightdazingzoroark.squirreltweaks.client.elevators;

import anightdazingzoroark.riftlib.block.AnimatedBlockStateHolder;
import anightdazingzoroark.riftlib.model.AnimatedGeoModel;
import anightdazingzoroark.riftlib.renderers.geo.IGeoRenderer;
import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.client.ropes.RopeRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;

@SideOnly(Side.CLIENT)
public class PulleyElevatorRenderer implements IGeoRenderer<AnimatedBlockStateHolder> {
    private final AnimatedGeoModel<AnimatedBlockStateHolder> model = new AnimatedGeoModel<>() {
        @Override
        @NotNull
        public String getModId() {
            return SquirrelTweaks.MODID;
        }

        @Override
        @NotNull
        public String getModelIdentifier(@NotNull AnimatedBlockStateHolder holder) {
            return "geometry.bwm_rope";
        }

        @Override
        @NotNull
        public String getTextureLocation(@NotNull AnimatedBlockStateHolder holder) {
            return "blocks/rope.png";
        }
    };

    @Override
    @NotNull
    public AnimatedGeoModel<AnimatedBlockStateHolder> getGeoModelProvider() {
        return this.model;
    }

    @Override
    @NotNull
    public ResourceLocation getTextureLocation(@NotNull AnimatedBlockStateHolder holder) {
        return RopeRenderer.BWM_ROPE_TEXTURE;
    }
}
