package com.ultimatesmp.gui;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

public class GuiListener implements Listener {

    private final UltimateSMPCorePlugin plugin;

    public GuiListener(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getEconomyManager().getOrCreateAccount(player);
        plugin.getHudManager().updateTablist(player);
        plugin.getHudManager().updateScoreboard(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getHudManager().removePlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MenuHolder holder)) return;

        MenuHolder.MenuType type = holder.getType();
        int rawSlot = event.getRawSlot();

        if (type == MenuHolder.MenuType.SELL_GUI) {
            if (event.getClick() == ClickType.DOUBLE_CLICK) {
                event.setCancelled(true);
                return;
            }
            if (rawSlot >= 45 && rawSlot < 54) {
                event.setCancelled(true);
                plugin.getSellGui().handleControlClick(player, rawSlot);
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getSellGui().refreshEstimate(top));
            return;
        }

        event.setCancelled(true);
        if (rawSlot < 0 || rawSlot >= top.getSize()) return;

        switch (type) {
            case SHOP_MAIN -> plugin.getShopMenu().handleMainClick(player, rawSlot);
            case SHOP_CATEGORY -> plugin.getShopMenu().handleCategoryClick(player, holder, rawSlot, event.getClick());
            case AUCTION_BROWSE, AUCTION_MY_LISTINGS, AUCTION_CLAIMS ->
                    plugin.getAuctionGui().handleClick(player, holder, top, rawSlot);
            case SPAWNER_STORAGE -> plugin.getSpawnerGui().handleClick(player, holder, top, rawSlot);
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MenuHolder holder)) return;

        if (holder.getType() == MenuHolder.MenuType.SELL_GUI) {
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= 45 && rawSlot < 54) {
                    event.setCancelled(true);
                    return;
                }
            }
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getSellGui().refreshEstimate(top));
            return;
        }

        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < top.getSize()) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        Inventory top = event.getInventory();
        if (!(top.getHolder() instanceof MenuHolder holder)) return;

        if (holder.getType() == MenuHolder.MenuType.SELL_GUI) {
            plugin.getSellGui().handleClose(player, top);
        }
    }
}
