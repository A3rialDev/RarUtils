package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WhereAmICommand implements CommandExecutor {

    private final RarUtils plugin;

    public WhereAmICommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.whereami", label)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }

        String server = plugin.getPlayerPresenceService().resolveCurrentServerLabel();
        MessageUtil.sendFeature(player, plugin.getSocialConfig(), "whereami", "{server}", server);
        SoundUtil.play(player, plugin.getSocialConfig(), "whereami");
        return true;
    }
}
