package anightdazingzoroark.squirreltweaks.server.entities;

import anightdazingzoroark.squirreltweaks.SquirrelTweaks;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public class SquirrelTweaksEntities {
    public static void registerEntities() {
        if (SquirrelTweaksConfig.modules.cushionSeat) {
            ForgeRegistries.ENTITIES.register(EntityEntryBuilder.<CushionSeatEntity>create()
                .entity(CushionSeatEntity.class)
                .id(new ResourceLocation(SquirrelTweaks.MODID, "cushion_seat"), 0)
                .name("cushion_seat")
                .tracker(64, 20, false)
                .build()
            );
        }
    }
}
