package com.thevoid.mod.skill;

import com.thevoid.mod.VoidServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

import java.util.*;

/** Server side only. Removes blocks in small batches and re-checks permission for each one. */
public final class VoidDestruction {
    private static final int LOOKS_PER_CHANGE = 10;
    private static final int MAX_LOOKS = 12000;
    private static final float[] HARDNESS = {0.6F, 2F, 5F, 10F, 50F};
    private static final Set<Block> NEVER = Set.of(Blocks.BEDROCK, Blocks.BARRIER, Blocks.COMMAND_BLOCK,
            Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK, Blocks.STRUCTURE_BLOCK,
            Blocks.STRUCTURE_VOID, Blocks.JIGSAW, Blocks.END_PORTAL, Blocks.END_PORTAL_FRAME,
            Blocks.END_GATEWAY, Blocks.NETHER_PORTAL, Blocks.LIGHT, Blocks.REINFORCED_DEEPSLATE,
            Blocks.MOVING_PISTON);

    private record Area(BlockPos center, int radius, int depth, int height, int startAge) {}

    private static final class Job {
        UUID owner;
        ResourceKey<Level> dimension;
        BlockPos center;
        Vec3 from, to;
        VoidSkill skill;
        int radius, age;
        boolean terrain, damage;
        final Deque<Area> areas = new ArrayDeque<>();
        List<Area> impacts = new ArrayList<>();
        List<UUID> targets = new ArrayList<>();
        AreaCursor cursor;
    }

    private static final Map<UUID, Job> JOBS = new LinkedHashMap<>();

    public static boolean isBusy(UUID owner) {
        return JOBS.containsKey(owner);
    }

    /** Returns the entity ids Oblivion will erase, for the client effect. */
    public static int[] start(ServerPlayer player, VoidSkill skill, BlockPos center, Vec3 end, int radius,
                              long seed, boolean terrain, boolean damage) {
        Job job = new Job();
        ServerLevel level = player.serverLevel();
        job.owner = player.getUUID();
        job.dimension = level.dimension();
        job.center = center.immutable();
        job.from = player.getEyePosition();
        job.to = end;
        job.skill = skill;
        job.radius = radius;
        job.terrain = terrain;
        job.damage = damage;
        int[] ids = new int[0];
        switch (skill) {
            case BURST, DOMAIN -> job.areas.add(new Area(job.center, radius,
                    skill == VoidSkill.BURST ? radius : Math.min(8, radius), radius, 0));
            case COLLAPSE -> job.areas.add(new Area(job.center, radius, radius / 2, radius / 3, 40));
            case METEOR -> {
                for (int[] hit : VoidSkill.impacts(seed, radius)) {
                    int x = job.center.getX() + hit[0], z = job.center.getZ() + hit[1];
                    int y = level.hasChunkAt(new BlockPos(x, job.center.getY(), z))
                            ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1 : job.center.getY();
                    Area area = new Area(new BlockPos(x, y, z), 3, 3, 3, hit[2]);
                    job.areas.add(area);
                    job.impacts.add(area);
                }
            }
            case BEAM -> {
                Vec3 step = end.subtract(job.from).normalize();
                double length = job.from.distanceTo(end);
                for (int d = 4; d <= length; d += 2) {
                    job.areas.add(new Area(BlockPos.containing(job.from.add(step.scale(d))), 2, 2, 2, d / 6));
                }
            }
            case OBLIVION -> {
                if (damage) {
                    ids = level.getEntitiesOfClass(Mob.class, new AABB(job.center).inflate(radius),
                            mob -> canErase(player, mob)
                                    && mob.distanceToSqr(Vec3.atCenterOf(job.center)) <= (double) radius * radius)
                            .stream().limit(64).mapToInt(mob -> {
                                job.targets.add(mob.getUUID());
                                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6));
                                return mob.getId();
                            }).toArray();
                }
            }
        }
        JOBS.put(job.owner, job);
        return ids;
    }

    /** No players, bosses, villagers, pets or named mobs. Protection mods can cancel the attack event. */
    private static boolean canErase(ServerPlayer player, Mob mob) {
        if (!mob.isAlive() || mob.hasCustomName() || mob instanceof AbstractVillager
                || mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden
                || mob instanceof TamableAnimal pet && pet.isTame()) return false;
        return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(player, mob));
    }

    public static boolean stop(UUID owner) {
        return JOBS.remove(owner) != null;
    }

    public static void clear() {
        JOBS.clear();
    }

    public static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) return;
        int share = Math.max(1, VoidServerConfig.PER_TICK.get() / JOBS.size());
        for (Job job : new ArrayList<>(JOBS.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(job.owner);
            ServerLevel level = server.getLevel(job.dimension);
            if (player == null || level == null || player.level() != level || !player.isAlive()
                    || !VoidPermissions.isAuthorized(player)) {
                JOBS.remove(job.owner);
                continue;
            }
            job.age++;
            if (job.damage && VoidServerConfig.MOB_DAMAGE.get()) affectMobs(level, player, job);
            boolean terrain = job.terrain && VoidServerConfig.TERRAIN.get();
            if (terrain) destroy(level, player, job, share);
            boolean working = terrain && (job.cursor != null || !job.areas.isEmpty());
            boolean finished = job.skill == VoidSkill.DOMAIN ? job.age >= job.skill.serverTicks
                    : !working && job.age >= job.skill.serverTicks;
            if (finished) {
                JOBS.remove(job.owner);
                if (working) {
                    player.displayClientMessage(Component.literal("Domain ended before the whole area was processed."), true);
                }
            }
        }
    }

    private static void destroy(ServerLevel level, ServerPlayer player, Job job, int budget) {
        Set<String> blocked = new HashSet<>(VoidServerConfig.PROTECTED.get());
        float limit = HARDNESS[VoidServerConfig.STRENGTH.get() - 1];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int changed = 0, effects = 0;
        int looks = Math.min(MAX_LOOKS, budget * LOOKS_PER_CHANGE);
        while (looks-- > 0 && changed < budget) {
            if (job.cursor == null) {
                Area next = job.areas.peek();
                if (next == null || next.startAge() > job.age) return;
                job.cursor = new AreaCursor(next.radius(), next.depth(), next.height());
            }
            if (!job.cursor.next()) {
                job.cursor = null;
                job.areas.poll();
                continue;
            }
            pos.setWithOffset(job.areas.peek().center(), job.cursor.x, job.cursor.y, job.cursor.z);
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)) continue; // never loads chunks
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) continue;
            if (NEVER.contains(state.getBlock())
                    || blocked.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0 || hardness > limit) continue;
            if (underAPlayer(level, pos) || !mayBreak(level, player, pos.immutable(), state)) continue;

            // Break particles and sound of this exact block, capped to limit packets.
            if (effects < 4 && changed % 25 == 0) {
                level.levelEvent(2001, pos, Block.getId(state));
                effects++;
            }
            // Send to clients without neighbor updates, so large areas do not cascade.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            changed++;
        }
    }

    /** Spawn protection, world border, adventure mode, and claim mods that listen for BreakEvent. */
    private static boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        if (!level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) return false;
        if (player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) return false;
        if (!state.canEntityDestroy(level, pos, player)) return false;
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player));
    }

    private static boolean underAPlayer(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            BlockPos feet = p.blockPosition();
            if (pos.getY() < feet.getY() && Math.abs(pos.getX() - feet.getX()) <= 1
                    && Math.abs(pos.getZ() - feet.getZ()) <= 1) return true;
        }
        return false;
    }

    /** Mobs only: never players, pets or named mobs. Each skill hits differently. */
    private static void affectMobs(ServerLevel level, ServerPlayer player, Job job) {
        int strength = VoidServerConfig.STRENGTH.get();
        Vec3 center = Vec3.atCenterOf(job.center);
        switch (job.skill) {
            case BURST -> {
                if (job.age == 1) for (Mob mob : mobs(level, center, job.radius)) {
                    hurt(level, player, mob, 4F * strength);
                    Vec3 away = mob.position().subtract(center).normalize();
                    mob.setDeltaMovement(away.x * 1.4, 0.8, away.z * 1.4);
                }
            }
            case COLLAPSE -> {
                Vec3 hole = center.add(0, 6, 0);
                for (Mob mob : mobs(level, center, job.radius)) {
                    Vec3 pull = hole.subtract(mob.position()).normalize().scale(0.18);
                    mob.setDeltaMovement(mob.getDeltaMovement().add(pull));
                    mob.fallDistance = 0;
                    if (job.age % 20 == 0) hurt(level, player, mob, 2F * strength);
                }
            }
            case DOMAIN -> {
                if (job.age % 20 == 0) for (Mob mob : mobs(level, center, job.radius)) {
                    hurt(level, player, mob, 2F * strength);
                }
            }
            case METEOR -> {
                for (Area hit : job.impacts) {
                    if (hit.startAge() != job.age) continue;
                    for (Mob mob : mobs(level, Vec3.atCenterOf(hit.center()), 4)) hurt(level, player, mob, 5F * strength);
                }
            }
            case BEAM -> {
                if (job.age == 2) {
                    for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(job.from, job.to).inflate(3), Entity::isAlive)) {
                        if (mob.getBoundingBox().inflate(2).clip(job.from, job.to).isPresent()) {
                            hurt(level, player, mob, 8F * strength);
                        }
                    }
                }
            }
            case OBLIVION -> {
                if (job.age == job.skill.serverTicks) {
                    for (UUID id : job.targets) {
                        if (level.getEntity(id) instanceof Mob mob && mob.isAlive()) mob.discard(); // no drops
                    }
                }
            }
        }
    }

    private static List<Mob> mobs(ServerLevel level, Vec3 center, double radius) {
        return level.getEntitiesOfClass(Mob.class, new AABB(center, center).inflate(radius),
                mob -> mob.isAlive() && mob.position().distanceToSqr(center) <= radius * radius);
    }

    private static void hurt(ServerLevel level, ServerPlayer player, Mob mob, float amount) {
        if (mob.hasCustomName() || mob instanceof TamableAnimal pet && pet.isTame()) return;
        mob.hurt(level.damageSources().playerAttack(player), amount);
    }

    private VoidDestruction() {}
}
