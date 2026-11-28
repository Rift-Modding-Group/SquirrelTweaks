package anightdazingzoroark.squirreltweaks.server.ropes;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.squirreltweaks.server.items.SquirrelTweaksItems;
import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.jetbrains.annotations.NotNull;
import valkyrienwarfare.api.event.ShipBlockRelocationEvent;

import java.util.HashMap;
import java.util.Map;

public class RopeEvents {
    @SubscribeEvent
    public void onPlayerTick(@NotNull TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (player.world.isRemote || event.phase != TickEvent.Phase.END || !player.getEntityData().hasKey(RopeConnectorTileEntity.HELD_ROPE)) {
            return;
        }

        NBTTagCompound held = player.getEntityData().getCompoundTag(RopeConnectorTileEntity.HELD_ROPE);
        if (held.getInteger("Dimension") != player.dimension
            || (player.world.isBlockLoaded(BlockPos.fromLong(held.getLong("Pos")))
                && RopeConnectorTileEntity.getHeldConnector(player) == null)
        ) {
            player.getEntityData().removeTag(RopeConnectorTileEntity.HELD_ROPE);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(@NotNull PlayerInteractEvent.RightClickBlock event) {
        if (SquirrelTweaksUtils.isCompatibleRope(event.getItemStack())
            && event.getWorld().getTileEntity(event.getPos()) instanceof RopeConnectorTileEntity connector
            && connector.interact(event.getEntityPlayer(), event.getHand())
        ) {
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRelocation(@NotNull ShipBlockRelocationEvent.PreCopied event) {
        World world = event.getWorld();
        Map<BlockPos, NBTTagCompound> ropes = new HashMap<>();
        for (BlockPos source : event.getSourceBlocks()) {
            if (!(world.getTileEntity(source) instanceof RopeConnectorTileEntity connector)) continue;
            connector.relocating = true;
            connector.stopForces();
            NBTTagCompound rope = connector.getRope().copy();
            if (rope.hasKey("Target")) {
                BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
                if (event.getSourceBlocks().contains(target)) rope.setLong("Target", target.add(event.getOffset()).toLong());
            }
            ropes.put(source, rope);
        }
        if (ropes.isEmpty()) return;

        event.afterRelocation(() -> {
            for (Map.Entry<BlockPos, NBTTagCompound> entry : ropes.entrySet()) {
                BlockPos source = entry.getKey();
                BlockPos destination = source.add(event.getOffset());
                NBTTagCompound rope = entry.getValue();
                if (world.getTileEntity(destination) instanceof RopeConnectorTileEntity connector) {
                    connector.relocating = false;
                    connector.setRope(rope);
                }
                if (rope.hasKey("Target")) {
                    BlockPos target = BlockPos.fromLong(rope.getLong("Target"));
                    if (world.getTileEntity(target) instanceof RopeConnectorTileEntity other
                        && other.getRope().hasKey("Target") && other.getRope().getLong("Target") == source.toLong()
                        && other.getRope().getUniqueId("Link").equals(rope.getUniqueId("Link"))
                    ) {
                        NBTTagCompound updated = other.getRope().copy();
                        updated.setLong("Target", destination.toLong());
                        other.stopForces();
                        other.setRope(updated);
                    }
                }
                if (rope.hasUniqueId("Holder")) {
                    EntityPlayer holder = world.getPlayerEntityByUUID(rope.getUniqueId("Holder"));
                    if (holder != null) {
                        NBTTagCompound selection = holder.getEntityData().getCompoundTag(RopeConnectorTileEntity.HELD_ROPE);
                        if (selection.getInteger("Dimension") == holder.dimension && selection.getLong("Pos") == source.toLong()) {
                            selection.setLong("Pos", destination.toLong());
                        }
                    }
                }
            }
        });
    }
}
