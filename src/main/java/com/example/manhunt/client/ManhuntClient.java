package com.example.manhunt.client;

import com.example.manhunt.CompassItems;
import com.example.manhunt.ManhuntMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

public class ManhuntClient implements ClientModInitializer {
    private static String dimension;
    private static BlockPos target;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ManhuntMod.SYNC, (client, handler, buf, sender) -> {
            String dim = buf.readString(256);
            BlockPos pos = buf.readBoolean() ? buf.readBlockPos() : null;
            client.execute(() -> {
                dimension = dim;
                target = pos;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            dimension = null;
            target = null;
        });
        registerNeedle();
    }

    /** Sustituye el predicado "angle", delegando en vanilla para las brújulas normales. */
    private static void registerNeedle() {
        Identifier id = new Identifier("angle");
        ModelPredicateProvider vanilla = ModelPredicateProviderRegistry.get(Items.COMPASS, id);

        FabricModelPredicateProviderRegistry.register(Items.COMPASS, id, (stack, world, entity) -> {
            if (!CompassItems.isTracker(stack)) {
                return vanilla.call(stack, world, entity);
            }
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.world == null || client.player == null) return 0.0F;

            // Sin datos para esta dimensión, la aguja gira
            boolean valid = target != null
                    && client.world.getRegistryKey().getValue().toString().equals(dimension);
            if (!valid || (entity != null && entity != client.player)) {
                return (client.world.getTime() % 32L) / 32.0F;
            }
            double dx = target.getX() + 0.5 - client.player.getX();
            double dz = target.getZ() + 0.5 - client.player.getZ();
            double toTarget = Math.atan2(dz, dx) / (Math.PI * 2.0);
            double facing = client.player.yaw / 360.0;
            return MathHelper.floorMod((float) (0.5 - (facing - 0.25 - toTarget)), 1.0F);
        });
    }
}
