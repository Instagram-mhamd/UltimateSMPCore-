package com.ultimatesmp;

import com.ultimatesmp.auction.AuctionGui;
import com.ultimatesmp.auction.AuctionManager;
import com.ultimatesmp.bounty.BountyGui;
import com.ultimatesmp.bounty.BountyListener;
import com.ultimatesmp.bounty.BountyManager;
import com.ultimatesmp.clearlag.ClearLagManager;
import com.ultimatesmp.command.AuctionCommand;
import com.ultimatesmp.command.BalanceCommand;
import com.ultimatesmp.command.BaltopCommand;
import com.ultimatesmp.command.BountyCommand;
import com.ultimatesmp.command.CoreAdminCommand;
import com.ultimatesmp.command.EcoCommand;
import com.ultimatesmp.command.PayCommand;
import com.ultimatesmp.command.SellCommand;
import com.ultimatesmp.command.ShopCommand;
import com.ultimatesmp.command.TeleportCommands;
import com.ultimatesmp.economy.EconomyManager;
import com.ultimatesmp.gui.GuiListener;
import com.ultimatesmp.hook.PlaceholderAPIHook;
import com.ultimatesmp.hook.VaultEconomyHook;
import com.ultimatesmp.hud.HudManager;
import com.ultimatesmp.sell.SellGui;
import com.ultimatesmp.sell.SellManager;
import com.ultimatesmp.shop.ShopManager;
import com.ultimatesmp.shop.ShopMenu;
import com.ultimatesmp.spawner.SpawnerGui;
import com.ultimatesmp.spawner.SpawnerListener;
import com.ultimatesmp.spawner.SpawnerManager;
import com.ultimatesmp.storage.SQLiteDatabase;
import com.ultimatesmp.teleport.TeleportListener;
import com.ultimatesmp.teleport.TeleportManager;
import com.ultimatesmp.util.TextUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.logging.Level;

public class UltimateSMPCorePlugin extends JavaPlugin {

    private SQLiteDatabase database;
    private EconomyManager economyManager;
    private ShopManager shopManager;
    private ShopMenu shopMenu;
    private SellManager sellManager;
    private SellGui sellGui;
    private AuctionManager auctionManager;
    private AuctionGui auctionGui;
    private SpawnerManager spawnerManager;
    private SpawnerGui spawnerGui;
    private BountyManager bountyManager;
    private BountyGui bountyGui;
    private TeleportManager teleportManager;
    private HudManager hudManager;
    private ClearLagManager clearLagManager;

    private VaultEconomyHook vaultHook;
    private BukkitTask autoSaveTask;
    private BukkitTask auctionExpiryTask;
    private BukkitTask spawnerLootTask;
    private BukkitTask tablistTask;
    private BukkitTask scoreboardTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "shops.yml").exists()) {
            saveResource("shops.yml", false);
        }

        database = new SQLiteDatabase(this);
        try {
            database.init();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed to initialize SQLite database!", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        economyManager = new EconomyManager(this, database);
        economyManager.loadAll();

        shopManager = new ShopManager(this);
        shopManager.load();
        shopMenu = new ShopMenu(this);

        sellManager = new SellManager(this);
        sellManager.load();
        sellGui = new SellGui(this);

        auctionManager = new AuctionManager(this);
        auctionManager.loadAll();
        auctionGui = new AuctionGui(this);

        spawnerManager = new SpawnerManager(this);
        spawnerManager.loadAll();
        spawnerGui = new SpawnerGui(this);

        bountyManager = new BountyManager(this);
        bountyManager.loadAll();
        bountyGui = new BountyGui(this);

        teleportManager = new TeleportManager(this);
        teleportManager.loadSpawn();

        hudManager = new HudManager(this);
        clearLagManager = new ClearLagManager(this);

        registerVault();
        hudManager.initVaultChat();
        registerPlaceholderAPI();

        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new SpawnerListener(this), this);
        getServer().getPluginManager().registerEvents(new BountyListener(this), this);
        getServer().getPluginManager().registerEvents(new TeleportListener(this), this);

        registerCommands();
        startSchedulers();

        for (Player online : Bukkit.getOnlinePlayers()) {
            economyManager.getOrCreateAccount(online);
            hudManager.updateTablist(online);
            hudManager.updateScoreboard(online);
        }

        getLogger().info("UltimateSMPCore enabled successfully with Async SQLite (WAL).");
    }

    @Override
    public void onDisable() {
        if (autoSaveTask != null) autoSaveTask.cancel();
        if (auctionExpiryTask != null) auctionExpiryTask.cancel();
        if (spawnerLootTask != null) spawnerLootTask.cancel();
        if (tablistTask != null) tablistTask.cancel();
        if (scoreboardTask != null) scoreboardTask.cancel();
        if (clearLagManager != null) clearLagManager.stop();

        if (spawnerManager != null) {
            spawnerManager.removeAllHolograms();
            spawnerManager.flushDirtySync();
        }
        if (economyManager != null) {
            economyManager.flushDirtySync();
        }
        if (database != null) {
            database.shutdown();
        }
        if (vaultHook != null && getServer().getPluginManager().getPlugin("Vault") != null) {
            getServer().getServicesManager().unregister(Economy.class, vaultHook);
        }
        getLogger().info("UltimateSMPCore disabled cleanly.");
    }

    public void reloadAll() {
        reloadConfig();
        shopManager.load();
        sellManager.load();
        startSchedulers();
        hudManager.updateAllTablists();
        hudManager.updateAllScoreboards();
    }

    private void startSchedulers() {
        if (autoSaveTask != null) autoSaveTask.cancel();
        if (auctionExpiryTask != null) auctionExpiryTask.cancel();
        if (spawnerLootTask != null) spawnerLootTask.cancel();
        if (tablistTask != null) tablistTask.cancel();
        if (scoreboardTask != null) scoreboardTask.cancel();

        long saveTicks = Math.max(40L, getConfig().getLong("storage.auto-save-interval-seconds", 120) * 20L);
        autoSaveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
            economyManager.flushDirtyAsync();
            spawnerManager.flushDirtyAsync();
        }, saveTicks, saveTicks);

        auctionExpiryTask = Bukkit.getScheduler().runTaskTimer(this,
                () -> auctionManager.purgeExpiredListings(), 600L, 600L);

        long spawnerTicks = Math.max(20L, getConfig().getLong("spawners.generation-interval-seconds", 8) * 20L);
        spawnerLootTask = Bukkit.getScheduler().runTaskTimer(this,
                () -> spawnerManager.generateVirtualLootTick(), spawnerTicks, spawnerTicks);

        long tabTicks = Math.max(20L, getConfig().getLong("tablist.update-interval-ticks", 40));
        tablistTask = Bukkit.getScheduler().runTaskTimer(this,
                () -> hudManager.updateAllTablists(), 20L, tabTicks);

        long sbTicks = Math.max(20L, getConfig().getLong("scoreboard.update-interval-ticks", 20));
        scoreboardTask = Bukkit.getScheduler().runTaskTimer(this,
                () -> hudManager.updateAllScoreboards(), 20L, sbTicks);

        clearLagManager.start();
    }

    private void registerVault() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            getLogger().warning("Vault not found! Economy provider skipped.");
            return;
        }
        vaultHook = new VaultEconomyHook(this, economyManager);
        getServer().getServicesManager().register(Economy.class, vaultHook, this, ServicePriority.Highest);
        getLogger().info("Registered UltimateSMPCore as primary Vault Economy provider.");
    }

    private void registerPlaceholderAPI() {
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        new PlaceholderAPIHook(this).register();
        getLogger().info("Registered PlaceholderAPI expansion (%ultimatesmp_*%).");
    }

    private void registerCommands() {
        BalanceCommand balCmd = new BalanceCommand(this);
        bind("bal", balCmd, balCmd);

        PayCommand payCmd = new PayCommand(this);
        bind("pay", payCmd, payCmd);

        BaltopCommand baltopCmd = new BaltopCommand(this);
        bind("baltop", baltopCmd, null);

        EcoCommand ecoCmd = new EcoCommand(this);
        bind("eco", ecoCmd, ecoCmd);

        ShopCommand shopCmd = new ShopCommand(this);
        bind("shop", shopCmd, shopCmd);

        SellCommand sellCmd = new SellCommand(this);
        bind("sell", sellCmd, sellCmd);
        bind("sellgui", sellCmd, null);

        AuctionCommand ahCmd = new AuctionCommand(this);
        bind("ah", ahCmd, ahCmd);

        BountyCommand bountyCmd = new BountyCommand(this);
        bind("bounty", bountyCmd, bountyCmd);

        TeleportCommands tpCmds = new TeleportCommands(this);
        bind("rtp", tpCmds, null);
        bind("tpa", tpCmds, tpCmds);
        bind("tpaccept", tpCmds, null);
        bind("tpdeny", tpCmds, null);
        bind("setspawn", tpCmds, null);
        bind("spawn", tpCmds, null);

        CoreAdminCommand adminCmd = new CoreAdminCommand(this);
        bind("smpcore", adminCmd, adminCmd);
    }

    private void bind(String name, CommandExecutor executor, TabCompleter completer) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(executor);
            if (completer != null) cmd.setTabCompleter(completer);
        }
    }

    public String getRawPrefix() {
        return TextUtil.legacy(getConfig().getString("messages.prefix", "&#10B981&lSMP &8» &r"));
    }

    public String getMessage(String key) {
        String prefix = getConfig().getString("messages.prefix", "&#10B981&lSMP &8» &r");
        String body = getConfig().getString("messages." + key, "&cMissing message: " + key);
        return TextUtil.legacy(prefix + body);
    }

    public SQLiteDatabase getDatabase() {
        return database;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public ShopManager getShopManager() {
        return shopManager;
    }

    public ShopMenu getShopMenu() {
        return shopMenu;
    }

    public SellManager getSellManager() {
        return sellManager;
    }

    public SellGui getSellGui() {
        return sellGui;
    }

    public AuctionManager getAuctionManager() {
        return auctionManager;
    }

    public AuctionGui getAuctionGui() {
        return auctionGui;
    }

    public SpawnerManager getSpawnerManager() {
        return spawnerManager;
    }

    public SpawnerGui getSpawnerGui() {
        return spawnerGui;
    }

    public BountyManager getBountyManager() {
        return bountyManager;
    }

    public BountyGui getBountyGui() {
        return bountyGui;
    }

    public TeleportManager getTeleportManager() {
        return teleportManager;
    }

    public HudManager getHudManager() {
        return hudManager;
    }

    public ClearLagManager getClearLagManager() {
        return clearLagManager;
    }
}
