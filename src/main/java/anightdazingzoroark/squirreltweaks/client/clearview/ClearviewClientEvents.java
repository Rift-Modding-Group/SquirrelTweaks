package anightdazingzoroark.squirreltweaks.client.clearview;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.server.capabilities.SquirrelTweaksCapabilities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;

/**
 * Handles client lifecycle events for Clearview Glass: attaching ClearviewPassState
 * to client worlds, enabling framebuffer stencil bits, and clearing state on unload.
 */
@SideOnly(Side.CLIENT)
public class ClearviewClientEvents {
    public static final ResourceLocation CLEARVIEW_PASS_STATE_CAPABILITY_KEY = new ResourceLocation(
        SquirrelTweaks.MODID,
        "clearview_pass_state"
    );

    @SubscribeEvent
    public void onAttachCapabilities(@NotNull AttachCapabilitiesEvent<World> event) {
        if (!event.getObject().isRemote) return;
        SquirrelTweaksCapabilities.attach(
            event,
            CLEARVIEW_PASS_STATE_CAPABILITY_KEY,
            () -> ClearviewPassState.CAPABILITY,
            new ClearviewPassState(),
            null,
            null
        );
    }

    @SubscribeEvent
    public void onRenderTick(@NotNull TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (OpenGlHelper.isFramebufferEnabled()) {
            Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();
            if (!framebuffer.isStencilEnabled()) {
                framebuffer.enableStencil();
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(@NotNull WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) return;
        ClearviewPassState state = ClearviewPassState.get(event.getWorld());
        if (state != null) {
            state.clearWorldState();
        }
    }
}
