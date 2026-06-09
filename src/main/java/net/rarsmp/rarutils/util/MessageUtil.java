package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class MessageUtil {

    private MessageUtil() {
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body) {
        sendPrefixed(recipient, prefix, body, MessageDelivery.BOTH);
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body, MessageDelivery delivery) {
        send(recipient, format(TextUtil.normalizePrefix(prefix), body), delivery);
    }

    public static void send(CommandSender recipient, String text, MessageDelivery delivery) {
        Component line = TextUtil.parse(text);
        switch (delivery) {
            case CHAT -> recipient.sendMessage(line);
            case ACTIONBAR -> {
                if (recipient instanceof Player player) {
                    player.sendActionBar(line);
                } else {
                    recipient.sendMessage(line);
                }
            }
            case BOTH -> {
                recipient.sendMessage(line);
                if (recipient instanceof Player player) {
                    player.sendActionBar(line);
                }
            }
        }
    }

    public static String format(String prefix, String body) {
        if (body.contains("{prefix}")) {
            return body.replace("{prefix}", prefix);
        }
        return prefix + " " + body;
    }

    public static void sendFeature(CommandSender recipient, FileConfiguration config, String messageKey, String... replacements) {
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String body = section != null
                ? section.getString("message", "")
                : "";
        if (body.isEmpty()) {
            return;
        }
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            body = body.replace(replacements[i], replacements[i + 1]);
        }
        sendPrefixed(recipient, prefix, body, delivery);
    }
}
