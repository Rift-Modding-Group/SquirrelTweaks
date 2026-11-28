/*
 * Copyright (c) 2026 CleanroomMC contributors
 * SPDX-License-Identifier: MIT
 */

/*
 * Copyright (c) 2026 CleanroomMC contributors
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package anightdazingzoroark.squirreltweaks;

import anightdazingzoroark.squirreltweaks.server.ServerProxy;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = "@{MOD_ID}", name = "@{MOD_NAME}", version = "@{MOD_VERSION}",
    dependencies = "after:valkyrienskies@[2.3.0,);"+"after:riftlib@[2.4.0,)"+"after:betterwithmods"
)
public class SquirrelTweaks {
    public static final Logger LOGGER = LogManager.getLogger("@{MOD_NAME}");
    public static final CreativeTabs CREATIVE_TAB = new CreativeTabs("@{MOD_ID}") {
        @Override
        public ItemStack createIcon() {
            return ItemStack.EMPTY;
        }
    };

    @SidedProxy(
        clientSide = "anightdazingzoroark.squirreltweaks.client.ClientProxy",
        serverSide = "anightdazingzoroark.squirreltweaks.server.ServerProxy",
        modId = "@{MOD_ID}"
    )
    public static ServerProxy PROXY;

    /**
     * <a href="https://cleanroommc.com/wiki/forge-mod-development/event#overview">
     *     Take a look at how many FMLStateEvents you can listen to via the @Mod.EventHandler annotation here
     * </a>
     */
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        PROXY.preInit(event);
        LOGGER.info("Hello From {}!", "@{MOD_NAME}");
    }
}
