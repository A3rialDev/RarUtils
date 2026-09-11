package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.kyori.adventure.text.Component;

public final class BanScreen {

    private BanScreen() {}

    public static Component build(Punishment p, RarUtils plugin) {
        String expires = p.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : Punishment.formatDuration(Math.max(0, p.getExpiresAt() - System.currentTimeMillis()));
        String banStateLine = p.isPermanent()
                ? "You are banned"
                : "You are temporarily banned";

        String linesPath = p.getType() == PunishType.BLACKLIST
                ? "blacklist-screen.lines"
                : "ban-screen.lines";

        return plugin.getPunishMessageService().getScreenComponent(
                linesPath,
                "player",  p.getPlayerName(),
                "date",    p.getFormattedIssuedAt(),
                "reason",  p.getReason(),
                "expires", expires,
                "ban_state_line", banStateLine,
                "id",      p.getId(),
                "server",  plugin.getServer().getName()
        );
    }
}
