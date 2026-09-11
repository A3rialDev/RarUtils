package net.rarsmp.rarutils.home.command;

import net.rarsmp.rarutils.home.HomeNameUtil;
import net.rarsmp.rarutils.RarUtils;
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

public final class SetHomeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SetHomeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getHomesConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.home.set", "sethome")) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }
        if (plugin.getHomeService().isBlockedWorld(player.getWorld().getName())) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "blocked-world");
            return true;
        }
        String accent = plugin.getHomesConfig().getString("accent", "&#FF8C42");
        String name = args.length >= 1 ? HomeNameUtil.withHomePrefix(String.join(" ", args), accent)
                : HomeNameUtil.defaultName(plugin.getHomeService().getHomeCount(player.getUniqueId()) + 1, accent);
        if (!plugin.getHomeService().hasHome(player.getUniqueId(), name)
                && plugin.getHomeService().getHomeCount(player.getUniqueId()) >= plugin.getHomeService().getPlayerLimit(player)) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "max-homes");
            return true;
        }
        plugin.getHomeService().setHome(player, name).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-set", "{name}",
                                HomeNameUtil.forMessage(name, accent))));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return Collections.emptyList();
    }
}
