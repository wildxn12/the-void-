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

    private static final class Job {
        UUID owner;
        ResourceKey<Level> dimension;
        BlockPos center;
        VoidSkill skill;
        int radius, age;
        boolean terrain, damage;
        AreaCursor cursor;
        boolean cursorDone;
    }

    private static final Map<UUID, Job> JOBS = new LinkedHashMap<>();

    public static boolean isBusy(UUID owner) {
        return JOBS.containsKey(owner);
    }

    public static void start(ServerPlayer player, VoidSkill skill, BlockPos center, int radius,
                             boolean terrain, boolean damage) {
        Job job = new Job();
        job.owner = player.getUUID();
        job.dimension = player.level().dimension();
        job.center = center.immutable();
        job.skill = skill;
        job.radius = radius;
        job.terrain = terrain;
        job.damage = damage;
        job.cursor = new AreaCursor(radius, skill.depth(radius), skill.height(radius));
        JOBS.put(job.owner, job);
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
            if (job.damage && (job.age == 1 || job.skill == VoidSkill.DOMAIN && job.age % 20 == 0)) {
                hurtMobs(level, player, job);
            }
            if (job.terrain && VoidServerConfig.TERRAIN.get() && !job.cursorDone) {
                destroy(level, player, job, share);
            }
            boolean working = job.terrain && !job.cursorDone && VoidServerConfig.TERRAIN.get();
            boolean finished = job.skill == VoidSkill.DOMAIN ? job.age >= job.skill.durationTicks : !working;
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
            if (!job.cursor.next()) {
                job.cursorDone = true;
                return;
            }
            pos.setWithOffset(job.center, job.cursor.x, job.cursor.y, job.cursor.z);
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

    /** Mobs only: never players, pets or named mobs. */
    private static void hurtMobs(ServerLevel level, ServerPlayer player, Job job) {
        Vec3 center = Vec3.atCenterOf(job.center);
        float amount = VoidServerConfig.STRENGTH.get()
                * (job.skill == VoidSkill.BURST ? 4F : job.skill == VoidSkill.COLLAPSE ? 6F : 2F);
        AABB box = new AABB(job.center).inflate(job.radius);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, Entity::isAlive)) {
            if (mob.hasCustomName() || mob instanceof TamableAnimal pet && pet.isTame()) continue;
            if (mob.position().distanceToSqr(center) > (double) job.radius * job.radius) continue;
            mob.hurt(level.damageSources().playerAttack(player), amount);
        }
    }

    private VoidDestruction() {}
}
