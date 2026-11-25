package anightdazingzoroark.squirreltweaks.server;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import net.minecraft.world.EnumDifficulty;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class ServerEvents {
    //prevent people from removing this mod, setting peaceful mode, and adding back in
    @SubscribeEvent
    public void setDifficultyOnLoad(WorldEvent.Load event) {
        if (!SquirrelTweaksConfig.modules.noPeacefulMode) return;
        if (!event.getWorld().isRemote) {
            if (event.getWorld().getDifficulty() == EnumDifficulty.PEACEFUL) {
                event.getWorld().getWorldInfo().setDifficulty(EnumDifficulty.EASY);
            }
        }
    }
}
