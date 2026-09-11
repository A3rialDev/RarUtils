package net.rarsmp.rarutils.tpa.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.tpa.TpaType;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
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

public final class TpaHereCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TpaHereCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.tpahere", "tpahere")) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "usage-tpahere");
            return true;
        }
        if (plugin.getTpaRequestService().isOnSendCooldown(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "on-cooldown");
            return true;
        }
        if (args[0].equalsIgnoreCase(player.getName())) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-to-self");
            return true;
        }
        if (isInCombat(player)) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "you-in-combat");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null || !target.isOnline()) {
            var bot = SpoofPlayerUtil.find(plugin, args[0]);
            if (bot != null) {
                MessageUtil.sendFeature(player, plugin.getTpaConfig(), "request-sent-tpahere",
                        "{player}", bot.name());
                return true;
            }
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "player-not-found");
            return true;
        }
        if (plugin.getTpaRequestService().hasPendingRequest(player.getUniqueId(), target.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "already-has-request");
            return true;
        }
        plugin.getTpaGuiService().openSendGui(player, target.getUniqueId(), target.getName(),
                player.getWorld().getName(), TpaType.TPAHERE);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return SpoofPlayerUtil.matchNames(plugin, args[0]);
        }
        return Collections.emptyList();
    }

    private boolean isInCombat(Player player) {
        return plugin.getFeatureManager().isEnabled("combat")
                && plugin.getCombatService() != null
                && !plugin.getCombatService().canBypassCombat(player)
                && plugin.getCombatService().isInCombat(player);
    }
}
