package anightdazingzoroark.squirreltweaks;

import net.minecraftforge.common.config.Config;

@Config(modid = "@{MOD_ID}")
public class SquirrelTweaksConfig {
    @Config.Name("Modules")
    public static final Modules modules = new Modules();

    @Config.Name("Spartan Weaponry Two Handed Exception Module")
    public static final SpartanTwoHandedException spartanTwoHandedException = new SpartanTwoHandedException();

    public static class Modules {
        @Config.Name("No Peaceful Mode")
        @Config.Comment({
            "Enables the No Peaceful Mode Module.",
            "This blocks all attempts to change the difficulty to peaceful.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean noPeacefulMode = false;

        @Config.Name("Spartan Weaponry Two Handed Exception")
        @Config.Comment({
            "Enables the Spartan Weaponry Two Handed Exception Module.",
            "This enables the configurable whitelist that allows items",
            "in the offhand to not trigger Spartan Weaponry's Two Handed debuff",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean spartanTwoHandedException = true;
    }

    public static class SpartanTwoHandedException {
        @Config.Name("Two Handed Exception Whitelist")
        @Config.Comment({
            "A whitelist containing items that will be exempt from the Two Handed debuff when in the offhand.",
            "Use modid:item for metadata 0, modid:item:metadata for a specific variant,",
            "or modid:item:-1 for any metadata.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public String[] whitelist = {
            "minecraft:torch",
            "thaumcraft:caster_basic"
        };
    }
}
