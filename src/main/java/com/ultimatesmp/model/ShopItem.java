package com.ultimatesmp.model;

import org.bukkit.Material;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

public class ShopItem {

    private final Material material;
    private final int slot;
    private final String displayName;
    private final double buyPrice;
    private final double sellPrice;
    private final EntityType spawnerType;

    public ShopItem(Material material, int slot, String displayName, double buyPrice, double sellPrice, EntityType spawnerType) {
        this.material = material;
        this.slot = slot;
        this.displayName = displayName;
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.spawnerType = spawnerType;
    }

    public Material getMaterial() {
        return material;
    }

    public int getSlot() {
        return slot;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getBuyPrice() {
        return buyPrice;
    }

    public double getSellPrice() {
        return sellPrice;
    }

    public EntityType getSpawnerType() {
        return spawnerType;
    }

    public ItemStack buildProductStack(int amount) {
        ItemStack stack = new ItemStack(material, Math.max(1, amount));
        if (material == Material.SPAWNER && spawnerType != null && stack.getItemMeta() instanceof BlockStateMeta meta) {
            if (meta.getBlockState() instanceof CreatureSpawner spawner) {
                spawner.setSpawnedType(spawnerType);
                meta.setBlockState(spawner);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
