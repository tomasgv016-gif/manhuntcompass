package com.example.manhunt;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.LiteralText;

/** Creación e identificación de la brújula marcada. */
public final class CompassItems {
    private static final String TAG = "manhunt_compass";

    private CompassItems() {}

    public static boolean isTracker(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return stack.getItem() == Items.COMPASS && tag != null && tag.getBoolean(TAG);
    }

    public static boolean hasTracker(ServerPlayerEntity player) {
        PlayerInventory inv = player.inventory;
        for (int i = 0; i < inv.size(); i++) {
            if (isTracker(inv.getStack(i))) return true;
        }
        return isTracker(inv.getCursorStack());
    }

    /** Actualiza las brújulas marcadas; si no hay ninguna, entrega una. */
    public static void giveOrUpdate(ServerPlayerEntity player, String targetName) {
        LiteralText name = new LiteralText("Brújula: " + targetName);
        boolean found = false;
        PlayerInventory inv = player.inventory;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (isTracker(stack)) {
                stack.setCustomName(name);
                found = true;
            }
        }
        if (isTracker(inv.getCursorStack())) {
            inv.getCursorStack().setCustomName(name);
            found = true;
        }
        if (!found) {
            ItemStack compass = new ItemStack(Items.COMPASS);
            compass.getOrCreateTag().putBoolean(TAG, true);
            compass.setCustomName(name);
            give(player, compass);
        }
    }

    public static void give(ServerPlayerEntity player, ItemStack stack) {
        if (!player.inventory.insertStack(stack)) {
            player.dropItem(stack, false); // inventario lleno
        }
    }
}
