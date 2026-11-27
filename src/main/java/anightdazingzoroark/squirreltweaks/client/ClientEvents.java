package anightdazingzoroark.squirreltweaks.client;

import java.util.HashMap;
import java.util.Map;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.server.blocks.FluidDrainBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SealedButtonBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;

@SideOnly(Side.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public void onModelRegistry(@NotNull ModelRegistryEvent event) {
        if (SquirrelTweaksConfig.modules.fluidDrain) {
            ModelLoader.setCustomStateMapper(SquirrelTweaksBlocks.FLUID_DRAIN, block -> {
                Map<IBlockState, ModelResourceLocation> models = new HashMap<>();
                for (IBlockState state : block.getBlockState().getValidStates()) {
                    String model = state.getValue(FluidDrainBlock.POWERED) ? "fluid_drain_on" : "fluid_drain_off";
                    models.put(
                        state,
                        new ModelResourceLocation(
                            "@{MOD_ID}:" + model,
                            "facing=" + state.getValue(FluidDrainBlock.FACING).getName()
                        )
                    );
                }
                return models;
            });
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.FLUID_DRAIN),
                0, new ModelResourceLocation("squirreltweaks:fluid_drain", "inventory")
            );
        }

        if (SquirrelTweaksConfig.modules.sealedButton) {
            if (SquirrelTweaksConfig.sealedButton.woodenSealedButton) {
                ModelLoader.setCustomStateMapper(SquirrelTweaksBlocks.WOODEN_SEALED_BUTTON, block -> {
                    Map<IBlockState, ModelResourceLocation> models = new HashMap<>();
                    for (IBlockState state : block.getBlockState().getValidStates()) {
                        models.put(
                            state,
                            new ModelResourceLocation(
                                "@{MOD_ID}:wooden_sealed_button",
                                "powered=" + state.getValue(SealedButtonBlock.PRESSED).toString()
                            )
                        );
                    }
                    return models;
                });
                ModelLoader.setCustomModelResourceLocation(
                    SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.WOODEN_SEALED_BUTTON),
                    0, new ModelResourceLocation("squirreltweaks:wooden_sealed_button", "inventory")
                );
            }
            if (SquirrelTweaksConfig.sealedButton.stoneSealedButton) {
                ModelLoader.setCustomStateMapper(SquirrelTweaksBlocks.STONE_SEALED_BUTTON, block -> {
                    Map<IBlockState, ModelResourceLocation> models = new HashMap<>();
                    for (IBlockState state : block.getBlockState().getValidStates()) {
                        models.put(
                            state,
                            new ModelResourceLocation(
                                "@{MOD_ID}:stone_sealed_button",
                                "powered=" + state.getValue(SealedButtonBlock.PRESSED).toString()
                            )
                        );
                    }
                    return models;
                });
                ModelLoader.setCustomModelResourceLocation(
                    SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.STONE_SEALED_BUTTON),
                    0, new ModelResourceLocation("squirreltweaks:stone_sealed_button", "inventory")
                );
            }
        }
    }
}
