package com.example.manhunt.mixin;

import com.example.manhunt.CompassItems;
import com.example.manhunt.TrackerState;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Devuelve las brújulas al reaparecer. */
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {
    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void manhunt$restoreCompass(ServerPlayerEntity oldPlayer, boolean alive, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        for (ItemStack stack : TrackerState.get(player.server).takeStored(player.getUuid())) {
            CompassItems.give(player, stack);
        }
    }
}
