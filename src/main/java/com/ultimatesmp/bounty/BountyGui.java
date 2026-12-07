package com.ultimatesmp.bounty;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.model.BountyEntry;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;

public class BountyGui {

    private final UltimateSMPCorePlugin plugin;

    public BountyGui(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.BOUNTY_LIST);
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.color("&8&lقائمة المطلوبين | Bounties"));
        holder.setInventory(inv);

        List<BountyEntry> list = plugin.getBountyManager().getAllBountiesSorted();
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        for (int i = 0; i < Math.min(45, list.size()); i++) {
            BountyEntry entry = list.get(i);
            ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
            if (skull.getItemMeta() instanceof SkullMeta meta) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.getTargetUuid());
                meta.setOwningPlayer(offline);
                meta.displayName(TextUtil.color("&c&l" + entry.getTargetName()));
                meta.lore(TextUtil.colorList(List.of(
                        "&8&m--------------------",
                        "&7قيمة الجائزة: &a" + sym + NumberFormatter.format(entry.getAmount()),
                        "&7وضعها: &e" + entry.getLastSetterName(),
                        "&8&m--------------------",
                        "&7اقتل هذا اللاعب للحصول على الجائزة!"
                )));
                skull.setItemMeta(meta);
            }
            inv.setItem(i, skull);
        }

        ItemStack bar = TextUtil.createFiller(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) inv.setItem(i, bar);

        inv.setItem(49, TextUtil.createItem(
                Material.CROSSBOW,
                "&6&lوضع مكافأة جديدة",
                List.of("&7استخدم الأمر:", "&e/bounty set <اللاعب> <المبلغ>", "&7يدعم الاختصارات مثل &f10k &7و &f1.5m")
        ));

        player.openInventory(inv);
    }
}
