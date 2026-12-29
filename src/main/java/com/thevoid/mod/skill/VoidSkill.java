package com.thevoid.mod.skill;

/** radius, depth below center, height above center (as fractions of radius where noted). */
public enum VoidSkill {
    BURST("Cosmic Burst", 12, 12, 0),
    COLLAPSE("Gravity Collapse", 18, 35, 0),
    DOMAIN("Cosmic Domain: Annihilation", 64, 180, 600);

    public final String title;
    public final int radius, cooldownSeconds, durationTicks;

    VoidSkill(String title, int radius, int cooldownSeconds, int durationTicks) {
        this.title = title;
        this.radius = radius;
        this.cooldownSeconds = cooldownSeconds;
        this.durationTicks = durationTicks;
    }

    public int depth(int r) {
        return this == BURST ? r : this == COLLAPSE ? r / 2 : Math.min(8, r);
    }

    public int height(int r) {
        return this == COLLAPSE ? r / 3 : r;
    }
}
