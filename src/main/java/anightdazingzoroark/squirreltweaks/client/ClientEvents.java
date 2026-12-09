package anightdazingzoroark.squirreltweaks.client;

import anightdazingzoroark.riftlib.core.manager.AnimationDataItemStack;
import anightdazingzoroark.riftlib.geo.GeoModel;
import anightdazingzoroark.riftlib.item.AnimatedItemStackHolder;
import anightdazingzoroark.riftlib.model.AnimatedGeoModel;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.riftlib.renderers.geo.GeoBlockRenderer;
import anightdazingzoroark.riftlib.renderers.geo.GeoItemRenderer;
import anightdazingzoroark.squirreltweaks.client.clearview.ClearviewPassState;
import anightdazingzoroark.squirreltweaks.client.ropes.RopeConnectorRenderer;
import anightdazingzoroark.squirreltweaks.server.blocks.FluidDrainBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.OpticalSensorBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SealedButtonBlock;
import anightdazingzoroark.squirreltweaks.server.blocks.SquirrelTweaksBlocks;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SideOnly(Side.CLIENT)
public class ClientEvents {
    public static final ResourceLocation CLEARVIEW_PASS_STATE_CAPABILITY_KEY = new ResourceLocation(
        SquirrelTweaks.MODID,
        "clearview_pass_state"
    );

    @SubscribeEvent
    public void onAttachWorldCapabilities(@NotNull AttachCapabilitiesEvent<World> event) {
        if (!SquirrelTweaksConfig.modules.clearviewGlass || !event.getObject().isRemote) return;
        ClearviewPassState state = new ClearviewPassState();
        event.addCapability(CLEARVIEW_PASS_STATE_CAPABILITY_KEY, new ICapabilityProvider() {
            @Override
            public boolean hasCapability(@NotNull Capability<?> capability, @Nullable EnumFacing facing) {
                return capability == ClearviewPassState.CAPABILITY;
            }

            @Override
            @Nullable
            public <T> T getCapability(@NotNull Capability<T> capability, @Nullable EnumFacing facing) {
                Capability<ClearviewPassState> clearviewCapability = ClearviewPassState.CAPABILITY;
                if (capability == clearviewCapability) {
                    return clearviewCapability.cast(state);
                }
                return null;
            }
        });
    }

    @SubscribeEvent
    public void onRenderTick(@NotNull TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !SquirrelTweaksConfig.modules.clearviewGlass) return;
        if (OpenGlHelper.isFramebufferEnabled()) {
            Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();
            if (!framebuffer.isStencilEnabled()) {
                framebuffer.enableStencil();
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(@NotNull WorldEvent.Unload event) {
        if (!event.getWorld().isRemote || !SquirrelTweaksConfig.modules.clearviewGlass) return;
        ClearviewPassState state = ClearviewPassState.get(event.getWorld());
        if (state != null) {
            state.clearWorldState();
        }
    }

    @SubscribeEvent
    public void onDrawForeground(@NotNull GuiContainerEvent.DrawForeground event) {
        if (!(event.getGuiContainer() instanceof GuiContainerCreative gui)) return;

        for (CreativeTabs tab : CreativeTabs.CREATIVE_TAB_ARRAY) {
            if (tab != SquirrelTweaks.CREATIVE_TAB || tab.getTabPage() != GuiContainerCreative.tabPage) continue;

            int column = tab.getColumn();
            int x;
            if (tab.isAlignedRight()) {
                x = gui.getXSize() - 28 * (6 - column) + 6;
            }
            else {
                x = column * 29 + 6;
            }
            int y = tab.isOnTopRow() ? -19 : gui.getYSize() + 3;

            GlStateManager.disableLighting();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.enableBlend();
            Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(SquirrelTweaks.MODID, "textures/gui/creative_tab.png"));
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, 16, 16, 16, 16);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
        }
    }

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
                            SquirrelTweaks.MODID + ":" + model,
                            "facing=" + state.getValue(FluidDrainBlock.FACING).getName()
                        )
                    );
                }
                return models;
            });
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.FLUID_DRAIN),
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":fluid_drain", "inventory")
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
                                SquirrelTweaks.MODID + ":wooden_sealed_button",
                                "powered=" + state.getValue(SealedButtonBlock.PRESSED).toString()
                            )
                        );
                    }
                    return models;
                });
                ModelLoader.setCustomModelResourceLocation(
                    SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.WOODEN_SEALED_BUTTON),
                    0, new ModelResourceLocation(SquirrelTweaks.MODID + ":wooden_sealed_button", "inventory")
                );
            }
            if (SquirrelTweaksConfig.sealedButton.stoneSealedButton) {
                ModelLoader.setCustomStateMapper(SquirrelTweaksBlocks.STONE_SEALED_BUTTON, block -> {
                    Map<IBlockState, ModelResourceLocation> models = new HashMap<>();
                    for (IBlockState state : block.getBlockState().getValidStates()) {
                        models.put(
                            state,
                            new ModelResourceLocation(
                                SquirrelTweaks.MODID + ":stone_sealed_button",
                                "powered=" + state.getValue(SealedButtonBlock.PRESSED).toString()
                            )
                        );
                    }
                    return models;
                });
                ModelLoader.setCustomModelResourceLocation(
                    SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.STONE_SEALED_BUTTON),
                    0, new ModelResourceLocation(SquirrelTweaks.MODID + ":stone_sealed_button", "inventory")
                );
            }
        }

        if (SquirrelTweaksConfig.modules.cushionSeat) {
            for (EnumDyeColor color : EnumDyeColor.values()) {
                ModelLoader.setCustomModelResourceLocation(
                    SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.CUSHION_SEAT), color.getMetadata(),
                    new ModelResourceLocation(SquirrelTweaks.MODID + ":cushion_seat", "color=" + color.getName())
                );
            }
        }

        if (SquirrelTweaksConfig.modules.ropes) {
            GeoBlockRenderer.registerBlockRenderer(SquirrelTweaksBlocks.ROPE_CONNECTOR, new RopeConnectorRenderer());
            SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.ROPE_CONNECTOR).setTileEntityItemStackRenderer(
                new GeoItemRenderer<>(
                    new AnimatedGeoModel<AnimatedItemStackHolder>() {
                        @Override
                        public @NotNull String getModId() {
                            return SquirrelTweaks.MODID;
                        }

                        @Override
                        @NotNull
                        public String getModelIdentifier(@NotNull AnimatedItemStackHolder holder) {
                            return "geometry.rope_connector";
                        }

                        @Override
                        @NotNull
                        public String getTextureLocation(@NotNull AnimatedItemStackHolder holder) {
                            return "blocks/rope_connector.png";
                        }
                    },
                    stack -> new AnimatedItemStackHolder(stack) {
                        @Override
                        public void initializeAnimationData(@NotNull AnimationDataItemStack animationData) {}
                    }
                ) {
                    @Override
                    public void render(
                        @NotNull GeoModel model, @NotNull AnimatedItemStackHolder holder, float partialTicks,
                        float red, float green, float blue, float alpha
                    ) {
                        model.getAllBones().get("knot").setHidden(true);
                        super.render(model, holder, partialTicks, red, green, blue, alpha);
                    }
                }
            );
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.ROPE_CONNECTOR),
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":rope_connector", "inventory")
            );
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.ROPE,
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":rope", "inventory")
            );
        }

        if (SquirrelTweaksConfig.modules.opticalSensor) {
            ModelLoader.setCustomStateMapper(
                SquirrelTweaksBlocks.OPTICAL_SENSOR,
                new StateMap.Builder().ignore(OpticalSensorBlock.POWERED).build()
            );
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.OPTICAL_SENSOR),
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":optical_sensor", "inventory")
            );
        }

        if (SquirrelTweaksConfig.modules.headlight) {
            ModelLoader.setCustomStateMapper(SquirrelTweaksBlocks.HEADLIGHT_LIGHT, block -> Collections.emptyMap());
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.HEADLIGHT),
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":headlight", "inventory")
            );
        }

        if (SquirrelTweaksConfig.modules.clearviewGlass) {
            ModelLoader.setCustomModelResourceLocation(
                SquirrelTweaksItems.getBlockItem(SquirrelTweaksBlocks.CLEARVIEW_GLASS),
                0, new ModelResourceLocation(SquirrelTweaks.MODID + ":clearview_glass", "inventory")
            );
        }
    }
}
