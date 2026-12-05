package pl.kity;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AdminCommand implements CommandExecutor, TabCompleter {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final List<String> SUBS = List.of(
            "create", "delete", "setitems", "setcooldown", "seticon", "setname", "setslot",
            "reset", "list", "reload", "help");

    private final KityPlugin plugin;

    public AdminCommand(KityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kity.admin")) {
            plugin.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(sender, args);
            case "delete" -> delete(sender, args);
            case "setitems" -> setItems(sender, args);
            case "setcooldown" -> setCooldown(sender, args);
            case "seticon" -> setIcon(sender, args);
            case "setname" -> setName(sender, args);
            case "setslot" -> setSlot(sender, args);
            case "reset" -> reset(sender, args);
            case "list" -> list(sender);
            case "reload" -> {
                plugin.reload();
                plugin.sendRaw(sender, "&aPrzeladowano konfiguracje i kity.");
            }
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender s) {
        plugin.sendRaw(s, "&bKomendy administracyjne:");
        plugin.sendRaw(s, "&f/akit create <nazwa> [cooldown_sek] &7- tworzy kit z Twojego ekwipunku");
        plugin.sendRaw(s, "&f/akit setitems <nazwa> &7- podmienia zawartosc na Twoj ekwipunek");
        plugin.sendRaw(s, "&f/akit setcooldown <nazwa> <sek> &7- 0 = brak, -1 = jednorazowy");
        plugin.sendRaw(s, "&f/akit seticon <nazwa> &7- ikona z przedmiotu w rece");
        plugin.sendRaw(s, "&f/akit setname <nazwa> <tekst z &kolorami> &7- nazwa w menu");
        plugin.sendRaw(s, "&f/akit setslot <nazwa> <slot|-1> &7- pozycja w menu");
        plugin.sendRaw(s, "&f/akit reset <gracz> <nazwa|all> &7- zeruje cooldown");
        plugin.sendRaw(s, "&f/akit delete <nazwa>, /akit list, /akit reload");
    }

    private Kit need(CommandSender s, String[] args, int minArgs) {
        if (args.length < minArgs) {
            help(s);
            return null;
        }
        Kit k = plugin.manager().get(args[1]);
        if (k == null) plugin.send(s, "unknown-kit");
        return k;
    }

    private List<ItemStack> inventoryItems(Player p) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && !it.getType().isAir()) items.add(it.clone());
        }
        return items;
    }

    private void create(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            plugin.sendRaw(s, "&cTylko gracz moze tworzyc kity.");
            return;
        }
        if (args.length < 2) {
            help(s);
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (!ID.matcher(id).matches()) {
            plugin.sendRaw(s, "&cNazwa moze miec tylko a-z, 0-9, _ i - (max 32 znaki).");
            return;
        }
        if (plugin.manager().get(id) != null) {
            plugin.sendRaw(s, "&cKit o tej nazwie juz istnieje. Uzyj /akit setitems " + id);
            return;
        }
        long cd = 3600;
        if (args.length >= 3) {
            try {
                cd = Long.parseLong(args[2]);
            } catch (NumberFormatException ex) {
                plugin.sendRaw(s, "&cCooldown musi byc liczba (sekundy).");
                return;
            }
        }
        List<ItemStack> items = inventoryItems(p);
        if (items.isEmpty()) {
            plugin.sendRaw(s, "&cTwoj ekwipunek jest pusty.");
            return;
        }
        String display = "&a&l" + Character.toUpperCase(id.charAt(0)) + id.substring(1);
        plugin.manager().add(new Kit(id, display, Material.CHEST, cd, -1, items));
        plugin.sendRaw(s, "&aUtworzono kit &f" + id + " &a(" + items.size() + " przedmiotow). "
                + "Uprawnienie: &f" + "kity.kit." + id);
    }

    private void delete(CommandSender s, String[] args) {
        Kit k = need(s, args, 2);
        if (k == null) return;
        plugin.manager().remove(k.id());
        plugin.sendRaw(s, "&aUsunieto kit &f" + k.id() + "&a.");
    }

    private void setItems(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            plugin.sendRaw(s, "&cTylko gracz.");
            return;
        }
        Kit k = need(s, args, 2);
        if (k == null) return;
        List<ItemStack> items = inventoryItems(p);
        if (items.isEmpty()) {
            plugin.sendRaw(s, "&cTwoj ekwipunek jest pusty.");
            return;
        }
        k.items(items);
        plugin.manager().saveKits();
        plugin.sendRaw(s, "&aZaktualizowano zawartosc kitu &f" + k.id() + "&a.");
    }

    private void setCooldown(CommandSender s, String[] args) {
        Kit k = need(s, args, 3);
        if (k == null) return;
        try {
            k.cooldown(Long.parseLong(args[2]));
        } catch (NumberFormatException ex) {
            plugin.sendRaw(s, "&cPodaj liczbe sekund (0 = brak, -1 = jednorazowy).");
            return;
        }
        plugin.manager().saveKits();
        plugin.sendRaw(s, "&aUstawiono cooldown kitu &f" + k.id() + " &ana &f" + k.cooldown() + "s&a.");
    }

    private void setIcon(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            plugin.sendRaw(s, "&cTylko gracz.");
            return;
        }
        Kit k = need(s, args, 2);
        if (k == null) return;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            plugin.sendRaw(s, "&cTrzymaj w rece przedmiot, ktory ma byc ikona.");
            return;
        }
        k.icon(hand.getType());
        plugin.manager().saveKits();
        plugin.sendRaw(s, "&aUstawiono ikone kitu &f" + k.id() + "&a.");
    }

    private void setName(CommandSender s, String[] args) {
        Kit k = need(s, args, 3);
        if (k == null) return;
        String name = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        k.displayName(name);
        plugin.manager().saveKits();
        plugin.sendRaw(s, "&aUstawiono nazwe: " + name);
    }

    private void setSlot(CommandSender s, String[] args) {
        Kit k = need(s, args, 3);
        if (k == null) return;
        try {
            int slot = Integer.parseInt(args[2]);
            if (slot < -1 || slot > 53) throw new NumberFormatException();
            k.slot(slot);
        } catch (NumberFormatException ex) {
            plugin.sendRaw(s, "&cSlot: liczba 0-53 albo -1 (automatycznie).");
            return;
        }
        plugin.manager().saveKits();
        plugin.sendRaw(s, "&aUstawiono slot kitu &f" + k.id() + " &ana &f" + k.slot() + "&a.");
    }

    @SuppressWarnings("deprecation")
    private void reset(CommandSender s, String[] args) {
        if (args.length < 3) {
            help(s);
            return;
        }
        OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
        if (target == null) target = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (target == null) {
            plugin.sendRaw(s, "&cNie znaleziono gracza.");
            return;
        }
        String id = args[2].equalsIgnoreCase("all") ? null : args[2];
        if (id != null && plugin.manager().get(id) == null) {
            plugin.send(s, "unknown-kit");
            return;
        }
        plugin.manager().reset(target.getUniqueId(), id);
        plugin.sendRaw(s, "&aZresetowano cooldown (" + (id == null ? "wszystkie kity" : id) + ") dla &f"
                + args[1] + "&a.");
    }

    private void list(CommandSender s) {
        if (plugin.manager().kits().isEmpty()) {
            plugin.sendRaw(s, "&7Brak kitow. Stworz pierwszy: /akit create <nazwa>");
            return;
        }
        for (Kit k : plugin.manager().kits()) {
            plugin.sendRaw(s, "&f" + k.id() + " &8| &7cooldown: &f" + k.cooldown()
                    + "s &8| &7przedmiotow: &f" + k.items().size() + " &8| " + k.displayName());
        }
    }

    // ---------- tab complete ----------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("kity.admin")) return List.of();
        if (args.length == 1) return filter(SUBS, args[0]);

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (List.of("delete", "setitems", "setcooldown", "seticon", "setname", "setslot").contains(sub)) {
                return filter(kitIds(), args[1]);
            }
            if (sub.equals("reset")) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return filter(names, args[1]);
            }
        }
        if (args.length == 3) {
            if (sub.equals("reset")) {
                List<String> ids = kitIds();
                ids.add("all");
                return filter(ids, args[2]);
            }
            if (sub.equals("setcooldown") || sub.equals("create")) {
                return filter(List.of("0", "-1", "600", "3600", "86400"), args[2]);
            }
        }
        return List.of();
    }

    private List<String> kitIds() {
        List<String> ids = new ArrayList<>();
        for (Kit k : plugin.manager().kits()) ids.add(k.id());
        return ids;
    }

    private static List<String> filter(List<String> options, String start) {
        String s = start.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(s)) out.add(o);
        return out;
    }
}
