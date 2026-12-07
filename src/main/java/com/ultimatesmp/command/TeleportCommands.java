package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class TeleportCommands implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public TeleportCommands(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }

        String name = command.getName().toLowerCase();
        switch (name) {
            case "rtp" -> plugin.getTeleportManager().randomTeleport(player);
            case "tpa" -> {
                if (args.length < 1) {
                    player.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /tpa <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null || !target.isOnline()) {
                    player.sendMessage(plugin.getMessage("player-not-found").replace("{player}", args[0]));
                    return true;
                }
                plugin.getTeleportManager().sendTpaRequest(player, target);
            }
            case "tpaccept" -> plugin.getTeleportManager().acceptTpa(player);
            case "tpdeny" -> plugin.getTeleportManager().denyTpa(player);
            case "setspawn" -> {
                if (!player.hasPermission("smpcore.admin")) {
                    player.sendMessage(plugin.getMessage("no-permission"));
                    return true;
                }
                plugin.getTeleportManager().setSpawn(player.getLocation());
                player.sendMessage(plugin.getMessage("spawn-set"));
            }
            case "spawn" -> plugin.getTeleportManager().teleportToSpawn(player);
            default -> {
            }
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("tpa") && args.length == 1) {
            String prefix = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> !n.equals(sender.getName()) && n.toLowerCase().startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
