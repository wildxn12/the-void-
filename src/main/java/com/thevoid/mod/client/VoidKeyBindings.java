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

    private VoidKeyBindings() {}
}
