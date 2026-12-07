package com.ultimatesmp.hook;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.PlayerAccount;
import com.ultimatesmp.util.NumberFormatter;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class PlaceholderAPIHook extends PlaceholderExpansion {

    private final UltimateSMPCorePlugin plugin;

    public PlaceholderAPIHook(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "ultimatesmp";
    }

    @Override
    public @NotNull String getAuthor() {
        return "UltimateSMPCore";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.equalsIgnoreCase("balance")) {
            return player == null ? "0" : NumberFormatter.formatExact(plugin.getEconomyManager().getBalance(player));
        }
        if (params.equalsIgnoreCase("balance_formatted")) {
            return player == null ? "0" : NumberFormatter.format(plugin.getEconomyManager().getBalance(player));
        }
        if (params.equalsIgnoreCase("balance_symbol")) {
            return player == null
                    ? plugin.getEconomyManager().getCurrencySymbol() + "0"
                    : plugin.getEconomyManager().formatWithSymbol(plugin.getEconomyManager().getBalance(player));
        }
        if (params.equalsIgnoreCase("bounty")) {
            if (player == null) return "0";
            return NumberFormatter.format(plugin.getBountyManager().getBountyAmount(player.getUniqueId()));
        }
        if (params.toLowerCase().startsWith("top_")) {
            String[] parts = params.split("_");
            if (parts.length == 3) {
                try {
                    int rank = Integer.parseInt(parts[1]);
                    if (rank >= 1 && rank <= 10) {
                        List<PlayerAccount> top = plugin.getEconomyManager().getTopAccounts(10);
                        if (rank > top.size()) {
                            return parts[2].equalsIgnoreCase("name") ? "---" : "0";
                        }
                        PlayerAccount acc = top.get(rank - 1);
                        if (parts[2].equalsIgnoreCase("name")) return acc.getUsername();
                        if (parts[2].equalsIgnoreCase("balance")) return NumberFormatter.format(acc.getBalance());
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }
}
