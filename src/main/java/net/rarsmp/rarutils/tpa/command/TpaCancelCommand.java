package net.rarsmp.rarutils.tpa.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.tpa.TpaRequest;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import org.bukkit.Bukkit;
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

public final class TpaCancelCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TpaCancelCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.tpacancel", "tpacancel")) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-permission");
            return true;
        }

        List<TpaRequest> sent = plugin.getTpaRequestService().getRequestsFromSender(player.getUniqueId());
        if (sent.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-pending-requests");
            return true;
        }

        TpaRequest request;
        if (args.length >= 1) {
            String receiverName = args[0];
            request = sent.stream()
                    .filter(r -> r.getReceiverName().equalsIgnoreCase(receiverName))
                    .findFirst()
                    .orElse(null);
            if (request == null) {
                MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-does-not-exist");
                return true;
            }
        } else {
            request = sent.get(0);
        }

        MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-cancelled-sender", "{player}", request.getReceiverName());
        Player receiver = Bukkit.getPlayer(request.getReceiverUuid());
        if (receiver != null) {
            MessageUtil.sendFeature(receiver, plugin.getTpaConfig(), "request-cancelled-receiver", "{player}", player.getName());
        }
        plugin.getTpaRequestService().removeRequest(request.getId());
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player player) || args.length != 1) {
            return Collections.emptyList();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getTpaRequestService().getRequestsFromSender(player.getUniqueId()).stream()
                .map(TpaRequest::getReceiverName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct()
                .toList();
    }
}
