package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class AdminChatCommand implements CommandExecutor {

    private final RarUtils plugin;

    public AdminChatCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        FileConfiguration config = plugin.getStaffChatConfig();
        String permission = config.getString("adminchat.use-permission", "rarutils.adminchat");
        if (!player.hasPermission(permission)) {
            sendNoPermission(player, config);
            return true;
        }

        plugin.getStaffChatService().toggleAdminChat(player);
        return true;
    }

    private void sendNoPermission(Player player, FileConfiguration config) {
        String prefix = config.getString("adminchat.prefix", "&#ff5555&lADMIN CHAT &#888888▶");
        String body = config.getString("messages.no-permission", "{prefix} &cYou do not have permission.");
        MessageUtil.sendPrefixed(player, prefix, body);
    }
}
