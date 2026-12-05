package pl.kity;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class KitManager {
    public enum Result { OK, OK_DROPPED, NO_PERMISSION, COOLDOWN }

    private final KityPlugin plugin;
    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> used = new HashMap<>();
    private final File kitsFile;
    private final File dataFile;
    private boolean dirty = false;

    public KitManager(KityPlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.kitsFile = new File(plugin.getDataFolder(), "kits.yml");
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
    }

    // ---------- ladowanie / zapis ----------

    public void load() {
        kits.clear();
        used.clear();

        YamlConfiguration y = YamlConfiguration.loadConfiguration(kitsFile);
        ConfigurationSection root = y.getConfigurationSection("kits");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(id);
                if (s == null) continue;
                Material icon = Material.matchMaterial(s.getString("icon", "CHEST"));
                if (icon == null || !icon.isItem()) icon = Material.CHEST;
                List<ItemStack> items = new ArrayList<>();
                List<?> raw = s.getList("items");
                if (raw != null) {
                    for (Object o : raw) {
                        if (o instanceof ItemStack is) items.add(is);
                    }
                }
                String key = id.toLowerCase(Locale.ROOT);
                kits.put(key, new Kit(key, s.getString("display-name", "&a" + id), icon,
                        s.getLong("cooldown", 0), s.getInt("slot", -1), items));
            }
        }

        YamlConfiguration d = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection players = d.getConfigurationSection("players");
        if (players != null) {
            for (String u : players.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(u);
                } catch (IllegalArgumentException ex) {
                    continue;
                }
                ConfigurationSection ks = players.getConfigurationSection(u);
                if (ks == null) continue;
                Map<String, Long> m = new HashMap<>();
                for (String kitId : ks.getKeys(false)) m.put(kitId, ks.getLong(kitId));
                used.put(uuid, m);
            }
        }
    }

    public void saveKits() {
        YamlConfiguration y = new YamlConfiguration();
        for (Kit k : kits.values()) {
            String p = "kits." + k.id() + ".";
            y.set(p + "display-name", k.displayName());
            y.set(p + "icon", k.icon().name());
            y.set(p + "cooldown", k.cooldown());
            y.set(p + "slot", k.slot());
            y.set(p + "items", k.items());
        }
        try {
            y.save(kitsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nie udalo sie zapisac kits.yml: " + ex.getMessage());
        }
    }

    /** Zapisuje czasy odebrania kitow (jesli sie zmienily). */
    public void flushData(boolean async) {
        if (!dirty) return;
        dirty = false;
        YamlConfiguration d = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Long>> e : used.entrySet()) {
            for (Map.Entry<String, Long> k : e.getValue().entrySet()) {
                d.set("players." + e.getKey() + "." + k.getKey(), k.getValue());
            }
        }
        final String text = d.saveToString();
        Runnable write = () -> {
            try {
                Files.writeString(dataFile.toPath(), text, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                plugin.getLogger().warning("Nie udalo sie zapisac data.yml: " + ex.getMessage());
            }
        };
        if (async && plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, write);
        } else {
            write.run();
        }
    }

    // ---------- zarzadzanie kitami ----------

    public Collection<Kit> kits() { return kits.values(); }

    public Kit get(String id) {
        return id == null ? null : kits.get(id.toLowerCase(Locale.ROOT));
    }

    public void add(Kit kit) {
        kits.put(kit.id(), kit);
        saveKits();
    }

    public boolean remove(String id) {
        boolean ok = kits.remove(id.toLowerCase(Locale.ROOT)) != null;
        if (ok) saveKits();
        return ok;
    }

    public boolean reset(UUID uuid, String kitIdOrNull) {
        Map<String, Long> m = used.get(uuid);
        if (m == null) return false;
        if (kitIdOrNull == null) m.clear();
        else m.remove(kitIdOrNull.toLowerCase(Locale.ROOT));
        dirty = true;
        return true;
    }

    // ---------- cooldowny / uprawnienia (LuckPerms) ----------

    /**
     * Cooldown w sekundach dla gracza. Mozna go skrocic uprawnieniem
     * kity.cooldown.&lt;kit&gt;.&lt;sekundy&gt; nadanym w LuckPerms (np. dla rangi VIP).
     * 0 = brak, -1 = jednorazowy.
     */
    public long cooldownFor(Player p, Kit k) {
        long base = k.cooldown();
        if (base <= 0) return base;
        String prefix = "kity.cooldown." + k.id() + ".";
        long best = base;
        for (PermissionAttachmentInfo info : p.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            if (!perm.startsWith(prefix)) continue;
            try {
                long v = Long.parseLong(perm.substring(prefix.length()));
                if (v >= 0 && v < best) best = v;
            } catch (NumberFormatException ignored) {
                // np. kity.cooldown.start.* - pomijamy
            }
        }
        return best;
    }

    /** Pozostaly czas w ms; 0 = mozna odebrac; Long.MAX_VALUE = kit jednorazowy juz odebrany. */
    public long remaining(Player p, Kit k) {
        if (p.hasPermission("kity.bypass.cooldown")) return 0;
        long cd = cooldownFor(p, k);
        if (cd == 0) return 0;
        Map<String, Long> m = used.get(p.getUniqueId());
        if (m == null) return 0;
        Long last = m.get(k.id());
        if (last == null) return 0;
        if (cd < 0) return Long.MAX_VALUE;
        return Math.max(0, last + cd * 1000L - System.currentTimeMillis());
    }

    public Result claim(Player p, Kit k) {
        if (!p.hasPermission(k.permission())) return Result.NO_PERMISSION;
        if (remaining(p, k) > 0) return Result.COOLDOWN;
        boolean dropped = give(p, k);
        used.computeIfAbsent(p.getUniqueId(), u -> new HashMap<>()).put(k.id(), System.currentTimeMillis());
        dirty = true;
        return dropped ? Result.OK_DROPPED : Result.OK;
    }

    /** @return true, jesli cos nie zmiescilo sie w ekwipunku i wypadlo na ziemie */
    private boolean give(Player p, Kit k) {
        boolean autoEquip = plugin.getConfig().getBoolean("auto-equip-armor", true);
        PlayerInventory inv = p.getInventory();
        boolean dropped = false;

        for (ItemStack original : k.items()) {
            ItemStack item = original.clone();
            if (autoEquip) {
                EquipmentSlot slot = armorSlot(item.getType());
                if (slot != null) {
                    ItemStack current = inv.getItem(slot);
                    if (current == null || current.getType().isAir()) {
                        inv.setItem(slot, item);
                        continue;
                    }
                }
            }
            Map<Integer, ItemStack> left = inv.addItem(item);
            for (ItemStack rest : left.values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), rest);
                dropped = true;
            }
        }
        return dropped;
    }

    private static EquipmentSlot armorSlot(Material m) {
        String n = m.name();
        if (n.endsWith("_HELMET")) return EquipmentSlot.HEAD;
        if (n.endsWith("_CHESTPLATE")) return EquipmentSlot.CHEST;
        if (n.endsWith("_LEGGINGS")) return EquipmentSlot.LEGS;
        if (n.endsWith("_BOOTS")) return EquipmentSlot.FEET;
        return null;
    }
}
