package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import net.minecraft.block.Block;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

public class SquirrelTweaksBlocks {
    private static final List<Block> BLOCKS = new ArrayList<>();

    public static Block FLUID_DRAIN;
    public static Block WOODEN_SEALED_BUTTON;
    public static Block STONE_SEALED_BUTTON;
    public static Block CUSHION_SEAT;
    public static Block ROPE_CONNECTOR;
    public static Block OPTICAL_SENSOR;
    public static Block HEADLIGHT;
    public static Block HEADLIGHT_LIGHT;
    public static Block CLEARVIEW_GLASS;

    public static void registerBlocks() {
        if (SquirrelTweaksConfig.modules.fluidDrain) {
            FLUID_DRAIN = registerBlock(new FluidDrainBlock(), "fluid_drain", true, true);
        }
        if (SquirrelTweaksConfig.modules.sealedButton) {
            if (SquirrelTweaksConfig.sealedButton.woodenSealedButton) {
                WOODEN_SEALED_BUTTON = registerBlock(new SealedButtonBlock(true), "wooden_sealed_button", true, true);
            }
            if (SquirrelTweaksConfig.sealedButton.stoneSealedButton) {
                STONE_SEALED_BUTTON = registerBlock(new SealedButtonBlock(false), "stone_sealed_button", true, true);
            }
        }
        if (SquirrelTweaksConfig.modules.cushionSeat) {
            CUSHION_SEAT = registerBlock(new CushionSeatBlock(), "cushion_seat", true, true);
        }
        if (SquirrelTweaksConfig.modules.ropes) {
            ROPE_CONNECTOR = registerBlock(new RopeConnectorBlock(), "rope_connector", true, true);
        }
        if (SquirrelTweaksConfig.modules.opticalSensor) {
            OPTICAL_SENSOR = registerBlock(new OpticalSensorBlock(), "optical_sensor", true, true);
        }
        if (SquirrelTweaksConfig.modules.headlight) {
            HEADLIGHT = registerBlock(new HeadlightBlock(), "headlight", true, true);
            HEADLIGHT_LIGHT = registerBlock(new HeadlightLightBlock(), "headlight_light", false, false);
        }
        if (SquirrelTweaksConfig.modules.clearviewGlass) {
            CLEARVIEW_GLASS = registerBlock(new ClearviewGlassBlock(), "clearview_glass", true, true);
        }
    }

    private static <T extends Block> T registerBlock(T block, String registryName, boolean hasItem, boolean canBeInCreative) {
        if (canBeInCreative) block.setCreativeTab(SquirrelTweaks.CREATIVE_TAB);
        block.setRegistryName(registryName);
        block.setTranslationKey(SquirrelTweaks.MODID + "." + registryName);
        BLOCKS.add(block);
        if (hasItem) SquirrelTweaksItems.registerBlockItem(block, registryName, canBeInCreative);
        return block;
    }

    @SubscribeEvent
    public void onBlockRegistry(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(BLOCKS.toArray(new Block[0]));
    }
}
