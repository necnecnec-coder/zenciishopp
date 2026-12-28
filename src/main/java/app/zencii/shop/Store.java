package app.zencii.shop;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** shop.yml: kategoriler ve urunler. */
final class Store {

    static final class Category {
        final String id;
        String name;
        Material icon;
        int slot;
        final Map<Material, Double> items = new LinkedHashMap<>();

        Category(String id, String name, Material icon, int slot) {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.slot = slot;
        }
    }

    private final ShopPlugin plugin;
    private final File file;
    private final Map<String, Category> categories = new LinkedHashMap<>();

    Store(ShopPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shop.yml");
        if (!file.exists()) plugin.saveResource("shop.yml", false);
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (Exception e) {
            // Bozuk dosyanin uzerine yazilmasin
            throw new IllegalStateException("shop.yml okunamadi", e);
        }
        ConfigurationSection root = yaml.getConfigurationSection("kategoriler");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            Material icon = Material.matchMaterial(s.getString("ikon", "CHEST"));
            Category category = new Category(id, s.getString("isim", id),
                    icon == null || !icon.isItem() ? Material.CHEST : icon, s.getInt("slot", 10));
            ConfigurationSection items = s.getConfigurationSection("urunler");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    Material material = Material.matchMaterial(key);
                    double price = items.getDouble(key);
                    if (material != null && material.isItem() && price > 0) category.items.put(material, price);
                    else plugin.getLogger().warning("Gecersiz urun: " + id + "." + key);
                }
            }
            categories.put(id, category);
        }
    }

    List<Category> categories() {
        return new ArrayList<>(categories.values());
    }

    Category create() {
        int n = 1;
        while (categories.containsKey("kategori" + n)) n++;
        int slot = 10;
        for (int free : Gui.INNER) {
            if (categories.values().stream().noneMatch(c -> c.slot == free)) {
                slot = free;
                break;
            }
        }
        Category category = new Category("kategori" + n, "<white><bold>Yeni Kategori", Material.CHEST, slot);
        categories.put(category.id, category);
        save();
        return category;
    }

    void delete(Category category) {
        categories.remove(category.id);
        save();
    }

    void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Category c : categories.values()) {
            String path = "kategoriler." + c.id + ".";
            yaml.set(path + "isim", c.name);
            yaml.set(path + "ikon", c.icon.name());
            yaml.set(path + "slot", c.slot);
            yaml.createSection(path + "urunler");
            c.items.forEach((material, price) -> yaml.set(path + "urunler." + material.name(), price));
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "shop.yml kaydedilemedi", e);
        }
    }
}
