package com.thevoid.mod.net;

import com.thevoid.mod.SkinSettings;
import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidServerConfig;
import com.thevoid.mod.client.VoidClientEvents;
import com.thevoid.mod.client.VoidSkillClient;
import com.thevoid.mod.skill.VoidSkill;
import com.thevoid.mod.skill.VoidSkillServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.MinecraftServer;
import com.thevoid.mod.client.VoidSkinManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Optional channel: joining servers or clients without the mod still works. */
public final class VoidNetwork {
    private static final String VERSION = "4";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TheVoidMod.MOD_ID, "main"),
            () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION),
            NetworkRegistry.acceptMissingOr(VERSION));
    private static final Map<UUID, SkinSettings> SERVER_STATE = new HashMap<>();

    public record Update(SkinSettings settings) {
        void write(FriendlyByteBuf buf) { settings.write(buf); }
        static Update read(FriendlyByteBuf buf) { return new Update(SkinSettings.read(buf)); }
    }

    public record Sync(UUID player, SkinSettings settings) {
        void write(FriendlyByteBuf buf) {
            buf.writeUUID(player);
            settings.write(buf);
        }
        static Sync read(FriendlyByteBuf buf) { return new Sync(buf.readUUID(), SkinSettings.read(buf)); }
    }

    public record Cast(int skill, BlockPos target) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(skill);
            buf.writeBlockPos(target);
        }
        static Cast read(FriendlyByteBuf buf) { return new Cast(buf.readVarInt(), buf.readBlockPos()); }
    }

    /** skill -1 means "stop this caster's effect". */
    public record Effect(int skill, BlockPos center, Vec3 end, int radius, int caster, long seed, int[] targets) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(skill);
            buf.writeBlockPos(center);
            buf.writeDouble(end.x);
            buf.writeDouble(end.y);
            buf.writeDouble(end.z);
            buf.writeVarInt(radius);
            buf.writeVarInt(caster);
            buf.writeLong(seed);
            buf.writeVarIntArray(targets);
        }
        static Effect read(FriendlyByteBuf buf) {
            return new Effect(buf.readVarInt(), buf.readBlockPos(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    buf.readVarInt(), buf.readVarInt(), buf.readLong(), buf.readVarIntArray(64));
        }
    }

    public record Rules(boolean terrain, boolean mobDamage, int maxRadius, int strength) {
        void write(FriendlyByteBuf buf) {
            buf.writeBoolean(terrain);
            buf.writeBoolean(mobDamage);
            buf.writeVarInt(maxRadius);
            buf.writeVarInt(strength);
        }
        static Rules read(FriendlyByteBuf buf) {
            return new Rules(buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
        }
        static Rules current() {
            return new Rules(VoidServerConfig.TERRAIN.get(), VoidServerConfig.MOB_DAMAGE.get(),
                    VoidServerConfig.MAX_RADIUS.get(), VoidServerConfig.STRENGTH.get());
        }
    }

    public static void sendEffect(ServerPlayer caster, VoidSkill skill, BlockPos center, Vec3 end,
                                  int radius, long seed, int[] targets) {
        broadcast(caster, new Effect(skill.ordinal(), center, end, radius, caster.getId(), seed, targets));
    }

    public static void sendStop(ServerPlayer caster) {
        broadcast(caster, new Effect(-1, caster.blockPosition(), caster.position(), 0, caster.getId(), 0L, new int[0]));
    }

    private static void broadcast(ServerPlayer caster, Effect effect) {
        for (ServerPlayer other : caster.serverLevel().players()) {
            boolean near = effect.skill() < 0 || other.blockPosition().distSqr(effect.center()) < 192 * 192;
            if (near && CHANNEL.isRemotePresent(other.connection.connection)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), effect);
            }
        }
    }

    public static void sendRulesToAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(VoidNetwork::sendRules);
    }

    private static void sendRules(ServerPlayer player) {
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), Rules.current());
        }
    }

    public static void register() {
        CHANNEL.messageBuilder(Cast.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Cast::write).decoder(Cast::read)
                .consumerMainThread((msg, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    VoidSkill[] skills = VoidSkill.values();
                    if (sender != null && msg.skill() >= 0 && msg.skill() < skills.length) {
                        VoidSkillServer.cast(sender, skills[msg.skill()], msg.target());
                    }
                }).add();
        CHANNEL.messageBuilder(Effect.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Effect::write).decoder(Effect::read)
                .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                    if (msg.skill() < 0) VoidSkillClient.stop(msg.caster());
                    else VoidSkillClient.start(msg);
                })).add();
        CHANNEL.messageBuilder(Rules.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Rules::write).decoder(Rules::read)
                .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> VoidClientEvents.onRules(msg.terrain(), msg.mobDamage(),
                                msg.maxRadius(), msg.strength()))).add();
        CHANNEL.messageBuilder(Update.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Update::write).decoder(Update::read)
                .consumerMainThread(VoidNetwork::onUpdate).add();
        CHANNEL.messageBuilder(Sync.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Sync::write).decoder(Sync::read)
                .consumerMainThread(VoidNetwork::onSync).add();
    }

    private static void onUpdate(Update msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender == null) return;
        SERVER_STATE.put(sender.getUUID(), msg.settings());
        Sync sync = new Sync(sender.getUUID(), msg.settings());
        for (ServerPlayer other : sender.server.getPlayerList().getPlayers()) {
            if (other != sender) send(other, sync);
        }
    }

    private static void onSync(Sync msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> VoidSkinManager.setRemote(msg.player(), msg.settings()));
    }

    private static void send(ServerPlayer to, Sync msg) {
        if (CHANNEL.isRemotePresent(to.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), msg);
        }
    }

    public static final class ServerEvents {
        @SubscribeEvent
        public static void login(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                sendRules(player);
                SERVER_STATE.forEach((id, s) -> send(player, new Sync(id, s)));
            }
        }

        @SubscribeEvent
        public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
            SERVER_STATE.remove(event.getEntity().getUUID());
        }
    }

    private VoidNetwork() {}
}
