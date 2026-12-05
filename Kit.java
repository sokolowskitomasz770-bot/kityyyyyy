package pl.kity;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class Kit {
    private final String id;
    private String displayName;
    private Material icon;
    private long cooldown; // sekundy; 0 = brak, -1 = jednorazowy
    private int slot;      // -1 = automatycznie
    private List<ItemStack> items;

    public Kit(String id, String displayName, Material icon, long cooldown, int slot, List<ItemStack> items) {
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
        this.cooldown = cooldown;
        this.slot = slot;
        this.items = new ArrayList<>(items);
    }

    public String id() { return id; }
    public String permission() { return "kity.kit." + id; }

    public String displayName() { return displayName; }
    public void displayName(String v) { this.displayName = v; }

    public Material icon() { return icon; }
    public void icon(Material v) { this.icon = v; }

    public long cooldown() { return cooldown; }
    public void cooldown(long v) { this.cooldown = v; }

    public int slot() { return slot; }
    public void slot(int v) { this.slot = v; }

    public List<ItemStack> items() { return items; }
    public void items(List<ItemStack> v) { this.items = new ArrayList<>(v); }
}
