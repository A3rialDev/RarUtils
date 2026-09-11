package net.rarsmp.rarutils.tpa.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.tpa.TpaRequest;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class TpaDenyCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TpaDenyCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.tpadeny", "tpadeny")) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "usage-tpadeny");
            return true;
        }

        TpaRequest request = plugin.getTpaRequestService().findRequestBySenderPartial(player.getUniqueId(), args[0]);
        if (request == null || request.isExpired()) {
            if (request != null) {
                plugin.getTpaRequestService().removeRequest(request.getId());
            }
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-does-not-exist");
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-denied-receiver");
        SoundUtil.play(player, plugin.getTpaConfig(), "deny");
        plugin.getTpaRequestService().removeRequest(request.getId());
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player) || args.length != 1) {
            return Collections.emptyList();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getTpaRequestService().getRequestsForReceiver(player.getUniqueId()).stream()
                .map(TpaRequest::getSenderName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct()
                .toList();
    }
}
