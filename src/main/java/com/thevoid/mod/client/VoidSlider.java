package com.thevoid.mod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;

public class VoidSlider extends AbstractSliderButton {
    private final String label;
    private final int max;
    private final DoubleConsumer onChange;

    /** value is 0..1; max is only used for the number shown. */
    public VoidSlider(int x, int y, int width, String label, int max, double value, DoubleConsumer onChange) {
        super(x, y, width, 20, Component.empty(), value);
        this.label = label;
        this.max = max;
        this.onChange = onChange;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(label + ": " + Math.round(value * max)));
    }

    @Override
    protected void applyValue() {
        onChange.accept(value);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(getX(), getY(), getX() + width, getY() + height, 0xFF4B1E8A);
        graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF120920);
        int knob = getX() + 1 + (int) (value * (width - 6));
        graphics.fill(getX() + 1, getY() + 1, knob, getY() + height - 1, 0xFF34125F);
        graphics.fill(knob, getY() + 1, knob + 4, getY() + height - 1, 0xFFB57BFF);
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(),
                getX() + width / 2, getY() + 6, 0xFFFFFFFF);
    }
}
