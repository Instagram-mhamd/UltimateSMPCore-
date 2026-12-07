package com.ultimatesmp.spawner;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.VirtualSpawner;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class SpawnerListener implements Listener {

    private final UltimateSMPCorePlugin plugin;

    public SpawnerListener(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (block.getType() != Material.SPAWNER) return;

        Player player = event.getPlayer();
        ItemStack handItem = event.getItemInHand();
        EntityType type = plugin.getSpawnerManager().extractEntityType(handItem);
        if (type == null) type = EntityType.PIG;
        int addedStack = plugin.getSpawnerManager().extractStackCount(handItem);

        int radius = plugin.getConfig().getInt("spawners.merge-radius", 2);
        int maxStack = plugin.getConfig().getInt("spawners.max-stack-size", 500);

        VirtualSpawner nearby = plugin.getSpawnerManager().findNearbySameType(block.getLocation(), type, radius);
        if (nearby != null) {
            if (nearby.getStackCount() + addedStack > maxStack) {
                event.setCancelled(true);
                player.sendMessage(plugin.getMessage("spawner-max-stack").replace("{max}", String.valueOf(maxStack)));
                return;
            }
            // Merge into existing spawner block cleanly without placing a duplicate block
            event.setCancelled(true);
            handItem.setAmount(handItem.getAmount() - 1);

            nearby.setStackCount(nearby.getStackCount() + addedStack);
            plugin.getSpawnerManager().ensureHologram(nearby);
            plugin.getSpawnerManager().flushDirtyAsync();

            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.5f);
            player.sendMessage(plugin.getMessage("spawner-merged")
                    .replace("{count}", String.valueOf(nearby.getStackCount()))
                    .replace("{type}", TextUtil.prettifyEnum(type.name())));
            return;
        }

        if (block.getState() instanceof CreatureSpawner cs) {
            cs.setSpawnedType(type);
            cs.update(true, false);
        }

        VirtualSpawner created = new VirtualSpawner(
                VirtualSpawner.keyOf(block.getLocation()),
                block.getWorld().getName(),
                block.getX(),
                block.getY(),
                block.getZ(),
                type,
                Math.min(addedStack, maxStack),
                player.getUniqueId()
        );
        plugin.getSpawnerManager().registerSpawner(created);
        player.playSound(player.getLocation(), Sound.BLOCK_METAL_PLACE, 0.8f, 1.2f);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SPAWNER) return;

        VirtualSpawner spawner = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (spawner == null) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();

        // Direct right-click with matching spawner merges directly too
        if (hand.getType() == Material.SPAWNER) {
            EntityType handType = plugin.getSpawnerManager().extractEntityType(hand);
            if (handType == spawner.getEntityType()) {
                event.setCancelled(true);
                int maxStack = plugin.getConfig().getInt("spawners.max-stack-size", 500);
                int add = plugin.getSpawnerManager().extractStackCount(hand);
                if (spawner.getStackCount() + add > maxStack) {
                    player.sendMessage(plugin.getMessage("spawner-max-stack").replace("{max}", String.valueOf(maxStack)));
                    return;
                }
                hand.setAmount(hand.getAmount() - 1);
                spawner.setStackCount(spawner.getStackCount() + add);
                plugin.getSpawnerManager().ensureHologram(spawner);
                plugin.getSpawnerManager().flushDirtyAsync();
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.5f);
                player.sendMessage(plugin.getMessage("spawner-merged")
                        .replace("{count}", String.valueOf(spawner.getStackCount()))
                        .replace("{type}", TextUtil.prettifyEnum(spawner.getEntityType().name())));
                return;
            }
        }

        event.setCancelled(true);
        plugin.getSpawnerGui().open(player, spawner);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.SPAWNER) return;

        VirtualSpawner spawner = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (spawner == null) return;

        event.setDropItems(false);
        event.setExpToDrop(0);

        ItemStack drop = plugin.getSpawnerManager().createSpawnerItem(spawner.getEntityType(), spawner.getStackCount(), 1);
        plugin.getSpawnerManager().removeSpawner(spawner);
        block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), drop);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPhysicalSpawnerSpawn(SpawnerSpawnEvent event) {
        if (plugin.getSpawnerManager().getSpawner(event.getSpawner().getLocation()) != null) {
            // Cancel physical mob spawning so TPS remains 20.0; drops accumulate in Virtual Storage!
            event.setCancelled(true);
        }
    }
}
