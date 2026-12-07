package com.ultimatesmp.spawner;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.VirtualSpawner;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class SpawnerManager {

    private final UltimateSMPCorePlugin plugin;
    private final Map<String, VirtualSpawner> spawners = new ConcurrentHashMap<>();
    private final NamespacedKey spawnerTypeKey;
    private final NamespacedKey spawnerStackKey;
    private final NamespacedKey hologramKey;

    public SpawnerManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
        this.spawnerTypeKey = new NamespacedKey(plugin, "smp_spawner_type");
        this.spawnerStackKey = new NamespacedKey(plugin, "smp_spawner_stack");
        this.hologramKey = new NamespacedKey(plugin, "smp_spawner_holo");
    }

    public void loadAll() {
        spawners.clear();
        spawners.putAll(plugin.getDatabase().loadAllSpawners());
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (VirtualSpawner spawner : spawners.values()) {
                Location loc = spawner.toLocation();
                if (loc != null && loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                    ensureHologram(spawner);
                }
            }
        });
    }

    public VirtualSpawner getSpawner(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        return spawners.get(VirtualSpawner.keyOf(loc));
    }

    public VirtualSpawner findNearbySameType(Location center, EntityType type, int radius) {
        if (center.getWorld() == null) return null;
        String worldName = center.getWorld().getName();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        for (VirtualSpawner spawner : spawners.values()) {
            if (!spawner.getWorldName().equals(worldName)) continue;
            if (spawner.getEntityType() != type) continue;
            if (Math.abs(spawner.getX() - cx) <= radius
                    && Math.abs(spawner.getY() - cy) <= radius
                    && Math.abs(spawner.getZ() - cz) <= radius) {
                return spawner;
            }
        }
        return null;
    }

    public void registerSpawner(VirtualSpawner spawner) {
        spawners.put(spawner.getLocationKey(), spawner);
        spawner.setDirty(true);
        plugin.getDatabase().saveSpawnersBatchAsync(List.of(spawner));
        ensureHologram(spawner);
    }

    public void removeSpawner(VirtualSpawner spawner) {
        spawners.remove(spawner.getLocationKey());
        removeHologram(spawner);
        plugin.getDatabase().deleteSpawnerAsync(spawner.getLocationKey());
    }

    public void generateVirtualLootTick() {
        int maxStorage = plugin.getConfig().getInt("spawners.max-virtual-storage", 10000);
        for (VirtualSpawner spawner : spawners.values()) {
            Location loc = spawner.toLocation();
            if (loc == null) continue;
            World world = loc.getWorld();
            if (!world.isChunkLoaded(spawner.getX() >> 4, spawner.getZ() >> 4)) continue;

            if (loc.getBlock().getType() != Material.SPAWNER) continue;
            ensureHologram(spawner);

            int stack = spawner.getStackCount();
            int baseYield = Math.max(1, (int) Math.ceil(stack * ThreadLocalRandom.current().nextDouble(0.7, 1.35)));
            generateDropsForEntity(spawner, spawner.getEntityType(), baseYield, maxStorage);
        }
    }

    private void generateDropsForEntity(VirtualSpawner spawner, EntityType type, int qty, int maxStorage) {
        switch (type) {
            case IRON_GOLEM -> {
                spawner.addDrop(Material.IRON_INGOT, qty * 3, maxStorage);
                spawner.addDrop(Material.POPPY, Math.max(1, qty / 2), maxStorage);
            }
            case ZOMBIE -> spawner.addDrop(Material.ROTTEN_FLESH, qty * 2, maxStorage);
            case SKELETON -> {
                spawner.addDrop(Material.BONE, qty, maxStorage);
                spawner.addDrop(Material.ARROW, qty, maxStorage);
            }
            case CREEPER -> spawner.addDrop(Material.GUNPOWDER, qty * 2, maxStorage);
            case BLAZE -> spawner.addDrop(Material.BLAZE_ROD, qty, maxStorage);
            case ENDERMAN -> spawner.addDrop(Material.ENDER_PEARL, qty, maxStorage);
            case SPIDER -> {
                spawner.addDrop(Material.STRING, qty * 2, maxStorage);
                spawner.addDrop(Material.SPIDER_EYE, Math.max(1, qty / 2), maxStorage);
            }
            case SLIME -> spawner.addDrop(Material.SLIME_BALL, qty * 2, maxStorage);
            case COW -> {
                spawner.addDrop(Material.BEEF, qty * 2, maxStorage);
                spawner.addDrop(Material.LEATHER, qty, maxStorage);
            }
            case PIG -> spawner.addDrop(Material.PORKCHOP, qty * 2, maxStorage);
            case SHEEP -> {
                spawner.addDrop(Material.MUTTON, qty * 2, maxStorage);
                spawner.addDrop(Material.WHITE_WOOL, qty, maxStorage);
            }
            default -> spawner.addDrop(Material.ROTTEN_FLESH, qty, maxStorage);
        }
    }

    public void ensureHologram(VirtualSpawner spawner) {
        Location loc = spawner.toLocation();
        if (loc == null) return;
        Location holoLoc = loc.clone().add(0.5, 1.45, 0.5);

        String format = plugin.getConfig().getString("spawners.hologram-format", "&#F59E0B&l{count}x &f{type} Spawner")
                .replace("{count}", String.valueOf(spawner.getStackCount()))
                .replace("{type}", TextUtil.prettifyEnum(spawner.getEntityType().name()));

        TextDisplay display = null;
        if (spawner.getHologramEntityUuid() != null) {
            Entity existing = Bukkit.getEntity(spawner.getHologramEntityUuid());
            if (existing instanceof TextDisplay td && !existing.isDead()) {
                display = td;
            }
        }

        if (display == null) {
            // Cleanup orphaned holograms at the exact same spot
            for (Entity nearby : holoLoc.getWorld().getNearbyEntities(holoLoc, 0.6, 0.6, 0.6)) {
                if (nearby instanceof TextDisplay td && td.getPersistentDataContainer().has(hologramKey, PersistentDataType.BYTE)) {
                    td.remove();
                }
            }
            display = holoLoc.getWorld().spawn(holoLoc, TextDisplay.class, entity -> {
                entity.setBillboard(Display.Billboard.CENTER);
                entity.setShadowed(true);
                entity.setDefaultBackground(false);
                entity.setBackgroundColor(Color.fromARGB(140, 15, 23, 42));
                entity.setPersistent(false);
                entity.getPersistentDataContainer().set(hologramKey, PersistentDataType.BYTE, (byte) 1);
            });
            spawner.setHologramEntityUuid(display.getUniqueId());
        }

        display.text(TextUtil.color(format));
    }

    public void removeHologram(VirtualSpawner spawner) {
        if (spawner.getHologramEntityUuid() != null) {
            Entity entity = Bukkit.getEntity(spawner.getHologramEntityUuid());
            if (entity != null) {
                entity.remove();
            }
            spawner.setHologramEntityUuid(null);
        }
    }

    public void removeAllHolograms() {
        for (VirtualSpawner spawner : spawners.values()) {
            removeHologram(spawner);
        }
    }

    public ItemStack createSpawnerItem(EntityType type, int stackCount, int itemAmount) {
        ItemStack stack = new ItemStack(Material.SPAWNER, Math.max(1, itemAmount));
        ItemMeta rawMeta = stack.getItemMeta();
        if (rawMeta instanceof BlockStateMeta meta) {
            if (meta.getBlockState() instanceof CreatureSpawner cs) {
                cs.setSpawnedType(type);
                meta.setBlockState(cs);
            }
            String niceType = TextUtil.prettifyEnum(type.name());
            meta.displayName(TextUtil.color("&#F59E0B&l" + stackCount + "x &f" + niceType + " Spawner"));
            meta.lore(TextUtil.colorList(List.of(
                    "&7النوع: &e" + niceType,
                    "&7العدد المدمج: &a" + stackCount + "x",
                    "&8ضعه بجانب سبونر مشابه للدمج التلقائي"
            )));
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(spawnerTypeKey, PersistentDataType.STRING, type.name());
            pdc.set(spawnerStackKey, PersistentDataType.INTEGER, Math.max(1, stackCount));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public EntityType extractEntityType(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String rawType = meta.getPersistentDataContainer().get(spawnerTypeKey, PersistentDataType.STRING);
            if (rawType != null) {
                try {
                    return EntityType.valueOf(rawType);
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (meta instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof CreatureSpawner cs) {
                return cs.getSpawnedType();
            }
        }
        return EntityType.PIG;
    }

    public int extractStackCount(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) return 1;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return 1;
        Integer stored = meta.getPersistentDataContainer().get(spawnerStackKey, PersistentDataType.INTEGER);
        return stored != null && stored > 0 ? stored : 1;
    }

    public void flushDirtyAsync() {
        List<VirtualSpawner> dirty = new ArrayList<>();
        for (VirtualSpawner s : spawners.values()) {
            if (s.isDirty()) dirty.add(s);
        }
        if (!dirty.isEmpty()) plugin.getDatabase().saveSpawnersBatchAsync(dirty);
    }

    public void flushDirtySync() {
        List<VirtualSpawner> dirty = new ArrayList<>();
        for (VirtualSpawner s : spawners.values()) {
            if (s.isDirty()) dirty.add(s);
        }
        if (!dirty.isEmpty()) plugin.getDatabase().saveSpawnersBatchSync(dirty);
    }
}
