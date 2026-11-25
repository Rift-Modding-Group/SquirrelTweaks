package anightdazingzoroark.squirreltweaks;

import net.minecraftforge.common.config.Config;

@Config(modid = "@{MOD_ID}")
public class SquirrelTweaksConfig {
    @Config.Name("No Peaceful Mode")
    @Config.Comment({
        "Enables the No Peaceful Mode Module.",
        "This blocks all attempts to change the difficulty to peaceful.",
        "Requires a Minecraft restart."
    })
    @Config.RequiresMcRestart
    public static boolean noPeacefulMode = false;
}
