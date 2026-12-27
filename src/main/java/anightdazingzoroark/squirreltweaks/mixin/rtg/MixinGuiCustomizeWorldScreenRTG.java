package anightdazingzoroark.squirreltweaks.mixin.rtg;

import anightdazingzoroark.squirreltweaks.server.rtg.RTGTerrain;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.GuiPageButtonList;
import net.minecraft.client.gui.GuiPageButtonList.GuiLabelEntry;
import net.minecraft.client.gui.GuiPageButtonList.GuiListEntry;
import net.minecraft.client.gui.GuiPageButtonList.GuiResponder;
import net.minecraft.client.gui.GuiPageButtonList.GuiSlideEntry;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlider;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "rtg.client.GuiCustomizeWorldScreenRTG", remap = false)
public class MixinGuiCustomizeWorldScreenRTG {
    @Unique private static final int SQUIRREL_TWEAKS_SEA_LEVEL = 2000;
    @Unique private static final int SQUIRREL_TWEAKS_DEPTH_BASE_SIZE = 2001;
    @Shadow private GuiPageButtonList list;
    @Unique private RTGTerrain squirrelTweaks$terrain;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void squirrelTweaks$readTerrain(@NotNull GuiScreen parent, @NotNull String options, @NotNull CallbackInfo ci) {
        this.squirrelTweaks$terrain = RTGTerrain.read(options);
    }

    @ModifyArg(method = "createPagedList", index = 7, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiPageButtonList;<init>(Lnet/minecraft/client/Minecraft;IIIIILnet/minecraft/client/gui/GuiPageButtonList$GuiResponder;[[Lnet/minecraft/client/gui/GuiPageButtonList$GuiListEntry;)V"))
    private GuiListEntry[][] squirrelTweaks$addTerrainSliders(GuiListEntry @NotNull [][] pages) {
        // RTG uses two entries per row, with a null right entry for full-width labels.
        GuiListEntry[] page = new GuiListEntry[pages[0].length + 4];
        System.arraycopy(pages[0], 0, page, 4, pages[0].length);
        page[0] = new GuiLabelEntry(2002, "squirreltweaks.rtg.terrain_hint", true);
        page[2] = new GuiSlideEntry(SQUIRREL_TWEAKS_SEA_LEVEL, "squirreltweaks.rtg.sea_level", true,
                (id, name, value) -> name + ": " + Math.round(value), 1, 255, this.squirrelTweaks$terrain.seaLevel());
        page[3] = new GuiSlideEntry(SQUIRREL_TWEAKS_DEPTH_BASE_SIZE, "squirreltweaks.rtg.depth_base_size", true,
                (id, name, value) -> name + ": " + RTGTerrain.snapBaseSize(value),
                1, 25, this.squirrelTweaks$terrain.depthBaseSize());
        pages[0] = page;
        return pages;
    }

    // The slider track is only 142 pixels wide, so dragging alone skips some integer values.
    @Inject(method = {"handleMouseInput", "func_146274_d"}, at = @At("HEAD"), cancellable = true)
    private void squirrelTweaks$fineTuneTerrain(@NotNull CallbackInfo ci) {
        int step = Integer.signum(Mouse.getEventDWheel());
        if (step == 0 || !GuiScreen.isShiftKeyDown() || this.list.getPage() != 0) return;
        for (int id = SQUIRREL_TWEAKS_SEA_LEVEL; id <= SQUIRREL_TWEAKS_DEPTH_BASE_SIZE; id++) {
            if (this.list.getComponent(id) instanceof GuiSlider slider && slider.enabled && slider.isMouseOver()) {
                if (id == SQUIRREL_TWEAKS_SEA_LEVEL) {
                    slider.setSliderValue(Math.clamp(this.squirrelTweaks$terrain.seaLevel() + step, 1, 255), true);
                } else {
                    float value = this.squirrelTweaks$terrain.depthBaseSize() + (float) step / RTGTerrain.BLOCKS_PER_UNIT;
                    slider.setSliderValue(Math.clamp(value, 1F, 25F), true);
                }
                ci.cancel();
                return;
            }
        }
    }

    @Inject(method = {"setEntryValue(IF)V", "func_175320_a(IF)V"}, at = @At("HEAD"))
    private void squirrelTweaks$changeTerrain(int id, float value, @NotNull CallbackInfo ci) {
        switch (id) {
            case SQUIRREL_TWEAKS_SEA_LEVEL -> this.squirrelTweaks$terrain = new RTGTerrain(
                    Math.round(value), this.squirrelTweaks$terrain.depthBaseSize());
            case SQUIRREL_TWEAKS_DEPTH_BASE_SIZE -> this.squirrelTweaks$terrain = new RTGTerrain(
                    this.squirrelTweaks$terrain.seaLevel(), RTGTerrain.snapBaseSize(value));
            default -> { return; }
        }
        // RTG's text responder refreshes the Defaults and Clipboard buttons without changing any settings.
        ((GuiResponder) (Object) this).setEntryValue(id, "");
    }

    @ModifyVariable(method = "setSettingsModified", at = @At("HEAD"), argsOnly = true)
    private boolean squirrelTweaks$includeTerrainChanges(boolean modified) {
        return modified || this.squirrelTweaks$terrain.seaLevel() != 63 || this.squirrelTweaks$terrain.depthBaseSize() != RTGTerrain.DEFAULT_BASE_SIZE;
    }

    @Inject(method = "exitConfirmation", at = @At(value = "INVOKE",
            target = "Lrtg/client/GuiCustomizeWorldScreenRTG$Setting;resetToDefaults()V"))
    private void squirrelTweaks$resetTerrain(@NotNull CallbackInfo ci) {
        this.squirrelTweaks$terrain = new RTGTerrain(63, RTGTerrain.DEFAULT_BASE_SIZE);
    }

    // The RTG factory discards unknown keys, so merge our values after it serializes the native settings.
    @ModifyExpressionValue(method = {"actionPerformed", "func_146284_a"}, at = @At(value = "INVOKE",
            target = "Lrtg/api/world/gen/RTGChunkGenSettings$Factory;toString()Ljava/lang/String;"))
    @NotNull
    private String squirrelTweaks$saveTerrain(@NotNull String options) {
        JsonObject json = JsonParser.parseString(options).getAsJsonObject();
        this.squirrelTweaks$terrain.writeTo(json);
        return json.toString();
    }

    @ModifyExpressionValue(method = "copyToClipboard", at = @At(value = "INVOKE",
            target = "Lrtg/client/GuiCustomizeWorldScreenRTG$Setting;buildJson()Lcom/google/gson/JsonObject;"))
    @NotNull
    private JsonObject squirrelTweaks$copyTerrain(@NotNull JsonObject json) {
        this.squirrelTweaks$terrain.writeTo(json);
        return json;
    }
}
