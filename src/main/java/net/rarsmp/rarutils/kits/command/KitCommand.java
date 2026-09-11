package net.rarsmp.rarutils.kits.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class KitCommand implements CommandExecutor {

    private final RarUtils plugin;

    public KitCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /kit.");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.kit", label)) {
            player.sendMessage(TextUtil.parse("&#FF8C42&lRARSMP &8» &cYou don't have permission."));
            return true;
        }
        plugin.getKitGuiService().openKitList(player);
        return true;
    }
}
