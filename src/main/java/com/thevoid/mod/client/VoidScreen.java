package com.thevoid.mod.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shared black and purple panel with a short fade-in. */
public abstract class VoidScreen extends Screen {
    protected static final int PANEL_W = 220;
    private final int panelHeight;
    private long openedAt;
    protected int left, top;

    protected VoidScreen(String title, int panelHeight) {
        super(Component.literal(title));
        this.panelHeight = panelHeight;
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - panelHeight) / 2;
        if (openedAt == 0) openedAt = Util.getMillis();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float fade = Math.min(1F, (Util.getMillis() - openedAt) / 200F);
        graphics.fill(0, 0, width, height, (int) (fade * 0xB0) << 24 | 0x05010A);
        graphics.fill(left - 1, top - 1, left + PANEL_W + 1, top + panelHeight + 1, 0xFF6A23C9);
        graphics.fill(left, top, left + PANEL_W, top + panelHeight, 0xF208040F);
        graphics.drawCenteredString(font, title, width / 2, top + 9, 0xFFC79BFF);
        super.render(graphics, mouseX, mouseY, partialTick);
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
