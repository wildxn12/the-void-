package com.thevoid.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.thevoid.mod.TheVoidMod;
import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.skill.VoidSkill;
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
        if (mc.screen != null || mc.player == null) return;
        if (VoidKeyBindings.OPEN_MENU.isActiveAndMatches(key)) {
            mc.setScreen(new VoidMainScreen());
        } else if (VoidKeyBindings.TRANSFORM.isActiveAndMatches(key)) {
            // L is also vanilla's Advancements key: discard that click so only the transformation runs.
            if (mc.options.keyAdvancements.isActiveAndMatches(key)) {
                while (mc.options.keyAdvancements.consumeClick()) { }
            }
            VoidConfig.VOID_ON.set(!VoidConfig.VOID_ON.get());
            VoidSkinManager.saveAndShare();
        } else if (VoidKeyBindings.BURST.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.BURST);
        } else if (VoidKeyBindings.COLLAPSE.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.COLLAPSE);
        } else if (VoidKeyBindings.DOMAIN.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.DOMAIN);
        } else if (VoidKeyBindings.METEOR.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.METEOR);
        } else if (VoidKeyBindings.BEAM.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.BEAM);
        } else if (VoidKeyBindings.OBLIVION.isActiveAndMatches(key)) {
            VoidSkillClient.press(VoidSkill.OBLIVION);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            VoidSkinManager.tick();
            VoidSkillClient.tick();
        }
    }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        VoidSkinManager.saveAndShare();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        VoidSkinManager.clear();
        VoidSkillClient.clear();
        VoidSkillClient.rules(false, false, 64, 3);
    }

    public static void onRules(boolean terrain, boolean mobDamage, int maxRadius, int strength) {
        VoidSkillClient.rules(terrain, mobDamage, maxRadius, strength);
        if (Minecraft.getInstance().screen instanceof VoidSkillScreen screen) screen.refresh();
    }

    @Mod.EventBusSubscriber(modid = TheVoidMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(VoidKeyBindings.OPEN_MENU);
            event.register(VoidKeyBindings.TRANSFORM);
            event.register(VoidKeyBindings.BURST);
            event.register(VoidKeyBindings.COLLAPSE);
            event.register(VoidKeyBindings.DOMAIN);
            event.register(VoidKeyBindings.METEOR);
            event.register(VoidKeyBindings.BEAM);
            event.register(VoidKeyBindings.OBLIVION);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent event) {
            // Purple edge glow, strongest halfway through a transformation.
            event.registerBelowAll("transform_fx", (gui, graphics, partialTick, width, height) -> {
                Minecraft mc = Minecraft.getInstance();
                if (!VoidConfig.SCREEN_FX.get() || mc.player == null) return;
                float progress = VoidTransition.progress(mc.player.getUUID());
                if (progress <= 0F || progress >= 1F) return;
                float strength = (float) Math.sin(Math.PI * progress);
                int color = (int) (strength * 110) << 24 | 0x3A0A70;
                int clear = 0x003A0A70;
                int edgeY = height / 4;
                graphics.fillGradient(0, 0, width, edgeY, color, clear);
                graphics.fillGradient(0, height - edgeY, width, height, clear, color);
                int strip = Math.max(1, width / 80);
                for (int i = 0; i < 10; i++) {
                    int side = (int) (strength * 110 * (10 - i) / 10F) << 24 | 0x3A0A70;
                    graphics.fill(i * strip, edgeY, (i + 1) * strip, height - edgeY, side);
                    graphics.fill(width - (i + 1) * strip, edgeY, width - i * strip, height - edgeY, side);
                }
            });

            event.registerAboveAll("skill_flash", (gui, graphics, partialTick, width, height) -> {
                if (VoidConfig.SCREEN_FX.get() && VoidSkillClient.flash > 0.02F) {
                    graphics.fill(0, 0, width, height, (int) (VoidSkillClient.flash * 120) << 24 | 0x9A55FF);
                }
            });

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
