package net.rarsmp.rarutils.duel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.List;

public final class DuelChatService {

    private final RarUtils plugin;

    public DuelChatService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void sendChallenge(Player target, DuelRequest request) {
        FileConfiguration config = plugin.getDuelConfig();
        SoundUtil.play(target, config, "challenge");

        MessageUtil.sendFeature(target, config, "received", "{player}", request.challengerName());

        List<String> lines = config.getStringList("chat.challenge-lines");
        for (String line : lines) {
            String rendered = line
                    .replace("{challenger}", request.challengerName())
                    .replace("{target}", request.targetName());
            target.sendMessage(TextUtil.parse(rendered));
        }

        sendClickable(target, config, "click-accept", "accept-hover", "/duel accept");
        sendClickable(target, config, "click-deny", "deny-hover", "/duel deny");
    }

    private void sendClickable(Player player, FileConfiguration config, String messageKey,
                               String hoverKey, String command) {
        String line = config.getString("messages." + messageKey + ".message", "");
        String hover = config.getString("messages." + hoverKey, "&7Click");
        Component component = TextUtil.parse(line)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(TextUtil.parse(hover)))
                .decoration(TextDecoration.ITALIC, false);
        player.sendMessage(component);
    }
}
