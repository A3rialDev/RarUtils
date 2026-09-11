package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Applies automatic kicks/bans when a player reaches configured active warn counts.
 */
public final class WarnEscalationService {

    private final RarUtils plugin;
    private FileConfiguration config;

    public WarnEscalationService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/punish.yml");
    }

    public void applyAfterWarn(UUID playerUuid, String playerName, int activeWarnCount,
                               UUID staffUuid, String staffName) {
        if (!config.getBoolean("warn-escalation.enabled", true)) {
            return;
        }
        if (activeWarnCount == config.getInt("warn-escalation.thresholds.8-warns.count", 8)) {
            applyBan(playerUuid, playerName, staffUuid, staffName, "8-warns");
            return;
        }
        if (activeWarnCount == config.getInt("warn-escalation.thresholds.5-warns.count", 5)) {
            applyTimedBan(playerUuid, playerName, staffUuid, staffName, "5-warns", activeWarnCount);
            return;
        }
        if (activeWarnCount == config.getInt("warn-escalation.thresholds.3-warns.count", 3)) {
            applyTimedBan(playerUuid, playerName, staffUuid, staffName, "3-warns", activeWarnCount);
        }
    }

    private void applyTimedBan(UUID playerUuid, String playerName, UUID staffUuid, String staffName,
                               String tierKey, int activeWarnCount) {
        String duration = config.getString("warn-escalation.thresholds." + tierKey + ".duration", "30m");
        String reason = config.getString("warn-escalation.thresholds." + tierKey + ".reason",
                "Automatic punishment: reached warn limit");
        long expiresAt = Punishment.parseDuration(duration);

        Punishment ban = plugin.getPunishmentManager().issue(
                playerUuid, playerName, PunishType.BAN, reason, staffUuid, staffName, expiresAt);

        Player online = Bukkit.getPlayer(playerUuid);
        if (online != null && online.isOnline()) {
            online.kick(plugin.getPunishMessageService().getScreenComponent(
                    "kick-screen.lines",
                    "reason", reason,
                    "staff", "Warn System"));
        }

        plugin.getPunishMessageService().broadcastToStaff(
                config.getString("warn-escalation.broadcast-key", "broadcasts.warn-escalation-temp"),
                "player", playerName,
                "staff", staffName,
                "duration", Punishment.formatDuration(Math.max(0, ban.getExpiresAt() - System.currentTimeMillis())),
                "reason", reason,
                "id", ban.getId(),
                "count", String.valueOf(activeWarnCount));
    }

    private void applyBan(UUID playerUuid, String playerName, UUID staffUuid, String staffName, String tierKey) {
        String reason = config.getString("warn-escalation.thresholds." + tierKey + ".reason",
                "Automatic punishment: reached warn limit");
        Punishment ban = plugin.getPunishmentManager().issue(
                playerUuid, playerName, PunishType.BAN, reason, staffUuid, staffName, -1);

        Player online = Bukkit.getPlayer(playerUuid);
        if (online != null && online.isOnline()) {
            online.kick(BanScreen.build(ban, plugin));
        }

        plugin.getPunishMessageService().broadcastToAll(
                config.getString("warn-escalation.permanent-broadcast-key", "broadcasts.warn-escalation-ban"),
                "player", playerName,
                "staff", staffName,
                "reason", reason,
                "id", ban.getId());
    }
}
