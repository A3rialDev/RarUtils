package net.rarsmp.rarutils.bag.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /staffbag or /adminbag — opens the matching bag suite. */
public final class BagCommand implements CommandExecutor {

    private final RarUtils plugin;
    private final String bagKey;
    private final String permission;

    public BagCommand(RarUtils plugin, String bagKey, String permission) {
        this.plugin = plugin;
        this.bagKey = bagKey;
        this.permission = permission;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission(permission)) {
            player.sendMessage(TextUtil.parse("&#FF5555You do not have permission."));
            return true;
        }
        plugin.getBagGuiService().open(player, bagKey);
        return true;
    }
}
