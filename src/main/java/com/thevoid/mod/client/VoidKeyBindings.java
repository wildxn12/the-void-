package com.thevoid.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class VoidKeyBindings {
    public static final KeyMapping OPEN_MENU = new KeyMapping("key.thevoid.menu",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
            "key.categories.thevoid");

    public static final KeyMapping TRANSFORM = new KeyMapping("key.thevoid.transform",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L,
            "key.categories.thevoid");

    public static final KeyMapping BURST = new KeyMapping("key.thevoid.burst",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
            "key.categories.thevoid");

    public static final KeyMapping COLLAPSE = new KeyMapping("key.thevoid.collapse",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G,
            "key.categories.thevoid");

    public static final KeyMapping DOMAIN = new KeyMapping("key.thevoid.domain",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
            "key.categories.thevoid");

    public static final KeyMapping METEOR = new KeyMapping("key.thevoid.meteor",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z,
            "key.categories.thevoid");

    public static final KeyMapping BEAM = new KeyMapping("key.thevoid.beam",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
            "key.categories.thevoid");

    public static final KeyMapping OBLIVION = new KeyMapping("key.thevoid.oblivion",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            "key.categories.thevoid");

    private VoidKeyBindings() {}
}
