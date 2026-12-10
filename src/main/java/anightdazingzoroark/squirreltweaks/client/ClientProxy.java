package anightdazingzoroark.squirreltweaks.client;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewClientEvents;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewShipEvents;
import anightdazingzoroark.squirreltweaks.client.elevators.ElevatorClientEvents;
import anightdazingzoroark.squirreltweaks.client.headlight.HeadlightClientEvents;
import anightdazingzoroark.squirreltweaks.client.headlight.HeadlightLighting;
import anightdazingzoroark.squirreltweaks.server.ServerProxy;
import anightdazingzoroark.squirreltweaks.server.capabilities.SquirrelTweaksCapabilities;
import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import anightdazingzoroark.squirreltweaks.server.tileentities.OpticalSensorTileEntity;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ClientProxy extends ServerProxy {
    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);

        //---capabilities---
        if (SquirrelTweaksConfig.modules.clearviewGlass) {
            SquirrelTweaksCapabilities.register(ClearviewPassState.class, ClearviewPassState::new, null, null);
        }

        //---registries---
        if (SquirrelTweaksConfig.modules.cushionSeat) {
            RenderingRegistry.registerEntityRenderingHandler(CushionSeatEntity.class, manager -> new Render<CushionSeatEntity>(manager) {
                @Override
                protected @Nullable ResourceLocation getEntityTexture(@NotNull CushionSeatEntity entity) {
                    return null;
                }
            });
        }
        if (SquirrelTweaksConfig.modules.opticalSensor) {
            ClientRegistry.bindTileEntitySpecialRenderer(OpticalSensorTileEntity.class, new OpticalSensorRenderer());
        }
        if (SquirrelTweaksUtils.isBetterBWMElevatorsEnabled()) {
            MinecraftForge.EVENT_BUS.register(new ElevatorClientEvents());
        }
        if (SquirrelTweaksConfig.modules.clearviewGlass) {
            MinecraftForge.EVENT_BUS.register(new ClearviewClientEvents());
            if (Loader.isModLoaded("valkyrienskies")) {
                MinecraftForge.EVENT_BUS.register(new ClearviewShipEvents());
            }
        }
        if (SquirrelTweaksConfig.modules.headlight) {
            SquirrelTweaksCapabilities.register(HeadlightLighting.class, HeadlightLighting::new, null, null);
            MinecraftForge.EVENT_BUS.register(new HeadlightClientEvents());
        }
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
    }
}
