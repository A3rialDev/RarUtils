package net.rarsmp.rarutils.tpa.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class TpaAutoCommand implements CommandExecutor {

    private final RarUtils plugin;

    public TpaAutoCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.tpauto", "tpauto")) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-permission");
            return true;
        }

        boolean current = plugin.getPlayerSettingsService().resolveEnabled(
                player.getUniqueId(), plugin.getSettingsConfig(), net.rarsmp.rarutils.tpa.TpaRequestService.TPAUTO_SETTING_KEY);
        boolean enabled = !current;
        plugin.getPlayerSettingsService().setEnabled(player.getUniqueId(),
                net.rarsmp.rarutils.tpa.TpaRequestService.TPAUTO_SETTING_KEY, enabled);
        plugin.getPlayerSettingsService().setEnabled(player.getUniqueId(),
                net.rarsmp.rarutils.tpa.TpaRequestService.LEGACY_TPAUTO_SETTING_KEY, enabled);
        plugin.getTpaRequestService().toggleAutoAccept(player, enabled);
        MessageUtil.sendFeature(player, plugin.getTpaConfig(), enabled ? "tpauto-enabled" : "tpauto-disabled");
        return true;
    }
}
