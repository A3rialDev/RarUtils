package net.rarsmp.rarutils.voicechat.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.voicechat.VoiceTosService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class VoiceTermsCommand implements CommandExecutor {

    private final RarUtils plugin;

    public VoiceTermsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                               @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getVoiceModerationConfig(), "player-only");
            return true;
        }
        VoiceTosService tosService = plugin.getVoiceTosService();
        if (tosService == null || !tosService.enabled()) {
            sender.sendMessage("Voice chat terms are not enabled.");
            return true;
        }
        tosService.openTermsGui(player);
        return true;
    }
}
