package com.ultimatesmp.model;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

public class ShopCategory {

    private final String id;
    private final int slot;
    private final Material icon;
    private final String displayName;
    private final String menuTitle;
    private final List<String> lore;
    private final List<ShopItem> items = new ArrayList<>();

    public ShopCategory(String id, int slot, Material icon, String displayName, String menuTitle, List<String> lore) {
        this.id = id;
        this.slot = slot;
        this.icon = icon;
        this.displayName = displayName;
        this.menuTitle = menuTitle;
        this.lore = lore;
    }

    public String getId() {
        return id;
    }

    public int getSlot() {
        return slot;
    }

    public Material getIcon() {
        return icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getMenuTitle() {
        return menuTitle;
    }

    public List<String> getLore() {
        return lore;
    }

    public List<ShopItem> getItems() {
        return items;
    }

    public void addItem(ShopItem item) {
        items.add(item);
    }
}
