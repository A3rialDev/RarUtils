package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.kyori.adventure.text.Component;

public final class MuteScreen {

    private MuteScreen() {}

    public static Component build(Punishment p, RarUtils plugin) {
        String expires = p.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : Punishment.formatDuration(Math.max(0, p.getExpiresAt() - System.currentTimeMillis()));

        return plugin.getPunishMessageService().getScreenComponent(
                "mute-screen.lines",
                "player",  p.getPlayerName(),
                "date",    p.getFormattedIssuedAt(),
                "reason",  p.getReason(),
                "expires", expires,
                "id",      p.getId()
        );
    }
}
