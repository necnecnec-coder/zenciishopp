package app.zencii.shop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** /shop ekranlari. */
final class ShopMenus {

    private final ShopPlugin plugin;

    ShopMenus(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    void main(Player player) {
        Gui gui = new Gui("<gradient:#ffb300:#ff5e00><bold>Zencii Market</bold></gradient>", 6, true);
        for (Store.Category c : plugin.store().categories()) {
            gui.set(c.slot, Gui.item(c.icon, c.name, "<gray>" + c.items.size() + " urun", "<yellow>Tikla ve ac"),
                    click -> category(player, c, 0));
        }
        gui.set(48, Gui.item(Material.HOPPER, "<green><bold>Esya Sat", "<dark_gray>/sell"),
                click -> player.performCommand("sell"));
        Economy economy = plugin.economy();
        if (economy != null) {
            gui.set(49, Gui.item(Material.EMERALD, "<green><bold>Bakiyen",
                    "<white>" + plugin.money(economy.getBalance(player))), null);
        }
        gui.set(50, Gui.item(Material.BARRIER, "<red><bold>Kapat"), click -> player.closeInventory());
        gui.open(player);
    }

    private void category(Player player, Store.Category category, int page) {
        List<Map.Entry<Material, Double>> items = new ArrayList<>(category.items.entrySet());
        int pages = Math.max(1, (items.size() + Gui.INNER.length - 1) / Gui.INNER.length);
        int current = Math.max(0, Math.min(page, pages - 1));
        Gui gui = new Gui(category.name + " <dark_gray>(" + (current + 1) + "/" + pages + ")", 6, true);
        for (int i = 0; i < Gui.INNER.length; i++) {
            int index = current * Gui.INNER.length + i;
            if (index >= items.size()) break;
            Material material = items.get(index).getKey();
            double price = items.get(index).getValue();
            String name = "<white><bold><lang:" + material.translationKey() + ">";
            gui.set(Gui.INNER[i], Gui.item(material, name,
                    "<gray>Fiyat: <gold>" + plugin.money(price),
                    "<gray>Satis: <yellow>" + plugin.money(plugin.prices().unit(material)),
                    " ",
                    "<green>Sol tik: <gray>1 adet",
                    "<aqua>Shift + sol: <gray>16 adet",
                    "<light_purple>Sag tik: <gray>1 stack"), click -> {
                int max = material.getMaxStackSize();
                int amount = click.isRightClick() ? max : click.isShiftClick() ? Math.min(16, max) : 1;
                buy(player, material, price, amount);
                category(player, category, current);
            });
        }
        if (current > 0) gui.set(48, Gui.item(Material.ARROW, "<yellow>Onceki"), c -> category(player, category, current - 1));
        if (current < pages - 1) gui.set(50, Gui.item(Material.ARROW, "<yellow>Sonraki"), c -> category(player, category, current + 1));
        gui.set(49, Gui.item(Material.OAK_DOOR, "<red>Market"), c -> main(player));
        gui.open(player);
    }

    private void buy(Player player, Material material, double price, int amount) {
        Economy economy = plugin.economy();
        if (economy == null) {
            plugin.send(player, "<red>Ekonomi plugini bulunamadi.");
            return;
        }
        int space = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null) space += material.getMaxStackSize();
            else if (stack.isSimilar(new ItemStack(material))) space += material.getMaxStackSize() - stack.getAmount();
        }
        if (space < amount) {
            plugin.send(player, "<red>Envanterinde yer yok.");
            return;
        }
        double total = price * amount;
        if (!economy.has(player, total) || !economy.withdrawPlayer(player, total).transactionSuccess()) {
            plugin.send(player, "<red>Yetersiz bakiye. Gereken: <gold>" + plugin.money(total));
            return;
        }
        SellMenu.give(player, new ItemStack(material, amount));
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.2f);
        plugin.send(player, "<green>" + amount + "x <lang:" + material.translationKey() + "> alindi: <gold>"
                + plugin.money(total));
    }
}
