package anightdazingzoroark.squirreltweaks;

import anightdazingzoroark.riftlib.RiftLib;
import anightdazingzoroark.squirreltweaks.server.ServerProxy;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = SquirrelTweaks.MODID,
    name = SquirrelTweaks.MODNAME,
    version = SquirrelTweaks.MODVERSION,
    dependencies = "after:valkyrienskies@[2.3.0,);" + "after:riftlib@[2.4.0,);" + "after:betterwithmods;" + "before:oe"
)
public class SquirrelTweaks {
    public static final String MODID = "squirreltweaks";
    public static final String MODNAME = "SquirrelTweaks";
    public static final String MODVERSION = "1.0.0";
    public static final Logger LOGGER = LogManager.getLogger(MODNAME);
    public static final CreativeTabs CREATIVE_TAB = new CreativeTabs(MODID) {
        @Override
        public ItemStack createIcon() {
            return ItemStack.EMPTY;
        }
    };

    @SidedProxy(
        clientSide = "anightdazingzoroark.squirreltweaks.client.ClientProxy",
        serverSide = "anightdazingzoroark.squirreltweaks.server.ServerProxy",
        modId = MODID
    )
    public static ServerProxy PROXY;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        PROXY.preInit(event);
        LOGGER.info("Hello From {}!", MODNAME);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        RiftLib.initialize();
        PROXY.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        PROXY.postInit(event);
    }
}
