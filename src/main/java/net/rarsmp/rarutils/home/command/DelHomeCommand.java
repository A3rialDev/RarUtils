package net.rarsmp.rarutils.home.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.home.HomeHolder;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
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

public final class DelHomeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public DelHomeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getHomesConfig(), "player-only");
            return true;
        }

        if (args.length != 1) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "delhome-usage");
            return true;
        }

        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.home.delete", "delhome")) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }

        String name = args[0];
        if (plugin.getHomeService().getHome(player.getUniqueId(), name).isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-not-found");
            return true;
        }

        plugin.getHomeGuiService().openConfirmation(player, HomeHolder.GuiType.CONFIRM_DELETE, name);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return plugin.getHomeService().getHomeNames(player.getUniqueId()).stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
