package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.warp.command.WarpCommand;
import org.bukkit.entity.Player;

import java.util.Locale;

final class PortalZoneCommandDispatcher {

    private PortalZoneCommandDispatcher() {
    }

    static void dispatch(RarUtils plugin, Player player, String command, boolean instant) {
        String normalized = PortalZoneService.normalizeCommand(command);
        if (normalized.isBlank()) {
            return;
        }
        String[] parts = normalized.split("\\s+");
        String base = parts[0].toLowerCase(Locale.ROOT);
        switch (base) {
            case "warp" -> dispatchWarp(plugin, player, parts, instant);
            case "warps" -> player.performCommand(normalized);
            case "rtp", "wildtp" -> dispatchRtp(plugin, player, parts, instant);
            case "afk" -> dispatchAfk(plugin, player, parts, instant);
            default -> player.performCommand(normalized);
        }
    }

    private static void dispatchWarp(RarUtils plugin, Player player, String[] parts, boolean instant) {
        if (parts.length < 2) {
            WarpCommand.listWarps(player, plugin);
            return;
        }
        String warpName = parts[1].toLowerCase(Locale.ROOT);
        plugin.getWarpService().getWarp(warpName).ifPresentOrElse(
                warp -> {
                    if (instant) {
                        plugin.getWarpTeleportService().teleportImmediate(player, warp);
                    } else {
                        plugin.getWarpTeleportService().beginTeleport(player, warp);
                    }
                },
                () -> MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-not-found", "{warp}", warpName));
    }

    private static void dispatchRtp(RarUtils plugin, Player player, String[] parts, boolean instant) {
        if (parts.length >= 2) {
            RtpTargetWorld type = parseRtpType(parts[1]);
            if (type == RtpTargetWorld.SPAWN) {
                plugin.getRtpTeleportService().enqueueHardcodedSpawnTeleport(player);
                return;
            }
            if (type != null) {
                plugin.getRtpTeleportService().enqueueTeleport(player, type);
                return;
            }
        }
        plugin.getRtpGuiService().open(player);
    }

    private static void dispatchAfk(RarUtils plugin, Player player, String[] parts, boolean instant) {
        var afk = plugin.getAfkTeleportService();
        if (afk == null) {
            player.performCommand(PortalZoneService.normalizeCommand(String.join(" ", parts)));
            return;
        }
        if (parts.length >= 2) {
            String pointId = parts[1];
            if (instant) {
                afk.teleportToPointImmediate(player, pointId);
            } else {
                afk.teleportToPoint(player, pointId);
            }
            return;
        }
        if (instant) {
            afk.teleportImmediate(player);
        } else {
            afk.teleport(player);
        }
    }

    private static RtpTargetWorld parseRtpType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.toLowerCase(Locale.ROOT);
        return switch (value) {
            case "overworld", "world" -> RtpTargetWorld.OVERWORLD;
            case "nether" -> RtpTargetWorld.NETHER;
            case "end" -> RtpTargetWorld.END;
            case "spawn" -> RtpTargetWorld.SPAWN;
            default -> null;
        };
    }
}
