package app.zencii.shop;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** /shopeditor: kategori gorunumu, urunler ve fiyatlar. */
final class Editor {

    private final ShopPlugin plugin;

    Editor(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean denied(Player player) {
        return !player.hasPermission("zencii.shop.admin");
    }

    private void changed() {
        plugin.store().save();
        plugin.prices().recompute();
    }

    void main(Player player) {
        if (denied(player)) return;
        Gui gui = new Gui("<red><bold>Market Duzenleyici", 6, true);
        for (Store.Category c : plugin.store().categories()) {
            gui.set(c.slot, Gui.item(c.icon, c.name, "<gray>" + c.items.size() + " urun", " ",
                    "<green>Sol tik: <gray>urunleri duzenle", "<aqua>Sag tik: <gray>gorunumu duzenle"), click -> {
                if (click.isRightClick()) look(player, c);
                else items(player, c, 0);
            });
        }
        gui.set(49, Gui.item(Material.LIME_DYE, "<green><bold>Yeni kategori"),
                click -> look(player, plugin.store().create()));
        gui.open(player);
    }

    private void look(Player player, Store.Category c) {
        if (denied(player)) return;
        Gui gui = new Gui("<aqua><bold>Kategori Gorunumu", 6, true);
        gui.set(13, Gui.item(c.icon, c.name, "<gray>Ikon icin envanterindeki", "<gray>bir esyaya tikla"), null);
        gui.onOwnItem(stack -> {
            c.icon = stack.getType();
            plugin.store().save();
            look(player, c);
        });
        gui.set(29, Gui.item(Material.NAME_TAG, "<yellow><bold>Ismi degistir",
                "<gray>Renk kodu yazabilirsin, ornek:", "<gray>\\<red>\\<bold>Silahlar"),
                click -> plugin.prompt(player, "Yeni kategori ismini yaz", text -> {
                    c.name = text.length() > 80 ? text.substring(0, 80) : text;
                    plugin.store().save();
                    look(player, c);
                }));
        int position = 0;
        for (int i = 0; i < Gui.INNER.length; i++) if (Gui.INNER[i] == c.slot) position = i;
        final int index = position;
        gui.set(31, Gui.item(Material.COMPASS, "<aqua><bold>Menudeki yeri", "<gray>Sira: <white>" + (index + 1),
                "<green>Sol tik: <gray>ileri", "<red>Sag tik: <gray>geri"), click -> {
            int next = Math.floorMod(index + (click.isRightClick() ? -1 : 1), Gui.INNER.length);
            int target = Gui.INNER[next];
            // O yerdeki kategoriyle yer degistirir
            for (Store.Category other : plugin.store().categories()) {
                if (other != c && other.slot == target) other.slot = c.slot;
            }
            c.slot = target;
            plugin.store().save();
            look(player, c);
        });
        gui.set(33, Gui.item(Material.LAVA_BUCKET, "<red><bold>Kategoriyi sil", "<gray>Shift + sag tik"), click -> {
            if (click != ClickType.SHIFT_RIGHT) return;
            plugin.store().delete(c);
            plugin.prices().recompute();
            main(player);
        });
        gui.set(49, Gui.item(Material.OAK_DOOR, "<red>Geri"), click -> main(player));
        gui.open(player);
    }

    private void items(Player player, Store.Category c, int page) {
        if (denied(player)) return;
        List<Map.Entry<Material, Double>> list = new ArrayList<>(c.items.entrySet());
        int pages = Math.max(1, (list.size() + Gui.INNER.length - 1) / Gui.INNER.length);
        int current = Math.max(0, Math.min(page, pages - 1));
        Gui gui = new Gui("<green><bold>Urunler <dark_gray>(" + (current + 1) + "/" + pages + ")", 6, true);
        for (int i = 0; i < Gui.INNER.length; i++) {
            int index = current * Gui.INNER.length + i;
            if (index >= list.size()) break;
            Material m = list.get(index).getKey();
            gui.set(Gui.INNER[i], Gui.item(m, "<white><lang:" + m.translationKey() + ">",
                    "<gray>Alis: <gold>" + plugin.money(list.get(index).getValue()),
                    "<gray>Satis: <yellow>" + plugin.money(plugin.prices().unit(m)), " ",
                    "<green>Sol tik: <gray>fiyat duzenle", "<red>Shift + sag tik: <gray>kaldir"), click -> {
                if (click == ClickType.SHIFT_RIGHT) {
                    c.items.remove(m);
                    changed();
                    items(player, c, current);
                } else if (click.isLeftClick()) {
                    price(player, c, m);
                }
            });
        }
        gui.onOwnItem(stack -> {
            Material m = stack.getType();
            if (!c.items.containsKey(m)) {
                c.items.put(m, Math.max(1, Math.ceil(plugin.prices().unit(m) * 4)));
                changed();
            }
            items(player, c, Integer.MAX_VALUE);
        });
        gui.set(4, Gui.item(Material.BOOK, "<yellow><bold>Urun eklemek icin",
                "<gray>envanterindeki esyaya tikla"), null);
        if (current > 0) gui.set(48, Gui.item(Material.ARROW, "<yellow>Onceki"), x -> items(player, c, current - 1));
        if (current < pages - 1) gui.set(50, Gui.item(Material.ARROW, "<yellow>Sonraki"), x -> items(player, c, current + 1));
        gui.set(49, Gui.item(Material.OAK_DOOR, "<red>Geri"), x -> main(player));
        gui.open(player);
    }

    private void price(Player player, Store.Category c, Material m) {
        if (denied(player) || !c.items.containsKey(m)) return;
        double buy = c.items.get(m);
        Gui gui = new Gui("<gold><bold>Fiyat Ayari", 6, true);
        gui.set(13, Gui.item(m, "<white><lang:" + m.translationKey() + ">",
                "<gray>Alis: <gold>" + plugin.money(buy),
                "<gray>Satis: <yellow>" + plugin.money(plugin.prices().unit(m)), " ",
                "<dark_gray>Satis, alisin %80'ini gecemez"), null);
        int[] steps = {-1000, -100, -10, -1, 1, 10, 100};
        for (int i = 0; i < steps.length; i++) {
            int step = steps[i];
            gui.set(19 + i, Gui.item(step < 0 ? Material.RED_STAINED_GLASS : Material.LIME_STAINED_GLASS,
                    (step < 0 ? "<red><bold>" : "<green><bold>+") + step, "<gray>Alis fiyati"), x -> {
                c.items.put(m, Math.max(1, buy + step));
                changed();
                price(player, c, m);
            });
        }
        gui.set(30, Gui.item(Material.OAK_SIGN, "<gold><bold>Alis fiyatini yaz"),
                x -> ask(player, "Yeni ALIS fiyatini yaz", value -> {
                    c.items.put(m, value);
                    changed();
                    price(player, c, m);
                }));
        gui.set(32, Gui.item(Material.SPRUCE_SIGN, "<yellow><bold>Satis fiyatini yaz"),
                x -> ask(player, "Yeni SATIS fiyatini yaz", value -> {
                    plugin.prices().setOverride(m, value);
                    price(player, c, m);
                }));
        gui.set(49, Gui.item(Material.OAK_DOOR, "<red>Geri"), x -> items(player, c, 0));
        gui.open(player);
    }

    private void ask(Player player, String question, java.util.function.DoubleConsumer result) {
        plugin.prompt(player, question, text -> {
            try {
                double value = Double.parseDouble(text.replace(',', '.'));
                if (Double.isFinite(value) && value > 0 && value <= 1_000_000_000) {
                    result.accept(value);
                    return;
                }
            } catch (NumberFormatException ignored) {
                // asagida uyari verilir
            }
            plugin.send(player, "<red>Gecersiz sayi.");
            main(player);
        });
    }
}
