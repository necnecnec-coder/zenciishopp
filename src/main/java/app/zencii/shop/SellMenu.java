package app.zencii.shop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** /sell: esyalari koy, onayla. Onaylamadan kapatilirsa her sey geri verilir. */
final class SellMenu {

    private static final int AREA = 45;

    private final ShopPlugin plugin;

    SellMenu(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    void open(Player player) {
        Screen screen = new Screen();
        screen.draw();
        screen.open(player);
    }

    private final class Screen extends Gui {

        Screen() {
            super("<green><bold>Esya Sat", 6, false);
        }

        void draw() {
            double total = 0;
            for (int i = 0; i < AREA; i++) total += plugin.prices().value(inventory.getItem(i));
            for (int i = AREA; i < 54; i++) set(i, item(Material.BLACK_STAINED_GLASS_PANE, " "), null);
            set(49, item(Material.GOLD_INGOT, "<gold><bold>Toplam: " + plugin.money(total),
                    "<gray>Satilamayan esyalar geri verilir"), null);
        }

        private Player owner;

        @Override
        void open(Player player) {
            owner = player;
            set(47, item(Material.LIME_CONCRETE, "<green><bold>SAT", "<gray>Tikla ve sat"), c -> {
                sell(player, inventory, 0, AREA);
                refresh(player);
            });
            set(51, item(Material.RED_CONCRETE, "<red><bold>Vazgec", "<gray>Esyalarin geri verilir"),
                    c -> plugin.getServer().getScheduler().runTask(plugin, () -> player.closeInventory()));
            super.open(player);
        }

        @Override
        boolean allowsItems() {
            return true;
        }

        @Override
        void refresh(Player player) {
            double total = 0;
            for (int i = 0; i < AREA; i++) total += plugin.prices().value(inventory.getItem(i));
            set(49, item(Material.GOLD_INGOT, "<gold><bold>Toplam: " + plugin.money(total),
                    "<gray>Satilamayan esyalar geri verilir"), null);
        }

        @Override
        void click(Player player, int slot, ClickType type, ItemStack current) {
            if (type.isLeftClick() || type.isRightClick()) super.click(player, slot, type, current);
        }

        @Override
        void onClose(Player player) {
            for (int i = 0; i < AREA; i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack == null) continue;
                inventory.setItem(i, null);
                give(player, stack);
            }
        }
    }

    static void give(Player player, ItemStack stack) {
        if (player.isDead()) {
            player.getWorld().dropItemNaturally(player.getLocation(), stack);
            return;
        }
        player.getInventory().addItem(stack).values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    void hand(Player player) {
        int slot = player.getInventory().getHeldItemSlot();
        sell(player, player.getInventory(), slot, slot + 1);
    }

    void all(Player player) {
        sell(player, player.getInventory(), 0, 36);
    }

    private void sell(Player player, Inventory from, int start, int end) {
        Economy economy = plugin.economy();
        if (economy == null) {
            plugin.send(player, "<red>Ekonomi plugini bulunamadi.");
            return;
        }
        double total = 0;
        int count = 0;
        ItemStack[] taken = new ItemStack[end];
        for (int i = start; i < end; i++) {
            ItemStack stack = from.getItem(i);
            double value = plugin.prices().value(stack);
            if (value <= 0) continue;
            total += value;
            count += stack.getAmount();
            taken[i] = stack.clone();
            from.setItem(i, null);
        }
        if (count == 0) {
            plugin.send(player, "<red>Satilabilir esya yok. <gray>(Isimli, buyulu veya dolu esyalar satilmaz)");
            return;
        }
        if (!economy.depositPlayer(player, total).transactionSuccess()) {
            for (int i = start; i < end; i++) {
                if (taken[i] != null) from.setItem(i, taken[i]);
            }
            plugin.send(player, "<red>Para yatirilamadi, esyalarin geri verildi.");
            return;
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
        plugin.send(player, "<green>" + count + " esya satildi: <gold>" + plugin.money(total));
    }
}
