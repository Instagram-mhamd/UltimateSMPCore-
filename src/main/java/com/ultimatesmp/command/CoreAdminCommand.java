package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CoreAdminCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public CoreAdminCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("smpcore.admin")) {
            sender.sendMessage(plugin.getMessage("no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(plugin.getRawPrefix() + "§e/smpcore <reload|clearlag|spawner give <player> <type> <stack>>");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            plugin.reloadAll();
            sender.sendMessage(plugin.getMessage("reload-success"));
            return true;
        }

        if (args[0].equalsIgnoreCase("clearlag")) {
            int removed = plugin.getClearLagManager().clearItemsNow();
            sender.sendMessage(plugin.getRawPrefix() + "§aتم تنفيذ ClearLag وحذف §e" + removed + " §aغرض.");
            return true;
        }

        if (args[0].equalsIgnoreCase("spawner") && args.length >= 5 && args[1].equalsIgnoreCase("give")) {
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                sender.sendMessage(plugin.getMessage("player-not-found").replace("{player}", args[2]));
                return true;
            }
            EntityType type;
            try {
                type = EntityType.valueOf(args[3].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                sender.sendMessage(plugin.getRawPrefix() + "§cنوع السبونر غير صالح: " + args[3]);
                return true;
            }
            int stackCount;
            try {
                stackCount = Math.max(1, Integer.parseInt(args[4]));
            } catch (NumberFormatException ex) {
                sender.sendMessage(plugin.getMessage("invalid-amount"));
                return true;
            }
            ItemStack spawnerItem = plugin.getSpawnerManager().createSpawnerItem(type, stackCount, 1);
            target.getInventory().addItem(spawnerItem);
            sender.sendMessage(plugin.getRawPrefix() + "§aتم إعطاء §e" + stackCount + "x " + type.name() + " §aإلى §f" + target.getName());
            return true;
        }

        sender.sendMessage(plugin.getRawPrefix() + "§e/smpcore <reload|clearlag|spawner give <player> <type> <stack>>");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("smpcore.admin")) return Collections.emptyList();
        if (args.length == 1) {
            return List.of("reload", "clearlag", "spawner").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("spawner")) {
            return List.of("give");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("spawner")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("spawner")) {
            String p = args[3].toUpperCase(Locale.ROOT);
            return Arrays.stream(EntityType.values())
                    .filter(EntityType::isSpawnable)
                    .map(Enum::name)
                    .filter(n -> n.startsWith(p))
                    .limit(15)
                    .toList();
        }
        if (args.length == 5 && args[0].equalsIgnoreCase("spawner")) {
            return List.of("1", "10", "50", "100");
        }
        return Collections.emptyList();
    }
}
