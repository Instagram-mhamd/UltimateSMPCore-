package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.NumberFormatter;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class AuctionCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public AuctionCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }
        if (args.length == 0) {
            plugin.getAuctionGui().openBrowse(player, 0);
            return true;
        }
        if (args[0].equalsIgnoreCase("sell")) {
            if (args.length < 2) {
                player.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /ah sell <السعر> (مثال: /ah sell 10k)");
                return true;
            }
            double price = NumberFormatter.parse(args[1]);
            if (Double.isNaN(price) || price <= 0) {
                player.sendMessage(plugin.getMessage("invalid-amount"));
                return true;
            }
            plugin.getAuctionManager().listHandItem(player, price);
            return true;
        }
        if (args[0].equalsIgnoreCase("my")) {
            plugin.getAuctionGui().openMyListings(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("claims")) {
            plugin.getAuctionGui().openClaims(player);
            return true;
        }
        plugin.getAuctionGui().openBrowse(player, 0);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("sell", "my", "claims").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("sell")) {
            return List.of("1k", "10k", "50k", "100k", "1m");
        }
        return Collections.emptyList();
    }
}
