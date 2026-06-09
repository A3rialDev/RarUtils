package net.rarsmp.rarutils.crossserver;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.rarsmp.rarutils.util.TextUtil;

public final class CrossServerKickMessages {

    private static final String DISCORD_URL = "https://discord.gg/rarsmp";
    private static final String DISCORD_LABEL = "discord.gg/rarsmp";

    private CrossServerKickMessages() {
    }

    public static Component alreadyOnline() {
        return Component.empty()
                .append(TextUtil.parse("&#FF5555&lALREADY CONNECTED"))
                .append(Component.newline())
                .append(TextUtil.parse("&#AAAAAAYou are already online on another server."))
                .append(Component.newline())
                .append(TextUtil.parse("&#AAAAAAYou cannot join the same account from a different client."))
                .append(Component.newline())
                .append(Component.newline())
                .append(TextUtil.parse("&#55FF55This does not mean you have been hacked."))
                .append(Component.newline())
                .append(Component.newline())
                .append(discordLink());
    }

    public static Component illegalTransferPacket() {
        return Component.empty()
                .append(TextUtil.parse("&#FF5555&lCONNECTION BLOCKED"))
                .append(Component.newline())
                .append(TextUtil.parse("&#AAAAAAPlease do not use transfer packets to switch servers."))
                .append(Component.newline())
                .append(TextUtil.parse("&#AAAAAAUse the network menu or in-game teleports instead."))
                .append(Component.newline())
                .append(Component.newline())
                .append(TextUtil.parse("&#55FF55This does not mean you have been hacked."))
                .append(Component.newline())
                .append(Component.newline())
                .append(discordLink());
    }

    private static Component discordLink() {
        return TextUtil.parse("&#55aaffNeed help? &#FFFFFF" + DISCORD_LABEL)
                .clickEvent(ClickEvent.openUrl(DISCORD_URL))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                        TextUtil.parse("&#55aaffClick to open Discord")))
                .decoration(TextDecoration.UNDERLINED, true);
    }
}
