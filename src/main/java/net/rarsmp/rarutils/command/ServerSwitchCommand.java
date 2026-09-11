package net.rarsmp.rarutils.command;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CombatService;
import net.rarsmp.rarutils.util.TextUtil;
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

/**
 * Sends the player to another velocity server (/lobby, /smp, /events).
 * Blocked while combat-tagged so it can't be used to escape fights.
 */
public final class ServerSwitchCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final String targetServer;
    private final String displayName;

    public ServerSwitchCommand(RarUtils plugin, String targetServer, String displayName) {
        this.plugin = plugin;
        this.targetServer = targetServer;
        this.displayName = displayName;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        CombatService combat = plugin.getCombatService();
        if (combat != null && combat.isInCombat(player) && !combat.canBypassCombat(player)) {
            player.sendMessage(TextUtil.parse(
                    "&#FF4444You cannot switch servers while in combat! &7(" + combat.remainingTimeFormatted(player) + ")"));
            return true;
        }

        player.sendMessage(TextUtil.parse("&#FF9500Sending you to &#FFD700" + displayName + "&#FF9500..."));
        if (plugin.getCrossServerService() != null) {
            plugin.getCrossServerService().connectPlayer(player, targetServer);
            return true;
        }

        if (!Bukkit.getMessenger().isOutgoingChannelRegistered(plugin, "BungeeCord")) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, "BungeeCord");
        }
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("Connect");
        out.writeUTF(targetServer);
        player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        return Collections.emptyList();
    }
}
