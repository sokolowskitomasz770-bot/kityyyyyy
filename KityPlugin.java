package pl.kity;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class KityPlugin extends JavaPlugin {
    private KitManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new KitManager(this);
        manager.load();

        KitCommand kit = new KitCommand(this);
        AdminCommand admin = new AdminCommand(this);
        bind("kit", kit, kit);
        bind("akit", admin, admin);

        getServer().getPluginManager().registerEvents(new MenuListener(), this);

        // zapis czasow odebrania kitow co 5 minut (asynchronicznie)
        Bukkit.getScheduler().runTaskTimer(this, () -> manager.flushData(true), 6000L, 6000L);

        if (getServer().getPluginManager().getPlugin("LuckPerms") != null) {
            getLogger().info("Wykryto LuckPerms - uprawnienia kity.kit.<nazwa> dzialaja przez LuckPerms.");
        }
        getLogger().info("Zaladowano kitow: " + manager.kits().size());
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.flushData(false);
    }

    private void bind(String name, CommandExecutor exec, TabCompleter tab) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) return;
        cmd.setExecutor(exec);
        cmd.setTabCompleter(tab);
    }

    public KitManager manager() { return manager; }

    public void reload() {
        reloadConfig();
        manager.flushData(false);
        manager.load();
    }

    // ---------- wiadomosci ----------

    public String raw(String key) {
        return getConfig().getString("messages." + key, "&cBrak wiadomosci: " + key);
    }

    public void send(CommandSender to, String key, String... pairs) {
        String m = raw(key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            m = m.replace("{" + pairs[i] + "}", pairs[i + 1]);
        }
        sendRaw(to, m);
    }

    public void sendRaw(CommandSender to, String text) {
        to.sendMessage(Text.color(getConfig().getString("prefix", "") + text));
    }

    // ---------- odbieranie kitu (wspolne dla komendy i GUI) ----------

    public void claim(Player p, Kit k) {
        KitManager.Result result = manager.claim(p, k);
        switch (result) {
            case NO_PERMISSION -> {
                send(p, "kit-no-access", "kit", k.displayName());
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            }
            case COOLDOWN -> {
                long rem = manager.remaining(p, k);
                String time = rem == Long.MAX_VALUE ? "nigdy (kit jednorazowy)" : Text.time(rem);
                send(p, "kit-cooldown", "kit", k.displayName(), "time", time);
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            }
            case OK, OK_DROPPED -> {
                send(p, "kit-claimed", "kit", k.displayName());
                if (result == KitManager.Result.OK_DROPPED) send(p, "inventory-full");
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            }
        }
    }
}
