package net.rarsmp.rarutils.home.command;

import net.rarsmp.rarutils.home.Home;
import net.rarsmp.rarutils.home.HomeNameUtil;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class HomeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public HomeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getHomesConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.home", "home")) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.getHomeGuiService().openMain(player);
            return true;
        }

        Optional<String> homeName = resolveHomeName(player, args);
        if (homeName.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-not-found");
            return true;
        }

        boolean instant = args.length == 1 && isSlotArg(args[0]);
        plugin.getHomeTeleportService().beginTeleport(player, homeName.get(), instant);
        return true;
    }

    private Optional<String> resolveHomeName(Player player, String[] args) {
        if (args.length == 1 && isSlotArg(args[0])) {
            int slotIndex = Integer.parseInt(args[0]) - 1;
            List<String> names = plugin.getHomeService().getHomeNames(player.getUniqueId());
            if (slotIndex >= 0 && slotIndex < names.size()) {
                return Optional.of(names.get(slotIndex));
            }
            return Optional.empty();
        }

        String homeName = String.join(" ", args);
        return plugin.getHomeService().getHome(player.getUniqueId(), homeName).map(Home::getName);
    }

    private static boolean isSlotArg(String arg) {
        return arg.matches("\\d+");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }
        if (args.length > 1) {
            return Collections.emptyList();
        }
        String prefix = TabCompleteUtil.arg(args, 0).toLowerCase(Locale.ROOT);
        List<String> suggestions = plugin.getHomeService().getHomeNames(player.getUniqueId()).stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)
                        || HomeNameUtil.plain(name).toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
        if (suggestions.isEmpty() && prefix.matches("\\d*")) {
            int limit = plugin.getHomeService().getPlayerLimit(player);
            for (int i = 1; i <= limit; i++) {
                String slot = String.valueOf(i);
                if (slot.startsWith(prefix)) {
                    return List.of(slot);
                }
            }
        }
        return suggestions;
    }
}
