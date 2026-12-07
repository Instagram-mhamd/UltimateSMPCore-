package com.ultimatesmp.teleport;

import com.ultimatesmp.UltimateSMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class TeleportManager {

    private static final Set<Material> UNSAFE_GROUND = Set.of(
            Material.WATER, Material.LAVA, Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
            Material.CACTUS, Material.MAGMA_BLOCK, Material.FIRE, Material.SOUL_FIRE,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW
    );

    private final UltimateSMPCorePlugin plugin;
    private final Map<UUID, TpaRequest> tpaRequests = new ConcurrentHashMap<>();
    private final Map<UUID, WarmupTask> warmups = new ConcurrentHashMap<>();
    private final Map<UUID, Long> rtpCooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> rtpSearching = ConcurrentHashMap.newKeySet();
    private volatile Location spawnLocation;

    public TeleportManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void loadSpawn() {
        String raw = plugin.getDatabase().getServerData("spawn_location");
        if (raw == null || raw.isEmpty()) return;
        String[] parts = raw.split(";");
        if (parts.length != 6) return;
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) return;
        try {
            spawnLocation = new Location(
                    world,
                    Double.parseDouble(parts[1]),
                    Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]),
                    Float.parseFloat(parts[4]),
                    Float.parseFloat(parts[5])
            );
        } catch (NumberFormatException ignored) {
        }
    }

    public void setSpawn(Location loc) {
        this.spawnLocation = loc.clone();
        String serialized = loc.getWorld().getName() + ";"
                + loc.getX() + ";" + loc.getY() + ";" + loc.getZ() + ";"
                + loc.getYaw() + ";" + loc.getPitch();
        plugin.getDatabase().setServerDataAsync("spawn_location", serialized);
    }

    public Location getSpawnLocation() {
        return spawnLocation;
    }

    public void teleportToSpawn(Player player) {
        if (spawnLocation == null || spawnLocation.getWorld() == null) {
            player.sendMessage(plugin.getMessage("spawn-not-set"));
            return;
        }
        startWarmup(player, () -> {
            player.teleportAsync(spawnLocation);
            player.playSound(spawnLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.2f);
            player.sendMessage(plugin.getMessage("tp-success"));
        });
    }

    public void sendTpaRequest(Player requester, Player target) {
        if (requester.getUniqueId().equals(target.getUniqueId())) {
            requester.sendMessage(plugin.getMessage("tpa-self"));
            return;
        }
        long timeoutMs = plugin.getConfig().getLong("teleport.tpa-timeout-seconds", 45) * 1000L;
        tpaRequests.put(target.getUniqueId(), new TpaRequest(requester.getUniqueId(), System.currentTimeMillis() + timeoutMs));
        requester.sendMessage(plugin.getMessage("tpa-sent").replace("{player}", target.getName()));
        target.sendMessage(plugin.getMessage("tpa-received").replace("{player}", requester.getName()));
    }

    public void acceptTpa(Player target) {
        TpaRequest req = tpaRequests.remove(target.getUniqueId());
        if (req == null || System.currentTimeMillis() > req.expiresAt()) {
            target.sendMessage(plugin.getMessage("tpa-none"));
            return;
        }
        Player requester = Bukkit.getPlayer(req.requesterUuid());
        if (requester == null || !requester.isOnline()) {
            target.sendMessage(plugin.getMessage("tpa-none"));
            return;
        }
        startWarmup(requester, () -> {
            if (!target.isOnline()) {
                requester.sendMessage(plugin.getMessage("tpa-none"));
                return;
            }
            requester.teleportAsync(target.getLocation());
            requester.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.2f);
            requester.sendMessage(plugin.getMessage("tp-success"));
        });
    }

    public void denyTpa(Player target) {
        TpaRequest req = tpaRequests.remove(target.getUniqueId());
        if (req == null || System.currentTimeMillis() > req.expiresAt()) {
            target.sendMessage(plugin.getMessage("tpa-none"));
            return;
        }
        target.sendMessage(plugin.getMessage("tpa-denied"));
        Player requester = Bukkit.getPlayer(req.requesterUuid());
        if (requester != null && requester.isOnline()) {
            requester.sendMessage(plugin.getMessage("tpa-denied"));
        }
    }

    public void startWarmup(Player player, Runnable action) {
        cancelWarmup(player.getUniqueId(), false);
        int seconds = plugin.getConfig().getInt("teleport.warmup-seconds", 3);
        if (seconds <= 0 || player.hasPermission("smpcore.admin")) {
            action.run();
            return;
        }
        Location origin = player.getLocation().clone();
        player.sendMessage(plugin.getMessage("tp-warmup").replace("{seconds}", String.valueOf(seconds)));
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            warmups.remove(player.getUniqueId());
            if (player.isOnline()) {
                action.run();
            }
        }, seconds * 20L);
        warmups.put(player.getUniqueId(), new WarmupTask(task, origin.getBlockX(), origin.getBlockY(), origin.getBlockZ()));
    }

    public boolean hasWarmup(UUID uuid) {
        return warmups.containsKey(uuid);
    }

    public void handleMove(Player player, Location to) {
        WarmupTask warmup = warmups.get(player.getUniqueId());
        if (warmup == null) return;
        if (to.getBlockX() != warmup.bx() || to.getBlockY() != warmup.by() || to.getBlockZ() != warmup.bz()) {
            cancelWarmup(player.getUniqueId(), true);
        }
    }

    public void cancelWarmup(UUID uuid, boolean notify) {
        WarmupTask removed = warmups.remove(uuid);
        if (removed != null) {
            removed.task().cancel();
            if (notify) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) player.sendMessage(plugin.getMessage("tp-moved"));
            }
        }
    }

    public void randomTeleport(Player player) {
        long now = System.currentTimeMillis();
        long cooldownMs = plugin.getConfig().getLong("teleport.rtp-cooldown-seconds", 60) * 1000L;
        Long lastUsed = rtpCooldowns.get(player.getUniqueId());
        if (lastUsed != null && !player.hasPermission("smpcore.admin")) {
            long remainingSec = (lastUsed + cooldownMs - now) / 1000L;
            if (remainingSec > 0) {
                player.sendMessage(plugin.getMessage("rtp-cooldown").replace("{seconds}", String.valueOf(remainingSec)));
                return;
            }
        }

        if (!rtpSearching.add(player.getUniqueId())) return;

        String worldName = plugin.getConfig().getString("teleport.rtp-world", "world");
        World world = Bukkit.getWorld(worldName);
        if (world == null) world = player.getWorld();

        player.sendMessage(plugin.getMessage("rtp-searching"));
        tryNextRtpCandidate(player, world, 0);
    }

    private void tryNextRtpCandidate(Player player, World world, int attempt) {
        if (!player.isOnline()) {
            rtpSearching.remove(player.getUniqueId());
            return;
        }
        if (attempt >= 12) {
            rtpSearching.remove(player.getUniqueId());
            player.sendMessage(plugin.getMessage("rtp-failed"));
            return;
        }

        int minR = plugin.getConfig().getInt("teleport.rtp-min-radius", 250);
        int maxR = plugin.getConfig().getInt("teleport.rtp-max-radius", 5000);
        WorldBorder border = world.getWorldBorder();
        int borderHalf = (int) Math.max(100, (border.getSize() / 2.0) - 32);
        int effectiveMax = Math.min(maxR, borderHalf);
        int effectiveMin = Math.min(minR, Math.max(10, effectiveMax / 2));

        double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2.0);
        double dist = ThreadLocalRandom.current().nextDouble(effectiveMin, Math.max(effectiveMin + 10, effectiveMax));
        int x = (int) Math.round(border.getCenter().getX() + Math.cos(angle) * dist);
        int z = (int) Math.round(border.getCenter().getZ() + Math.sin(angle) * dist);

        // Async chunk loading via Paper API to prevent main-thread lag spikes
        world.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                rtpSearching.remove(player.getUniqueId());
                return;
            }
            int highestY = world.getHighestBlockYAt(x, z);
            Block ground = world.getBlockAt(x, highestY, z);
            Block feet = world.getBlockAt(x, highestY + 1, z);
            Block head = world.getBlockAt(x, highestY + 2, z);

            if (highestY > world.getMinHeight() + 5
                    && highestY < world.getMaxHeight() - 4
                    && ground.getType().isSolid()
                    && !UNSAFE_GROUND.contains(ground.getType())
                    && feet.isPassable() && !feet.isLiquid()
                    && head.isPassable() && !head.isLiquid()) {

                rtpSearching.remove(player.getUniqueId());
                rtpCooldowns.put(player.getUniqueId(), System.currentTimeMillis());

                Location safeLoc = new Location(world, x + 0.5, highestY + 1.0, z + 0.5);
                player.teleportAsync(safeLoc);
                player.playSound(safeLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
                player.sendMessage(plugin.getMessage("rtp-success")
                        .replace("{x}", String.valueOf(x))
                        .replace("{y}", String.valueOf(highestY + 1))
                        .replace("{z}", String.valueOf(z)));
            } else {
                tryNextRtpCandidate(player, world, attempt + 1);
            }
        }));
    }

    private record TpaRequest(UUID requesterUuid, long expiresAt) {
    }

    private record WarmupTask(BukkitTask task, int bx, int by, int bz) {
    }
}
