package net.rarsmp.rarutils.kits.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.kits.KitGuiService;
import net.rarsmp.rarutils.kits.KitTabUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class EditKitCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public EditKitCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /editkit.");
            return true;
        }
        if (!player.hasPermission("rarutils.kit.admin")) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cUsage: &f/editkit <kit>"));
            return true;
        }
        String kitId = args[0].toLowerCase();
        if (!plugin.getKitService().hasKit(kitId)) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cKit &f" + kitId + " &cnot found."));
            return true;
        }
        plugin.getKitGuiService().openEdit(player, kitId);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.kit.admin")) {
            return List.of();
        }
        if (args.length <= 1) {
            return KitTabUtil.matchKitIds(plugin, args.length == 0 ? "" : args[0]);
        }
        return List.of();
    }
}
