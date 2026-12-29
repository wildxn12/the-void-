package com.thevoid.mod;

import net.minecraftforge.common.ForgeConfigSpec;

public final class VoidConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue COLOR_ON, VOID_ON, SHOW_HUD, SHOW_OTHERS, SHARE;
    public static final ForgeConfigSpec.IntValue RGB;
    public static final ForgeConfigSpec.DoubleValue INTENSITY, DARKNESS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        COLOR_ON = b.define("colorEnabled", false);
        RGB = b.defineInRange("color", 0x8B3DFF, 0, 0xFFFFFF);
        INTENSITY = b.defineInRange("colorIntensity", 0.6, 0.0, 1.0);
        VOID_ON = b.define("voidActive", false);
        DARKNESS = b.defineInRange("voidDarkness", 0.75, 0.0, 1.0);
        SHOW_HUD = b.define("showIndicator", true);
        SHOW_OTHERS = b.define("showOtherPlayersColors", true);
        SHARE = b.define("shareMyColors", true);
        SPEC = b.build();
    }

    private VoidConfig() {}
}
