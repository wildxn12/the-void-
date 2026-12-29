package com.thevoid.mod.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One number per player: 0 = normal skin, 1 = fully Void. It only ever moves toward
 * the current target, so pressing L mid-fade reverses smoothly from where it is.
 */
public final class VoidTransition {
    public record Step(float progress, boolean target, boolean started, boolean completed) {}

    private static final Map<UUID, Float> PROGRESS = new HashMap<>();
    private static final Map<UUID, Boolean> TARGET = new HashMap<>();

    public static Step advance(UUID id, boolean target, int seconds) {
        // A player seen for the first time starts at the target, without an animation.
        float before = PROGRESS.getOrDefault(id, target ? 1F : 0F);
        boolean started = TARGET.getOrDefault(id, target) != target;
        float step = 1F / (Math.max(1, seconds) * 20F);
        float after = target ? Math.min(1F, before + step) : Math.max(0F, before - step);
        // Avoid float leftovers such as 0.9999999 keeping the fade one tick open.
        if (after > 0.9999F) after = 1F;
        if (after < 0.0001F) after = 0F;
        PROGRESS.put(id, after);
        TARGET.put(id, target);
        return new Step(after, target, started, target && before < 1F && after == 1F);
    }

    public static float progress(UUID id) {
        return PROGRESS.getOrDefault(id, 0F);
    }

    /** Smoothstep easing. */
    public static float ease(float t) {
        return t * t * (3F - 2F * t);
    }

    public static void clear() {
        PROGRESS.clear();
        TARGET.clear();
    }

    private VoidTransition() {}
}
