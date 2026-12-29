package com.thevoid.mod;

import net.minecraftforge.common.ForgeConfigSpec;

public final class VoidConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue COLOR_ON, VOID_ON, SHOW_HUD, SHOW_OTHERS, SHARE,
            SOUND, SCREEN_FX,
            PREVIEW, DOMAIN_FX;
    public static final ForgeConfigSpec.IntValue RGB, DURATION;
    public static final ForgeConfigSpec.DoubleValue INTENSITY, AURA, PARTICLES, ENERGY;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        COLOR_ON = b.define("colorEnabled", false);
        RGB = b.defineInRange("color", 0x8B3DFF, 0, 0xFFFFFF);
        INTENSITY = b.defineInRange("colorIntensity", 0.6, 0.0, 1.0);
        VOID_ON = b.define("voidActive", false);
        DURATION = b.defineInRange("transformSeconds", 3, 1, 10);
        AURA = b.defineInRange("auraIntensity", 0.6, 0.0, 1.0);
        PARTICLES = b.defineInRange("particleIntensity", 0.5, 0.0, 1.0);
        ENERGY = b.defineInRange("energyIntensity", 0.6, 0.0, 1.0);
        SOUND = b.define("transformSound", true);
        SCREEN_FX = b.define("screenEffects", true);
        SHOW_HUD = b.define("showIndicator", true);
        SHOW_OTHERS = b.define("showOtherPlayersColors", true);
        SHARE = b.define("shareMyColors", true);
        PREVIEW = b.define("destructionPreview", true);
        DOMAIN_FX = b.define("domainVisuals", true);
        SPEC = b.build();
    }

    private VoidConfig() {}
}
