package com.thevoid.mod;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Stored per world in serverconfig/thevoid-server.toml. */
public final class VoidServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue TERRAIN, MOB_DAMAGE;
    public static final ForgeConfigSpec.IntValue MAX_RADIUS, STRENGTH, PER_TICK;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PROTECTED, ALLOWED;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        TERRAIN = b.comment("Terrain destruction. The world owner must turn this on.").define("terrainDestruction", false);
        MOB_DAMAGE = b.define("mobDamage", false);
        MAX_RADIUS = b.defineInRange("maxRadius", 64, 1, 128);
        STRENGTH = b.comment("1 = soft blocks only, 5 = up to obsidian").defineInRange("strength", 3, 1, 5);
        PER_TICK = b.comment("Blocks removed per tick, shared by all skills").defineInRange("blocksPerTick", 300, 10, 2000);
        PROTECTED = b.defineList("protectedBlocks", List.of("minecraft:diamond_block", "minecraft:beacon"),
                o -> o instanceof String);
        ALLOWED = b.comment("Player UUIDs the owner has authorized").defineList("allowedPlayers", List.of(),
                o -> o instanceof String);
        SPEC = b.build();
    }

    private VoidServerConfig() {}
}
