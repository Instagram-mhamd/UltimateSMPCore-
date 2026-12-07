package com.ultimatesmp.auction;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.AuctionClaim;
import com.ultimatesmp.model.AuctionListing;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionManager {

    private final UltimateSMPCorePlugin plugin;
    private final Map<String, AuctionListing> activeListings = new ConcurrentHashMap<>();
    private final Map<String, AuctionClaim> pendingClaims = new ConcurrentHashMap<>();

    public AuctionManager(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        activeListings.clear();
        pendingClaims.clear();
        for (AuctionListing listing : plugin.getDatabase().loadAllAuctions()) {
            activeListings.put(listing.getId(), listing);
        }
        for (AuctionClaim claim : plugin.getDatabase().loadAllClaims()) {
            pendingClaims.put(claim.getId(), claim);
        }
        purgeExpiredListings();
    }

    public void purgeExpiredListings() {
        long now = System.currentTimeMillis();
        for (AuctionListing listing : activeListings.values()) {
            if (now >= listing.getExpiresAt()) {
                if (activeListings.remove(listing.getId(), listing)) {
                    plugin.getDatabase().deleteAuctionAsync(listing.getId());
                    AuctionClaim claim = new AuctionClaim(
                            UUID.randomUUID().toString(),
                            listing.getSellerUuid(),
                            AuctionClaim.ClaimType.EXPIRED_ITEM,
                            0.0,
                            listing.getItemBase64(),
                            now
                    );
                    pendingClaims.put(claim.getId(), claim);
                    plugin.getDatabase().insertClaimAsync(claim);
                }
            }
        }
    }

    public List<AuctionListing> getActiveListings() {
        purgeExpiredListings();
        List<AuctionListing> list = new ArrayList<>(activeListings.values());
        list.sort(Comparator.comparingLong(AuctionListing::getCreatedAt).reversed());
        return list;
    }

    public List<AuctionListing> getPlayerListings(UUID uuid) {
        purgeExpiredListings();
        List<AuctionListing> list = new ArrayList<>();
        for (AuctionListing listing : activeListings.values()) {
            if (listing.getSellerUuid().equals(uuid)) list.add(listing);
        }
        list.sort(Comparator.comparingLong(AuctionListing::getCreatedAt).reversed());
        return list;
    }

    public List<AuctionClaim> getPlayerClaims(UUID uuid) {
        List<AuctionClaim> list = new ArrayList<>();
        for (AuctionClaim claim : pendingClaims.values()) {
            if (claim.getPlayerUuid().equals(uuid)) list.add(claim);
        }
        list.sort(Comparator.comparingLong(AuctionClaim::getCreatedAt));
        return list;
    }

    public boolean listHandItem(Player seller, double price) {
        ItemStack hand = seller.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            seller.sendMessage(plugin.getMessage("ah-hold-item"));
            return false;
        }

        int max = plugin.getConfig().getInt("auction.max-listings-per-player", 10);
        if (getPlayerListings(seller.getUniqueId()).size() >= max) {
            seller.sendMessage(plugin.getMessage("ah-max-listings").replace("{max}", String.valueOf(max)));
            return false;
        }

        double min = plugin.getConfig().getDouble("auction.min-price", 10.0);
        double maxPrice = plugin.getConfig().getDouble("auction.max-price", 1_000_000_000.0);
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        if (price < min || price > maxPrice) {
            seller.sendMessage(plugin.getMessage("ah-price-bounds")
                    .replace("{symbol}", sym)
                    .replace("{min}", NumberFormatter.format(min))
                    .replace("{max}", NumberFormatter.format(maxPrice)));
            return false;
        }

        double feePercent = plugin.getConfig().getDouble("auction.listing-fee-percent", 2.0);
        double fee = feePercent > 0 ? price * (feePercent / 100.0) : 0.0;
        if (fee > 0 && !plugin.getEconomyManager().withdraw(seller.getUniqueId(), seller.getName(), fee)) {
            seller.sendMessage(plugin.getMessage("insufficient-funds")
                    .replace("{symbol}", sym)
                    .replace("{required}", NumberFormatter.format(fee)));
            return false;
        }

        ItemStack clone = hand.clone();
        seller.getInventory().setItemInMainHand(null);

        long now = System.currentTimeMillis();
        long duration = plugin.getConfig().getLong("auction.listing-duration-hours", 24) * 3600_000L;
        AuctionListing listing = new AuctionListing(
                UUID.randomUUID().toString(),
                seller.getUniqueId(),
                seller.getName(),
                AuctionListing.encodeItem(clone),
                price,
                now,
                now + duration
        );

        activeListings.put(listing.getId(), listing);
        plugin.getDatabase().insertAuctionAsync(listing);

        seller.playSound(seller.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
        seller.sendMessage(plugin.getMessage("ah-listed")
                .replace("{item}", TextUtil.getItemDisplayName(clone))
                .replace("{symbol}", sym)
                .replace("{price}", NumberFormatter.format(price)));
        return true;
    }

    public boolean buyListing(Player buyer, String listingId) {
        AuctionListing listing = activeListings.get(listingId);
        if (listing == null || listing.isExpired()) {
            buyer.sendMessage(plugin.getMessage("ah-already-sold"));
            return false;
        }
        if (listing.getSellerUuid().equals(buyer.getUniqueId())) return false;

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        if (!plugin.getEconomyManager().has(buyer.getUniqueId(), listing.getPrice())) {
            buyer.sendMessage(plugin.getMessage("insufficient-funds")
                    .replace("{symbol}", sym)
                    .replace("{required}", NumberFormatter.format(listing.getPrice())));
            return false;
        }
        if (!activeListings.remove(listingId, listing)) {
            buyer.sendMessage(plugin.getMessage("ah-already-sold"));
            return false;
        }
        if (!plugin.getEconomyManager().withdraw(buyer.getUniqueId(), buyer.getName(), listing.getPrice())) {
            activeListings.put(listingId, listing);
            return false;
        }

        plugin.getDatabase().deleteAuctionAsync(listingId);

        ItemStack bought = listing.createItemStack();
        Map<Integer, ItemStack> overflow = buyer.getInventory().addItem(bought);
        overflow.values().forEach(left -> buyer.getWorld().dropItemNaturally(buyer.getLocation(), left));

        buyer.playSound(buyer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.4f);
        buyer.sendMessage(plugin.getMessage("ah-bought")
                .replace("{item}", TextUtil.getItemDisplayName(bought))
                .replace("{seller}", listing.getSellerName())
                .replace("{symbol}", sym)
                .replace("{price}", NumberFormatter.format(listing.getPrice())));

        Player onlineSeller = Bukkit.getPlayer(listing.getSellerUuid());
        if (onlineSeller != null && onlineSeller.isOnline()) {
            plugin.getEconomyManager().deposit(listing.getSellerUuid(), listing.getSellerName(), listing.getPrice());
            onlineSeller.sendMessage(plugin.getMessage("ah-sold-notify")
                    .replace("{buyer}", buyer.getName())
                    .replace("{item}", TextUtil.getItemDisplayName(bought))
                    .replace("{symbol}", sym)
                    .replace("{price}", NumberFormatter.format(listing.getPrice())));
        } else {
            AuctionClaim claim = new AuctionClaim(
                    UUID.randomUUID().toString(),
                    listing.getSellerUuid(),
                    AuctionClaim.ClaimType.MONEY,
                    listing.getPrice(),
                    "",
                    System.currentTimeMillis()
            );
            pendingClaims.put(claim.getId(), claim);
            plugin.getDatabase().insertClaimAsync(claim);
        }
        return true;
    }

    public boolean cancelListing(Player seller, String listingId) {
        AuctionListing listing = activeListings.get(listingId);
        if (listing == null || !listing.getSellerUuid().equals(seller.getUniqueId())) return false;
        if (!activeListings.remove(listingId, listing)) return false;

        plugin.getDatabase().deleteAuctionAsync(listingId);
        ItemStack returned = listing.createItemStack();
        Map<Integer, ItemStack> overflow = seller.getInventory().addItem(returned);
        overflow.values().forEach(left -> seller.getWorld().dropItemNaturally(seller.getLocation(), left));

        seller.sendMessage(plugin.getMessage("ah-cancelled"));
        return true;
    }

    public boolean redeemClaim(Player player, String claimId) {
        AuctionClaim claim = pendingClaims.get(claimId);
        if (claim == null || !claim.getPlayerUuid().equals(player.getUniqueId())) return false;
        if (!pendingClaims.remove(claimId, claim)) return false;

        plugin.getDatabase().deleteClaimAsync(claimId);
        String sym = plugin.getEconomyManager().getCurrencySymbol();

        if (claim.getType() == AuctionClaim.ClaimType.MONEY) {
            plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), claim.getAmount());
            player.sendMessage(plugin.getMessage("ah-claimed-money")
                    .replace("{symbol}", sym)
                    .replace("{amount}", NumberFormatter.format(claim.getAmount())));
        } else {
            ItemStack item = claim.createItemStack();
            if (item != null) {
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
                overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            }
            player.sendMessage(plugin.getMessage("ah-claimed-item"));
        }
        return true;
    }
}
