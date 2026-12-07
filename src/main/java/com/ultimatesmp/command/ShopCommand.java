package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.ShopCategory;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class ShopCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public ShopCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }
        if (args.length >= 1) {
            ShopCategory cat = plugin.getShopManager().getCategory(args[0]);
            if (cat != null) {
                plugin.getShopMenu().openCategoryMenu(player, cat);
                return true;
            }
        }
        plugin.getShopMenu().openMainMenu(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return plugin.getShopManager().getCategories().keySet().stream()
                    .filter(k -> k.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
