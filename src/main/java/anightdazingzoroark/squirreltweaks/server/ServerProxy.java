package anightdazingzoroark.squirreltweaks.server;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import anightdazingzoroark.squirreltweaks.server.entities.SquirrelTweaksEntities;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import valkyrienwarfare.api.RiftedValkyriumAPI;

public class ServerProxy {
    public void preInit(FMLPreInitializationEvent event) {
        //---registries---
        SquirrelTweaksBlocks.registerBlocks();
        SquirrelTweaksEntities.registerEntities();

        //---events---
        MinecraftForge.EVENT_BUS.register(new SquirrelTweaksBlocks());
        MinecraftForge.EVENT_BUS.register(new SquirrelTweaksItems());
        MinecraftForge.EVENT_BUS.register(new ServerEvents());

        //--compat---
        if (SquirrelTweaksConfig.modules.cushionSeat) {
            RiftedValkyriumAPI.setEntityAlignWithShip(CushionSeatEntity.class);
        }
    }
}
