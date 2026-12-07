package com.ultimatesmp.command;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class SellCommand implements CommandExecutor, TabCompleter {

    private final UltimateSMPCorePlugin plugin;

    public SellCommand(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessage("player-only"));
            return true;
        }
        if (command.getName().equalsIgnoreCase("sellgui") || args.length == 0 || args[0].equalsIgnoreCase("gui")) {
            plugin.getSellGui().open(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("hand")) {
            plugin.getSellManager().sellHand(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("all")) {
            plugin.getSellManager().sellAll(player);
            return true;
        }
        player.sendMessage(plugin.getRawPrefix() + "§eالاستخدام: /sell <gui|hand|all>");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("sell") && args.length == 1) {
            return List.of("gui", "hand", "all").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return Collections.emptyList();
    }
}
