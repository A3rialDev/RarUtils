package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class RarCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final CommandType type;

    public RarCommand(RarUtils plugin, CommandType type) {
        this.plugin = plugin;
        this.type = type;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        switch (type) {
            case DISCORD -> plugin.getLinkService().sendDiscord(player);
            case WEBSITE -> plugin.getLinkService().sendWebsite(player);
            case STORE, RANKS, BUY -> plugin.getGuiService().openStore(player);
            case MEDIA -> plugin.getGuiService().openMedia(player);
            case RULES -> plugin.getGuiService().openRules(player);
            case LINKS -> plugin.getGuiService().openLinks(player);
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return Collections.emptyList();
    }

    public enum CommandType {
        DISCORD,
        WEBSITE,
        STORE,
        RANKS,
        BUY,
        MEDIA,
        RULES,
        LINKS
    }
}
