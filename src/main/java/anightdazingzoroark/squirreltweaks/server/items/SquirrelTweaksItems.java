package anightdazingzoroark.squirreltweaks.server.items;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockColored;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemCloth;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SquirrelTweaksItems {
    public static final List<Item> ITEMS = new ArrayList<>();
    public static final Map<Block, ItemBlock> BLOCK_ITEMS = new HashMap<>();

    public static Item ROPE;

    public static ItemBlock getBlockItem(Block block) {
        return BLOCK_ITEMS.get(block);
    }

    public static void registerItems() {
        if (SquirrelTweaksConfig.modules.ropes) {
            ROPE = registerItem(new RopeItem(), "rope", true);
        }
    }

    public static <T extends Item> T registerItem(T item, String registryName, boolean canBeInCreative) {
        if (canBeInCreative) item.setCreativeTab(SquirrelTweaks.CREATIVE_TAB);
        if (item.getRegistryName() == null) item.setRegistryName(registryName);
        item.setTranslationKey(SquirrelTweaks.MODID + "." + registryName);
        ITEMS.add(item);
        return item;
    }

    public static void registerBlockItem(Block block, String registryName, boolean canBeInCreative) {
        ItemBlock blockItem = block instanceof BlockColored ? new ItemCloth(block) : new ItemBlock(block);
        registerItem(blockItem, registryName, canBeInCreative);
        BLOCK_ITEMS.put(block, blockItem);
    }

    @SubscribeEvent
    public void onItemRegistry(RegistryEvent.Register<Item> e) {
        IForgeRegistry<Item> reg = e.getRegistry();
        reg.registerAll(ITEMS.toArray(new Item[0]));
    }
}
