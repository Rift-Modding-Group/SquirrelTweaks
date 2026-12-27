package anightdazingzoroark.squirreltweaks;

import anightdazingzoroark.squirreltweaks.server.blocks.HeadlightBlock;
import net.minecraftforge.common.config.Config;

@Config(modid = SquirrelTweaks.MODID)
public class SquirrelTweaksConfig {
    @Config.Name("Modules")
    @Config.Comment("Enable or disable each different module here")
    public static final Modules modules = new Modules();

    @Config.Name("Spartan Weaponry Two Handed Exception Module")
    public static final SpartanTwoHandedException spartanTwoHandedException = new SpartanTwoHandedException();

    @Config.Name("Fluid Drain Module")
    public static final FluidDrain fluidDrain = new FluidDrain();

    @Config.Name("Sealed Button Module")
    public static final SealedButton sealedButton = new SealedButton();

    @Config.Name("Rope Module")
    public static Ropes ropes = new Ropes();

    @Config.Name("Optical Sensor Module")
    public static OpticalSensor opticalSensor = new OpticalSensor();

    @Config.Name("Headlight")
    public static Headlight headlight = new Headlight();

    @Config.Name("Clearview Glass")
    public static ClearviewGlass clearviewGlass = new ClearviewGlass();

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

        @Config.Name("Fluid Drain")
        @Config.Comment({
            "Enables the Fluid Drain Module.",
            "Adds a configurable Fluid Drain that drains fluids in front",
            "and toggleable with a redstone signal.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean fluidDrain = true;

        @Config.Name("Sealed Button")
        @Config.Comment({
            "Enables the Sealed Drain Module.",
            "Adds solid blocks that act like the vanilla buttons.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean sealedButton = true;

        @Config.Name("Cushion Seat")
        @Config.Comment({
            "Enables the Cushion Seat Module.",
            "Adds sittable cushion seats.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean cushionSeat = true;

        @Config.Name("Ropes")
        @Config.Comment({
            "Enables the Rope Module.",
            "Adds Ropes, which can be used to pull and drag Rifted Valkyrium Ships",
            "as well as attach them to Rope Connectors.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean ropes = true;

        @Config.Name("Optical Sensor")
        @Config.Comment({
            "Enables the Optical Sensor Module.",
            "Adds the Optical Sensor, a block that uses a laser to detect",
            "a solid block or entity, and emits a redstone signal when",
            "detecting either of them",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean opticalSensor = true;

        @Config.Name("Better BWM Elevators")
        @Config.Comment({
                "Enables the Better BWM Elevator Module.",
                "Changes Better With Mod's Pulleys so that they can create ships, and",
                "the elevators they create act like ships they can pull up and down",
                "Requires a Minecraft restart and the mods Better With Mods/Better With Everything",
                "and Rifted Valkyrium installed."
        })
        @Config.RequiresMcRestart
        public boolean betterBWMElevators = true;

        @Config.Name("Headlight")
        @Config.Comment({
                "Enables the Headlight Module.",
                "Adds the Headlight, a block that shines a beam of light at where it's pointed at.",
                "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean headlight = true;

        @Config.Name("Clearview Glass")
        @Config.Comment({
                "Enables the Clearview Glass Module.",
                "Adds Clearview Glass, a special variant of the glass block that",
                "allows seeing completely through liquids.",
                "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean clearviewGlass = true;

        @Config.Name("No Potion Effect Particles")
        @Config.Comment({
                "Enables the No Potion Effect Particles Module.",
                "Disables particles emitted by entities under the effects of potions."
        })
        @Config.RequiresMcRestart
        public boolean noPotionEffectParticles = true;

        @Config.Name("RTG Terrain")
        @Config.Comment({
                "Adds Sea Level and Depth Base Size sliders to RTG's Customize screen.",
                "Keep enabled for worlds created with a custom Depth Base Size to avoid seams in new chunks."
        })
        @Config.RequiresMcRestart
        public boolean rtgTerrain = false;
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

    public static class FluidDrain {
        @Config.Name("Drainable Fluid Whitelist")
        @Config.Comment({
            "A whitelist containing fluids that will be drained by a fluid drain.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public String[] drainableFluidWhitelist = {
            "water"
        };

        @Config.Name("Fluid Drain Behavior")
        @Config.Comment({
            "Set the behavior of Fluid Drains. Supported values:",
            "ALWAYS: drains continuously unless powered by redstone.",
            "ALWAYS_INVERTED: drains continuously while powered by redstone.",
            "NEED_SIGNAL: drains once for each redstone pulse.",
            "NEED_SIGNAL_RESET: drains once successfully, then requires a redstone pulse to reset; waits while powered.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public String drainBehavior = "ALWAYS";

        @Config.Name("Fluid Drain Range")
        @Config.Comment({
            "Set the range of the Fluid Drain. First param sets both horizontal dimensions,",
            "second is vertical. The volume extends forward from the block in front of the drain.",
            "Note that even horizontal values will be rounded up to the nearest odd value."
        })
        @Config.RequiresMcRestart
        public int[] drainRange = {5, 5};
    }

    public static class SealedButton {
        @Config.Name("Wooden Sealed Button")
        @Config.Comment({
            "Enables Wooden Sealed Buttons.",
            "Requires a Minecraft restart."
        })
        public boolean woodenSealedButton = true;

        @Config.Name("Stone Sealed Button")
        @Config.Comment({
            "Enables Stone Sealed Buttons.",
            "Requires a Minecraft restart."
        })
        public boolean stoneSealedButton = true;
    }

    public static class Ropes {
        @Config.Comment("Rope stiffness in newtons per block of stretch.")
        public double stiffness = 50000;

        @Config.Comment("Maximum pulling force in newtons when holding a rope by hand.")
        public double handForce = 5000000;

        @Config.Comment("Multiplier applied to the dynamic breaking stretch (handForce / stiffness) before a rope snaps.")
        public double pullBreakMultiplier = 0.1D;

        @Config.Name("Better With Mods Compat")
        @Config.Comment({
            "Allows for Better With Mod's hemp ropes to be usable.",
            "Requires a Minecraft restart and Better With Mods/Better With Everything installed."
        })
        @Config.RequiresMcRestart
        public boolean betterWithModsCompat = true;
    }

    public static class OpticalSensor {
        @Config.Name("Optical Sensor Single Pulse")
        @Config.Comment({
            "Makes the Optical Sensor send a temporary redstone pulse that expires after a while.",
            "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean singlePulse = false;

        @Config.Name("Optical Sensor Detection Range")
        @Config.Comment({
            "Set the minimum and maximum length in blocks of the detecting laser.",
            "First param sets the minimum length, second sets the maximum length.",
            "Requires a Minecraft restart."
        })
        @Config.RangeInt(min = 1)
        @Config.RequiresMcRestart
        public int[] detectionRange = {1, 6};
    }

    public static class Headlight {
        @Config.Name("Headlight Lighting Behavior")
        @Config.Comment({
                "Set the behavior of Headlights. Supported values:",
                "REDSTONE: needs redstone to activate.",
                "REDSTONE_INVERTED: always active unless given redstone.",
                "ALWAYS: always active.",
                "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public HeadlightBlock.LightingBehavior lightingBehavior = HeadlightBlock.LightingBehavior.REDSTONE;

        @Config.Name("Headlight Lighting Range")
        @Config.Comment({
                "How far the light created by the Headlight will reach.",
                "First param sets the minimum length, second sets the maximum length.",
                "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public int[] headlightRange = {4, 16};

        @Config.Name("Headlight Brightness")
        @Config.Comment({
                "Client-side brightness multiplier for headlight illumination, visible beams and lens glow.",
                "Requires a Minecraft restart."
        })
        @Config.RangeDouble(min = 1D)
        @Config.RequiresMcRestart
        public double headlightBrightness = 1D;

        @Config.Name("Headlight Ray Width")
        @Config.Comment({
                "The radius in blocks at the far end of the client-side light cone.",
                "Requires a Minecraft restart."
        })
        @Config.RangeInt(min = 1)
        @Config.RequiresMcRestart
        public int headlightRayWidth = 8;
    }

    public static class ClearviewGlass {
        @Config.Name("Clearview Glass Underwater Vision")
        @Config.Comment({
                "Allows Clearview Glass to act like Night Vision + Water Breathing when viewing into water.",
                "Requires a Minecraft restart."
        })
        @Config.RequiresMcRestart
        public boolean underwaterVision = false;
    }
}
