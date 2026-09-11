package net.rarsmp.rarutils.duel.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class SpectateCommand implements CommandExecutor {

    private final RarUtils plugin;

    public SpectateCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "player-only");
            return true;
        }
        if (plugin.getDuelSpectateGuiService() != null) {
            plugin.getDuelSpectateGuiService().open(player, 0, "");
        }
        return true;
    }
}
