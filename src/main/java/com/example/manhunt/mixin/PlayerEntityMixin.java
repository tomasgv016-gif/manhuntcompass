package com.example.manhunt.mixin;

import com.example.manhunt.CompassItems;
import com.example.manhunt.TrackerState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retira las brújulas marcadas justo antes de soltar el inventario. */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "dropInventory", at = @At("HEAD"))
    private void manhunt$keepCompass(CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        // Con keepInventory no se suelta nada y el juego ya copia el inventario
        if (player.getServerWorld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY)) return;

        TrackerState state = TrackerState.get(player.server);
        PlayerInventory inv = player.inventory;
        for (int i = 0; i < inv.size(); i++) {
            if (CompassItems.isTracker(inv.getStack(i))) {
                state.store(player.getUuid(), inv.removeStack(i));
            }
        }
        if (CompassItems.isTracker(inv.getCursorStack())) {
            state.store(player.getUuid(), inv.getCursorStack());
            inv.setCursorStack(ItemStack.EMPTY);
        }
    }
}
