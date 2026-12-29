package com.thevoid.mod;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

/** One player's look. Safe to load on a dedicated server. */
public record SkinSettings(boolean colorOn, int rgb, float intensity, boolean voidOn, float darkness) {
    public static final SkinSettings NONE = new SkinSettings(false, 0, 0F, false, 0F);

    public boolean isNeutral() {
        return !colorOn && !voidOn;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(colorOn);
        buf.writeInt(rgb);
        buf.writeFloat(intensity);
        buf.writeBoolean(voidOn);
        buf.writeFloat(darkness);
    }

    public static SkinSettings read(FriendlyByteBuf buf) {
        boolean colorOn = buf.readBoolean();
        int rgb = buf.readInt() & 0xFFFFFF;
        float intensity = Mth.clamp(buf.readFloat(), 0F, 1F);
        boolean voidOn = buf.readBoolean();
        float darkness = Mth.clamp(buf.readFloat(), 0F, 1F);
        return new SkinSettings(colorOn, rgb, intensity, voidOn, darkness);
    }
}
