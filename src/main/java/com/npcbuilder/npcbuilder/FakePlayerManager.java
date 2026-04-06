package com.npcbuilder.npcbuilder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

public final class FakePlayerManager {
    private static final Map<UUID, ServerPlayer> FAKES = new ConcurrentHashMap<>();

    private FakePlayerManager() {}

    public static void track(ServerPlayer player) {
        if (player instanceof NpcFakePlayer) {
            FAKES.put(player.getUUID(), player);
        }
    }

    public static void untrack(ServerPlayer player) {
        FAKES.remove(player.getUUID());
    }

    public static boolean isTracked(ServerPlayer player) {
        return player instanceof NpcFakePlayer && FAKES.containsKey(player.getUUID());
    }

    public static Collection<ServerPlayer> all() {
        return FAKES.values();
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : new ArrayList<>(FAKES.values())) {
            if (player.connection != null) {
                player.connection.disconnect(Component.literal("[NPC Builder] Server stopping"));
            }
        }
        FAKES.clear();
    }
}
