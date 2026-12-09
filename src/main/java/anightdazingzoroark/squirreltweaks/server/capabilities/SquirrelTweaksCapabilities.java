package anightdazingzoroark.squirreltweaks.server.capabilities;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import anightdazingzoroark.squirreltweaks.server.elevators.PulleyElevatorController;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.Callable;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class SquirrelTweaksCapabilities {
    public static <T> void register(
        @NotNull Class<T> type, @NotNull Callable<? extends T> factory,
        @Nullable BiConsumer<T, NBTTagCompound> writer, @Nullable BiConsumer<T, NBTTagCompound> reader
    ) {
        CapabilityManager.INSTANCE.register(
            type,
            new Capability.IStorage<>() {
                @Override
                @Nullable
                public NBTBase writeNBT(@NotNull Capability<T> capability, @NotNull T instance, @Nullable EnumFacing side) {
                    if (writer == null) return null;
                    NBTTagCompound tag = new NBTTagCompound();
                    writer.accept(instance, tag);
                    return tag;
                }

                @Override
                public void readNBT(@NotNull Capability<T> capability, @NotNull T instance, @Nullable EnumFacing side, @Nullable NBTBase nbt) {
                    if (reader != null && nbt instanceof NBTTagCompound tag) {
                        reader.accept(instance, tag);
                    }
                }
            },
            factory
        );
    }

    public static <T> void attach(
        @NotNull AttachCapabilitiesEvent<?> event, @NotNull ResourceLocation key,
        @NotNull Supplier<Capability<T>> capabilitySupplier, @NotNull T instance,
        @Nullable Consumer<NBTTagCompound> writer, @Nullable Consumer<NBTTagCompound> reader
    ) {
        if (writer != null && reader != null) {
            event.addCapability(key, new ICapabilitySerializable<NBTTagCompound>() {
                @Override
                public boolean hasCapability(@NotNull Capability<?> capability, @Nullable EnumFacing facing) {
                    return capability == capabilitySupplier.get();
                }

                @Override
                @Nullable
                public <U> U getCapability(@NotNull Capability<U> capability, @Nullable EnumFacing facing) {
                    Capability<T> target = capabilitySupplier.get();
                    if (capability == target) {
                        return target.cast(instance);
                    }
                    return null;
                }

                @Override
                @NotNull
                public NBTTagCompound serializeNBT() {
                    NBTTagCompound tag = new NBTTagCompound();
                    writer.accept(tag);
                    return tag;
                }

                @Override
                public void deserializeNBT(@NotNull NBTTagCompound nbt) {
                    reader.accept(nbt);
                }
            });
            return;
        }
        event.addCapability(key, new ICapabilityProvider() {
            @Override
            public boolean hasCapability(@NotNull Capability<?> capability, @Nullable EnumFacing facing) {
                return capability == capabilitySupplier.get();
            }

            @Override
            @Nullable
            public <U> U getCapability(@NotNull Capability<U> capability, @Nullable EnumFacing facing) {
                Capability<T> target = capabilitySupplier.get();
                if (capability == target) {
                    return target.cast(instance);
                }
                return null;
            }
        });
    }
}
