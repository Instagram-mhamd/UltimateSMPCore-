package com.ultimatesmp.shop;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.model.ShopCategory;
import com.ultimatesmp.model.ShopItem;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ShopMenu {

    private final UltimateSMPCorePlugin plugin;

    public ShopMenu(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openMainMenu(Player player) {
        ShopManager shopManager = plugin.getShopManager();
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.SHOP_MAIN);
        Inventory inv = Bukkit.createInventory(holder, shopManager.getMainMenuSize(),
                TextUtil.color(shopManager.getMainMenuTitle()));
        holder.setInventory(inv);

        ItemStack border = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, border);
        }

        for (ShopCategory cat : shopManager.getCategories().values()) {
            if (cat.getSlot() >= 0 && cat.getSlot() < inv.getSize()) {
                inv.setItem(cat.getSlot(), TextUtil.createItem(cat.getIcon(), cat.getDisplayName(), cat.getLore()));
            }
        }

        double balance = plugin.getEconomyManager().getBalance(player.getUniqueId());
        inv.setItem(inv.getSize() - 5, TextUtil.createItem(
                Material.EMERALD,
                "&a&lرصيدك الحالي",
                List.of("&7الرصيد: &a" + plugin.getEconomyManager().formatWithSymbol(balance))
        ));
        player.openInventory(inv);
    }

    public void openCategoryMenu(Player player, ShopCategory category) {
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.SHOP_CATEGORY);
        holder.setCategoryId(category.getId());
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.color(category.getMenuTitle()));
        holder.setInventory(inv);

        ItemStack border = TextUtil.createFiller(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 9; i++) inv.setItem(i, border);
        for (int i = 45; i < 54; i++) inv.setItem(i, border);

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        for (ShopItem item : category.getItems()) {
            if (item.getSlot() < 0 || item.getSlot() >= 45) continue;

            ItemStack display = item.buildProductStack(1);
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                meta.displayName(TextUtil.color(item.getDisplayName()));
                List<String> lore = new ArrayList<>();
                lore.add("&8&m--------------------");
                if (item.getBuyPrice() > 0) {
                    lore.add("&7سعر الشراء (1x): &a" + sym + NumberFormatter.format(item.getBuyPrice()));
                    lore.add("&7سعر الستاك (64x): &a" + sym + NumberFormatter.format(item.getBuyPrice() * 64));
                } else {
                    lore.add("&cغير متاح للشراء");
                }
                if (item.getSellPrice() > 0) {
                    lore.add("&7سعر البيع (1x): &e" + sym + NumberFormatter.format(item.getSellPrice()));
                }
                lore.add("&8&m--------------------");
                if (item.getBuyPrice() > 0) {
                    lore.add("&a▸ كليك يسار: &fشراء 1");
                    lore.add("&a▸ Shift + يسار: &fشراء 64");
                }
                if (item.getSellPrice() > 0) {
                    lore.add("&e▸ كليك يمين: &fبيع 1");
                    lore.add("&e▸ Shift + يمين: &fبيع 64");
                }
                meta.lore(TextUtil.colorList(lore));
                display.setItemMeta(meta);
            }
            inv.setItem(item.getSlot(), display);
        }

        inv.setItem(45, TextUtil.createItem(Material.ARROW, "&c&lرجوع للأقسام", List.of("&7العودة إلى المتجر الرئيسي")));
        double balance = plugin.getEconomyManager().getBalance(player.getUniqueId());
        inv.setItem(49, TextUtil.createItem(Material.GOLD_INGOT,
                "&6&lرصيدك: &f" + plugin.getEconomyManager().formatWithSymbol(balance),
                List.of("&7استخدم /sell للبيع السريع")));

        player.openInventory(inv);
    }

    public void handleMainClick(Player player, int slot) {
        for (ShopCategory cat : plugin.getShopManager().getCategories().values()) {
            if (cat.getSlot() == slot) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
                openCategoryMenu(player, cat);
                return;
            }
        }
    }

    public void handleCategoryClick(Player player, MenuHolder holder, int slot, ClickType clickType) {
        if (slot == 45) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
            openMainMenu(player);
            return;
        }
        ShopCategory category = plugin.getShopManager().getCategory(holder.getCategoryId());
        if (category == null) return;

        ShopItem target = null;
        for (ShopItem item : category.getItems()) {
            if (item.getSlot() == slot) {
                target = item;
                break;
            }
        }
        if (target == null) return;

        boolean isBuy = clickType == ClickType.LEFT || clickType == ClickType.SHIFT_LEFT;
        boolean isSell = clickType == ClickType.RIGHT || clickType == ClickType.SHIFT_RIGHT;
        int amount = (clickType == ClickType.SHIFT_LEFT || clickType == ClickType.SHIFT_RIGHT) ? 64 : 1;

        if (isBuy) {
            processBuy(player, target, amount);
            openCategoryMenu(player, category);
        } else if (isSell) {
            processSell(player, target, amount);
            openCategoryMenu(player, category);
        }
    }

    private void processBuy(Player player, ShopItem item, int amount) {
        if (item.getBuyPrice() <= 0) return;

        int stackLimit = item.getMaterial().getMaxStackSize();
        int finalAmount = Math.min(amount, stackLimit == 1 && amount > 1 ? 16 : amount);
        double totalCost = item.getBuyPrice() * finalAmount;
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        if (!plugin.getEconomyManager().has(player.getUniqueId(), totalCost)) {
            player.sendMessage(plugin.getMessage("insufficient-funds")
                    .replace("{symbol}", sym)
                    .replace("{required}", NumberFormatter.format(totalCost)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return;
        }

        ItemStack toGive = (item.getMaterial() == Material.SPAWNER && item.getSpawnerType() != null)
                ? plugin.getSpawnerManager().createSpawnerItem(item.getSpawnerType(), 1, finalAmount)
                : item.buildProductStack(finalAmount);

        if (!hasInventorySpace(player, toGive)) {
            player.sendMessage(plugin.getMessage("shop-inventory-full"));
            return;
        }
        if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), player.getName(), totalCost)) {
            return;
        }

        Map<Integer, ItemStack> overflow = player.getInventory().addItem(toGive);
        overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
        player.sendMessage(plugin.getMessage("shop-bought")
                .replace("{amount}", String.valueOf(finalAmount))
                .replace("{item}", TextUtil.getItemDisplayName(toGive))
                .replace("{symbol}", sym)
                .replace("{price}", NumberFormatter.format(totalCost)));
    }

    private void processSell(Player player, ShopItem item, int maxAmount) {
        if (item.getSellPrice() <= 0) return;

        int found = countMaterial(player, item.getMaterial());
        if (found <= 0) {
            player.sendMessage(plugin.getMessage("shop-no-items"));
            return;
        }
        int toSell = Math.min(found, maxAmount);
        removeMaterial(player, item.getMaterial(), toSell);

        double earned = item.getSellPrice() * toSell;
        plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), earned);

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f);
        player.sendMessage(plugin.getMessage("shop-sold")
                .replace("{amount}", String.valueOf(toSell))
                .replace("{item}", item.getMaterial().name())
                .replace("{symbol}", sym)
                .replace("{price}", NumberFormatter.format(earned)));
    }

    private boolean hasInventorySpace(Player player, ItemStack item) {
        int remaining = item.getAmount();
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                remaining -= item.getMaxStackSize();
            } else if (slot.isSimilar(item)) {
                remaining -= (slot.getMaxStackSize() - slot.getAmount());
            }
            if (remaining <= 0) return true;
        }
        return false;
    }

    private int countMaterial(Player player, Material mat) {
        int count = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot != null && slot.getType() == mat) count += slot.getAmount();
        }
        return count;
    }

    private void removeMaterial(Player player, Material mat, int amount) {
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack slot = contents[i];
            if (slot != null && slot.getType() == mat) {
                int take = Math.min(remaining, slot.getAmount());
                slot.setAmount(slot.getAmount() - take);
                if (slot.getAmount() <= 0) player.getInventory().setItem(i, null);
                remaining -= take;
            }
        }
    }
}
