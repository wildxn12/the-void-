package com.thevoid.mod;

import com.thevoid.mod.net.VoidNetwork;
import com.thevoid.mod.skill.VoidSkillServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(TheVoidMod.MOD_ID)
public class TheVoidMod {
    public static final String MOD_ID = "thevoid";

    public TheVoidMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, VoidConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, VoidServerConfig.SPEC);
        VoidNetwork.register();
        MinecraftForge.EVENT_BUS.register(VoidSkillServer.class);
        MinecraftForge.EVENT_BUS.register(VoidNetwork.ServerEvents.class);
    }
}
