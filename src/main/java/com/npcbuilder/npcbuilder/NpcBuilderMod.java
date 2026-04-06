package com.npcbuilder.npcbuilder;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(NpcBuilderMod.MOD_ID)
public class NpcBuilderMod {
    public static final String MOD_ID = "npcbuilder";

    public NpcBuilderMod(IEventBus modEventBus) {
        NeoForge.EVENT_BUS.addListener(FakePlayerCommands::register);
        NeoForge.EVENT_BUS.addListener(FakePlayerManager::onServerStopping);
    }
}
