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

public class EcoCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public EcoCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("smpcore.admin")) {
            sender.sendMessage(plugin.getMessage("no-permission"));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /eco <give|take|set> <player> <amount>");
            return true;
        }

        String action = args[0].toLowerCase();
        String targetName = args[1];
        double amount = NumberFormatter.parse(args[2]);
        if (Double.isNaN(amount) || amount < 0) {
            sender.sendMessage(plugin.getMessage("invalid-amount"));
            return true;
        }

        UUID targetUuid = null;
        String resolvedName = targetName;
        Player online = Bukkit.getPlayerExact(targetName);
        if (online != null) {
            targetUuid = online.getUniqueId();
            resolvedName = online.getName();
        } else {
            UUID cached = plugin.getEconomyManager().findUuidByName(targetName);
            if (cached != null) {
                targetUuid = cached;
            } else {
                OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(targetName);
                if (offline != null) {
                    targetUuid = offline.getUniqueId();
                    if (offline.getName() != null) resolvedName = offline.getName();
                }
            }
        }

        if (targetUuid == null) {
            sender.sendMessage(plugin.getMessage("player-not-found").replace("{player}", targetName));
            return true;
        }

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        switch (action) {
            case "give" -> {
                plugin.getEconomyManager().deposit(targetUuid, resolvedName, amount);
                double newBal = plugin.getEconomyManager().getBalance(targetUuid);
                sender.sendMessage(plugin.getMessage("eco-give")
                        .replace("{symbol}", sym)
                        .replace("{amount}", NumberFormatter.format(amount))
                        .replace("{player}", resolvedName)
                        .replace("{balance}", NumberFormatter.format(newBal)));
            }
            case "take" -> {
                double current = plugin.getEconomyManager().getBalance(targetUuid);
                double toTake = Math.min(current, amount);
                plugin.getEconomyManager().withdraw(targetUuid, resolvedName, toTake);
                double newBal = plugin.getEconomyManager().getBalance(targetUuid);
                sender.sendMessage(plugin.getMessage("eco-take")
                        .replace("{symbol}", sym)
                        .replace("{amount}", NumberFormatter.format(toTake))
                        .replace("{player}", resolvedName)
                        .replace("{balance}", NumberFormatter.format(newBal)));
            }
            case "set" -> {
                plugin.getEconomyManager().setBalance(targetUuid, resolvedName, amount);
                double newBal = plugin.getEconomyManager().getBalance(targetUuid);
                sender.sendMessage(plugin.getMessage("eco-set")
                        .replace("{symbol}", sym)
                        .replace("{player}", resolvedName)
                        .replace("{balance}", NumberFormatter.format(newBal)));
            }
            default -> sender.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /eco <give|take|set> <player> <amount>");
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("smpcore.admin")) return Collections.emptyList();
        if (args.length == 1) {
            return List.of("give", "take", "set").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2) {
            String prefix = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase().startsWith(prefix)).toList();
        }
        if (args.length == 3) return List.of("1k", "10k", "100k", "1m", "10m");
        return Collections.emptyList();
    }
}
