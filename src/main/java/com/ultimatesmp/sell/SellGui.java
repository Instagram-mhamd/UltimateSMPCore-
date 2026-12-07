package com.ultimatesmp.sell;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SellGui {

    public static final int CONFIRM_SLOT = 49;
    public static final int CANCEL_SLOT = 45;
    private final UltimateSMPCorePlugin plugin;
    private final Map<UUID, Boolean> cancelledSessions = new ConcurrentHashMap<>();

    public SellGui(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        cancelledSessions.remove(player.getUniqueId());
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.SELL_GUI);
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.color("&8&lالبيع السريع | SellGUI"));
        holder.setInventory(inv);

        ItemStack filler = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) inv.setItem(i, filler);

        inv.setItem(CANCEL_SLOT, TextUtil.createItem(Material.RED_CONCRETE,
                "&c&lإلغاء وإرجاع الأغراض", List.of("&7اضغط لإلغاء البيع")));

        updateConfirmButton(inv, 0.0, 0);
        player.openInventory(inv);
    }

    public void updateConfirmButton(Inventory inv, double total, int count) {
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        inv.setItem(CONFIRM_SLOT, TextUtil.createItem(
                Material.EMERALD_BLOCK,
                "&a&lتأكيد البيع | Confirm Sale",
                List.of(
                        "&7ضع الأغراض في الخانات بالأعلى",
                        "&7الإجمالي: &a" + sym + NumberFormatter.format(total),
                        "&7الكمية: &e" + count,
                        "",
                        "&eاضغط هنا أو أغلق الواجهة للبيع!"
                )
        ));
    }

    public void refreshEstimate(Inventory inv) {
        double total = 0.0;
        int count = 0;
        for (int i = 0; i < 45; i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            double unit = plugin.getSellManager().getUnitSellPrice(item);
            if (unit > 0) {
                total += unit * item.getAmount();
                count += item.getAmount();
            }
        }
        updateConfirmButton(inv, total, count);
    }

    public void handleControlClick(Player player, int slot) {
        if (slot == CANCEL_SLOT) {
            cancelledSessions.put(player.getUniqueId(), true);
            player.closeInventory();
        } else if (slot == CONFIRM_SLOT) {
            player.closeInventory();
        }
    }

    public void handleClose(Player player, Inventory inv) {
        boolean cancelled = Boolean.TRUE.equals(cancelledSessions.remove(player.getUniqueId()));
        List<ItemStack> toReturn = new ArrayList<>();
        double totalEarned = 0.0;
        int soldCount = 0;

        for (int i = 0; i < 45; i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            inv.setItem(i, null);

            if (cancelled) {
                toReturn.add(item);
                continue;
            }
            double unit = plugin.getSellManager().getUnitSellPrice(item);
            if (unit > 0) {
                totalEarned += unit * item.getAmount();
                soldCount += item.getAmount();
            } else {
                toReturn.add(item);
            }
        }

        if (!toReturn.isEmpty()) {
            for (ItemStack item : toReturn) {
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
                overflow.values().forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
            }
            if (!cancelled) {
                player.sendMessage(plugin.getMessage("sell-returned").replace("{count}", String.valueOf(toReturn.size())));
            }
        }

        if (!cancelled && soldCount > 0 && totalEarned > 0) {
            plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), totalEarned);
            String sym = plugin.getEconomyManager().getCurrencySymbol();
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
            player.sendMessage(plugin.getMessage("sell-success")
                    .replace("{count}", String.valueOf(soldCount))
                    .replace("{symbol}", sym)
                    .replace("{total}", NumberFormatter.format(totalEarned)));
        }
    }
}
