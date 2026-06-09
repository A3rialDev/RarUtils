package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chat.StaffChatMode;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StaffChatService {

    private final RarUtils plugin;
    private final Map<UUID, StaffChatMode> modes = new ConcurrentHashMap<>();

    public StaffChatService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public StaffChatMode getMode(Player player) {
        return modes.getOrDefault(player.getUniqueId(), StaffChatMode.NONE);
    }

    public boolean isInStaffChat(Player player) {
        return getMode(player) == StaffChatMode.STAFF;
    }

    public boolean isInAdminChat(Player player) {
        return getMode(player) == StaffChatMode.ADMIN;
    }

    public boolean toggleStaffChat(Player player) {
        if (isInStaffChat(player)) {
            modes.remove(player.getUniqueId());
            sendToggleMessage(player, "staffchat", false);
            return false;
        }
        modes.put(player.getUniqueId(), StaffChatMode.STAFF);
        sendToggleMessage(player, "staffchat", true);
        return true;
    }

    public boolean toggleAdminChat(Player player) {
        if (isInAdminChat(player)) {
            modes.remove(player.getUniqueId());
            sendToggleMessage(player, "adminchat", false);
            return false;
        }
        modes.put(player.getUniqueId(), StaffChatMode.ADMIN);
        sendToggleMessage(player, "adminchat", true);
        return true;
    }

    public void clear(Player player) {
        modes.remove(player.getUniqueId());
    }

    public void sendChannelMessage(Player sender, StaffChatMode mode, String message) {
        FileConfiguration config = plugin.getStaffChatConfig();
        String sectionKey = mode == StaffChatMode.ADMIN ? "adminchat" : "staffchat";
        ConfigurationSection section = config.getConfigurationSection(sectionKey);
        if (section == null) {
            return;
        }

        String viewPermission = section.getString("view-permission", mode == StaffChatMode.ADMIN
                ? "rarutils.adminchat"
                : "rarutils.staffchat");
        String format = section.getString("format", "{tag} {lp_prefix}{player} &7» &f{message}");
        String tag = TextUtil.normalizePrefix(section.getString("tag", mode == StaffChatMode.ADMIN ? "&#ff5555&lADMIN CHAT" : "&#55f629&lSTAFF CHAT"));
        String formatted = format
                .replace("{player}", sender.getName())
                .replace("{lp_prefix}", LuckPermsHook.getPrefix(sender))
                .replace("{lp_suffix}", LuckPermsHook.getSuffix(sender))
                .replace("{tag}", tag)
                .replace("{message}", message);

        var component = TextUtil.parse(formatted);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.hasPermission(viewPermission)) {
                    online.sendMessage(component);
                }
            }
        });
    }

    private void sendToggleMessage(Player player, String sectionKey, boolean enabled) {
        FileConfiguration config = plugin.getStaffChatConfig();
        ConfigurationSection section = config.getConfigurationSection(sectionKey);
        if (section == null) {
            return;
        }
        String messageKey = enabled ? "enabled" : "disabled";
        ConfigurationSection messageSection = section.getConfigurationSection("messages." + messageKey);
        String prefix = section.getString("prefix", "&#55f629&lSTAFF CHAT &#888888▶");
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fChat mode updated.")
                : "{prefix} &fChat mode updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }
}
