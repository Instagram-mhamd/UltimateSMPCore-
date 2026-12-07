package com.ultimatesmp.model;

import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.UUID;

public class AuctionListing {

    private final String id;
    private final UUID sellerUuid;
    private final String sellerName;
    private final String itemBase64;
    private final double price;
    private final long createdAt;
    private final long expiresAt;

    public AuctionListing(String id, UUID sellerUuid, String sellerName, String itemBase64,
                          double price, long createdAt, long expiresAt) {
        this.id = id;
        this.sellerUuid = sellerUuid;
        this.sellerName = sellerName;
        this.itemBase64 = itemBase64;
        this.price = price;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public static String encodeItem(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public static ItemStack decodeItem(String base64) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(base64));
    }

    public String getId() {
        return id;
    }

    public UUID getSellerUuid() {
        return sellerUuid;
    }

    public String getSellerName() {
        return sellerName;
    }

    public String getItemBase64() {
        return itemBase64;
    }

    public ItemStack createItemStack() {
        return decodeItem(itemBase64);
    }

    public double getPrice() {
        return price;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= expiresAt;
    }
}
