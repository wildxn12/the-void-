package com.thevoid.mod.skill;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.thevoid.mod.VoidServerConfig;
import com.thevoid.mod.net.VoidNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

public final class VoidSkillServer {
    private static final Map<String, Integer> READY_AT = new HashMap<>();

    /** Handles a request from a client. Nothing the client sends is trusted. */
    public static void cast(ServerPlayer player, VoidSkill skill, BlockPos target) {
        if (!player.isAlive() || player.isSpectator()) return;
        BlockPos center = skill.selfCentered() ? player.blockPosition() : target;
        if (center.distSqr(player.blockPosition()) > 48 * 48) return;
        String key = player.getUUID() + ":" + skill.name();
        int now = player.server.getTickCount();
        int wait = READY_AT.getOrDefault(key, 0) - now;
        if (wait > 0) {
            tell(player, skill.title + " cooldown: " + (wait + 19) / 20 + " s");
            return;
        }
        if (VoidDestruction.isBusy(player.getUUID())) {
            tell(player, "Another skill is still active.");
            return;
        }
        READY_AT.put(key, now + skill.cooldownSeconds * 20);

        int radius = Math.min(skill.radius, VoidServerConfig.MAX_RADIUS.get());
        boolean authorized = VoidPermissions.isAuthorized(player);
        boolean terrain = authorized && VoidServerConfig.TERRAIN.get();
        boolean damage = authorized && VoidServerConfig.MOB_DAMAGE.get();
        if (!authorized) tell(player, "Visual only: the world owner has not authorized you.");
        else if (!VoidServerConfig.TERRAIN.get()) tell(player, "Terrain destruction is off.");
        // The ray's end comes from the server's own view of where the player looks.
        Vec3 end = player.getEyePosition().add(player.getLookAngle().scale(radius));
        long seed = player.getRandom().nextLong();
        int[] targets = VoidDestruction.start(player, skill, center, end, radius, seed, terrain, damage);
        if (skill == VoidSkill.OBLIVION && !damage) tell(player, "Oblivion erases mobs only when Mob damage is ON.");
        VoidNetwork.sendEffect(player, skill, center, end, radius, seed, targets);
    }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) VoidDestruction.tick(event.getServer());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        VoidDestruction.clear();
        READY_AT.clear();
    }

    private static boolean owner(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player != null) return VoidPermissions.isOwner(player);
        return source.getEntity() == null && source.hasPermission(4); // server console
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("thevoid");
        root.then(toggle("terrain", VoidServerConfig.TERRAIN));
        root.then(toggle("mobdamage", VoidServerConfig.MOB_DAMAGE));
        root.then(number("radius", VoidServerConfig.MAX_RADIUS, 1, 128));
        root.then(number("strength", VoidServerConfig.STRENGTH, 1, 5));
        root.then(number("pertick", VoidServerConfig.PER_TICK, 10, 2000));
        root.then(list("allow", true));
        root.then(list("revoke", false));
        root.then(Commands.literal("protect").requires(VoidSkillServer::owner)
                .then(protect("add", true)).then(protect("remove", false)));
        root.then(Commands.literal("stop").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            boolean stopped = VoidDestruction.stop(player.getUUID());
            if (stopped) VoidNetwork.sendStop(player);
            tell(player, stopped ? "Skill stopped." : "Nothing to stop.");
            return 1;
        }));
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> toggle(String name, ForgeConfigSpec.BooleanValue value) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(name).requires(VoidSkillServer::owner);
        for (boolean on : new boolean[]{true, false}) {
            node.then(Commands.literal(on ? "on" : "off").executes(ctx -> {
                value.set(on);
                return saved(ctx.getSource(), name + " = " + (on ? "on" : "off"));
            }));
        }
        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> number(String name, ForgeConfigSpec.IntValue value,
                                                                     int min, int max) {
        return Commands.literal(name).requires(VoidSkillServer::owner)
                .then(Commands.argument("value", IntegerArgumentType.integer(min, max)).executes(ctx -> {
                    value.set(IntegerArgumentType.getInteger(ctx, "value"));
                    return saved(ctx.getSource(), name + " = " + value.get());
                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> list(String name, boolean add) {
        return Commands.literal(name).requires(VoidSkillServer::owner)
                .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                    edit(VoidServerConfig.ALLOWED, player.getUUID().toString(), add);
                    return saved(ctx.getSource(), name + ": " + player.getGameProfile().getName());
                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> protect(String name, boolean add) {
        return Commands.literal(name)
                .then(Commands.argument("block", ResourceLocationArgument.id()).executes(ctx -> {
                    String id = ResourceLocationArgument.getId(ctx, "block").toString();
                    edit(VoidServerConfig.PROTECTED, id, add);
                    return saved(ctx.getSource(), "protect " + name + ": " + id);
                }));
    }

    private static void edit(ForgeConfigSpec.ConfigValue<List<? extends String>> config, String entry, boolean add) {
        List<String> values = new ArrayList<>(config.get());
        values.remove(entry);
        if (add) values.add(entry);
        config.set(values);
    }

    private static int saved(CommandSourceStack source, String message) {
        VoidServerConfig.SPEC.save();
        VoidNetwork.sendRulesToAll(source.getServer());
        source.sendSuccess(() -> Component.literal("[The Void] " + message), true);
        return 1;
    }

    private VoidSkillServer() {}
}
