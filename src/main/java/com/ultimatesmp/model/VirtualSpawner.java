package com.ultimatesmp.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.EntityType;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public class VirtualSpawner {

    private final String locationKey;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;
    private final EntityType entityType;
    private int stackCount;
    private final UUID ownerUuid;
    private final Map<Material, Integer> virtualDrops = new EnumMap<>(Material.class);
    private UUID hologramEntityUuid;
    private boolean dirty;

    public VirtualSpawner(String locationKey, String worldName, int x, int y, int z,
                          EntityType entityType, int stackCount, UUID ownerUuid) {
        this.locationKey = locationKey;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.entityType = entityType;
        this.stackCount = Math.max(1, stackCount);
        this.ownerUuid = ownerUuid;
    }

    public static String keyOf(Location loc) {
        return loc.getWorld().getName() + ";" + loc.getBlockX() + ";" + loc.getBlockY() + ";" + loc.getBlockZ();
    }

    public String getLocationKey() {
        return locationKey;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public Location toLocation() {
        World world = Bukkit.getWorld(worldName);
        return world == null ? null : new Location(world, x, y, z);
    }

    public EntityType getEntityType() {
        return entityType;
    }

    public synchronized int getStackCount() {
        return stackCount;
    }

    public synchronized void setStackCount(int stackCount) {
        this.stackCount = Math.max(1, stackCount);
        this.dirty = true;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public synchronized Map<Material, Integer> getVirtualDrops() {
        return new EnumMap<>(virtualDrops);
    }

    public synchronized int getTotalStoredItems() {
        int total = 0;
        for (int qty : virtualDrops.values()) {
            total += qty;
        }
        return total;
    }

    public synchronized void addDrop(Material mat, int amount, int maxStorage) {
        if (mat == null || amount <= 0) return;
        int currentTotal = getTotalStoredItems();
        int room = Math.max(0, maxStorage - currentTotal);
        if (room <= 0) return;
        int toAdd = Math.min(amount, room);
        virtualDrops.merge(mat, toAdd, Integer::sum);
        this.dirty = true;
    }

    public synchronized void clearDrops() {
        virtualDrops.clear();
        this.dirty = true;
    }

    public synchronized void setDropAmount(Material mat, int amount) {
        if (amount <= 0) {
            virtualDrops.remove(mat);
        } else {
            virtualDrops.put(mat, amount);
        }
        this.dirty = true;
    }

    public synchronized String serializeDrops() {
        if (virtualDrops.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Material, Integer> entry : virtualDrops.entrySet()) {
            if (!sb.isEmpty()) sb.append(';');
            sb.append(entry.getKey().name()).append(':').append(entry.getValue());
        }
        return sb.toString();
    }

    public synchronized void deserializeDrops(String raw) {
        virtualDrops.clear();
        if (raw == null || raw.isEmpty()) return;
        for (String pair : raw.split(";")) {
            String[] kv = pair.split(":");
            if (kv.length != 2) continue;
            Material mat = Material.matchMaterial(kv[0]);
            if (mat == null) continue;
            try {
                int qty = Integer.parseInt(kv[1]);
                if (qty > 0) virtualDrops.put(mat, qty);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public UUID getHologramEntityUuid() {
        return hologramEntityUuid;
    }

    public void setHologramEntityUuid(UUID hologramEntityUuid) {
        this.hologramEntityUuid = hologramEntityUuid;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void setDirty(boolean dirty) {
        this.dirty = dirty;
    }
}
