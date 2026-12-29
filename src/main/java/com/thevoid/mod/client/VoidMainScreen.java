package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;

public class VoidMainScreen extends VoidScreen {
    public VoidMainScreen() {
        super("THE VOID", 154);
    }

    @Override
    protected void init() {
        super.init();
        int x = left + 20, w = PANEL_W - 40;
        boolean active = VoidConfig.VOID_ON.get();
        addRenderableWidget(new VoidButton(x, top + 26, w, active ? "LEAVE THE VOID" : "ENTER THE VOID", () -> {
            VoidConfig.VOID_ON.set(!active);
            VoidSkinManager.saveAndShare();
            rebuildWidgets();
        }));
        addRenderableWidget(new VoidSlider(x, top + 50, w, "Darkness %", 100,
                VoidConfig.DARKNESS.get(), VoidConfig.DARKNESS::set));
        addRenderableWidget(new VoidButton(x, top + 74, w, "SKIN COLOR",
                () -> minecraft.setScreen(new VoidSkinScreen())));
        addRenderableWidget(new VoidButton(x, top + 98, w, "SETTINGS",
                () -> minecraft.setScreen(new VoidSettingsScreen())));
        addRenderableWidget(new VoidButton(x, top + 122, w, "EXIT", this::onClose));
    }
}
