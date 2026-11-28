package anightdazingzoroark.squirreltweaks.server.items;

import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class RopeItem extends Item {
    @Override
    @NotNull
    public EnumActionResult onItemUse(
        @NotNull EntityPlayer player, @NotNull World world, @NotNull BlockPos pos,
        @NotNull EnumHand hand, @NotNull EnumFacing facing, float hitX, float hitY, float hitZ
    ) {
        if (world.getTileEntity(pos) instanceof RopeConnectorTileEntity connector) {
            return connector.interact(player, hand) ? EnumActionResult.SUCCESS : EnumActionResult.FAIL;
        }
        return EnumActionResult.PASS;
    }

    @Override
    @NotNull
    public ActionResult<ItemStack> onItemRightClick(@NotNull World world, @NotNull EntityPlayer player, @NotNull EnumHand hand) {
        if (player.isSneaking()) {
            if (!world.isRemote) {
                RopeConnectorTileEntity connector = RopeConnectorTileEntity.getHeldConnector(player);
                if (connector != null) connector.disconnect(true);
                player.getEntityData().removeTag(RopeConnectorTileEntity.HELD_ROPE);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
        }
        return new ActionResult<>(EnumActionResult.PASS, player.getHeldItem(hand));
    }
}
