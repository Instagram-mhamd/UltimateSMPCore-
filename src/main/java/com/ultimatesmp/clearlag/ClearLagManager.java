package com.ultimatesmp.clearlag;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitTask;

public class ClearLagManager {

    private final UltimateSMPCorePlugin plugin;
    private BukkitTask task;
    private int secondsRemaining;

    public ClearLagManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("clearlag.enabled", true)) return;

        int interval = Math.max(60, plugin.getConfig().getInt("clearlag.interval-seconds", 600));
        secondsRemaining = interval;

        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int warnAt = plugin.getConfig().getInt("clearlag.warning-seconds", 30);
            secondsRemaining--;

            if (secondsRemaining == warnAt) {
                String warnMsg = plugin.getMessage("clearlag-warning")
                        .replace("{seconds}", String.valueOf(warnAt));
                Bukkit.broadcast(TextUtil.color(warnMsg));
            } else if (secondsRemaining <= 0) {
                clearItemsNow();
                secondsRemaining = Math.max(60, plugin.getConfig().getInt("clearlag.interval-seconds", 600));
            }
        }, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public int clearItemsNow() {
        boolean protectNamed = plugin.getConfig().getBoolean("clearlag.protect-named-items", true);
        int removed = 0;

        for (World world : Bukkit.getWorlds()) {
            for (Item itemEntity : world.getEntitiesByClass(Item.class)) {
                if (protectNamed && itemEntity.getItemStack().hasItemMeta()
                        && itemEntity.getItemStack().getItemMeta().hasDisplayName()) {
                    continue;
                }
                itemEntity.remove();
                removed++;
            }
        }

        String doneMsg = plugin.getMessage("clearlag-done").replace("{count}", String.valueOf(removed));
        Bukkit.broadcast(TextUtil.color(doneMsg));
        return removed;
    }
}
