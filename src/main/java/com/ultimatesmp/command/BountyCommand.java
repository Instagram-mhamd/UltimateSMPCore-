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

public class BountyCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public BountyCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }

        if (args.length == 0) {
            plugin.getBountyGui().open(player);
            return true;
        }

        if (args[0].equalsIgnoreCase("set")) {
            if (args.length < 3) {
                player.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /bounty set <player> <amount>");
                return true;
            }
            OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                UUID cached = plugin.getEconomyManager().findUuidByName(args[1]);
                if (cached != null) target = Bukkit.getOfflinePlayer(cached);
                else target = Bukkit.getOfflinePlayerIfCached(args[1]);
            }
            if (target == null) {
                player.sendMessage(plugin.getMessage("player-not-found").replace("{player}", args[1]));
                return true;
            }

            double amount = NumberFormatter.parse(args[2]);
            if (Double.isNaN(amount) || amount <= 0) {
                player.sendMessage(plugin.getMessage("invalid-amount"));
                return true;
            }
            plugin.getBountyManager().placeBounty(player, target, amount);
            return true;
        }

        plugin.getBountyGui().open(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("set").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            String prefix = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> !n.equals(sender.getName()) && n.toLowerCase().startsWith(prefix))
                    .toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            return List.of("1k", "10k", "50k", "100k", "1m");
        }
        return Collections.emptyList();
    }
}
