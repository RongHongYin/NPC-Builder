package com.npcbuilder.npcbuilder.mixin;

import com.npcbuilder.npcbuilder.NpcFakePlayer;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {
    @Shadow
    private int activePlayers;

    @Shadow
    private int sleepingPlayers;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void npcbuilder$excludeFakePlayersFromSleepCount(
            List<ServerPlayer> players,
            CallbackInfoReturnable<Boolean> cir) {
        int previousActive = this.activePlayers;
        int previousSleeping = this.sleepingPlayers;

        this.activePlayers = 0;
        this.sleepingPlayers = 0;

        for (ServerPlayer player : players) {
            if (player instanceof NpcFakePlayer) {
                continue;
            }
            if (!player.isSpectator()) {
                this.activePlayers++;
                if (player.isSleeping()) {
                    this.sleepingPlayers++;
                }
            }
        }

        boolean changed = (previousSleeping > 0 || this.sleepingPlayers > 0)
                && (previousActive != this.activePlayers || previousSleeping != this.sleepingPlayers);
        cir.setReturnValue(changed);
    }
}
