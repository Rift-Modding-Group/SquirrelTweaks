package anightdazingzoroark.squirreltweaks.client;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.squirreltweaks.client.elevators.ElevatorClientEvents;
import anightdazingzoroark.squirreltweaks.server.ServerProxy;
import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import anightdazingzoroark.squirreltweaks.server.tileentities.OpticalSensorTileEntity;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.util.ResourceLocation;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ClientProxy extends ServerProxy {
    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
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
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
    }
}
