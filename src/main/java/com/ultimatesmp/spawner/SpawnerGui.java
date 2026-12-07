package com.ultimatesmp.spawner;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.gui.MenuHolder;
import com.ultimatesmp.model.VirtualSpawner;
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

import java.util.List;
import java.util.Map;

public class SpawnerGui {

    private static final int[] DROP_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };
    private final UltimateSMPCorePlugin plugin;
    private final NamespacedKey dropMaterialKey;

    public SpawnerGui(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
        this.dropMaterialKey = new NamespacedKey(plugin, "smp_spawner_drop_mat");
    }

    public void open(Player player, VirtualSpawner spawner) {
        MenuHolder holder = new MenuHolder(MenuHolder.MenuType.SPAWNER_STORAGE);
        holder.setVirtualSpawner(spawner);
        String typeName = TextUtil.prettifyEnum(spawner.getEntityType().name());
        Inventory inv = Bukkit.createInventory(holder, 45,
                TextUtil.color("&8&lمخزن السبونر | " + spawner.getStackCount() + "x " + typeName));
        holder.setInventory(inv);

        ItemStack border = TextUtil.createFiller(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < 45; i++) {
            if (i < 10 || i > 25 || i == 17 || i == 18) {
                inv.setItem(i, border);
            }
        }

        Map<Material, Integer> drops = spawner.getVirtualDrops();
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        double totalEstimatedValue = 0.0;
        int idx = 0;

        for (Map.Entry<Material, Integer> entry : drops.entrySet()) {
            Material mat = entry.getKey();
            int qty = entry.getValue();
            double unitPrice = plugin.getSellManager().getUnitSellPrice(mat);
            double stackValue = unitPrice > 0 ? unitPrice * qty : 0.0;
            totalEstimatedValue += stackValue;

            if (idx < DROP_SLOTS.length) {
                ItemStack icon = TextUtil.createItem(
                        mat,
                        "&e&l" + TextUtil.prettifyEnum(mat.name()) + " &8(&fx" + NumberFormatter.format(qty) + "&8)",
                        List.of(
                                "&7الكمية المخزنة: &f" + NumberFormatter.formatExact(qty),
                                "&7سعر البيع الإجمالي: &a" + sym + NumberFormatter.format(stackValue),
                                "",
                                "&e▸ اضغط لسحب 64 حبة لحقيبتك"
                        )
                );
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    meta.getPersistentDataContainer().set(dropMaterialKey, PersistentDataType.STRING, mat.name());
                    icon.setItemMeta(meta);
                }
                inv.setItem(DROP_SLOTS[idx++], icon);
            }
        }

        int maxStorage = plugin.getConfig().getInt("spawners.max-virtual-storage", 10000);
        inv.setItem(38, TextUtil.createItem(
                Material.SPAWNER,
                "&6&lمعلومات السبونر الذكي",
                List.of(
                        "&7النوع: &e" + typeName,
                        "&7العدد المدمج: &a" + spawner.getStackCount() + "x",
                        "&7المخزون: &f" + NumberFormatter.formatExact(spawner.getTotalStoredItems()) + " / " + NumberFormatter.formatExact(maxStorage),
                        "&7القيمة التقديرية: &a" + sym + NumberFormatter.format(totalEstimatedValue)
                )
        ));

        inv.setItem(40, TextUtil.createItem(
                Material.EMERALD_BLOCK,
                "&a&lبيع الكل فوراً (Sell All)",
                List.of(
                        "&7تحويل جميع الغنائم المخزنة إلى مال",
                        "&7المبلغ المتوقع: &a" + sym + NumberFormatter.format(totalEstimatedValue),
                        "",
                        "&e▸ اضغط الآن للبيع الفوري!"
                )
        ));

        inv.setItem(42, TextUtil.createItem(
                Material.CHEST,
                "&b&lسحب الغنائم للحقيبة",
                List.of("&7سحب أكبر قدر ممكن لحقيبتك")
        ));

        player.openInventory(inv);
    }

    public void handleClick(Player player, MenuHolder holder, Inventory inv, int slot) {
        VirtualSpawner spawner = holder.getVirtualSpawner();
        if (spawner == null) return;

        if (slot == 40) {
            sellAllDrops(player, spawner);
            open(player, spawner);
            return;
        }
        if (slot == 42) {
            withdrawAllPossible(player, spawner);
            open(player, spawner);
            return;
        }

        ItemStack clicked = inv.getItem(slot);
        if (clicked == null || !clicked.hasItemMeta()) return;
        String matName = clicked.getItemMeta().getPersistentDataContainer().get(dropMaterialKey, PersistentDataType.STRING);
        if (matName == null) return;

        Material mat = Material.matchMaterial(matName);
        if (mat == null) return;

        Map<Material, Integer> drops = spawner.getVirtualDrops();
        int available = drops.getOrDefault(mat, 0);
        if (available <= 0) return;

        int take = Math.min(available, mat.getMaxStackSize());
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(mat, take));
        int notAdded = overflow.values().stream().mapToInt(ItemStack::getAmount).sum();
        int actuallyTaken = take - notAdded;

        if (actuallyTaken > 0) {
            spawner.setDropAmount(mat, available - actuallyTaken);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.2f);
            open(player, spawner);
        } else {
            player.sendMessage(plugin.getMessage("shop-inventory-full"));
        }
    }

    private void sellAllDrops(Player player, VirtualSpawner spawner) {
        Map<Material, Integer> drops = spawner.getVirtualDrops();
        if (drops.isEmpty()) {
            player.sendMessage(plugin.getMessage("spawner-empty"));
            return;
        }

        double totalEarned = 0.0;
        int soldItems = 0;

        for (Map.Entry<Material, Integer> entry : drops.entrySet()) {
            double unit = plugin.getSellManager().getUnitSellPrice(entry.getKey());
            if (unit > 0) {
                totalEarned += unit * entry.getValue();
                soldItems += entry.getValue();
                spawner.setDropAmount(entry.getKey(), 0);
            }
        }

        if (soldItems == 0 || totalEarned <= 0) {
            player.sendMessage(plugin.getMessage("spawner-empty"));
            return;
        }

        plugin.getEconomyManager().deposit(player.getUniqueId(), player.getName(), totalEarned);
        String sym = plugin.getEconomyManager().getCurrencySymbol();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        player.sendMessage(plugin.getMessage("spawner-sold-all")
                .replace("{count}", NumberFormatter.formatExact(soldItems))
                .replace("{symbol}", sym)
                .replace("{total}", NumberFormatter.format(totalEarned)));
    }

    private void withdrawAllPossible(Player player, VirtualSpawner spawner) {
        Map<Material, Integer> drops = spawner.getVirtualDrops();
        if (drops.isEmpty()) {
            player.sendMessage(plugin.getMessage("spawner-empty"));
            return;
        }
        boolean withdrewAny = false;
        for (Map.Entry<Material, Integer> entry : drops.entrySet()) {
            Material mat = entry.getKey();
            int qty = entry.getValue();
            if (qty <= 0) continue;

            int give = Math.min(qty, 2304); // Up to full inventory capacity
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(mat, give));
            int notAdded = overflow.values().stream().mapToInt(ItemStack::getAmount).sum();
            int taken = give - notAdded;
            if (taken > 0) {
                spawner.setDropAmount(mat, qty - taken);
                withdrewAny = true;
            }
        }
        if (withdrewAny) {
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.2f);
            player.sendMessage(plugin.getMessage("spawner-withdrawn"));
        } else {
            player.sendMessage(plugin.getMessage("shop-inventory-full"));
        }
    }
}
