package com.ultimatesmp.gui;

import com.ultimatesmp.model.VirtualSpawner;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public class MenuHolder implements InventoryHolder {

    public enum MenuType {
        SHOP_MAIN,
        SHOP_CATEGORY,
        SELL_GUI,
        AUCTION_BROWSE,
        AUCTION_MY_LISTINGS,
        AUCTION_CLAIMS,
        SPAWNER_STORAGE,
        BOUNTY_LIST,
        BALTOP
    }

    private final MenuType type;
    private Inventory inventory;
    private String categoryId;
    private int page;
    private VirtualSpawner virtualSpawner;

    public MenuHolder(MenuType type) {
        this.type = type;
    }

    public MenuType getType() {
        return type;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public VirtualSpawner getVirtualSpawner() {
        return virtualSpawner;
    }

    public void setVirtualSpawner(VirtualSpawner virtualSpawner) {
        this.virtualSpawner = virtualSpawner;
    }
}
