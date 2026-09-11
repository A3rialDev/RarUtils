package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PortalZoneCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PortalZoneCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getPortalZonesConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.portal.admin")) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "usage-zone");
            return true;
        }

        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null) {
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "wand" -> {
                player.getInventory().addItem(service.createWand());
                player.sendMessage(TextUtil.parse("&#55FF55Portal wand given."));
                yield true;
            }
            case "create" -> {
                if (args.length < 2) {
                    MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "usage-zone");
                    yield true;
                }
                yield service.createZone(player, args[1]);
            }
            case "set" -> {
                if (args.length < 3 || !"command".equalsIgnoreCase(args[1])) {
                    MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "usage-zone");
                    yield true;
                }
                String zoneName;
                String commandText;
                if (args.length >= 4 && service.zone(args[2]) != null) {
                    zoneName = args[2];
                    commandText = joinFrom(args, 3);
                } else {
                    zoneName = service.resolveZoneName(player, null);
                    commandText = joinFrom(args, 2);
                }
                if (zoneName == null) {
                    MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-not-found", "{name}", "unknown");
                    yield true;
                }
                yield service.setCommand(player, zoneName, commandText);
            }
            case "settings" -> {
                String zoneName = service.resolveZoneName(player, args.length >= 2 ? args[1] : null);
                if (zoneName == null) {
                    MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-not-found", "{name}", "unknown");
                    yield true;
                }
                PortalZoneSettingsGuiService gui = plugin.getPortalZoneSettingsGuiService();
                if (gui != null) {
                    gui.open(player, zoneName);
                }
                yield true;
            }
            case "delete", "remove" -> {
                if (args.length < 2) {
                    MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "usage-zone");
                    yield true;
                }
                yield service.deleteZone(player, args[1]);
            }
            case "list" -> {
                List<String> names = service.zoneNames();
                if (names.isEmpty()) {
                    player.sendMessage(TextUtil.parse("&#AAAAAANo portal zones configured."));
                } else {
                    player.sendMessage(TextUtil.parse("&#AAAAAAPortal zones: &#FFFFFF" + String.join("&#AAAAAA, &#FFFFFF", names)));
                }
                yield true;
            }
            default -> {
                MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "usage-zone");
                yield true;
            }
        };
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player) || !sender.hasPermission("rarutils.portal.admin")) {
            return List.of();
        }
        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("wand", "create", "set", "settings", "delete", "list"), args[0]);
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "create" -> List.of("<name>");
                case "set" -> filter(List.of("command"), args[1]);
                case "settings", "delete", "remove" -> filter(service.zoneNames(), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3 && "set".equalsIgnoreCase(args[0]) && "command".equalsIgnoreCase(args[1])) {
            return filter(service.zoneNames(), args[2]);
        }
        if (args.length >= 3 && "set".equalsIgnoreCase(args[0]) && "command".equalsIgnoreCase(args[1])) {
            return filter(List.of("rtp", "rtp nether", "rtp end", "warp", "afk"), args[args.length - 1]);
        }
        return List.of();
    }

    private static String joinFrom(String[] args, int start) {
        StringBuilder builder = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (i > start) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }
}
