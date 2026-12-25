package com.example.manhunt;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Datos guardados con el mundo: sobreviven a reinicios del servidor. */
public class TrackerState extends PersistentState {
    private static final String ID = "manhuntcompass";

    /** cazador -> objetivo */
    private final Map<UUID, UUID> targets = new HashMap<>();
    /** jugador -> (dimensión -> última posición en ella) */
    private final Map<UUID, Map<String, BlockPos>> lastPositions = new HashMap<>();
    /** brújulas retiradas al morir, pendientes de devolver */
    private final Map<UUID, List<CompoundTag>> pending = new HashMap<>();

    public TrackerState() {
        super(ID);
    }

    public static TrackerState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TrackerState::new, ID);
    }

    public void setTarget(UUID hunter, UUID target) {
        targets.put(hunter, target);
        markDirty();
    }

    public UUID getTarget(UUID hunter) {
        return targets.get(hunter);
    }

    public void remember(UUID player, String dimension, BlockPos pos) {
        Map<String, BlockPos> byDim = lastPositions.computeIfAbsent(player, k -> new HashMap<>());
        if (!pos.equals(byDim.put(dimension, pos.toImmutable()))) markDirty();
    }

    public BlockPos lastPosition(UUID player, String dimension) {
        Map<String, BlockPos> byDim = lastPositions.get(player);
        return byDim == null ? null : byDim.get(dimension);
    }

    public void store(UUID player, ItemStack stack) {
        pending.computeIfAbsent(player, k -> new ArrayList<>()).add(stack.toTag(new CompoundTag()));
        markDirty();
    }

    public List<ItemStack> takeStored(UUID player) {
        List<ItemStack> stacks = new ArrayList<>();
        List<CompoundTag> tags = pending.remove(player);
        if (tags != null) {
            for (CompoundTag tag : tags) stacks.add(ItemStack.fromTag(tag));
            markDirty();
        }
        return stacks;
    }

    @Override
    public void fromTag(CompoundTag root) {
        CompoundTag t = root.getCompound("targets");
        for (String key : t.getKeys()) targets.put(UUID.fromString(key), t.getUuid(key));

        CompoundTag p = root.getCompound("positions");
        for (String player : p.getKeys()) {
            CompoundTag dims = p.getCompound(player);
            Map<String, BlockPos> byDim = new HashMap<>();
            for (String dim : dims.getKeys()) byDim.put(dim, BlockPos.fromLong(dims.getLong(dim)));
            lastPositions.put(UUID.fromString(player), byDim);
        }

        CompoundTag s = root.getCompound("pending");
        for (String player : s.getKeys()) {
            ListTag list = s.getList(player, 10); // 10 = CompoundTag
            List<CompoundTag> stacks = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) stacks.add(list.getCompound(i));
            pending.put(UUID.fromString(player), stacks);
        }
    }

    @Override
    public CompoundTag toTag(CompoundTag root) {
        CompoundTag t = new CompoundTag();
        targets.forEach((hunter, target) -> t.putUuid(hunter.toString(), target));
        root.put("targets", t);

        CompoundTag p = new CompoundTag();
        lastPositions.forEach((player, byDim) -> {
            CompoundTag dims = new CompoundTag();
            byDim.forEach((dim, pos) -> dims.putLong(dim, pos.asLong()));
            p.put(player.toString(), dims);
        });
        root.put("positions", p);

        CompoundTag s = new CompoundTag();
        pending.forEach((player, stacks) -> {
            ListTag list = new ListTag();
            list.addAll(stacks);
            s.put(player.toString(), list);
        });
        root.put("pending", s);
        return root;
    }
}
