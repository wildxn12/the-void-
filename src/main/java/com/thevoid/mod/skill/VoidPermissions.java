package com.thevoid.mod.skill;

import com.thevoid.mod.VoidServerConfig;
import net.minecraft.server.level.ServerPlayer;

public final class VoidPermissions {
    /** The single-player/LAN host, or a level 4 operator on a dedicated server. */
    public static boolean isOwner(ServerPlayer player) {
        return player.server.isSingleplayerOwner(player.getGameProfile()) || player.hasPermissions(4);
    }

    public static boolean isAuthorized(ServerPlayer player) {
        return isOwner(player) || VoidServerConfig.ALLOWED.get().contains(player.getUUID().toString());
    }

    private VoidPermissions() {}
}
