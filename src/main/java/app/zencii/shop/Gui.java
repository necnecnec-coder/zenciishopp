package app.zencii.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Butonlu menu. Satis ekrani bu sinifi genisletir. */
class Gui implements InventoryHolder {

    static final MiniMessage MM = MiniMessage.miniMessage();

    /** 6 satirlik menunun ic kismi. */
    static final int[] INNER = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    protected final Inventory inventory;
    private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
    private Consumer<ItemStack> ownItem;

    Gui(String title, int rows, boolean frame) {
        inventory = Bukkit.createInventory(this, rows * 9, MM.deserialize(title));
        if (!frame) return;
        int size = rows * 9;
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                boolean corner = i == 0 || i == 8 || i == size - 9 || i == size - 1;
                inventory.setItem(i, item(corner ? Material.ORANGE_STAINED_GLASS_PANE
                        : Material.BLACK_STAINED_GLASS_PANE, " "));
            }
        }
    }

    static ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(meta -> {
            meta.displayName(text(name));
            meta.lore(Arrays.stream(lore).map(Gui::text).toList());
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        });
        return stack;
    }

    static Component text(String mini) {
        return MM.deserialize(mini).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    void set(int slot, ItemStack stack, Consumer<ClickType> action) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, stack);
        if (action == null) actions.remove(slot);
        else actions.put(slot, action);
    }

    /** Oyuncu kendi envanterindeki bir esyaya tiklayinca. */
    void onOwnItem(Consumer<ItemStack> handler) {
        ownItem = handler;
    }

    void click(Player player, int slot, ClickType type, ItemStack current) {
        if (slot >= inventory.getSize()) {
            if (ownItem != null && current != null && !current.getType().isAir()) ownItem.accept(current);
            return;
        }
        Consumer<ClickType> action = actions.get(slot);
        if (action != null) action.accept(type);
    }

    boolean allowsItems() { return false; }

    void refresh(Player player) { }

    void onClose(Player player) { }

    void open(Player player) {
        player.openInventory(inventory);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
