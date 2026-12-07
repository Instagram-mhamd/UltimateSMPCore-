package com.ultimatesmp.hud;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import net.kyori.adventure.text.Component;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HudManager {

    private static final String[] ENTRY_KEYS = {
            "§0§r", "§1§r", "§2§r", "§3§r", "§4§r",
            "§5§r", "§6§r", "§7§r", "§8§r", "§9§r",
            "§a§r", "§b§r", "§c§r", "§d§r", "§e§r"
    };

    private final UltimateSMPCorePlugin plugin;
    private final Map<UUID, Scoreboard> playerBoards = new ConcurrentHashMap<>();
    private Chat vaultChat;

    public HudManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void initVaultChat() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Chat> rsp = plugin.getServer().getServicesManager().getRegistration(Chat.class);
            if (rsp != null) {
                vaultChat = rsp.getProvider();
            }
        }
    }

    public void updateAllTablists() {
        if (!plugin.getConfig().getBoolean("tablist.enabled", true)) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateTablist(player);
        }
    }

    public void updateAllScoreboards() {
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true)) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateScoreboard(player);
        }
    }

    public void updateTablist(Player player) {
        List<String> headerLines = plugin.getConfig().getStringList("tablist.header");
        List<String> footerLines = plugin.getConfig().getStringList("tablist.footer");

        String headerStr = applyPlaceholders(player, String.join("\n", headerLines));
        String footerStr = applyPlaceholders(player, String.join("\n", footerLines));

        player.sendPlayerListHeaderAndFooter(TextUtil.color(headerStr), TextUtil.color(footerStr));

        String rank = resolveRank(player);
        player.playerListName(TextUtil.color(rank + " &f" + player.getName() + " &8[" + "&a" + player.getPing() + "ms&8]"));
    }

    public void updateScoreboard(Player player) {
        Scoreboard board = playerBoards.computeIfAbsent(player.getUniqueId(), uuid -> {
            Scoreboard b = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = b.registerNewObjective("smp_hud", Criteria.DUMMY,
                    TextUtil.color(plugin.getConfig().getString("scoreboard.title", "&#10B981&lUltimateSMP")));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            return b;
        });

        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }

        Objective obj = board.getObjective("smp_hud");
        if (obj == null) return;
        obj.displayName(TextUtil.color(plugin.getConfig().getString("scoreboard.title", "&#10B981&lUltimateSMP")));

        List<String> lines = plugin.getConfig().getStringList("scoreboard.lines");
        int maxLines = Math.min(lines.size(), ENTRY_KEYS.length);

        // Remove stale scores if config line count shrank
        for (int i = maxLines; i < ENTRY_KEYS.length; i++) {
            board.resetScores(ENTRY_KEYS[i]);
        }

        for (int i = 0; i < maxLines; i++) {
            String entry = ENTRY_KEYS[i];
            String teamName = "line_" + i;
            Team team = board.getTeam(teamName);
            if (team == null) {
                team = board.registerNewTeam(teamName);
                team.addEntry(entry);
            }
            String formatted = applyPlaceholders(player, lines.get(i));
            Component comp = TextUtil.color(formatted);
            team.prefix(comp);
            obj.getScore(entry).setScore(maxLines - i);
        }
    }

    public void removePlayer(Player player) {
        playerBoards.remove(player.getUniqueId());
    }

    private String applyPlaceholders(Player player, String input) {
        double balance = plugin.getEconomyManager().getBalance(player.getUniqueId());
        double bounty = plugin.getBountyManager().getBountyAmount(player.getUniqueId());
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        double tps = Math.min(20.0, Bukkit.getTPS()[0]);

        return input
                .replace("{player}", player.getName())
                .replace("{rank}", resolveRank(player))
                .replace("{ping}", String.valueOf(player.getPing()))
                .replace("{balance}", sym + NumberFormatter.format(balance))
                .replace("{bounty}", bounty > 0 ? sym + NumberFormatter.format(bounty) : "&7لا يوجد")
                .replace("{kills}", String.valueOf(player.getStatistic(Statistic.PLAYER_KILLS)))
                .replace("{deaths}", String.valueOf(player.getStatistic(Statistic.DEATHS)))
                .replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{max}", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("{tps}", String.format("%.1f", tps));
    }

    private String resolveRank(Player player) {
        if (vaultChat != null) {
            String prefix = vaultChat.getPlayerPrefix(player);
            if (prefix != null && !prefix.isEmpty()) {
                return prefix.trim();
            }
        }
        return player.isOp() ? "&cAdmin" : "&7Member";
    }
}
