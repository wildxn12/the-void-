package com.thevoid.mod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public class VoidButton extends AbstractButton {
    private final Runnable action;

    public VoidButton(int x, int y, int width, String label, Runnable action) {
        super(x, y, width, 20, Component.literal(label));
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hot = isHoveredOrFocused();
        graphics.fill(getX(), getY(), getX() + width, getY() + height, hot ? 0xFFB57BFF : 0xFF4B1E8A);
        graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1,
                hot ? 0xFF2A0F4F : 0xFF120920);
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(),
                getX() + width / 2, getY() + 6, hot ? 0xFFFFFFFF : 0xFFD8C4F5);
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
