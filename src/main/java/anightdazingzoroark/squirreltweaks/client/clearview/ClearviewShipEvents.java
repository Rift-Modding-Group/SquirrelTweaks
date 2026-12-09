package anightdazingzoroark.squirreltweaks.client.clearview;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import valkyrienwarfare.api.event.ShipBlockRenderEvent;

/**
 * Listens for Rifted Valkyrium ship block renders to track Clearview Glass
 * positions on physics ships and flag masks for refresh.
 */
@SideOnly(Side.CLIENT)
public class ClearviewShipEvents {
    @SubscribeEvent
    public void onShipBlockRender(@NotNull ShipBlockRenderEvent event) {
        if (!SquirrelTweaksConfig.modules.clearviewGlass || SquirrelTweaksBlocks.CLEARVIEW_GLASS == null) return;
        if (event.getLayer() != BlockRenderLayer.CUTOUT) return;
        if (event.getState().getBlock() != SquirrelTweaksBlocks.CLEARVIEW_GLASS) return;

        World world;
        if (event.getBlockAccess() instanceof World eventWorld) {
            world = eventWorld;
        }
        else {
            world = Minecraft.getMinecraft().world;
        }
        ClearviewPassState state = ClearviewPassState.get(world);
        if (state != null && state.trackedShipGlassPositions.add(event.getPos().toImmutable())) {
            state.shipGlassDirty = true;
        }
    }
}
