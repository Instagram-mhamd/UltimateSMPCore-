package com.ultimatesmp.sell;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;

public class SellManager {

    private final UltimateSMPCorePlugin plugin;
    private final Map<Material, Double> sellPrices = new EnumMap<>(Material.class);

    public SellManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        sellPrices.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("sell-prices");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material mat = Material.matchMaterial(key);
                if (mat != null) {
                    double price = section.getDouble(key, -1.0);
                    if (price > 0) sellPrices.put(mat, price);
                }
            }
        }
    }

    public double getUnitSellPrice(Material material) {
        if (material == null || material.isAir()) return -1.0;
        Double configured = sellPrices.get(material);
        if (configured != null && configured > 0) return configured;
        return plugin.getShopManager().getShopSellPrice(new ItemStack(material));
    }

    public double getUnitSellPrice(ItemStack item) {
        if (item == null || item.getType().isAir()) return -1.0;
        return getUnitSellPrice(item.getType());
    }

    public void sellHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            player.sendMessage(plugin.getMessage("sell-nothing"));
            return;
        }
        double unit = getUnitSellPrice(hand);
        if (unit <= 0) {
            player.sendMessage(plugin.getMessage("sell-nothing"));
            return;
        }
        int count = hand.getAmount();
        double total = unit * count;
        String itemName = TextUtil.getItemDisplayName(hand);
        player.getInventory().setItemInMainHand(null);

        plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), total);
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        player.sendMessage(plugin.getMessage("shop-sold")
                .replace("{amount}", String.valueOf(count))
                .replace("{item}", itemName)
                .replace("{symbol}", sym)
                .replace("{price}", NumberFormatter.format(total)));
    }

    public void sellAll(Player player) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        int soldCount = 0;
        double total = 0.0;

        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType().isAir()) continue;
            double unit = getUnitSellPrice(item);
            if (unit > 0) {
                soldCount += item.getAmount();
                total += unit * item.getAmount();
                player.getInventory().setItem(i, null);
            }
        }

        if (soldCount == 0 || total <= 0) {
            player.sendMessage(plugin.getMessage("sell-nothing"));
            return;
        }

        plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), total);
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        player.sendMessage(plugin.getMessage("sell-success")
                .replace("{count}", String.valueOf(soldCount))
                .replace("{symbol}", sym)
                .replace("{total}", NumberFormatter.format(total)));
    }
}
