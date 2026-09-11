package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.RtpGuiService;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.rtp.RtpWorldToggleService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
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

        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.rtp", "rtp")) {
            MessageUtil.sendFeature(player, config, "no-permission");
            return true;
        }

        if (args.length >= 1) {
            RtpTargetWorld type = parseType(args[0]);
            if (type == RtpTargetWorld.SPAWN) {
                plugin.getRtpTeleportService().enqueueHardcodedSpawnTeleport(player);
                return true;
            }
            if (type != null && isWorldAvailable(type)) {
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
        List<String> options = availableRtpOptions();
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted()
                .toList();
    }

    private List<String> availableRtpOptions() {
        List<String> options = new ArrayList<>();
        RtpWorldToggleService toggles = plugin.getRtpWorldToggleService();
        if (toggles == null) {
            return options;
        }

        for (RtpTargetWorld world : RtpTargetWorld.values()) {
            if (world == RtpTargetWorld.SPAWN) {
                continue; // spawn is not offered via /rtp tab-complete — only overworld / nether / end
            }
            if (toggles.isEnabled(world)) {
                options.add(world.configKey());
            }
        }

        RtpGuiService gui = plugin.getRtpGuiService();
        if (gui != null && gui.shouldOpenOverworldCrossServerGui()) {
            ConfigurationSection regions = plugin.getRtpConfig()
                    .getConfigurationSection("gui.items.overworld.cross-server-gui.regions");
            if (regions != null) {
                options.addAll(regions.getKeys(false));
            }
        }

        return options;
    }

    private boolean isWorldAvailable(RtpTargetWorld type) {
        RtpWorldToggleService toggles = plugin.getRtpWorldToggleService();
        return toggles != null && toggles.isEnabled(type);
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
}
