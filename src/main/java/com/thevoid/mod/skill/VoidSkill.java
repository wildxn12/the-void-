package com.thevoid.mod.skill;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public enum VoidSkill {
    BURST("Cosmic Burst", 12, 12, 1, 50, "burst"),
    COLLAPSE("Black Hole", 18, 35, 80, 110, "blackhole"),
    DOMAIN("Cosmic Domain: Annihilation", 64, 180, 600, 600, "domain"),
    METEOR("Void Meteor Rain", 16, 25, 100, 120, "burst"),
    BEAM("Annihilation Ray", 48, 15, 10, 40, "beam"),
    OBLIVION("Oblivion", 16, 45, 40, 60, "oblivion");

    public final String title, sound;
    public final int radius, cooldownSeconds, serverTicks, effectTicks;

    VoidSkill(String title, int radius, int cooldownSeconds, int serverTicks, int effectTicks, String sound) {
        this.title = title;
        this.radius = radius;
        this.cooldownSeconds = cooldownSeconds;
        this.serverTicks = serverTicks;
        this.effectTicks = effectTicks;
        this.sound = sound;
    }

    /** Skills cast around the caster instead of at the crosshair. */
    public boolean selfCentered() {
        return this == DOMAIN || this == BEAM || this == OBLIVION;
    }

    /** {dx, dz, impactTick} for each meteor. Server and client use the same seed. */
    public static List<int[]> impacts(long seed, int radius) {
        Random random = new Random(seed);
        List<int[]> list = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            list.add(new int[]{(int) Math.round(Math.cos(angle) * distance),
                    (int) Math.round(Math.sin(angle) * distance), 24 + i * 6});
        }
        return list;
    }
}
