package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerRtpService;
import net.rarsmp.rarutils.home.HomeTeleportService;
import net.rarsmp.rarutils.team.TeamTeleportService;
import net.rarsmp.rarutils.shardshop.AfkTeleportService;
import net.rarsmp.rarutils.portal.PortalZoneTeleportService;
import net.rarsmp.rarutils.tpa.TpaTeleportService;
import net.rarsmp.rarutils.warp.WarpTeleportService;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class TeleportLockService {

    private final RarUtils plugin;

    public TeleportLockService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isTeleporting(Player player) {
        if (player == null) {
            return false;
        }
        if (isRtpQueueBlocked(player)) {
            return true;
        }
        UUID uuid = player.getUniqueId();

        RtpTeleportService rtp = plugin.getRtpTeleportService();
        if (rtp != null && (rtp.isTeleporting(player) || rtp.isQueued(uuid))) {
            return true;
        }

        SpawnTeleportService spawn = plugin.getSpawnTeleportService();
        if (spawn != null && spawn.isTeleporting(player)) {
            return true;
        }

        AfkTeleportService afk = plugin.getAfkTeleportService();
        if (afk != null && afk.isTeleporting(player)) {
            return true;
        }

        WarpTeleportService warp = plugin.getWarpTeleportService();
        if (warp != null && warp.isTeleporting(player)) {
            return true;
        }

        HomeTeleportService home = plugin.getHomeTeleportService();
        if (home != null && home.isTeleporting(player)) {
            return true;
        }

        TeamTeleportService team = plugin.getTeamTeleportService();
        if (team != null && team.isTeleporting(player)) {
            return true;
        }

        TpaTeleportService tpa = plugin.getTpaTeleportService();
        if (tpa != null && tpa.isTeleporting(player)) {
            return true;
        }

        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        if (crossRtp != null && crossRtp.isTeleporting(player)) {
            return true;
        }

        PortalZoneTeleportService portalZone = plugin.getPortalZoneTeleportService();
        return portalZone != null && portalZone.isTeleporting(player);
    }

    public boolean isRtpQueueBlocked(Player player) {
        if (player == null) {
            return false;
        }
        net.rarsmp.rarutils.rtpqueue.RtpQueueService rtpQueue = plugin.getRtpQueueService();
        if (rtpQueue != null && (rtpQueue.isQueued(player.getUniqueId()) || rtpQueue.isInMatch(player.getUniqueId()))) {
            return true;
        }
        return false;
    }
}
