package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

public class VoidSkinScreen extends VoidScreen {
    private static final int[] SWATCHES = {
            0x8B3DFF, 0xE23B3B, 0xFF8A2B, 0xF5D547, 0x3FBF5F, 0x2BC4C4,
            0x3B78E2, 0xFF5FB0, 0xFFFFFF, 0x808080, 0x7A4A2A, 0x101018};

    public VoidSkinScreen() {
        super("SKIN COLOR", 192);
    }

    @Override
    protected void init() {
        super.init();
        int x = left + 10, w = PANEL_W - 20;
        addChannel(x, top + 46, w, "Red", 16);
        addChannel(x, top + 68, w, "Green", 8);
        addChannel(x, top + 90, w, "Blue", 0);
        addRenderableWidget(new VoidSlider(x, top + 112, w, "Intensity %", 100,
                VoidConfig.INTENSITY.get(), v -> {
                    VoidConfig.INTENSITY.set(v);
                    VoidConfig.COLOR_ON.set(true);
                }));
        addRenderableWidget(new VoidButton(x, top + 140, 98, "RESET", () -> {
            VoidConfig.COLOR_ON.set(false);
            VoidConfig.RGB.set(VoidConfig.RGB.getDefault());
            VoidConfig.INTENSITY.set(VoidConfig.INTENSITY.getDefault());
            VoidSkinManager.saveAndShare();
            rebuildWidgets();
        }));
        addRenderableWidget(new VoidButton(x + 102, top + 140, 98, "BACK",
                () -> minecraft.setScreen(new VoidMainScreen())));
    }

    private void addChannel(int x, int y, int w, String name, int shift) {
        double value = ((VoidConfig.RGB.get() >> shift) & 0xFF) / 255.0;
        addRenderableWidget(new VoidSlider(x, y, w, name, 255, value, v -> {
            int rgb = VoidConfig.RGB.get() & ~(0xFF << shift);
            VoidConfig.RGB.set(rgb | (int) Math.round(v * 255) << shift);
            VoidConfig.COLOR_ON.set(true);
        }));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < SWATCHES.length; i++) {
            int sx = left + 11 + i * 17, sy = top + 24;
            boolean selected = VoidConfig.COLOR_ON.get() && VoidConfig.RGB.get() == SWATCHES[i];
            graphics.fill(sx, sy, sx + 15, sy + 15, selected ? 0xFFFFFFFF : 0xFF4B1E8A);
            graphics.fill(sx + 2, sy + 2, sx + 13, sy + 13, 0xFF000000 | SWATCHES[i]);
        }
        String status = VoidConfig.COLOR_ON.get() ? "Color: ON" : "Color: original";
        graphics.drawCenteredString(font, status, width / 2, top + 172, 0xFF9C86BD);
        // Live preview, only when there is room beside the panel.
        if (left >= 80 && minecraft.player != null) {
            int px = left - 40, py = top + 150;
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, px, py, 55,
                    px - mouseX, py - 80 - mouseY, minecraft.player);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseY >= top + 24 && mouseY < top + 39) {
            for (int i = 0; i < SWATCHES.length; i++) {
                int sx = left + 11 + i * 17;
                if (mouseX >= sx && mouseX < sx + 15) {
                    VoidConfig.RGB.set(SWATCHES[i]);
                    VoidConfig.COLOR_ON.set(true);
                    VoidSkinManager.saveAndShare();
                    rebuildWidgets();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
