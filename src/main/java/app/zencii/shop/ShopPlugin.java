package app.zencii.shop;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ShopPlugin extends JavaPlugin implements Listener {

    /** Sohbete yazilacak cevabi bekleyen yoneticiler. */
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    private Store store;
    private Prices prices;
    private ShopMenus shop;
    private SellMenu sell;
    private Editor editor;

    @Override
    public void onEnable() {
        store = new Store(this);
        prices = new Prices(this, store);
        shop = new ShopMenus(this);
        sell = new SellMenu(this);
        editor = new Editor(this);
        getServer().getPluginManager().registerEvents(this, this);
        // Diger pluginlerin tarifleri de yuklensin diye ilk tick'te hesaplanir
        getServer().getScheduler().runTask(this, prices::recompute);
    }

    @Override
    public void onDisable() {
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Gui gui) {
                gui.onClose(player);
                player.closeInventory();
            }
        }
    }

    Store store() { return store; }
    Prices prices() { return prices; }
    ShopMenus shop() { return shop; }

    Economy economy() {
        RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
        return provider == null ? null : provider.getProvider();
    }

    /**
     * LuckPerms ile rank bonusu: zencii.shop.bonus.10 = %10 fazla satis parasi.
     * En fazla %25; boylece marketten alip satmak yine kar ettirmez.
     */
    int bonus(Player player) {
        int best = 0;
        for (var info : player.getEffectivePermissions()) {
            String permission = info.getPermission();
            if (!info.getValue() || !permission.startsWith("zencii.shop.bonus.")) continue;
            try {
                best = Math.max(best, Integer.parseInt(permission.substring("zencii.shop.bonus.".length())));
            } catch (NumberFormatException ignored) {
                // sayi olmayan izin yok sayilir
            }
        }
        return Math.min(25, best);
    }

    double withBonus(Player player, double total) {
        return Math.floor(total * (100 + bonus(player))) / 100;
    }

    String money(double amount) {
        Economy economy = economy();
        return economy == null ? String.format(Locale.US, "%,.2f", amount) : economy.format(amount);
    }

    void send(Player player, String mini) {
        player.sendMessage(Gui.MM.deserialize(
                "<gradient:#ffb300:#ff5e00><bold>Market</bold></gradient> <dark_gray>» " + mini));
    }

    void prompt(Player player, String question, Consumer<String> answer) {
        player.closeInventory();
        prompts.put(player.getUniqueId(), answer);
        send(player, "<yellow>" + question + " <gray>(vazgecmek icin: iptal)");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Bu komut sadece oyuncular icin.");
            return true;
        }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "shop" -> shop.main(player);
            case "sell" -> {
                String mode = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
                switch (mode) {
                    case "el", "hand" -> sell.hand(player);
                    case "hepsi", "all" -> {
                        if (args.length > 1 && args[1].equalsIgnoreCase("onayla")) sell.all(player);
                        else send(player, "<red>Envanterindeki (kusandiklarin haric) tum satilabilir esyalar, "
                                + "aletler dahil, satilacak! <yellow>/sell hepsi onayla");
                    }
                    default -> sell.open(player);
                }
            }
            case "shopeditor" -> editor.main(player);
            default -> { }
        }
        return true;
    }

    // ---- Menu olaylari ----
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Gui gui)) return;
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        int slot = event.getRawSlot();
        if (gui.allowsItems()) {
            // Satis menusu: alt satir kilitli, diger yerlere esya konabilir
            if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
            } else if (slot >= 45 && slot < 54) {
                event.setCancelled(true);
                gui.click(player, slot, event.getClick(), null);
            } else {
                getServer().getScheduler().runTask(this, () -> gui.refresh(player));
            }
            return;
        }
        event.setCancelled(true);
        ClickType type = event.getClick();
        if (!type.isLeftClick() && !type.isRightClick()) return;
        var current = event.getCurrentItem() == null ? null : event.getCurrentItem().clone();
        // Envanter acma/kapama tiklama olayinin disinda yapilmali
        getServer().getScheduler().runTask(this, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == gui) {
                gui.click(player, slot, type, current);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Gui gui)) return;
        if (!gui.allowsItems() || event.getRawSlots().stream().anyMatch(s -> s >= 45 && s < 54)) {
            event.setCancelled(true);
        } else if (event.getWhoClicked() instanceof Player player) {
            getServer().getScheduler().runTask(this, () -> gui.refresh(player));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Gui gui && event.getPlayer() instanceof Player player) {
            gui.onClose(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Consumer<String> answer = prompts.remove(event.getPlayer().getUniqueId());
        if (answer == null) return;
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Player player = event.getPlayer();
        getServer().getScheduler().runTask(this, () -> {
            if (!player.isOnline() || !player.hasPermission("zencii.shop.admin")) return;
            if (text.equalsIgnoreCase("iptal")) editor.main(player);
            else answer.accept(text);
        });
    }
}
