package com.thevoid.mod.net;

import com.thevoid.mod.SkinSettings;
import com.thevoid.mod.TheVoidMod;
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
    private static final String VERSION = "1";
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

    public static void register() {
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
