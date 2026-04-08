package com.npcbuilder.npcbuilder;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side player used for AFK presence. Ticks like a normal {@link ServerPlayer} so chunk/player proximity logic stays active.
 */
public class NpcFakePlayer extends ServerPlayer {
    public NpcFakePlayer(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation clientInformation) {
        super(server, level, profile, clientInformation);
    }

    @Override
    public void tick() {
        if (this.level().getServer().getTickCount() % 10 == 0) {
            this.connection.resetPosition();
            this.level().getChunkSource().move(this);
        }
        super.tick();
        this.doTick();
    }

    @Override
    public boolean isFakePlayer() {
        return true;
    }
}
