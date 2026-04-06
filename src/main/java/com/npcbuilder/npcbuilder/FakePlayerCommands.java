package com.npcbuilder.npcbuilder;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class FakePlayerCommands {
    private FakePlayerCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("fakeplayer")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(ctx -> spawn(ctx, null, null))
                                        .then(Commands.argument("gamemode", GameModeArgument.gameMode())
                                                .executes(ctx -> spawn(ctx, null, GameModeArgument.getGameMode(ctx, "gamemode"))))
                                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                                .executes(ctx -> spawn(ctx, readPos(ctx), null))
                                                                .then(Commands.argument("gamemode", GameModeArgument.gameMode())
                                                                        .executes(ctx -> spawn(
                                                                                ctx,
                                                                                readPos(ctx),
                                                                                GameModeArgument.getGameMode(ctx, "gamemode")))))))))
                        .then(Commands.literal("kill")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(FakePlayerCommands::suggestKillTargets)
                                        .executes(FakePlayerCommands::kill)))
                        .then(Commands.literal("list").executes(FakePlayerCommands::list)));
    }

    private static Vec3 readPos(CommandContext<CommandSourceStack> ctx) {
        double x = DoubleArgumentType.getDouble(ctx, "x");
        double y = DoubleArgumentType.getDouble(ctx, "y");
        double z = DoubleArgumentType.getDouble(ctx, "z");
        return new Vec3(x, y, z);
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, Vec3 maybePos, GameType maybeMode) {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        String name = StringArgumentType.getString(ctx, "name");
        if (!isValidName(name)) {
            source.sendFailure(Component.literal("创建失败：假人名称不合法。仅允许字母/数字/下划线，且长度不能超过 16。"));
            return 0;
        }
        PlayerList list = server.getPlayerList();
        if (list.getPlayerByName(name) != null) {
            source.sendFailure(Component.literal("创建失败：名称为 ").append(name).append(" 的玩家已在线（真人或假人）。"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        Vec3 pos = maybePos != null ? maybePos : source.getPosition();
        if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) {
            source.sendFailure(Component.literal("创建失败：坐标超出世界可生成范围：")
                    .append(String.format(" (%.2f, %.2f, %.2f)", pos.x, pos.y, pos.z)));
            return 0;
        }
        Vec2 rot = source.getRotation();
        float yaw = rot.y;
        float pitch = rot.x;

        GameType mode = GameType.SURVIVAL;
        boolean flying = false;
        if (source.getEntity() instanceof ServerPlayer exec) {
            mode = exec.gameMode.getGameModeForPlayer();
            flying = exec.getAbilities().flying;
        }
        if (maybeMode != null) {
            mode = maybeMode;
        }
        if (mode == GameType.SPECTATOR) {
            flying = true;
        } else if (mode.isSurvival()) {
            flying = false;
        }

        NpcFakePlayer player = null;
        try {
            GameProfile profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
            ClientInformation clientInfo = ClientInformation.createDefault();
            player = new NpcFakePlayer(server, level, profile, clientInfo);
            Connection conn = new NpcFakeClientConnection();
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            list.placeNewPlayer(conn, player, cookie);

            player.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, false);
            player.setHealth(20.0F);
            player.gameMode.changeGameModeForPlayer(mode);
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();

            FakePlayerManager.track(player);
            GameType finalMode = mode;
            source.sendSuccess(
                    () -> Component.literal("创建成功：假人 ").append(name).append("（模式：").append(finalMode.getName()).append("）"),
                    true);
            return 1;
        } catch (Exception e) {
            if (player != null) {
                try {
                    if (source.getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
                        source.getServer().getPlayerList().remove(player);
                    }
                    FakePlayerManager.untrack(player);
                } catch (Exception ignored) {
                }
            }
            String reason = e.getClass().getSimpleName();
            if (e.getMessage() != null && !e.getMessage().isBlank()) {
                reason += " - " + e.getMessage();
            }
            source.sendFailure(Component.literal("创建失败：生成假人时发生异常。原因：").append(reason));
            return 0;
        }
    }

    private static int kill(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "name");
        if ("all".equalsIgnoreCase(name)) {
            int removed = killAll(source);
            if (removed == 0) {
                source.sendFailure(Component.literal("移除失败：当前没有可移除的假人。"));
                return 0;
            }
            int finalRemoved = removed;
            source.sendSuccess(() -> Component.literal("已移除全部假人，共 ").append(String.valueOf(finalRemoved)).append(" 个。"), true);
            return 1;
        }
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(name);
        if (!(target instanceof NpcFakePlayer)) {
            source.sendFailure(Component.literal("移除失败：未找到名为 ").append(name).append(" 的本模组假人。"));
            return 0;
        }
        if (target.connection != null) {
            target.connection.disconnect(Component.literal("Removed by command"));
        }
        // For fake in-memory connections, force immediate cleanup from player list/world.
        if (source.getServer().getPlayerList().getPlayer(target.getUUID()) != null) {
            source.getServer().getPlayerList().remove(target);
        }
        FakePlayerManager.untrack(target);
        source.sendSuccess(() -> Component.literal("已移除假人：").append(name), true);
        return 1;
    }

    private static int killAll(CommandSourceStack source) {
        List<ServerPlayer> snapshot = new ArrayList<>(FakePlayerManager.all());
        int removed = 0;
        for (ServerPlayer player : snapshot) {
            if (!(player instanceof NpcFakePlayer)) {
                continue;
            }
            if (player.connection != null) {
                player.connection.disconnect(Component.literal("Removed by command"));
            }
            if (source.getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
                source.getServer().getPlayerList().remove(player);
            }
            FakePlayerManager.untrack(player);
            removed++;
        }
        return removed;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        var snapshot = new ArrayList<>(FakePlayerManager.all());
        if (snapshot.isEmpty()) {
            source.sendSuccess(() -> Component.literal("(no active fake players tracked)"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("Fake players: ");
        boolean first = true;
        for (ServerPlayer p : snapshot) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            sb.append(p.getGameProfile().name());
        }
        String msg = sb.toString();
        source.sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static boolean isValidName(String name) {
        if (name.isEmpty() || name.length() > SharedConstants.MAX_PLAYER_NAME_LENGTH) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            if (!allowedChar(name.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean allowedChar(char c) {
        if (c >= 'a' && c <= 'z') {
            return true;
        }
        if (c >= 'A' && c <= 'Z') {
            return true;
        }
        if (c >= '0' && c <= '9') {
            return true;
        }
        return c == '_';
    }

    private static CompletableFuture<Suggestions> suggestKillTargets(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        List<String> candidates = new ArrayList<>();
        candidates.add("all");
        for (ServerPlayer p : FakePlayerManager.all()) {
            candidates.add(p.getGameProfile().name());
        }
        String remaining = builder.getRemaining().toLowerCase();
        for (String candidate : candidates) {
            if (candidate.toLowerCase().startsWith(remaining)) {
                builder.suggest(candidate);
            }
        }
        return builder.buildFuture();
    }
}
