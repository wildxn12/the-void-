package com.thevoid.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidConfig;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = TheVoidMod.MOD_ID, value = Dist.CLIENT)
public final class VoidClientEvents {

    // Only a fresh press opens the menu, so holding the key cannot reopen it.
    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            open(InputConstants.getKey(event.getKey(), event.getScanCode()));
        }
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            open(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
        }
    }

    private static void open(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && VoidKeyBindings.OPEN_MENU.isActiveAndMatches(key)) {
            mc.setScreen(new VoidMainScreen());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) VoidSkinManager.tick();
    }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        VoidSkinManager.saveAndShare();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        VoidSkinManager.clear();
    }

    @Mod.EventBusSubscriber(modid = TheVoidMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(VoidKeyBindings.OPEN_MENU);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("indicator", (gui, graphics, partialTick, width, height) -> {
                Minecraft mc = Minecraft.getInstance();
                if (!VoidConfig.VOID_ON.get() || !VoidConfig.SHOW_HUD.get()
                        || mc.options.hideGui || mc.options.renderDebug) return;
                String text = "\u25C6 THE VOID ACTIVE";
                graphics.fill(4, 4, 14 + mc.font.width(text), 19, 0xB008040F);
                graphics.fill(4, 4, 6, 19, 0xFF9B4DFF);
                graphics.drawString(mc.font, text, 10, 8, 0xFFC79BFF);
            });
        }
    }

    private VoidClientEvents() {}
}
