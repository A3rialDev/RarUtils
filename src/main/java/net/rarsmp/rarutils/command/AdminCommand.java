package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PluginMessages;
import net.rarsmp.rarutils.util.SettingsUserSupport;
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
import java.util.Optional;

public final class AdminCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public AdminCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("Usage: /admin settings [user <player>] | /adminsettings [user <player>]");
            return true;
        }
        if (!args[0].equalsIgnoreCase("settings")) {
            sender.sendMessage("Usage: /admin settings [user <player>] | /adminsettings [user <player>]");
            return true;
        }
        if (!player.hasPermission("rarutils.admin.settings")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }
        String[] settingsArgs = args.length > 1 ? java.util.Arrays.copyOfRange(args, 1, args.length) : new String[0];
        Optional<SettingsUserSupport.EditTarget> target = SettingsUserSupport.resolve(player, settingsArgs, "rarutils.admin.settings.others");
        if (target.isEmpty()) {
            if (settingsArgs.length >= 1 && "user".equalsIgnoreCase(settingsArgs[0])) {
                PluginMessages.send(plugin, player, "no-permission");
            }
            return true;
        }
        SettingsUserSupport.EditTarget edit = target.get();
        plugin.getAdminSettingsGuiService().open(
                edit.editor(),
                edit.editingOther() ? edit.targetId() : null,
                edit.editingOther() ? edit.targetName() : null,
                0);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return TabCompleteUtil.filter(args[0], "settings");
        }
        if (args.length == 2 && "settings".equalsIgnoreCase(args[0])) {
            if (sender.hasPermission("rarutils.admin.settings.others")) {
                return TabCompleteUtil.filter(args[1], "user");
            }
            return Collections.emptyList();
        }
        if (args.length == 3 && "settings".equalsIgnoreCase(args[0]) && "user".equalsIgnoreCase(args[1])
                && sender.hasPermission("rarutils.admin.settings.others")) {
            return TabCompleteUtil.onlinePlayers(args[2]);
        }
        return Collections.emptyList();
    }
}
