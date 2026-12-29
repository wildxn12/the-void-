package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import net.minecraftforge.common.ForgeConfigSpec;

public class VoidPowerScreen extends VoidScreen {
    public VoidPowerScreen() {
        super("VOID POWER", 182);
    }

    @Override
    protected void init() {
        super.init();
        int x = left + 10, w = PANEL_W - 20;
        addRenderableWidget(new VoidSlider(x, top + 24, w, (VoidConfig.DURATION.get() - 1) / 9.0,
                v -> "Duration: " + seconds(v) + " s",
                v -> VoidConfig.DURATION.set(seconds(v))));
        percent(x, top + 46, w, "Aura %", VoidConfig.AURA);
        percent(x, top + 68, w, "Particles %", VoidConfig.PARTICLES);
        percent(x, top + 90, w, "Purple energy %", VoidConfig.ENERGY);
        toggle(x, top + 112, w, "Transformation sound", VoidConfig.SOUND);
        toggle(x, top + 134, w, "Screen effects", VoidConfig.SCREEN_FX);
        addRenderableWidget(new VoidButton(x, top + 156, w, "BACK",
                () -> minecraft.setScreen(new VoidMainScreen())));
    }

    private static int seconds(double slider) {
        return 1 + (int) Math.round(slider * 9);
    }

    private void percent(int x, int y, int w, String label, ForgeConfigSpec.DoubleValue value) {
        addRenderableWidget(new VoidSlider(x, y, w, label, 100, value.get(), value::set));
    }

    private void toggle(int x, int y, int w, String label, ForgeConfigSpec.BooleanValue value) {
        addRenderableWidget(new VoidButton(x, y, w, label + ": " + (value.get() ? "ON" : "OFF"), () -> {
            value.set(!value.get());
            VoidSkinManager.saveAndShare();
            rebuildWidgets();
        }));
    }
}
