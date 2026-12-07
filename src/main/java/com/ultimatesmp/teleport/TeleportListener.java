package com.ultimatesmp.teleport;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class TeleportListener implements Listener {

    private final UltimateSMPCorePlugin plugin;

    public TeleportListener(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;
        if (plugin.getTeleportManager().hasWarmup(event.getPlayer().getUniqueId())) {
            plugin.getTeleportManager().handleMove(event.getPlayer(), event.getTo());
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getTeleportManager().cancelWarmup(event.getPlayer().getUniqueId(), false);
    }
}
