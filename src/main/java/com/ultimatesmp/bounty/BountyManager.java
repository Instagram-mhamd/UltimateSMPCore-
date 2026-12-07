package com.ultimatesmp.bounty;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.BountyEntry;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BountyManager {

    private final UltimateSMPCorePlugin plugin;
    private final Map<UUID, BountyEntry> bounties = new ConcurrentHashMap<>();

    public BountyManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        bounties.clear();
        bounties.putAll(plugin.getDatabase().loadAllBounties());
    }

    public double getBountyAmount(UUID targetUuid) {
        BountyEntry entry = bounties.get(targetUuid);
        return entry != null ? entry.getAmount() : 0.0;
    }

    public List<BountyEntry> getAllBountiesSorted() {
        List<BountyEntry> list = new ArrayList<>(bounties.values());
        list.sort(Comparator.comparingDouble(BountyEntry::getAmount).reversed());
        return list;
    }

    public boolean placeBounty(Player setter, OfflinePlayer target, double amount) {
        if (setter.getUniqueId().equals(target.getUniqueId())) {
            setter.sendMessage(plugin.getMessage("bounty-self"));
            return false;
        }

        double min = plugin.getConfig().getDouble("bounty.min-amount", 100.0);
        double max = plugin.getConfig().getDouble("bounty.max-amount", 500_000_000.0);
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        if (Double.isNaN(amount) || amount < min || amount > max) {
            setter.sendMessage(plugin.getMessage("invalid-amount"));
            return false;
        }
        if (!plugin.getEconomyManager().withdraw(setter.getUniqueId(), setter.getName(), amount)) {
            setter.sendMessage(plugin.getMessage("insufficient-funds")
                    .replace("{symbol}", sym)
                    .replace("{required}", NumberFormatter.format(amount)));
            return false;
        }

        String targetName = target.getName() != null ? target.getName() : "Unknown";
        BountyEntry entry = bounties.compute(target.getUniqueId(), (uuid, existing) -> {
            if (existing == null) {
                return new BountyEntry(uuid, targetName, amount, setter.getName(), System.currentTimeMillis());
            }
            existing.setTargetName(targetName);
            existing.addAmount(amount, setter.getName());
            return existing;
        });

        plugin.getDatabase().upsertBountyAsync(entry);
        setter.playSound(setter.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);

        String broadcast = plugin.getMessage("bounty-set")
                .replace("{setter}", setter.getName())
                .replace("{target}", targetName)
                .replace("{symbol}", sym)
                .replace("{amount}", NumberFormatter.format(entry.getAmount()));
        Bukkit.broadcast(TextUtil.color(broadcast));
        return true;
    }

    public void claimBounty(Player victim, Player killer) {
        BountyEntry entry = bounties.remove(victim.getUniqueId());
        if (entry == null || entry.getAmount() <= 0) return;

        plugin.getDatabase().deleteBountyAsync(victim.getUniqueId());
        plugin.getEconomyManager().deposit(killer.getUniqueId(), killer.getName(), entry.getAmount());
        killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        String msg = plugin.getMessage("bounty-claimed")
                .replace("{killer}", killer.getName())
                .replace("{victim}", victim.getName())
                .replace("{symbol}", sym)
                .replace("{amount}", NumberFormatter.format(entry.getAmount()));
        Bukkit.broadcast(TextUtil.color(msg));
    }
}
