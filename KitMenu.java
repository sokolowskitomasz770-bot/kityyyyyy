package pl.kity;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class KitMenu implements InventoryHolder {
    private enum Type { MAIN, PREVIEW }

    private static final int BACK_SLOT = 49;

    private final KityPlugin plugin;
    private final Player player;
    private final Type type;
    private final Kit kit; // tylko dla PREVIEW
    private final Map<Integer, Kit> slotKits = new HashMap<>();
    private Inventory inventory;

    private KitMenu(KityPlugin plugin, Player player, Type type, Kit kit) {
        this.plugin = plugin;
        this.player = player;
        this.type = type;
        this.kit = kit;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    // ---------- otwieranie ----------

    public static void openMain(KityPlugin plugin, Player p) {
        KitMenu m = new KitMenu(plugin, p, Type.MAIN, null);
        int rows = Math.max(1, Math.min(6, plugin.getConfig().getInt("gui.rows", 3)));
        m.inventory = Bukkit.createInventory(m, rows * 9,
                Text.color(plugin.getConfig().getString("gui.title", "&8Kity")));
        m.refresh();
        p.openInventory(m.inventory);
    }

    public static void openPreview(KityPlugin plugin, Player p, Kit kit) {
        KitMenu m = new KitMenu(plugin, p, Type.PREVIEW, kit);
        String prefix = plugin.getConfig().getString("gui.preview-title", "&8Podglad: ");
        m.inventory = Bukkit.createInventory(m, 54, Text.color(prefix + kit.displayName()));
        for (int i = 45; i < 54; i++) m.inventory.setItem(i, m.filler());
        int i = 0;
        for (ItemStack it : kit.items()) {
            if (i >= 45) break;
            m.inventory.setItem(i++, it.clone());
        }
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta meta = back.getItemMeta();
        meta.displayName(Text.item(plugin.getConfig().getString("gui.back-button", "&cPowrot")));
        back.setItemMeta(meta);
        m.inventory.setItem(BACK_SLOT, back);
        p.openInventory(m.inventory);
    }

    // ---------- budowanie glownego menu ----------

    /** Przebudowuje zawartosc (np. po odebraniu kitu, zeby odswiezyc cooldowny). */
    public void refresh() {
        slotKits.clear();
        ItemStack filler = filler();
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, filler);

        List<Kit> auto = new ArrayList<>();
        for (Kit k : plugin.manager().kits()) {
            if (k.slot() >= 0 && k.slot() < inventory.getSize() && !slotKits.containsKey(k.slot())) {
                slotKits.put(k.slot(), k);
            } else {
                auto.add(k);
            }
        }
        int next = 0;
        for (Kit k : auto) {
            while (next < inventory.getSize() && slotKits.containsKey(next)) next++;
            if (next >= inventory.getSize()) break;
            slotKits.put(next, k);
        }
        for (Map.Entry<Integer, Kit> e : slotKits.entrySet()) {
            inventory.setItem(e.getKey(), kitItem(e.getValue()));
        }
    }

    private ItemStack filler() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (m == null || !m.isItem()) m = Material.GRAY_STAINED_GLASS_PANE;
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.space());
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack kitItem(Kit k) {
        KitManager m = plugin.manager();
        boolean allowed = player.hasPermission(k.permission());
        long cd = m.cooldownFor(player, k);
        long rem = m.remaining(player, k);

        String state = !allowed ? "locked" : (rem > 0 ? "cooldown" : "ready");
        String cdText = cd == 0 ? "brak" : (cd < 0 ? "jednorazowy" : Text.time(cd * 1000L));
        String remText = rem == Long.MAX_VALUE ? "nigdy (juz odebrany)" : Text.time(rem);

        ItemStack it = new ItemStack(k.icon());
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.item(k.displayName()));
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList("gui.lore." + state)) {
            lore.add(Text.item(line.replace("{cooldown}", cdText).replace("{remaining}", remText)));
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        it.setItemMeta(meta);
        return it;
    }

    // ---------- klikniecia ----------

    public void handleClick(Player p, int rawSlot, ClickType click) {
        if (type == Type.PREVIEW) {
            if (rawSlot == BACK_SLOT) {
                Bukkit.getScheduler().runTask(plugin, () -> openMain(plugin, p));
            }
            return;
        }

        Kit k = slotKits.get(rawSlot);
        if (k == null) return;

        if (click.isRightClick()) {
            Bukkit.getScheduler().runTask(plugin, () -> openPreview(plugin, p, k));
            return;
        }
        if (!click.isLeftClick()) return;

        plugin.claim(p, k);
        if (plugin.getConfig().getBoolean("close-on-claim", false)) {
            Bukkit.getScheduler().runTask(plugin, () -> p.closeInventory());
        } else {
            refresh();
        }
    }
}
