package com.ultimatesmp.auction;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.model.AuctionClaim;
import com.ultimatesmp.model.AuctionListing;
import com.ultimatesmp.util.NumberFormatter;
import com.ultimatesmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class AuctionGui {

    private static final int ITEMS_PER_PAGE = 45;
    private final UltimateSMPCorePlugin plugin;
    private final NamespacedKey listingKey;
    private final NamespacedKey claimKey;

    public AuctionGui(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
        this.listingKey = new NamespacedKey(plugin, "ah_listing_id");
        this.claimKey = new NamespacedKey(plugin, "ah_claim_id");
    }

    public void openBrowse(Player player, int page) {
        List<AuctionListing> listings = plugin.getAuctionManager().getActiveListings();
        int totalPages = Math.max(1, (int) Math.ceil(listings.size() / (double) ITEMS_PER_PAGE));
        int currentPage = Math.max(0, Math.min(page, totalPages - 1));

        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.AUCTION_BROWSE);
        holder.setPage(currentPage);
        Inventory inv = Bukkit.createInventory(holder, 54,
                TextUtil.color("&8&lالمزاد المفتوح | صفحة " + (currentPage + 1) + "/" + totalPages));
        holder.setInventory(inv);

        String sym = plugin.getEconomyManager().getCurrencySymbol();
        int start = currentPage * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, listings.size());

        for (int i = start; i < end; i++) {
            AuctionListing listing = listings.get(i);
            ItemStack item = listing.createItemStack();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                List<String> lore = new ArrayList<>();
                lore.add("&8&m--------------------");
                lore.add("&7البائع: &e" + listing.getSellerName());
                lore.add("&7السعر: &a" + sym + NumberFormatter.format(listing.getPrice()));
                lore.add("&7الوقت المتبقي: &b" + TextUtil.formatDuration(listing.getExpiresAt() - System.currentTimeMillis()));
                lore.add("&8&m--------------------");
                lore.add(listing.getSellerUuid().equals(player.getUniqueId())
                        ? "&eهذا عرضك (أدره من عروضي)"
                        : "&a▸ اضغط للشراء الآن");
                meta.lore(TextUtil.colorList(lore));
                meta.getPersistentDataContainer().set(listingKey, PersistentDataType.STRING, listing.getId());
                item.setItemMeta(meta);
            }
            inv.setItem(i - start, item);
        }

        ItemStack bar = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) inv.setItem(i, bar);

        if (currentPage > 0) {
            inv.setItem(45, TextUtil.createItem(Material.ARROW, "&e&lالسابق", List.of()));
        }
        int myCount = plugin.getAuctionManager().getPlayerListings(player.getUniqueId()).size();
        inv.setItem(48, TextUtil.createItem(Material.CHEST, "&b&lعروضي (&f" + myCount + "&b)", List.of("&7إلغاء معروضاتك")));
        inv.setItem(49, TextUtil.createItem(Material.EMERALD,
                "&a&lرصيدك: &f" + plugin.getEconomyManager().formatWithSymbol(plugin.getEconomyManager().getBalance(player.getUniqueId())),
                List.of("&7للعرض: &e/ah sell <السعر>")));
        int claimsCount = plugin.getAuctionManager().getPlayerClaims(player.getUniqueId()).size();
        inv.setItem(50, TextUtil.createItem(claimsCount > 0 ? Material.GOLD_BLOCK : Material.HOPPER,
                "&6&lالأرباح والمستردات (&f" + claimsCount + "&6)", List.of("&7جمع الأرباح والأغراض المنتهية")));
        inv.setItem(51, TextUtil.createItem(Material.SUNFLOWER, "&e&lتحديث", List.of()));
        if (currentPage < totalPages - 1) {
            inv.setItem(53, TextUtil.createItem(Material.ARROW, "&e&lالتالي", List.of()));
        }
        player.openInventory(inv);
    }

    public void openMyListings(Player player) {
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.AUCTION_MY_LISTINGS);
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.color("&8&lعروضي في المزاد"));
        holder.setInventory(inv);

        List<AuctionListing> mine = plugin.getAuctionManager().getPlayerListings(player.getUniqueId());
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        for (int i = 0; i < Math.min(45, mine.size()); i++) {
            AuctionListing listing = mine.get(i);
            ItemStack item = listing.createItemStack();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.lore(TextUtil.colorList(List.of(
                        "&7السعر: &a" + sym + NumberFormatter.format(listing.getPrice()),
                        "&7المتبقي: &b" + TextUtil.formatDuration(listing.getExpiresAt() - System.currentTimeMillis()),
                        "&c▸ اضغط لإلغاء العرض"
                )));
                meta.getPersistentDataContainer().set(listingKey, PersistentDataType.STRING, listing.getId());
                item.setItemMeta(meta);
            }
            inv.setItem(i, item);
        }

        ItemStack bar = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) inv.setItem(i, bar);
        inv.setItem(45, TextUtil.createItem(Material.ARROW, "&c&lرجوع", List.of()));
        player.openInventory(inv);
    }

    public void openClaims(Player player) {
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.AUCTION_CLAIMS);
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.color("&8&lالأرباح والمستردات"));
        holder.setInventory(inv);

        List<AuctionClaim> claims = plugin.getAuctionManager().getPlayerClaims(player.getUniqueId());
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        for (int i = 0; i < Math.min(45, claims.size()); i++) {
            AuctionClaim claim = claims.get(i);
            ItemStack icon = claim.getType() == AuctionClaim.ClaimType.MONEY
                    ? TextUtil.createItem(Material.GOLD_INGOT, "&a&lأرباح: " + sym + NumberFormatter.format(claim.getAmount()),
                    List.of("&a▸ اضغط لإضافة المبلغ لرصيدك"))
                    : claim.createItemStack();
            if (icon == null) icon = new ItemStack(Material.BARRIER);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.getPersistentDataContainer().set(claimKey, PersistentDataType.STRING, claim.getId());
                icon.setItemMeta(meta);
            }
            inv.setItem(i, icon);
        }

        ItemStack bar = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) inv.setItem(i, bar);
        inv.setItem(45, TextUtil.createItem(Material.ARROW, "&c&lرجوع", List.of()));
        player.openInventory(inv);
    }

    public void handleClick(Player player, MenuHolder holder, Inventory inv, int slot) {
        if (slot < 0 || slot >= 54) return;
        MenuHolder.MenuType type = holder.getType();
        if (type == MenuHolder.MenuType.AUCTION_BROWSE) {
            if (slot == 45 && holder.getPage() > 0) {
                openBrowse(player, holder.getPage() - 1);
            } else if (slot == 53) {
                openBrowse(player, holder.getPage() + 1);
            } else if (slot == 48) {
                openMyListings(player);
            } else if (slot == 50) {
                openClaims(player);
            } else if (slot == 51) {
                openBrowse(player, holder.getPage());
            } else if (slot < 45) {
                ItemStack clicked = inv.getItem(slot);
                if (clicked == null || !clicked.hasItemMeta()) return;
                String id = clicked.getItemMeta().getPersistentDataContainer().get(listingKey, PersistentDataType.STRING);
                if (id != null && plugin.getAuctionManager().buyListing(player, id)) {
                    openBrowse(player, holder.getPage());
                }
            }
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.1f);
        } else if (type == MenuHolder.MenuType.AUCTION_MY_LISTINGS) {
            if (slot == 45) {
                openBrowse(player, 0);
            } else if (slot < 45) {
                ItemStack clicked = inv.getItem(slot);
                if (clicked == null || !clicked.hasItemMeta()) return;
                String id = clicked.getItemMeta().getPersistentDataContainer().get(listingKey, PersistentDataType.STRING);
                if (id != null && plugin.getAuctionManager().cancelListing(player, id)) {
                    openMyListings(player);
                }
            }
        } else if (type == MenuHolder.MenuType.AUCTION_CLAIMS) {
            if (slot == 45) {
                openBrowse(player, 0);
            } else if (slot < 45) {
                ItemStack clicked = inv.getItem(slot);
                if (clicked == null || !clicked.hasItemMeta()) return;
                String id = clicked.getItemMeta().getPersistentDataContainer().get(claimKey, PersistentDataType.STRING);
                if (id != null && plugin.getAuctionManager().redeemClaim(player, id)) {
                    openClaims(player);
                }
            }
        }
    }
}
