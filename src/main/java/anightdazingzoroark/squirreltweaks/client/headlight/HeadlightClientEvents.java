package anightdazingzoroark.squirreltweaks.client.headlight;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.server.capabilities.SquirrelTweaksCapabilities;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;

@SideOnly(Side.CLIENT)
public class HeadlightClientEvents {
    private static final ResourceLocation KEY = new ResourceLocation(SquirrelTweaks.MODID, "headlight_lighting");

    @SubscribeEvent
    public void onAttachCapabilities(@NotNull AttachCapabilitiesEvent<World> event) {
        if (event.getObject().isRemote) {
            SquirrelTweaksCapabilities.attach(event, KEY, () -> HeadlightLighting.CAPABILITY,
                new HeadlightLighting(), null, null);
        }
    }

    @SubscribeEvent
    public void onRenderTick(@NotNull TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) HeadlightLighting.prepareFrame();
    }

    @SubscribeEvent
    public void onRenderWorldLast(@NotNull RenderWorldLastEvent event) {
        HeadlightLighting.renderVolume();
    }

    @SubscribeEvent
    public void onChunkChange(@NotNull ChunkEvent event) {
        HeadlightLighting.invalidateWorldShadows(event.getWorld());
    }

    @SubscribeEvent
    public void onWorldUnload(@NotNull WorldEvent.Unload event) {
        HeadlightLighting.unload(event.getWorld());
    }
}
