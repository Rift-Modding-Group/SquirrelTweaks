package anightdazingzoroark.squirreltweaks.server;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.riftlib.model.AnimatedGeoModel;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import anightdazingzoroark.squirreltweaks.server.capabilities.SquirrelTweaksCapabilities;
import anightdazingzoroark.squirreltweaks.server.elevators.ElevatorEvents;
import anightdazingzoroark.squirreltweaks.server.elevators.PulleyElevatorController;
import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import anightdazingzoroark.squirreltweaks.server.entities.SquirrelTweaksEntities;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import anightdazingzoroark.squirreltweaks.server.nopeacefulmode.NoPeacefulModeEvents;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanBiomes;
import anightdazingzoroark.squirreltweaks.server.oceans.OceanFishSpawns;
import anightdazingzoroark.squirreltweaks.server.tileentities.HeadlightTileEntity;
import anightdazingzoroark.squirreltweaks.server.tileentities.OpticalSensorTileEntity;
import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import anightdazingzoroark.squirreltweaks.server.ropes.RopeEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.jetbrains.annotations.NotNull;
import rtg.api.RTGAPI;
import rtg.world.biome.realistic.subaquatic.*;
import valkyrienwarfare.api.BlockMass;
import valkyrienwarfare.api.RiftedValkyriumAPI;

public class ServerProxy {
    public void preInit(FMLPreInitializationEvent event) {
        //---registries---
        SquirrelTweaksBlocks.registerBlocks();
        SquirrelTweaksItems.registerItems();
        SquirrelTweaksEntities.registerEntities();

        //---capabilities---
        if (SquirrelTweaksUtils.isBetterBWMElevatorsEnabled()) {
            SquirrelTweaksCapabilities.register(
                    PulleyElevatorController.class,
                    PulleyElevatorController::new,
                    PulleyElevatorController::writeToNBT,
                    PulleyElevatorController::readFromNBT
            );
        }

        //---events---
        MinecraftForge.EVENT_BUS.register(new SquirrelTweaksBlocks());
        MinecraftForge.EVENT_BUS.register(new SquirrelTweaksItems());
        if (SquirrelTweaksConfig.modules.noPeacefulMode) {
            MinecraftForge.EVENT_BUS.register(new NoPeacefulModeEvents());
        }

        //--compat---
        if (SquirrelTweaksConfig.modules.cushionSeat) {
            RiftedValkyriumAPI.setEntityAlignWithShip(CushionSeatEntity.class);
        }
        if (SquirrelTweaksConfig.modules.ropes) {
            GameRegistry.registerTileEntity(RopeConnectorTileEntity.class, new ResourceLocation(SquirrelTweaks.MODID, "rope_connector"));
            AnimatedGeoModel.registerServerModel(RopeConnectorTileEntity.class, () -> new AnimatedGeoModel<>() {
                @Override
                @NotNull
                public String getModId() {
                    return SquirrelTweaks.MODID;
                }

                @Override
                @NotNull
                public String getModelIdentifier(@NotNull RopeConnectorTileEntity connector) {
                    return "geometry.rope_connector";
                }

                @Override
                @NotNull
                public String getTextureLocation(@NotNull RopeConnectorTileEntity connector) {
                    return "blocks/rope_connector.png";
                }
            });
            MinecraftForge.EVENT_BUS.register(new RopeEvents());
            RiftedValkyriumAPI.setBlockMass(SquirrelTweaksBlocks.ROPE_CONNECTOR, BlockMass.NEGLIGIBLE);
        }
        if (SquirrelTweaksConfig.modules.opticalSensor) {
            GameRegistry.registerTileEntity(OpticalSensorTileEntity.class, new ResourceLocation(SquirrelTweaks.MODID, "optical_sensor"));
        }
        if (SquirrelTweaksConfig.modules.headlight) {
            GameRegistry.registerTileEntity(HeadlightTileEntity.class, new ResourceLocation(SquirrelTweaks.MODID, "headlight"));
            RiftedValkyriumAPI.setBlockMass(SquirrelTweaksBlocks.HEADLIGHT, BlockMass.LIGHT);
        }
        if (SquirrelTweaksConfig.modules.clearviewGlass) {
            RiftedValkyriumAPI.setBlockMass(SquirrelTweaksBlocks.CLEARVIEW_GLASS, BlockMass.LIGHT);
        }
        if (SquirrelTweaksUtils.isBetterBWMElevatorsEnabled()) {
            MinecraftForge.EVENT_BUS.register(new ElevatorEvents());
        }
        if (SquirrelTweaksConfig.modules.oceanBiomes && Loader.isModLoaded("oe")) OceanBiomes.register();
    }

    public void init(FMLInitializationEvent event) {
        //---compat---
        if (SquirrelTweaksConfig.modules.oceanBiomes && Loader.isModLoaded("oe") && Loader.isModLoaded("rtg")) {
            RTGAPI.addRTGBiomes(
                    new RealisticBiomeSubaquaticWarmOcean(OceanBiomes.WARM),
                    new RealisticBiomeSubaquaticLukewarmOcean(OceanBiomes.LUKEWARM),
                    new RealisticBiomeSubaquaticColdOcean(OceanBiomes.COLD),
                    new RealisticBiomeSubaquaticDeepLukewarmOcean(OceanBiomes.DEEP_LUKEWARM),
                    new RealisticBiomeSubaquaticDeepColdOcean(OceanBiomes.DEEP_COLD),
                    new RealisticBiomeSubaquaticDeepFrozenOcean(OceanBiomes.DEEP_FROZEN)
            );
        }
    }

    public void postInit(FMLPostInitializationEvent event) {
        if (SquirrelTweaksConfig.modules.oceanBiomes && SquirrelTweaksConfig.oceanFishSpawning.enabled && Loader.isModLoaded("oe")) {
            OceanFishSpawns.register();
        }
    }
}
