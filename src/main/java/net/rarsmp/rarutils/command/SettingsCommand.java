package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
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

public final class SettingsCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SettingsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        Optional<SettingsUserSupport.EditTarget> target = SettingsUserSupport.resolve(player, args, "rarutils.settings.others");
        if (target.isEmpty()) {
            if (args.length >= 1 && "user".equalsIgnoreCase(args[0])) {
                player.sendMessage("You do not have permission to edit other players' settings.");
            }
            return true;
        }
        SettingsUserSupport.EditTarget edit = target.get();
        plugin.getSettingsGuiService().open(
                edit.editor(),
                edit.editingOther() ? edit.targetId() : null,
                edit.editingOther() ? edit.targetName() : null,
                0);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player) || !player.hasPermission("rarutils.settings.others")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return TabCompleteUtil.filter(args[0], "user");
        }
        if (args.length == 2 && "user".equalsIgnoreCase(args[0])) {
            return TabCompleteUtil.onlinePlayers(args[1]);
        }
        return Collections.emptyList();
    }
}
