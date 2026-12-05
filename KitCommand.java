package pl.kity;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class KitCommand implements CommandExecutor, TabCompleter {
    private final KityPlugin plugin;

    public KitCommand(KityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Ta komenda jest tylko dla graczy.");
            return true;
        }
        if (!p.hasPermission("kity.use")) {
            plugin.send(p, "no-permission");
            return true;
        }
        if (args.length == 0) {
            KitMenu.openMain(plugin, p);
            return true;
        }
        Kit k = plugin.manager().get(args[0]);
        if (k == null) {
            plugin.send(p, "unknown-kit");
            return true;
        }
        plugin.claim(p, k);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length != 1 || !(sender instanceof Player p)) return out;
        String start = args[0].toLowerCase(Locale.ROOT);
        for (Kit k : plugin.manager().kits()) {
            if (p.hasPermission(k.permission()) && k.id().startsWith(start)) out.add(k.id());
        }
        return out;
    }
}
