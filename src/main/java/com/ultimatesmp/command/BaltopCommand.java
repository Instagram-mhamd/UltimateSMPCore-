package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.model.PlayerAccount;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class BaltopCommand implements CommandExecutor {

    private static final int[] TOP_SLOTS = {4, 12, 14, 19, 20, 21, 22, 23, 24, 25};
    private final UltimateSMPCorePlugin plugin;

    public BaltopCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        List<PlayerAccount> top = plugin.getEconomyManager().getTopAccounts(10);
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        if (!(sender instanceof Player player) || (args.length > 0 && args[0].equalsIgnoreCase("chat"))) {
            sender.sendMessage(TextUtil.color("&8&m------&r &6&lأغنى 10 لاعبين &8&m------"));
            for (int i = 0; i < top.size(); i++) {
                PlayerAccount acc = top.get(i);
                sender.sendMessage(TextUtil.color("&e#" + (i + 1) + " &f" + acc.getUsername()
                        + " &8- &a" + sym + NumberFormatter.format(acc.getBalance())));
            }
            return true;
        }

        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.BALTOP);
        Inventory inv = Bukkit.createInventory(holder, 36, TextUtil.color("&8&lأغنى 10 لاعبين | Baltop"));
        holder.setInventory(inv);

        ItemStack border = TextUtil.createFiller(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, border);

        for (int i = 0; i < top.size() && i < TOP_SLOTS.length; i++) {
            PlayerAccount acc = top.get(i);
            ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
            if (skull.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(acc.getUuid()));
                meta.displayName(TextUtil.color("&6#" + (i + 1) + " &f" + acc.getUsername()));
                meta.lore(TextUtil.colorList(List.of(
                        "&7الرصيد: &a" + sym + NumberFormatter.format(acc.getBalance()),
                        "&7الكامل: &f" + sym + NumberFormatter.formatExact(acc.getBalance())
                )));
                skull.setItemMeta(meta);
            }
            inv.setItem(TOP_SLOTS[i], skull);
        }

        player.openInventory(inv);
        return true;
    }
}
