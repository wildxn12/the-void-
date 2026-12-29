package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import net.minecraftforge.common.ForgeConfigSpec;

public class VoidSettingsScreen extends VoidScreen {
    public VoidSettingsScreen() {
        super("SETTINGS", 130);
    }

    @Override
    protected void init() {
        super.init();
        toggle(top + 26, "HUD indicator", VoidConfig.SHOW_HUD);
        toggle(top + 50, "Share my colors", VoidConfig.SHARE);
        toggle(top + 74, "See others' colors", VoidConfig.SHOW_OTHERS);
        addRenderableWidget(new VoidButton(left + 20, top + 102, PANEL_W - 40, "BACK",
                () -> minecraft.setScreen(new VoidMainScreen())));
    }

    private void toggle(int y, String label, ForgeConfigSpec.BooleanValue value) {
        addRenderableWidget(new VoidButton(left + 20, y, PANEL_W - 40,
                label + ": " + (value.get() ? "ON" : "OFF"), () -> {
            value.set(!value.get());
            VoidSkinManager.saveAndShare();
            rebuildWidgets();
        }));
    }
}
