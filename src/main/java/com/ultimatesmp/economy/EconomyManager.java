package com.ultimatesmp.economy;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.PlayerAccount;
import com.ultimatesmp.storage.SQLiteDatabase;
import com.ultimatesmp.util.NumberFormatter;
import org.bukkit.OfflinePlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyManager {

    private final UltimateSMPCorePlugin plugin;
    private final SQLiteDatabase database;
    private final Map<UUID, PlayerAccount> accounts = new ConcurrentHashMap<>();
    private final Map<String, UUID> nameToUuid = new ConcurrentHashMap<>();

    public EconomyManager(UltimateSMPCorePlugin plugin, SQLiteDatabase database) {
        this.plugin = plugin;
        this.database = database;
    }

    public void loadAll() {
        Map<UUID, PlayerAccount> loaded = database.loadAllAccounts();
        accounts.clear();
        nameToUuid.clear();
        accounts.putAll(loaded);
        for (PlayerAccount acc : loaded.values()) {
            if (acc.getUsername() != null) {
                nameToUuid.put(acc.getUsername().toLowerCase(Locale.ROOT), acc.getUuid());
            }
        }
    }

    public PlayerAccount getOrCreateAccount(UUID uuid, String username) {
        PlayerAccount existing = accounts.get(uuid);
        if (existing != null) {
            if (username != null && !username.isEmpty() && !username.equals(existing.getUsername())) {
                existing.setUsername(username);
                nameToUuid.put(username.toLowerCase(Locale.ROOT), uuid);
            }
            return existing;
        }
        double startBal = plugin.getConfig().getDouble("economy.starting-balance", 1000.0);
        String resolved = (username == null || username.isEmpty()) ? "Unknown" : username;
        PlayerAccount created = new PlayerAccount(uuid, resolved, startBal);
        created.setDirty(true);
        PlayerAccount prev = accounts.putIfAbsent(uuid, created);
        if (prev != null) {
            return prev;
        }
        nameToUuid.put(resolved.toLowerCase(Locale.ROOT), uuid);
        database.saveAccountAsync(created);
        return created;
    }

    public PlayerAccount getOrCreateAccount(OfflinePlayer player) {
        return getOrCreateAccount(player.getUniqueId(), player.getName());
    }

    public boolean hasAccount(UUID uuid) {
        return accounts.containsKey(uuid);
    }

    public UUID findUuidByName(String name) {
        if (name == null) return null;
        return nameToUuid.get(name.toLowerCase(Locale.ROOT));
    }

    public double getBalance(UUID uuid) {
        PlayerAccount acc = accounts.get(uuid);
        return acc != null ? acc.getBalance() : plugin.getConfig().getDouble("economy.starting-balance", 1000.0);
    }

    public double getBalance(OfflinePlayer player) {
        return getOrCreateAccount(player).getBalance();
    }

    public boolean has(UUID uuid, double amount) {
        return amount >= 0 && getBalance(uuid) >= amount;
    }

    public boolean setBalance(UUID uuid, String username, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0) return false;
        double maxBal = plugin.getConfig().getDouble("economy.max-balance", 1_000_000_000_000.0);
        PlayerAccount acc = getOrCreateAccount(uuid, username);
        synchronized (acc) {
            acc.setBalance(Math.min(amount, maxBal));
        }
        database.saveAccountAsync(acc);
        return true;
    }

    public boolean deposit(UUID uuid, String username, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0) return false;
        double maxBal = plugin.getConfig().getDouble("economy.max-balance", 1_000_000_000_000.0);
        PlayerAccount acc = getOrCreateAccount(uuid, username);
        synchronized (acc) {
            acc.setBalance(Math.min(acc.getBalance() + amount, maxBal));
        }
        database.saveAccountAsync(acc);
        return true;
    }

    public boolean withdraw(UUID uuid, String username, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0) return false;
        PlayerAccount acc = getOrCreateAccount(uuid, username);
        synchronized (acc) {
            if (acc.getBalance() < amount) return false;
            acc.setBalance(acc.getBalance() - amount);
        }
        database.saveAccountAsync(acc);
        return true;
    }

    public boolean transfer(UUID fromUuid, String fromName, UUID toUuid, String toName, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0 || fromUuid.equals(toUuid)) {
            return false;
        }
        PlayerAccount from = getOrCreateAccount(fromUuid, fromName);
        PlayerAccount to = getOrCreateAccount(toUuid, toName);

        PlayerAccount first = fromUuid.compareTo(toUuid) < 0 ? from : to;
        PlayerAccount second = first == from ? to : from;

        synchronized (first) {
            synchronized (second) {
                if (from.getBalance() < amount) return false;
                double maxBal = plugin.getConfig().getDouble("economy.max-balance", 1_000_000_000_000.0);
                from.setBalance(from.getBalance() - amount);
                to.setBalance(Math.min(to.getBalance() + amount, maxBal));
            }
        }
        database.saveAccountsBatchAsync(List.of(from, to));
        return true;
    }

    public List<PlayerAccount> getTopAccounts(int limit) {
        List<PlayerAccount> list = new ArrayList<>(accounts.values());
        list.sort(Comparator.comparingDouble(PlayerAccount::getBalance).reversed());
        return list.size() > limit ? list.subList(0, limit) : list;
    }

    public void flushDirtyAsync() {
        List<PlayerAccount> dirty = new ArrayList<>();
        for (PlayerAccount acc : accounts.values()) {
            if (acc.isDirty()) dirty.add(acc);
        }
        if (!dirty.isEmpty()) database.saveAccountsBatchAsync(dirty);
    }

    public void flushDirtySync() {
        List<PlayerAccount> dirty = new ArrayList<>();
        for (PlayerAccount acc : accounts.values()) {
            if (acc.isDirty()) dirty.add(acc);
        }
        if (!dirty.isEmpty()) database.saveAccountsBatchSync(dirty);
    }

    public String getCurrencySymbol() {
        return plugin.getConfig().getString("economy.currency-symbol", "$");
    }

    public String formatWithSymbol(double amount) {
        return getCurrencySymbol() + NumberFormatter.format(amount);
    }
}
