package net.rarsmp.rarutils.voicechat.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.voicechat.VoiceChatIntegration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class VoiceModCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public VoiceModCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                               @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.voicemod")) {
            MessageUtil.sendFeature(sender, plugin.getVoiceModerationConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("Usage: /vcmod <mute|unmute> <player> [reason]");
            return true;
        }
        VoiceChatIntegration integration = plugin.getVoiceChatIntegration();
        if (integration == null) {
            sender.sendMessage("Voice moderation is not enabled.");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length < 2) {
            sender.sendMessage("Usage: /vcmod " + sub + " <player>");
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[1]);
        if (target == null) {
            MessageUtil.sendFeature(sender, plugin.getVoiceModerationConfig(), "player-not-found");
            return true;
        }
        if ("mute".equals(sub)) {
            String reason = args.length > 2
                    ? String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length))
                    : "Staff voice mute";
            int duration = plugin.getVoiceModerationConfig().getInt("actions.voice-mute-duration-seconds", 300);
            integration.moderationService().muteVoice(target, reason, duration);
            MessageUtil.sendFeature(sender, plugin.getVoiceModerationConfig(), "voice-muted-other",
                    "{player}", target.getName(), "{reason}", reason);
            return true;
        }
        if ("unmute".equals(sub)) {
            integration.moderationService().unmuteVoice(target);
            MessageUtil.sendFeature(sender, plugin.getVoiceModerationConfig(), "voice-unmuted-other",
                    "{player}", target.getName());
            return true;
        }
        sender.sendMessage("Usage: /vcmod <mute|unmute> <player> [reason]");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.voicemod")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filter(List.of("mute", "unmute"), args[0]);
        }
        if (args.length == 2) {
            return PlayerMatchUtil.matchNames(args[1], plugin);
        }
        return Collections.emptyList();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }
}
