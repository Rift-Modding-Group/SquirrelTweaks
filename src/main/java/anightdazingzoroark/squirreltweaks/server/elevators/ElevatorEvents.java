package anightdazingzoroark.squirreltweaks.server.elevators;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import betterwithmods.common.BWMBlocks;
import betterwithmods.common.blocks.mechanical.tile.TileEntityPulley;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import valkyrienwarfare.api.RiftedValkyriumAPI;
import valkyrienwarfare.api.event.ShipBlockRelocationEvent;

import java.util.HashMap;
import java.util.Map;

public class ElevatorEvents {
    public static final ResourceLocation PULLEY_ELEVATOR_CAPABILITY_KEY = new ResourceLocation(SquirrelTweaks.MODID, "pulley_elevator");

    @SubscribeEvent
    public void onAttachCapabilities(@NotNull AttachCapabilitiesEvent<TileEntity> event) {
        if (!(event.getObject() instanceof TileEntityPulley pulley)) return;
        PulleyElevatorController controller = new PulleyElevatorController(pulley);
        event.addCapability(PULLEY_ELEVATOR_CAPABILITY_KEY, new ICapabilitySerializable<NBTTagCompound>() {
            @Override
            public boolean hasCapability(@NotNull Capability<?> capability, @Nullable EnumFacing facing) {
                return capability == PulleyElevatorController.CAPABILITY;
            }

            @Override
            @Nullable
            public <T> T getCapability(@NotNull Capability<T> capability, @Nullable EnumFacing facing) {
                Capability<PulleyElevatorController> pulleyCapability = PulleyElevatorController.CAPABILITY;
                if (capability == pulleyCapability) {
                    return pulleyCapability.cast(controller);
                }
                return null;
            }

            @Override
            @NotNull
            public NBTTagCompound serializeNBT() {
                NBTTagCompound tag = new NBTTagCompound();
                controller.writeToNBT(tag);
                return tag;
            }

            @Override
            public void deserializeNBT(@NotNull NBTTagCompound nbt) {
                controller.readFromNBT(nbt);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockPlace(@NotNull BlockEvent.EntityPlaceEvent event) {
        World world = event.getWorld();
        if (world.isRemote || !(world instanceof WorldServer worldServer)) return;

        BlockPos anchorPos = event.getPos();
        if (!PulleyElevatorController.isUpwardRopeConnector(worldServer, anchorPos)) return;
        if (RiftedValkyriumAPI.isPosInShipyard(worldServer, anchorPos)) return;

        BlockPos cursor = anchorPos.up();
        while (cursor.getY() < worldServer.getHeight() && worldServer.getBlockState(cursor).getBlock() == BWMBlocks.ROPE) {
            cursor = cursor.up();
        }
        if (!(worldServer.getTileEntity(cursor) instanceof TileEntityPulley pulley)) return;

        PulleyElevatorController controller = PulleyElevatorController.get(pulley);
        if (controller == null || controller.shipUuid != null) return;
        controller.assembleFromWorldAnchor(worldServer, cursor, anchorPos, anchorPos.up());
    }

    @SubscribeEvent
    public void onChunkUnload(@NotNull ChunkEvent.Unload event) {
        for (TileEntity tile : event.getChunk().getTileEntityMap().values()) {
            PulleyElevatorController controller = PulleyElevatorController.get(tile);
            if (controller != null) {
                controller.stopForces();
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(@NotNull WorldEvent.Unload event) {
        for (TileEntity tile : event.getWorld().loadedTileEntityList) {
            PulleyElevatorController controller = PulleyElevatorController.get(tile);
            if (controller != null) {
                controller.stopForces();
            }
        }
    }

    @SubscribeEvent
    public void onRelocation(@NotNull ShipBlockRelocationEvent.PreCopied event) {
        World world = event.getWorld();
        Map<BlockPos, NBTTagCompound> pulleys = new HashMap<>();
        for (BlockPos source : event.getSourceBlocks()) {
            PulleyElevatorController controller = PulleyElevatorController.get(world.getTileEntity(source));
            if (controller == null || !controller.isAttached()) continue;
            controller.relocating = true;
            controller.stopForces();
            NBTTagCompound saved = new NBTTagCompound();
            controller.writeToNBT(saved);
            pulleys.put(source, saved);
        }
        if (pulleys.isEmpty()) return;

        event.afterRelocation(() -> {
            for (Map.Entry<BlockPos, NBTTagCompound> entry : pulleys.entrySet()) {
                BlockPos destination = entry.getKey().add(event.getOffset());
                PulleyElevatorController controller = PulleyElevatorController.get(world.getTileEntity(destination));
                if (controller != null) {
                    controller.relocating = false;
                    controller.readFromNBT(entry.getValue());
                    if (!world.isRemote && world.isBlockLoaded(destination)) {
                        IBlockState state = world.getBlockState(destination);
                        world.notifyBlockUpdate(destination, state, state, 3);
                    }
                }
            }
        });
    }
}
