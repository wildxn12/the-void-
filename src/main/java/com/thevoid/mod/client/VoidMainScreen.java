package com.thevoid.mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.thevoid.mod.VoidConfig;
import com.thevoid.mod.skill.VoidSkill;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.joml.Matrix4f;

/** Radial menu: inner ring = menu actions, outer ring = skills. */
public class VoidMainScreen extends Screen {
    private static final VoidSkill[] SKILLS = VoidSkill.values();
    private static final String[] SKILL_NAMES = {"R Burst", "G Black Hole", "V Domain", "Z Meteor", "X Ray", "C Oblivion"};
    private final long openedAt = Util.getMillis();

    public VoidMainScreen() {
        super(Component.literal("THE VOID"));
    }

    private String[] actions() {
        return new String[]{VoidConfig.VOID_ON.get() ? "LEAVE" : "ENTER", "SKIN", "POWER", "RULES", "SETTINGS", "EXIT"};
    }

    private float outer() {
        return Math.max(96, Math.min(150, Math.min(width, height) / 2F - 8));
    }

    /** -1 nothing, 0..5 inner actions, 6..11 outer skills. Slice 0 is at the top. */
    private int slot(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0;
        double distance = Math.sqrt(dx * dx + dy * dy), r = outer();
        if (distance < r * 0.24 || distance > r) return -1;
        double angle = (Math.toDegrees(Math.atan2(dy, dx)) + 90 + 30 + 360) % 360;
        int slice = (int) (angle / 60) % 6;
        return distance < r * 0.60 ? slice : 6 + slice;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float open = Math.min(1F, (Util.getMillis() - openedAt) / 180F);
        open = 1 - (1 - open) * (1 - open);
        graphics.fill(0, 0, width, height, (int) (open * 0x90) << 24 | 0x05010A);
        int cx = width / 2, cy = height / 2, hover = slot(mouseX, mouseY);
        float r = outer() * open;
        String[] actions = actions();
        for (int i = 0; i < 6; i++) {
            sector(graphics, cx, cy, r * 0.24F, r * 0.59F, i, hover == i ? 0xF07B2FD6 : 0xE0160A28);
            sector(graphics, cx, cy, r * 0.61F, r, i, hover == 6 + i ? 0xF09B4DFF : 0xD00A0414);
        }
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60 - 90);
            label(graphics, actions[i], cx + Math.cos(a) * r * 0.42, cy + Math.sin(a) * r * 0.42, 0xFFE6D6FF);
            label(graphics, SKILL_NAMES[i], cx + Math.cos(a) * r * 0.80, cy + Math.sin(a) * r * 0.80, 0xFFC79BFF);
        }
        label(graphics, "VOID", cx, cy, 0xFFB57BFF);
        if (hover >= 6) {
            graphics.drawCenteredString(font, SKILLS[hover - 6].title, cx, height - 12, 0xFFFFFFFF);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void label(GuiGraphics graphics, String text, double x, double y, int color) {
        graphics.drawCenteredString(font, text, (int) x, (int) y - 4, color);
    }

    private void sector(GuiGraphics graphics, int cx, int cy, float inner, float outerRadius, int slice, int argb) {
        graphics.flush();
        Matrix4f matrix = graphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 8; i++) {
            double a0 = Math.toRadians(slice * 60 - 119 + i * 7.25);
            double a1 = Math.toRadians(slice * 60 - 119 + (i + 1) * 7.25);
            float[][] corners = {
                    {(float) Math.cos(a0) * inner, (float) Math.sin(a0) * inner},
                    {(float) Math.cos(a0) * outerRadius, (float) Math.sin(a0) * outerRadius},
                    {(float) Math.cos(a1) * outerRadius, (float) Math.sin(a1) * outerRadius},
                    {(float) Math.cos(a1) * inner, (float) Math.sin(a1) * inner}};
            for (float[] c : corners) {
                buffer.vertex(matrix, cx + c[0], cy + c[1], 0F)
                        .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
            }
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int slot = slot(mouseX, mouseY);
        if (button != 0 || slot < 0) return super.mouseClicked(mouseX, mouseY, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        if (slot >= 6) {
            onClose();
            VoidSkillClient.press(SKILLS[slot - 6]);
            return true;
        }
        switch (slot) {
            case 0 -> {
                VoidConfig.VOID_ON.set(!VoidConfig.VOID_ON.get());
                onClose();
            }
            case 1 -> minecraft.setScreen(new VoidSkinScreen());
            case 2 -> minecraft.setScreen(new VoidPowerScreen());
            case 3 -> minecraft.setScreen(new VoidSkillScreen());
            case 4 -> minecraft.setScreen(new VoidSettingsScreen());
            default -> onClose();
        }
        return true;
    }

    @Override
    public void removed() {
        VoidSkinManager.saveAndShare();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
