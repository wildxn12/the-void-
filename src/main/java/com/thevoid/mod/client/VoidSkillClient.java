package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.net.VoidNetwork;
import com.thevoid.mod.skill.VoidSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Targeting, preview and visuals. Never changes blocks. */
public final class VoidSkillClient {
    private static final ParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.55F, 0.1F, 0.95F), 2F);
    private static final ParticleOptions BLACK = new DustParticleOptions(new Vector3f(0F, 0F, 0F), 2F);

    private static final class Effect {
        VoidSkill skill;
        BlockPos center;
        int radius, age, length;
        int caster;
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static VoidSkill pending;
    private static BlockPos pendingCenter;
    private static int pendingTicks;
    public static boolean terrain, mobDamage;
    public static int maxRadius = 64, strength = 3;

    public static void rules(boolean terrainOn, boolean mobs, int radius, int power) {
        terrain = terrainOn;
        mobDamage = mobs;
        maxRadius = radius;
        strength = power;
    }

    /** First press shows the outline, second press within 5 s casts. */
    public static void press(VoidSkill skill) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener connection = mc.getConnection();
        if (mc.player == null || connection == null) return;
        if (!VoidNetwork.CHANNEL.isRemotePresent(connection.getConnection())) {
            mc.player.displayClientMessage(Component.literal("This server does not have The Void."), true);
            return;
        }
        if (pending == skill) {
            VoidNetwork.CHANNEL.sendToServer(new VoidNetwork.Cast(skill.ordinal(), pendingCenter));
            pending = null;
            return;
        }
        BlockPos center = mc.player.blockPosition();
        if (skill != VoidSkill.DOMAIN) {
            HitResult hit = mc.player.pick(32, 0F, false);
            if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
                center = block.getBlockPos();
            }
        }
        if (!VoidConfig.PREVIEW.get()) {
            VoidNetwork.CHANNEL.sendToServer(new VoidNetwork.Cast(skill.ordinal(), center));
            return;
        }
        pending = skill;
        pendingCenter = center;
        pendingTicks = 100;
        mc.player.displayClientMessage(Component.literal(
                skill.title + ": press the same key again to confirm"), true);
    }

    public static void start(int skill, BlockPos center, int radius, int casterId) {
        Effect effect = new Effect();
        effect.skill = VoidSkill.values()[skill];
        effect.center = center;
        effect.radius = radius;
        effect.caster = casterId;
        effect.length = effect.skill == VoidSkill.DOMAIN ? effect.skill.durationTicks : 40;
        EFFECTS.add(effect);
        boom(center, 0.6F);
    }

    public static void stop(int casterId) {
        EFFECTS.removeIf(e -> e.caster == casterId);
    }

    public static void clear() {
        EFFECTS.clear();
        pending = null;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        float amount = VoidConfig.PARTICLES.get().floatValue();
        if (pending != null) {
            if (--pendingTicks <= 0) pending = null;
            else if (pendingTicks % 5 == 0) outline(level, pending, pendingCenter,
                    Math.min(pending.radius, maxRadius));
        }
        EFFECTS.removeIf(effect -> {
            effect.age++;
            animate(level, effect, amount);
            if (effect.age < effect.length) return false;
            boom(effect.center, 0.8F);
            level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, effect.center.getX() + 0.5,
                    effect.center.getY() + 1, effect.center.getZ() + 0.5, 0, 0, 0);
            return true;
        });
    }

    private static void animate(ClientLevel level, Effect e, float amount) {
        RandomSource random = level.random;
        double cx = e.center.getX() + 0.5, cy = e.center.getY() + 0.5, cz = e.center.getZ() + 0.5;
        if (e.skill == VoidSkill.BURST) {
            if (e.age <= 20 && e.age % 2 == 0) {
                ring(level, cx, cy + 0.5, cz, e.radius * e.age / 20.0, Math.round(48 * amount), PURPLE);
            }
        } else if (e.skill == VoidSkill.COLLAPSE) {
            // Debris made of the real nearby blocks, thrown toward the center.
            for (int i = Math.round(30 * amount); i > 0; i--) {
                BlockPos pos = e.center.offset(random.nextInt(e.radius * 2 + 1) - e.radius,
                        random.nextInt(9) - 3, random.nextInt(e.radius * 2 + 1) - e.radius);
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty()) continue;
                double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), true, x, y, z,
                        (cx - x) * 0.3, (cy + 3 - y) * 0.3, (cz - z) * 0.3);
            }
            ring(level, cx, cy + 1, cz, e.radius * (1 - (e.age % 20) / 20.0), Math.round(32 * amount), BLACK);
        } else {
            int left = e.length - e.age;
            double shrink = left < 60 ? left / 60.0 : 1; // collapse during the last 3 s
            if (VoidConfig.DOMAIN_FX.get()) {
                for (int i = Math.round(140 * amount); i > 0; i--) {
                    double angle = random.nextDouble() * Math.PI * 2;
                    double up = random.nextDouble(); // uniform over a hemisphere
                    double flat = Math.sqrt(1 - up * up) * e.radius * shrink;
                    level.addParticle(random.nextInt(3) == 0 ? BLACK : PURPLE, true,
                            cx + Math.cos(angle) * flat, cy + up * e.radius * shrink,
                            cz + Math.sin(angle) * flat, 0, 0, 0);
                }
            }
            // Expanding voxel shockwave, repeating every 4 s.
            if (e.age % 2 == 0) {
                double wave = e.radius * ((e.age % 80) / 80.0) * shrink;
                ParticleOptions voxel = new BlockParticleOption(ParticleTypes.BLOCK,
                        Blocks.CRYING_OBSIDIAN.defaultBlockState());
                ring(level, cx, cy + 0.6, cz, wave, Math.round(64 * amount), voxel);
            }
            if (e.age % 40 == 0) boom(e.center, 0.5F);
        }
    }

    private static void ring(ClientLevel level, double x, double y, double z, double radius,
                             int points, ParticleOptions type) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            level.addParticle(type, true, Math.floor(x + Math.cos(angle) * radius) + 0.5, y,
                    Math.floor(z + Math.sin(angle) * radius) + 0.5, 0, 0, 0);
        }
    }

    /** Ground circle plus two arcs showing the height and depth of the area. */
    private static void outline(ClientLevel level, VoidSkill skill, BlockPos center, int r) {
        double cx = center.getX() + 0.5, cy = center.getY() + 1.1, cz = center.getZ() + 0.5;
        ring(level, cx, cy, cz, r, Math.min(160, r * 6), PURPLE);
        for (int i = 0; i <= 24; i++) {
            double a = Math.PI * i / 24 - Math.PI / 2;
            double flat = Math.sin(a) * r;
            double up = Math.cos(a) * skill.height(r), down = -Math.cos(a) * skill.depth(r);
            for (double y : new double[]{up, down}) {
                level.addParticle(PURPLE, true, cx + flat, cy + y, cz, 0, 0, 0);
                level.addParticle(PURPLE, true, cx, cy + y, cz + flat, 0, 0, 0);
            }
        }
    }

    private static void boom(BlockPos pos, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !VoidConfig.SOUND.get()) return;
        level.playLocalSound(pos.getX(), pos.getY(), pos.getZ(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 1F, pitch, false);
    }

    private VoidSkillClient() {}
}
