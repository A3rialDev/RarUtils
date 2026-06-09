package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PluginMessages;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class DevModeCommand implements CommandExecutor {

    private final RarUtils plugin;

    public DevModeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (!player.hasPermission("rarutils.devmode")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }

        FileConfiguration config = plugin.getDevModeConfig();
        boolean enabled = plugin.getDevModeService().toggle(player);
        String messageKey = enabled ? "enabled" : "disabled";
        SoundUtil.play(player, config, enabled ? "enabled" : "disabled");

        ConfigurationSection messageSection = config.getConfigurationSection("messages." + messageKey);
        String prefix = config.getString("prefix", "&#a855f7&lDEVMODE &#888888▶");
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fDev overlay updated.")
                : "{prefix} &fDev overlay updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
        return true;
    }
}
