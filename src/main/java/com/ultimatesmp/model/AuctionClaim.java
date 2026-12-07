package com.ultimatesmp.model;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class AuctionClaim {

    public enum ClaimType {
        MONEY,
        EXPIRED_ITEM
    }

    private final String id;
    private final UUID playerUuid;
    private final ClaimType type;
    private final double amount;
    private final String itemBase64;
    private final long createdAt;

    public AuctionClaim(String id, UUID playerUuid, ClaimType type, double amount, String itemBase64, long createdAt) {
        this.id = id;
        this.playerUuid = playerUuid;
        this.type = type;
        this.amount = amount;
        this.itemBase64 = itemBase64;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public ClaimType getType() {
        return type;
    }

    public double getAmount() {
        return amount;
    }

    public String getItemBase64() {
        return itemBase64;
    }

    public ItemStack createItemStack() {
        if (itemBase64 == null || itemBase64.isEmpty()) {
            return null;
        }
        return AuctionListing.decodeItem(itemBase64);
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
