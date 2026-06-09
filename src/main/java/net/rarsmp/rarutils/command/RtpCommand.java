package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class RtpCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public RtpCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        var config = plugin.getRtpConfig();

        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, config, "player-only");
            return true;
        }

        if (!player.hasPermission("rarutils.rtp")) {
            MessageUtil.sendFeature(player, config, "no-permission");
            return true;
        }

        if (args.length >= 1) {
            RtpTargetWorld type = parseType(args[0]);
            if (type != null) {
                plugin.getRtpTeleportService().enqueueTeleport(player, type);
                return true;
            }
        }

        plugin.getRtpGuiService().open(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        addIfMatches(options, "overworld", prefix);
        addIfMatches(options, "nether", prefix);
        addIfMatches(options, "end", prefix);
        addIfMatches(options, "spawn", prefix);

        ConfigurationSection regions = plugin.getRtpConfig()
                .getConfigurationSection("gui.items.overworld.cross-server-gui.regions");
        if (regions == null) {
            regions = plugin.getRtpConfig().getConfigurationSection("gui.items.overworld.sub-gui.regions");
        }
        if (regions != null) {
            for (String key : regions.getKeys(false)) {
                addIfMatches(options, key, prefix);
            }
        }
        Collections.sort(options);
        return options;
    }

    private RtpTargetWorld parseType(String arg) {
        return switch (arg.toLowerCase(Locale.ROOT)) {
            case "overworld" -> RtpTargetWorld.OVERWORLD;
            case "nether" -> RtpTargetWorld.NETHER;
            case "end" -> RtpTargetWorld.END;
            case "spawn" -> RtpTargetWorld.SPAWN;
            default -> null;
        };
    }

    private void addIfMatches(List<String> out, String value, String prefix) {
        if (value.startsWith(prefix)) {
            out.add(value);
        }
    }
}
