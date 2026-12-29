package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Vanilla particles and sounds only: no shaders, so no conflict with Oculus is expected. */
public final class VoidEffects {
    private static final ParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.55F, 0.1F, 0.95F), 0.8F);
    private static final ParticleOptions BLACK = new DustParticleOptions(new Vector3f(0F, 0F, 0F), 1.1F);
    private static final double RANGE_SQ = 48 * 48;
    private static final Map<UUID, Long> LAST_SOUND = new HashMap<>();

    public static void tick(UUID id, VoidTransition.Step step) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        Player player = level.getPlayerByUUID(id);
        // Never give away invisible or spectating players.
        if (player == null || player.isInvisible() || player.isSpectator()
                || player.distanceToSqr(mc.player) > RANGE_SQ) return;

        if (step.started()) playSound(level, player, step.target());

        float power = VoidTransition.ease(step.progress());
        if (power <= 0F) return;
        boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        double top = firstPerson ? 0.8 : player.getBbHeight(); // keep the view clear
        RandomSource random = level.random;
        float aura = VoidConfig.AURA.get().floatValue() * power;
        float particles = VoidConfig.PARTICLES.get().floatValue() * power;
        float energy = VoidConfig.ENERGY.get().floatValue() * power;

        for (int i = count(aura * 4F, random); i > 0; i--) {
            double angle = random.nextDouble() * Math.PI * 2;
            level.addParticle(random.nextBoolean() ? PURPLE : BLACK,
                    player.getX() + Math.cos(angle) * 0.55, player.getY() + random.nextDouble() * top,
                    player.getZ() + Math.sin(angle) * 0.55, 0, 0.02, 0);
        }
        for (int i = count(particles * 1.5F, random); i > 0; i--) {
            level.addParticle(random.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.REVERSE_PORTAL,
                    player.getX() + (random.nextDouble() - 0.5) * 1.6,
                    player.getY() + random.nextDouble() * top,
                    player.getZ() + (random.nextDouble() - 0.5) * 1.6, 0, 0.01, 0);
        }
        // Pulse: a ring that rises up the body once every 40 ticks.
        int phase = player.tickCount % 40;
        if (energy > 0F && phase < 10) {
            ring(level, player, PURPLE, Math.round(6 + 12 * energy), 0.65, top * phase / 10.0);
        }
        // Trail while moving.
        double dx = player.getX() - player.xOld, dz = player.getZ() - player.zOld;
        if (!firstPerson && dx * dx + dz * dz > 0.003) {
            for (int i = count(particles * 3F, random); i > 0; i--) {
                level.addParticle(random.nextInt(3) == 0 ? PURPLE : BLACK,
                        player.xOld - dx, player.getY() + 0.2 + random.nextDouble() * 1.2,
                        player.zOld - dz, 0, 0, 0);
            }
        }
        // Burst when the transformation finishes.
        if (step.completed() && energy > 0F) {
            int points = Math.round(12 + 24 * energy);
            ring(level, player, PURPLE, points, 1.0, 0.1);
            ring(level, player, BLACK, points, 1.3, firstPerson ? 0.2 : 1.0);
        }
    }

    private static int count(float amount, RandomSource random) {
        int whole = (int) amount;
        return random.nextFloat() < amount - whole ? whole + 1 : whole;
    }

    private static void ring(ClientLevel level, Player player, ParticleOptions type,
                             int points, double radius, double height) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            level.addParticle(type, player.getX() + Math.cos(angle) * radius, player.getY() + height,
                    player.getZ() + Math.sin(angle) * radius, 0, 0, 0);
        }
    }

    private static void playSound(ClientLevel level, Player player, boolean entering) {
        if (!VoidConfig.SOUND.get()) return;
        long now = level.getGameTime();
        Long last = LAST_SOUND.get(player.getUUID());
        if (last != null && now - last >= 0 && now - last < 20) return; // no spam
        LAST_SOUND.put(player.getUUID(), now);
        if (entering) {
            play(level, player, SoundEvents.BEACON_ACTIVATE, 0.6F);
            play(level, player, SoundEvents.WARDEN_SONIC_CHARGE, 0.7F);
        } else {
            play(level, player, SoundEvents.BEACON_DEACTIVATE, 0.7F);
        }
    }

    private static void play(ClientLevel level, Player player, SoundEvent sound, float pitch) {
        level.playLocalSound(player.getX(), player.getY(), player.getZ(), sound,
                SoundSource.PLAYERS, 0.8F, pitch, false);
    }

    public static void clear() {
        LAST_SOUND.clear();
    }

    private VoidEffects() {}
}
