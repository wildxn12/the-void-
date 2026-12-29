package com.thevoid.mod.client;

import com.thevoid.mod.VoidConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.common.ForgeConfigSpec;

/** World rules are sent as commands, so the server decides who may change them. */
public class VoidSkillScreen extends VoidScreen {
    public VoidSkillScreen() {
        super("COSMIC SKILLS", 214);
    }

    @Override
    protected void init() {
        super.init();
        rule(0, "Terrain destruction: " + onOff(VoidSkillClient.terrain),
                "thevoid terrain " + (VoidSkillClient.terrain ? "off" : "on"));
        rule(1, "Mob damage: " + onOff(VoidSkillClient.mobDamage),
                "thevoid mobdamage " + (VoidSkillClient.mobDamage ? "off" : "on"));
        rule(2, "Strength: " + VoidSkillClient.strength,
                "thevoid strength " + (VoidSkillClient.strength % 5 + 1));
        int next = VoidSkillClient.maxRadius >= 128 ? 16 : Math.min(128, VoidSkillClient.maxRadius * 2);
        rule(3, "Max radius: " + VoidSkillClient.maxRadius, "thevoid radius " + next);
        toggle(4, "Destruction preview", VoidConfig.PREVIEW);
        toggle(5, "Domain visuals", VoidConfig.DOMAIN_FX);
        addRenderableWidget(new VoidButton(left + 10, top + 156, PANEL_W - 20, "BACK",
                () -> minecraft.setScreen(new VoidMainScreen())));
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private void rule(int row, String label, String command) {
        addRenderableWidget(new VoidButton(left + 10, top + 24 + row * 22, PANEL_W - 20, label, () -> {
            if (minecraft.getConnection() != null) minecraft.getConnection().sendCommand(command);
        }));
    }

    private void toggle(int row, String label, ForgeConfigSpec.BooleanValue value) {
        addRenderableWidget(new VoidButton(left + 10, top + 24 + row * 22, PANEL_W - 20,
                label + ": " + onOff(value.get()), () -> {
            value.set(!value.get());
            VoidConfig.SPEC.save();
            rebuildWidgets();
        }));
    }

    /** Called when the server sends new rules, so the labels stay correct. */
    public void refresh() {
        rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, "R Burst   G Black Hole   V Domain", width / 2, top + 182, 0xFFC79BFF);
        graphics.drawCenteredString(font, "Z Meteors   X Ray   C Oblivion", width / 2, top + 196, 0xFF9C86BD);
    }
}
