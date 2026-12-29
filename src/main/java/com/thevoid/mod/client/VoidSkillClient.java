package com.thevoid.mod.client;

import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.net.VoidNetwork;
import com.thevoid.mod.skill.VoidSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Targeting, effect timing, sounds and screen shake. Never changes blocks. */
public final class VoidSkillClient {
    static final class Target {
        int id;
        AABB box;
    }

    static final class Effect {
        VoidSkill skill;
        BlockPos center;
        Vec3 end;
        int radius, age, caster;
        long seed;
        List<Vec3> impacts = new ArrayList<>();
        List<Integer> impactTicks = new ArrayList<>();
        List<Target> targets = new ArrayList<>();
    }

    static final List<Effect> EFFECTS = new ArrayList<>();
    static VoidSkill pending;
    static BlockPos pendingCenter;
    private static int pendingTicks;
    public static boolean terrain, mobDamage;
    public static int maxRadius = 64, strength = 3;
    public static float flash, shake;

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
        if (!skill.selfCentered()) {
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
                skill.title + ": press its key again to confirm"), true);
    }

    public static void start(VoidNetwork.Effect msg) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || msg.skill() >= VoidSkill.values().length) return;
        Effect e = new Effect();
        e.skill = VoidSkill.values()[msg.skill()];
        e.center = msg.center();
        e.end = msg.end();
        e.radius = msg.radius();
        e.caster = msg.caster();
        e.seed = msg.seed();
        if (e.skill == VoidSkill.METEOR) {
            for (int[] hit : VoidSkill.impacts(e.seed, e.radius)) {
                int x = e.center.getX() + hit[0], z = e.center.getZ() + hit[1];
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                e.impacts.add(new Vec3(x + 0.5, y, z + 0.5));
                e.impactTicks.add(hit[2]);
            }
        }
        for (int id : msg.targets()) {
            Entity entity = level.getEntity(id);
            if (entity == null) continue;
            Target target = new Target();
            target.id = id;
            target.box = entity.getBoundingBox();
            e.targets.add(target);
        }
        EFFECTS.add(e);
        sound(Vec3.atCenterOf(e.center), e.skill.sound, 1F);
        impulse(Vec3.atCenterOf(e.center), e.skill == VoidSkill.DOMAIN ? 0.8F : 0.5F);
    }

    public static void stop(int casterId) {
        EFFECTS.removeIf(e -> e.caster == casterId);
    }

    public static void clear() {
        EFFECTS.clear();
        pending = null;
        flash = shake = 0;
    }

    /** True while Oblivion has dissolved most of this mob. */
    static boolean isDissolved(int entityId) {
        for (Effect e : EFFECTS) {
            for (Target t : e.targets) {
                if (t.id == entityId && (e.age > 22 || e.age > 10 && e.age % 4 < 2)) return true;
            }
        }
        return false;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        flash *= 0.82F;
        shake *= 0.88F;
        if (pending != null && --pendingTicks <= 0) pending = null;
        EFFECTS.removeIf(e -> {
            e.age++;
            Vec3 center = Vec3.atCenterOf(e.center);
            for (Target t : e.targets) {
                Entity entity = level.getEntity(t.id);
                if (entity != null) t.box = entity.getBoundingBox();
            }
            for (int i = 0; i < e.impacts.size(); i++) {
                if (e.impactTicks.get(i) != e.age) continue;
                Vec3 hit = e.impacts.get(i);
                sound(hit, "meteor", 0.8F + level.random.nextFloat() * 0.4F);
                impulse(hit, 0.45F);
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, hit.x, hit.y + 0.5, hit.z, 0, 0, 0);
                debris(level, BlockPos.containing(hit).below(), 24);
            }
            if (e.skill == VoidSkill.COLLAPSE && e.age < 90) debris(level, randomNear(level, e, e.center), 4);
            if (e.skill == VoidSkill.BURST && e.age < 16) debris(level, randomNear(level, e, e.center), 8);
            if (e.skill == VoidSkill.DOMAIN && e.age % 30 == 0) impulse(center, 0.25F);
            // The big finish: collapse of the black hole or the domain.
            int finale = e.skill == VoidSkill.COLLAPSE ? 90 : e.skill == VoidSkill.DOMAIN ? 570 : -1;
            if (e.age == finale) {
                sound(center, "collapse", 1F);
                impulse(center, 1F);
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, center.x, center.y + 4, center.z, 0, 0, 0);
            }
            return e.age >= e.skill.effectTicks;
        });
    }

    private static BlockPos randomNear(ClientLevel level, Effect e, BlockPos center) {
        RandomSource random = level.random;
        int x = center.getX() + random.nextInt(e.radius * 2 + 1) - e.radius;
        int z = center.getZ() + random.nextInt(e.radius * 2 + 1) - e.radius;
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
    }

    /** Vanilla block particles made from the real block at that spot. */
    private static void debris(ClientLevel level, BlockPos pos, int amount) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) return;
        RandomSource random = level.random;
        int count = Math.round(amount * VoidConfig.PARTICLES.get().floatValue());
        for (int i = 0; i < count; i++) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), true,
                    pos.getX() + random.nextDouble(), pos.getY() + 1.1, pos.getZ() + random.nextDouble(),
                    random.nextGaussian() * 0.3, 0.5 + random.nextDouble(), random.nextGaussian() * 0.3);
        }
    }

    /** Shake and flash, fading with distance. */
    private static void impulse(Vec3 at, float power) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float near = (float) Math.max(0, 1 - mc.player.position().distanceTo(at) / 96);
        shake = Math.min(1F, Math.max(shake, power * near));
        flash = Math.min(1F, Math.max(flash, (power - 0.4F) * near));
    }

    /** Custom sounds are played by name, so nothing has to be added to the game registry. */
    private static void sound(Vec3 at, String name, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !VoidConfig.SOUND.get()) return;
        SoundEvent event = SoundEvent.createVariableRangeEvent(new ResourceLocation(TheVoidMod.MOD_ID, name));
        level.playLocalSound(at.x, at.y, at.z, event, SoundSource.PLAYERS, 4F, pitch, false);
    }

    private VoidSkillClient() {}
}
