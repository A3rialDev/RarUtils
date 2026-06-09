package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class StaffChatCommand implements CommandExecutor {

    private final RarUtils plugin;

    public StaffChatCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        FileConfiguration config = plugin.getStaffChatConfig();
        String permission = config.getString("staffchat.use-permission", "rarutils.staffchat");
        if (!player.hasPermission(permission)) {
            sendNoPermission(player, config);
            return true;
        }

        plugin.getStaffChatService().toggleStaffChat(player);
        return true;
    }

    private void sendNoPermission(Player player, FileConfiguration config) {
        String prefix = config.getString("staffchat.prefix", "&#55f629&lSTAFF CHAT &#888888▶");
        String body = config.getString("messages.no-permission", "{prefix} &cYou do not have permission.");
        MessageUtil.sendPrefixed(player, prefix, body);
    }
}
