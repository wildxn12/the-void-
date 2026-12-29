package com.thevoid.mod.client;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.thevoid.mod.SkinSettings;
import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.net.VoidNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.*;

/**
 * Swaps the SKIN entry of each PlayerInfo for a recolored copy. The model type
 * (Steve/Alex), second layer, cape and original files are never touched.
 */
public final class VoidSkinManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Cached copy of one player's skin, so fading never re-reads the GPU every tick. */
    private static final class Applied {
        PlayerInfo info;
        ResourceLocation original, ours;
        DynamicTexture texture;
        int width, height;
        int[] source;
        int sourceHash, colorKey;
        float blackness;
    }

    private static final Map<UUID, Applied> APPLIED = new HashMap<>();
    private static final Map<UUID, SkinSettings> REMOTE = new HashMap<>();
    private static Field textureMapField;
    private static int ticks;

    public static SkinSettings local() {
        return new SkinSettings(VoidConfig.COLOR_ON.get(), VoidConfig.RGB.get(),
                VoidConfig.INTENSITY.get().floatValue(), VoidConfig.VOID_ON.get(),
                VoidConfig.DURATION.get());
    }

    public static void setRemote(UUID id, SkinSettings settings) {
        REMOTE.put(id, settings);
    }

    /** Saves the config and tells the server (only if it has the mod). */
    public static void saveAndShare() {
        VoidConfig.SPEC.save();
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null && VoidNetwork.CHANNEL.isRemotePresent(connection.getConnection())) {
            SkinSettings shared = VoidConfig.SHARE.get() ? local() : SkinSettings.NONE;
            VoidNetwork.CHANNEL.sendToServer(new VoidNetwork.Update(shared));
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null || mc.isPaused()) return;
        boolean recheck = ++ticks % 20 == 0;
        UUID me = mc.player.getUUID();
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            SkinSettings wanted = id.equals(me) ? local()
                    : VoidConfig.SHOW_OTHERS.get() ? REMOTE.getOrDefault(id, SkinSettings.NONE)
                    : SkinSettings.NONE;
            VoidTransition.Step step = VoidTransition.advance(id, wanted.voidOn(), wanted.duration());
            try {
                update(id, info, wanted, VoidTransition.ease(step.progress()), recheck);
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.error("The Void could not recolor the skin of {}", id, e);
            }
            VoidEffects.tick(id, step);
        }
    }

    private static void update(UUID id, PlayerInfo info, SkinSettings wanted, float blackness, boolean recheck)
            throws ReflectiveOperationException {
        Applied state = APPLIED.get(id);
        if (!wanted.colorOn() && blackness <= 0F) {
            if (state != null) restore(id);
            return;
        }
        info.getSkinLocation(); // starts the normal skin download
        Map<MinecraftProfileTexture.Type, ResourceLocation> textures = textures(info);
        ResourceLocation current = textures.get(MinecraftProfileTexture.Type.SKIN);
        boolean showing = state != null && state.info == info && state.ours.equals(current);
        int colorKey = wanted.colorOn()
                ? Objects.hash(wanted.rgb(), wanted.intensity()) : 0;
        boolean changed = !showing || state.colorKey != colorKey || state.blackness != blackness;

        if (!showing || recheck) {
            ResourceLocation original = showing ? state.original : current;
            ResourceLocation from = original != null ? original : DefaultPlayerSkin.getDefaultSkin(id);
            try (NativeImage image = download(from)) {
                if (image == null) return;
                int hash = hash(image);
                if (state == null || state.width != image.getWidth() || state.height != image.getHeight()) {
                    if (state != null) restore(id);
                    state = new Applied();
                    state.width = image.getWidth();
                    state.height = image.getHeight();
                    state.source = new int[state.width * state.height];
                    state.ours = new ResourceLocation(TheVoidMod.MOD_ID, "skin/" + id.toString().replace("-", ""));
                    state.texture = new DynamicTexture(new NativeImage(state.width, state.height, true));
                    Minecraft.getInstance().getTextureManager().register(state.ours, state.texture);
                    APPLIED.put(id, state);
                    changed = true;
                }
                changed |= state.sourceHash != hash;
                state.sourceHash = hash;
                state.info = info;
                state.original = original;
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        state.source[y * state.width + x] = image.getPixelRGBA(x, y);
                    }
                }
            }
        }

        NativeImage out = state.texture.getPixels();
        if (changed && out != null) {
            state.colorKey = colorKey;
            state.blackness = blackness;
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    out.setPixelRGBA(x, y, recolor(state.source[y * state.width + x], wanted, blackness));
                }
            }
            state.texture.upload();
        }
        textures.put(MinecraftProfileTexture.Type.SKIN, state.ours);
    }

    /** Reads the loaded texture back from the GPU (works for online and default skins). */
    private static NativeImage download(ResourceLocation location) {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location);
        RenderSystem.bindTexture(texture.getId());
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0) return null;
        NativeImage image = new NativeImage(width, height, false);
        image.downloadTexture(0, false);
        return image;
    }

    private static int hash(NativeImage image) {
        int hash = 1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) hash = 31 * hash + image.getPixelRGBA(x, y);
        }
        return hash;
    }

    /** Color first, then fade to #000000. Alpha is never changed. Pixels are packed as ABGR. */
    private static int recolor(int p, SkinSettings s, float blackness) {
        int a = p >>> 24;
        if (a == 0) return p;
        float r = p & 0xFF, g = (p >> 8) & 0xFF, b = (p >> 16) & 0xFF;
        if (s.colorOn()) {
            float light = 0.299F * r + 0.587F * g + 0.114F * b;
            r = mix(r, shade((s.rgb() >> 16) & 0xFF, light), s.intensity());
            g = mix(g, shade((s.rgb() >> 8) & 0xFF, light), s.intensity());
            b = mix(b, shade(s.rgb() & 0xFF, light), s.intensity());
        }
        float keep = 1F - blackness;
        return a << 24 | clamp(b * keep) << 16 | clamp(g * keep) << 8 | clamp(r * keep);
    }

    /** Keeps the original light and shadow while changing the hue. */
    private static float shade(int color, float light) {
        return light < 128 ? color * light / 128F : color + (255 - color) * (light - 128) / 127F;
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    /** PlayerInfo has one Map field; finding it by type avoids obfuscated names. */
    @SuppressWarnings("unchecked")
    private static Map<MinecraftProfileTexture.Type, ResourceLocation> textures(PlayerInfo info)
            throws ReflectiveOperationException {
        if (textureMapField == null) {
            for (Field field : PlayerInfo.class.getDeclaredFields()) {
                if (Map.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    textureMapField = field;
                    break;
                }
            }
            if (textureMapField == null) throw new NoSuchFieldException("PlayerInfo texture map");
        }
        return (Map<MinecraftProfileTexture.Type, ResourceLocation>) textureMapField.get(info);
    }

    private static void restore(UUID id) throws ReflectiveOperationException {
        Applied applied = APPLIED.remove(id);
        if (applied == null) return;
        Map<MinecraftProfileTexture.Type, ResourceLocation> textures = textures(applied.info);
        if (applied.ours.equals(textures.get(MinecraftProfileTexture.Type.SKIN))) {
            if (applied.original == null) textures.remove(MinecraftProfileTexture.Type.SKIN);
            else textures.put(MinecraftProfileTexture.Type.SKIN, applied.original);
        }
        Minecraft.getInstance().getTextureManager().release(applied.ours);
    }

    public static void clear() {
        for (UUID id : new ArrayList<>(APPLIED.keySet())) {
            try {
                restore(id);
            } catch (ReflectiveOperationException e) {
                LOGGER.error("The Void could not restore a skin", e);
            }
        }
        REMOTE.clear();
        VoidTransition.clear();
        VoidEffects.clear();
    }

    private VoidSkinManager() {}
}
