package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.NumberFormatter;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class PayCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public PayCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /pay <player> <amount>");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || !target.isOnline()) {
            player.sendMessage(plugin.getMessage("player-not-found").replace("{player}", args[0]));
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(plugin.getMessage("pay-self"));
            return true;
        }

        double amount = NumberFormatter.parse(args[1]);
        double minPay = plugin.getConfig().getDouble("economy.min-pay-amount", 1.0);
        if (Double.isNaN(amount) || amount < minPay) {
            player.sendMessage(plugin.getMessage("invalid-amount"));
            return true;
        }

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        if (!plugin.getEconomyManager().transfer(player.getUniqueId(), player.getName(), target.getUniqueId(), target.getName(), amount)) {
            player.sendMessage(plugin.getMessage("insufficient-funds")
                    .replace("{symbol}", sym)
                    .replace("{required}", NumberFormatter.format(amount)));
            return true;
        }

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
        target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f);

        player.sendMessage(plugin.getMessage("pay-sent")
                .replace("{symbol}", sym)
                .replace("{amount}", NumberFormatter.format(amount))
                .replace("{player}", target.getName()));
        target.sendMessage(plugin.getMessage("pay-received")
                .replace("{symbol}", sym)
                .replace("{amount}", NumberFormatter.format(amount))
                .replace("{player}", player.getName()));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> !n.equals(sender.getName()) && n.toLowerCase().startsWith(prefix))
                    .toList();
        }
        if (args.length == 2) {
            return List.of("500", "5k", "50k", "1m", "10m");
        }
        return Collections.emptyList();
    }
}
