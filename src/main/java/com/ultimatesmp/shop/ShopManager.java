package com.ultimatesmp.shop;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.ShopCategory;
import com.ultimatesmp.model.ShopItem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ShopManager {

    private final UltimateSMPCorePlugin plugin;
    private final Map<String, ShopCategory> categories = new LinkedHashMap<>();
    private final Map<Material, Double> shopSellPrices = new EnumMap<>(Material.class);
    private String mainMenuTitle = "&8&lالمتجر الرئيسي | UltimateSMP";
    private int mainMenuSize = 45;

    public ShopManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        categories.clear();
        shopSellPrices.clear();

        File file = new File(plugin.getDataFolder(), "shops.yml");
        if (!file.exists()) {
            plugin.saveResource("shops.yml", false);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        mainMenuTitle = config.getString("main-menu.title", "&8&lالمتجر الرئيسي | UltimateSMP");
        mainMenuSize = config.getInt("main-menu.size", 45);
        if (mainMenuSize % 9 != 0 || mainMenuSize < 27 || mainMenuSize > 54) {
            mainMenuSize = 45;
        }

        ConfigurationSection catSection = config.getConfigurationSection("categories");
        if (catSection == null) return;

        for (String key : catSection.getKeys(false)) {
            ConfigurationSection sec = catSection.getConfigurationSection(key);
            if (sec == null) continue;

            int slot = sec.getInt("slot", 0);
            Material icon = Material.matchMaterial(sec.getString("icon", "CHEST"));
            if (icon == null) icon = Material.CHEST;

            ShopCategory category = new ShopCategory(
                    key.toLowerCase(Locale.ROOT),
                    slot,
                    icon,
                    sec.getString("name", "&f" + key),
                    sec.getString("title", "&8" + key),
                    sec.getStringList("lore")
            );

            for (Map<?, ?> map : sec.getMapList("items")) {
                Object matObj = map.get("material");
                if (matObj == null) continue;
                Material mat = Material.matchMaterial(String.valueOf(matObj));
                if (mat == null) continue;

                int itemSlot = map.containsKey("slot") ? ((Number) map.get("slot")).intValue() : 0;
                String itemName = map.containsKey("name") ? String.valueOf(map.get("name")) : "&f" + mat.name();
                double buyPrice = map.containsKey("buy-price") ? ((Number) map.get("buy-price")).doubleValue() : -1.0;
                double sellPrice = map.containsKey("sell-price") ? ((Number) map.get("sell-price")).doubleValue() : -1.0;

                EntityType spawnerType = null;
                if (map.containsKey("spawner-type")) {
                    try {
                        spawnerType = EntityType.valueOf(String.valueOf(map.get("spawner-type")).toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                category.addItem(new ShopItem(mat, itemSlot, itemName, buyPrice, sellPrice, spawnerType));
                if (sellPrice > 0 && mat != Material.SPAWNER) {
                    shopSellPrices.putIfAbsent(mat, sellPrice);
                }
            }
            categories.put(category.getId(), category);
        }
    }

    public Map<String, ShopCategory> getCategories() {
        return Collections.unmodifiableMap(categories);
    }

    public ShopCategory getCategory(String id) {
        return id == null ? null : categories.get(id.toLowerCase(Locale.ROOT));
    }

    public String getMainMenuTitle() {
        return mainMenuTitle;
    }

    public int getMainMenuSize() {
        return mainMenuSize;
    }

    public double getShopSellPrice(ItemStack item) {
        if (item == null || item.getType().isAir()) return -1.0;
        return shopSellPrices.getOrDefault(item.getType(), -1.0);
    }
}
