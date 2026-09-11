package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ReplyCommand implements CommandExecutor {

    private final RarUtils plugin;

    public ReplyCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.msg", label)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "reply-usage");
            return true;
        }

        var partnerId = plugin.getPrivateMessageService().getLastPartner(player.getUniqueId());
        if (partnerId == null) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "reply-no-target");
            SoundUtil.play(player, plugin.getSocialConfig(), "fail");
            return true;
        }

        Player target = Bukkit.getPlayer(partnerId);
        if (target == null || !target.isOnline()) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-offline");
            SoundUtil.play(player, plugin.getSocialConfig(), "fail");
            return true;
        }

        String message = String.join(" ", args).trim();
        if (message.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "reply-usage");
            return true;
        }

        MsgCommand.deliver(plugin, player, target, message, true);
        return true;
    }
}
