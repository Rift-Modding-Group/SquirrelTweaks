package anightdazingzoroark.squirreltweaks;

import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import betterwithmods.common.BWMBlocks;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.jetbrains.annotations.NotNull;

public class SquirrelTweaksUtils {
    /**
     * the good ol reliable
     * */
    public static boolean itemStackMatchesString(@NotNull ItemStack itemStack, @NotNull String string) {
        ResourceLocation itemResource = Item.REGISTRY.getNameForObject(itemStack.getItem());
        if (itemResource == null) return false;

        ImmutablePair<String, Integer> stackNameAndMeta = getRegistryNameAndMeta(string);
        String testedStackName = itemResource.toString();

        //if metadata is negative, presume wildcard
        if (stackNameAndMeta.getRight() < 0) return testedStackName.equals(stackNameAndMeta.getLeft());
        else return testedStackName.equals(stackNameAndMeta.getLeft()) && itemStack.getMetadata() == stackNameAndMeta.getRight();
    }

    @NotNull
    private static ImmutablePair<String, Integer> getRegistryNameAndMeta(@NotNull String string) {
        int firstColonIndex = string.indexOf(":");
        int secondColonIndex = string.indexOf(":", firstColonIndex + 1);

        //no metadata, presume default of 0
        if (secondColonIndex < 0) return new ImmutablePair<>(string, 0);

        String itemId = string.substring(0, secondColonIndex);
        int metadata = Integer.parseInt(string.substring(secondColonIndex + 1));

        return new ImmutablePair<>(itemId, metadata);
    }

    public static boolean isCompatibleRope(@NotNull ItemStack stack) {
        if (!SquirrelTweaksConfig.modules.ropes || stack.isEmpty()) return false;
        if (isBWMHempRope(stack)) return true;
        return stack.getItem() == SquirrelTweaksItems.ROPE;
    }

    public static boolean isBWMHempRope(@NotNull ItemStack stack) {
        return SquirrelTweaksConfig.modules.ropes
            && SquirrelTweaksConfig.ropes.betterWithModsCompat
            && Loader.isModLoaded("betterwithmods")
            && !stack.isEmpty()
            && Block.getBlockFromItem(stack.getItem()) == BWMBlocks.ROPE;
    }

    public static boolean isBetterBWMElevatorsEnabled() {
        return SquirrelTweaksConfig.modules.betterBWMElevators
            && Loader.isModLoaded("betterwithmods")
            && Loader.isModLoaded("valkyrienskies");
    }
}
