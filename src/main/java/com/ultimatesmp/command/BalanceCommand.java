package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.NumberFormatter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class BalanceCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public BalanceCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(plugin.getMessage("player-only"));
                return true;
            }
            double bal = plugin.getEconomyManager().getBalance(player.getUniqueId());
            player.sendMessage(plugin.getMessage("balance-self")
                    .replace("{symbol}", sym)
                    .replace("{balance}", NumberFormatter.format(bal))
                    .replace("{exact}", NumberFormatter.formatExact(bal)));
            return true;
        }

        String targetName = args[0];
        Player online = Bukkit.getPlayerExact(targetName);
        if (online != null) {
            double bal = plugin.getEconomyManager().getBalance(online.getUniqueId());
            sender.sendMessage(plugin.getMessage("balance-other")
                    .replace("{player}", online.getName())
                    .replace("{symbol}", sym)
                    .replace("{balance}", NumberFormatter.format(bal))
                    .replace("{exact}", NumberFormatter.formatExact(bal)));
            return true;
        }

        UUID uuid = plugin.getEconomyManager().findUuidByName(targetName);
        if (uuid == null) {
            OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(targetName);
            if (offline == null || !plugin.getEconomyManager().hasAccount(offline.getUniqueId())) {
                sender.sendMessage(plugin.getMessage("player-not-found").replace("{player}", targetName));
                return true;
            }
            uuid = offline.getUniqueId();
        }
        double bal = plugin.getEconomyManager().getBalance(uuid);
        sender.sendMessage(plugin.getMessage("balance-other")
                .replace("{player}", targetName)
                .replace("{symbol}", sym)
                .replace("{balance}", NumberFormatter.format(bal))
                .replace("{exact}", NumberFormatter.formatExact(bal)));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
