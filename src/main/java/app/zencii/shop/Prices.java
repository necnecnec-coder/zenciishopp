package app.zencii.shop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Satis fiyatlari: prices.yml'deki degerler, eksikler tariflerden hesaplanir.
 * Son adimda her fiyat, o esyayi marketten alip uretme maliyetinin altina cekilir.
 */
final class Prices {

    /** Satis fiyati market maliyetinin en fazla bu orani olabilir. */
    private static final double MARGIN = 0.8;

    private record Made(Material result, int amount, List<RecipeChoice> inputs) {}

    private final ShopPlugin plugin;
    private final Store store;
    private final File file;
    private final YamlConfiguration yaml = new YamlConfiguration();
    private final Map<Material, Double> sell = new EnumMap<>(Material.class);
    private final Set<Material> blocked = EnumSet.noneOf(Material.class);

    Prices(ShopPlugin plugin, Store store) {
        this.plugin = plugin;
        this.store = store;
        this.file = new File(plugin.getDataFolder(), "prices.yml");
        if (!file.exists()) plugin.saveResource("prices.yml", false);
        try {
            yaml.load(file);
        } catch (Exception e) {
            throw new IllegalStateException("prices.yml okunamadi", e);
        }
    }

    void setOverride(Material material, double price) {
        yaml.set("fiyatlar." + material.name(), price);
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "prices.yml kaydedilemedi", e);
        }
        recompute();
    }

    void recompute() {
        sell.clear();
        blocked.clear();
        for (String name : yaml.getStringList("satilamaz")) {
            Material m = Material.matchMaterial(name);
            if (m != null) blocked.add(m);
        }
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.name().endsWith("_SPAWN_EGG")) blocked.add(m);
        }
        ConfigurationSection section = yaml.getConfigurationSection("fiyatlar");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material m = Material.matchMaterial(key);
                if (m != null) sell.put(m, Math.max(0, section.getDouble(key)));
            }
        }
        List<Made> recipes = recipes();
        Map<Material, Material> aliases = aliases();

        // Elle fiyati olmayanlar en ucuz tariften hesaplanir
        Set<Material> fixed = EnumSet.noneOf(Material.class);
        fixed.addAll(sell.keySet());
        for (int pass = 0; pass < 12; pass++) {
            boolean changed = false;
            for (Made made : recipes) {
                if (fixed.contains(made.result)) continue;
                double total = cost(made, sell);
                if (Double.isNaN(total)) continue;
                double each = total / made.amount;
                Double old = sell.get(made.result);
                if (old == null || each < old - 1e-9) {
                    sell.put(made.result, each);
                    changed = true;
                }
            }
            for (var alias : aliases.entrySet()) {
                Double base = sell.get(alias.getValue());
                if (base != null && sell.putIfAbsent(alias.getKey(), base) == null) changed = true;
            }
            if (!changed) break;
        }
        double fallback = yaml.getDouble("varsayilan", 1);
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && !m.isAir()) sell.putIfAbsent(m, fallback);
        }

        // Para kasma korumasi: marketten alip (ve craftlayip) satmak asla kar ettirmez
        Map<Material, Double> buy = new EnumMap<>(Material.class);
        for (Store.Category c : store.categories()) {
            c.items.forEach((m, price) -> buy.merge(m, price, Math::min));
        }
        for (int pass = 0; pass < 30; pass++) {
            boolean changed = false;
            for (Made made : recipes) {
                double total = cost(made, buy);
                if (Double.isNaN(total)) continue;
                double each = total / made.amount;
                Double old = buy.get(made.result);
                if (old == null || each < old - 1e-9) {
                    buy.put(made.result, each);
                    changed = true;
                }
            }
            for (var alias : aliases.entrySet()) {
                Double base = buy.get(alias.getValue());
                Double old = buy.get(alias.getKey());
                if (base != null && (old == null || base < old - 1e-9)) {
                    buy.put(alias.getKey(), base);
                    changed = true;
                }
            }
            if (!changed) break;
        }
        buy.forEach((m, price) -> sell.merge(m, price * MARGIN, Math::min));
    }

    /** Girdilerin toplam degeri; fiyati bilinmeyen girdi varsa NaN. */
    private static double cost(Made made, Map<Material, Double> values) {
        double total = 0;
        for (RecipeChoice input : made.inputs) {
            double best = Double.NaN;
            if (input instanceof RecipeChoice.MaterialChoice choice) {
                for (Material m : choice.getChoices()) {
                    Double v = values.get(m);
                    if (v != null && !(v >= best)) best = v;
                }
            }
            if (Double.isNaN(best)) return Double.NaN;
            total += best;
        }
        return total;
    }

    private static List<Made> recipes() {
        List<Made> list = new ArrayList<>();
        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            List<RecipeChoice> inputs = new ArrayList<>();
            if (recipe instanceof ShapedRecipe shaped) {
                Map<Character, RecipeChoice> map = shaped.getChoiceMap();
                for (String row : shaped.getShape()) {
                    for (char c : row.toCharArray()) {
                        if (map.get(c) != null) inputs.add(map.get(c));
                    }
                }
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                inputs.addAll(shapeless.getChoiceList());
            } else if (recipe instanceof CookingRecipe<?> cooking) {
                inputs.add(cooking.getInputChoice());
            } else if (recipe instanceof StonecuttingRecipe cutting) {
                inputs.add(cutting.getInputChoice());
            } else if (recipe instanceof SmithingRecipe smithing) {
                inputs.add(smithing.getBase());
                inputs.add(smithing.getAddition());
                if (smithing instanceof SmithingTransformRecipe transform) inputs.add(transform.getTemplate());
            }
            ItemStack result = recipe.getResult();
            if (inputs.isEmpty() || result.getType().isAir() || result.getAmount() < 1) continue;
            list.add(new Made(result.getType(), result.getAmount(), inputs));
        }
        return list;
    }

    /** Tarifsiz donusumler: anahtar esya, deger olan esyayla ayni fiyattadir. */
    private static Map<Material, Material> aliases() {
        Map<Material, Material> map = new HashMap<>();
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.isItem()) continue;
            String n = m.name();
            String base = null;
            if (n.startsWith("STRIPPED_")) base = n.substring(9);
            else if (n.endsWith("_CONCRETE")) base = n + "_POWDER";
            else if (n.endsWith("_SHULKER_BOX")) base = "SHULKER_BOX";
            else if (n.endsWith("_BUNDLE")) base = "BUNDLE";
            else if (n.startsWith("WAXED_")) base = n.substring(6);
            else if (n.startsWith("EXPOSED_")) base = n.substring(8);
            else if (n.startsWith("WEATHERED_")) base = n.substring(10);
            else if (n.startsWith("OXIDIZED_")) base = n.substring(9);
            else if (n.equals("CHIPPED_ANVIL") || n.equals("DAMAGED_ANVIL")) base = "ANVIL";
            if (base == null) continue;
            Material target = Material.getMaterial(base);
            if (target == null) target = Material.getMaterial(base + "_BLOCK");
            if (target != null) map.put(m, target);
        }
        return map;
    }

    double unit(Material material) {
        return blocked.contains(material) ? 0 : sell.getOrDefault(material, 0.0);
    }

    /**
     * Yiginin toplam satis degeri; satilamiyorsa 0.
     * Ismi, buyusu veya icerigi olan esyalar kazayla gitmesin diye satilmaz.
     */
    double value(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) return 0;
        ItemStack copy = stack.clone();
        double durability = 1;
        ItemMeta meta = copy.getItemMeta();
        if (meta instanceof Damageable damageable && damageable.hasDamage()) {
            int max = stack.getType().getMaxDurability();
            if (max > 0) durability = Math.max(0, (double) (max - damageable.getDamage()) / max);
            damageable.setDamage(0);
            copy.setItemMeta(meta);
        }
        if (!copy.isSimilar(new ItemStack(stack.getType()))) return 0;
        return Math.floor(unit(stack.getType()) * stack.getAmount() * durability * 100) / 100;
    }
}
