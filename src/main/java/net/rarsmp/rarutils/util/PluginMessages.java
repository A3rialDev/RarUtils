package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public final class PluginMessages {

    private PluginMessages() {
    }

    public static void send(RarUtils plugin, CommandSender recipient, String key) {
        FileConfiguration config = plugin.getMessagesConfig();
        if (MessageUtil.isUsageKey(key)) {
            MessageUtil.sendUsage(recipient, config, key);
            return;
        }
        ConfigurationSection section = config.getConfigurationSection("messages." + key);
        if (section == null) {
            return;
        }
        String prefix = config.getString("prefix", "");
        String body = section.getString("message", "");
        MessageDelivery delivery = MessageDelivery.fromConfig(section.getString("delivery", "CHAT"));
        MessageUtil.sendPrefixed(recipient, prefix, body, delivery);
    }
}
