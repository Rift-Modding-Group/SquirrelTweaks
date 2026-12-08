package anightdazingzoroark.squirreltweaks.server.ropes;

import anightdazingzoroark.squirreltweaks.server.tileentities.RopeConnectorTileEntity;
import net.minecraft.nbt.NBTTagCompound;
import org.jetbrains.annotations.Nullable;

public enum RopeType {
    DEFAULT,
    BWM_HEMP;

    @Nullable
    public static RopeType fromTileEntity(@Nullable Object tileEntity) {
        if (!(tileEntity instanceof RopeConnectorTileEntity connector)) return null;
        NBTTagCompound rope = connector.getRope();
        if (rope.isEmpty()) return null;
        byte ordinal = rope.getByte("Type");
        RopeType[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return DEFAULT;
        return values[ordinal];
    }
}
