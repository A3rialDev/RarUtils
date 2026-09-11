package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.List;

public final class ClientJoinListener implements Listener {

    private final RarUtils plugin;

    public ClientJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getFeatureManager().isEnabled("clientjoin")) {
            return;
        }

        Player joined = event.getPlayer();
        FileConfiguration config = plugin.getClientJoinConfig();
        long delay = config.getLong("brand-delay-ticks", 5L);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!joined.isOnline()) {
                return;
            }
            String client = resolveClientBrand(joined, config);
            notifyStaff(joined, client, config);
            notifyStaffJoin(joined);
        }, delay);
    }

    private String resolveClientBrand(Player player, FileConfiguration config) {
        String brand = player.getClientBrandName();
        if (brand == null || brand.isBlank()) {
            return config.getString("unknown-client", "Unknown");
        }
        return formatBrand(brand);
    }

    private String formatBrand(String brand) {
        if (brand.startsWith("lunarclient")) {
            return "Lunar Client";
        }
        if (brand.startsWith("badlion")) {
            return "Badlion Client";
        }
        if (brand.equalsIgnoreCase("vanilla")) {
            return "Vanilla";
        }
        if (brand.equalsIgnoreCase("fabric")) {
            return "Fabric";
        }
        if (brand.equalsIgnoreCase("forge")) {
            return "Forge";
        }
        if (brand.equalsIgnoreCase("feather")) {
            return "Feather Client";
        }
        return brand;
    }

    private void notifyStaff(Player joined, String client, FileConfiguration config) {
        List<String> permissions = config.getStringList("notify-permissions");
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#55FF47&lCLIENT &#A0A0A0▶"));
        String highlight = config.getString("highlight", "&#55FF47");
        String body = config.getString("message.text",
                "{prefix} {highlight}{player}&f has joined with {highlight}{client}");
        MessageDelivery delivery = MessageDelivery.fromConfig(config.getString("message.delivery", "CHAT"));

        body = body
                .replace("{prefix}", prefix)
                .replace("{highlight}", highlight)
                .replace("{player}", joined.getName())
                .replace("{client}", client);

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(joined)) {
                continue;
            }
            if (!canNotify(viewer, permissions)) {
                continue;
            }
            if (!wantsClientJoinAlerts(viewer)) {
                continue;
            }
            MessageUtil.send(viewer, body, delivery);
        }
    }

    private void notifyStaffJoin(Player joined) {
        if (!joined.hasPermission("rarutils.punish.use")) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(plugin.getStaffSettingsConfig().getString(
                "prefix", "&#2ba9fb&lSTAFF &#888888▶"));
        String body = prefix + " &#55FF55" + joined.getName() + " &#AAAAAAjoined the server";
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(joined)) {
                continue;
            }
            if (!viewer.hasPermission("rarutils.punish.use")) {
                continue;
            }
            if (!wantsStaffJoinAlerts(viewer)) {
                continue;
            }
            MessageUtil.send(viewer, body, MessageDelivery.CHAT);
        }
    }

    private boolean wantsClientJoinAlerts(Player viewer) {
        if (!plugin.getFeatureManager().isEnabled("staffsettings")
                || plugin.getStaffSettingsService() == null) {
            return true;
        }
        return plugin.getStaffSettingsService().wantsAlert(viewer, "client-join-alerts");
    }

    private boolean wantsStaffJoinAlerts(Player viewer) {
        if (!plugin.getFeatureManager().isEnabled("staffsettings")
                || plugin.getStaffSettingsService() == null) {
            return true;
        }
        return plugin.getStaffSettingsService().wantsAlert(viewer, "staff-join-alerts");
    }

    private boolean canNotify(Player viewer, List<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return viewer.isOp();
        }
        for (String permission : permissions) {
            if (viewer.hasPermission(permission)) {
                return true;
            }
        }
        return false;
    }
}
