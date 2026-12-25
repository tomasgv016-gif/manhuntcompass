package com.example.manhunt;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

import static net.minecraft.command.CommandSource.suggestMatching;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class ManhuntMod implements ModInitializer {
    public static final Identifier SYNC = new Identifier("manhuntcompass", "target");

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> dispatcher.register(
                literal("brujula").then(argument("target", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestMatching(ctx.getSource().getPlayerNames(), builder))
                        .executes(ctx -> track(ctx.getSource(),
                                StringArgumentType.getString(ctx, "target"))))));

        ServerTickEvents.END_SERVER_TICK.register(ManhuntMod::tick);
    }

    private static int track(ServerCommandSource source, String name) throws CommandSyntaxException {
        ServerPlayerEntity hunter = source.getPlayer();
        ServerPlayerEntity target = source.getMinecraftServer().getPlayerManager().getPlayer(name);
        if (target == null) {
            source.sendError(new LiteralText("El jugador '" + name + "' no existe o no está conectado."));
            return 0;
        }
        if (target == hunter) {
            source.sendError(new LiteralText("No puedes rastrearte a ti mismo."));
            return 0;
        }
        TrackerState.get(hunter.server).setTarget(hunter.getUuid(), target.getUuid());
        String targetName = target.getGameProfile().getName();
        CompassItems.giveOrUpdate(hunter, targetName);
        source.sendFeedback(new LiteralText("Ahora rastreas a " + targetName + "."), false);
        return 1;
    }

    private static String dimensionOf(ServerPlayerEntity player) {
        return player.getServerWorld().getRegistryKey().getValue().toString();
    }

    private static void tick(MinecraftServer server) {
        TrackerState state = TrackerState.get(server);

        // Se registra a todos cada tick: al cruzar un portal, la última
        // posición guardada en la dimensión de origen es la del portal.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isAlive() && !player.isSpectator()) {
                state.remember(player.getUuid(), dimensionOf(player), player.getBlockPos());
            }
        }

        if (server.getTicks() % 2 != 0) return;
        for (ServerPlayerEntity hunter : server.getPlayerManager().getPlayerList()) {
            UUID targetId = state.getTarget(hunter.getUuid());
            if (targetId != null && ServerPlayNetworking.canSend(hunter, SYNC)) {
                sync(server, state, hunter, targetId);
            }
        }
    }

    private static void sync(MinecraftServer server, TrackerState state,
                             ServerPlayerEntity hunter, UUID targetId) {
        String dimension = dimensionOf(hunter);
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetId);

        // En vivo si comparten dimensión; si no, el punto por donde salió
        boolean live = target != null && target.isAlive() && !target.isSpectator()
                && dimensionOf(target).equals(dimension);
        BlockPos pos = live ? target.getBlockPos() : state.lastPosition(targetId, dimension);

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(dimension);
        buf.writeBoolean(pos != null);
        if (pos != null) buf.writeBlockPos(pos);
        ServerPlayNetworking.send(hunter, SYNC, buf);
    }
}
