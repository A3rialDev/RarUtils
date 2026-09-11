package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /rg                       - list all regions
 * /rg delete <name>         - delete a region
 * /rg info <name>           - show region details
 * /rg renew <name>          - update region bounds from wand positions
 * /rg settings <name>        - open region settings GUI
 * /rg setting <name> <key>   - legacy alias for settings
 */
public final class RgCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public RgCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.guard.admin")) {
            sender.sendMessage(TextUtil.parse("&#FF5555No permission."));
            return true;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            sender.sendMessage(TextUtil.parse("&#FF5555Guard system is disabled."));
            return true;
        }

        if (args.length == 0) {
            listRegions(sender, guard);
            return true;
        }

        if (args.length >= 3 && "set".equalsIgnoreCase(args[1])) {
            GuardRegion named = guard.region(args[0]);
            if (named != null) {
                Boolean zoneNotify = args.length >= 4 ? GuardNotifyUtil.parseToggle(args[args.length - 1]) : null;
                String typeArg = args[2];
                if (zoneNotify != null && args.length >= 4) {
                    typeArg = args[2];
                }
                GuardZoneType type = GuardZoneType.parse(typeArg);
                guard.setRegionType(named.id(), type, zoneNotify);
                sender.sendMessage(TextUtil.parse("&#55FF55Set region &#FFFFFF" + named.id()
                        + " &#55FF55type to &#FFFFFF" + type.displayName()));
                if (zoneNotify != null) {
                    sender.sendMessage(TextUtil.parse(zoneNotify
                            ? "&#55FF55WARNING notifications enabled for &#FFFFFF" + named.id()
                            : "&#FF5555WARNING notifications disabled for &#FFFFFF" + named.id()));
                }
                return true;
            }
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> listRegions(sender, guard);
            case "delete", "del", "remove" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Usage: /rg delete <name>"));
                    return true;
                }
                boolean deleted = guard.deleteRegion(args[1]);
                if (deleted) {
                    sender.sendMessage(TextUtil.parse("&#55FF55Region &f" + args[1] + " &adeleted."));
                } else {
                    sender.sendMessage(TextUtil.parse("&#FF5555Region &f" + args[1] + " &cnot found."));
                }
            }
            case "info" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Usage: /rg info <name>"));
                    return true;
                }
                GuardRegion region = guard.region(args[1]);
                if (region == null) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Region &f" + args[1] + " &cnot found."));
                    return true;
                }
                showInfo(sender, region);
            }
            case "renew" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Usage: /rg renew <name>"));
                    return true;
                }
                if (!(sender instanceof org.bukkit.entity.Player player)) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Only players can renew region bounds."));
                    return true;
                }
                guard.renewRegion(player, args[1]);
            }
            case "settings", "setting" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Usage: /rg settings <name>"));
                    return true;
                }
                if (!(sender instanceof org.bukkit.entity.Player player)) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Only players can open region settings."));
                    return true;
                }
                GuardRegion region = guard.region(args[1]);
                if (region == null) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Region &f" + args[1] + " &cnot found."));
                    return true;
                }
                GuardRegionSettingsGuiService gui = plugin.getGuardRegionSettingsGuiService();
                if (gui == null) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Region settings GUI is unavailable."));
                    return true;
                }
                gui.open(player, region.id());
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Usage: /rg <region> set <spawn|afk|rtp|custom>"));
                    return true;
                }
                GuardRegion region = guard.region(args[1]);
                if (region == null) {
                    sender.sendMessage(TextUtil.parse("&#FF5555Region &f" + args[1] + " &cnot found."));
                    return true;
                }
                GuardZoneType type = GuardZoneType.parse(args[2]);
                guard.setRegionType(region.id(), type);
                sender.sendMessage(TextUtil.parse("&#55FF55Set region &#FFFFFF" + region.id()
                        + " &#55FF55type to &#FFFFFF" + type.displayName()));
            }
            default -> {
                if (args.length == 2 && "center".equalsIgnoreCase(args[1])) {
                    GuardRegion region = guard.region(args[0]);
                    if (region == null) {
                        sender.sendMessage(TextUtil.parse("&#FF5555Region &f" + args[0] + " &cnot found."));
                        return true;
                    }
                    if (!(sender instanceof org.bukkit.entity.Player player)) {
                        sender.sendMessage(TextUtil.parse("&#FF5555Only players can teleport to a region center."));
                        return true;
                    }
                    if (guard.teleportToCenter(player, region.id())) {
                        sender.sendMessage(TextUtil.parse("&#55FF55Teleported to center of &#FFFFFF" + region.id() + "&#55FF55."));
                    } else {
                        sender.sendMessage(TextUtil.parse("&#FF5555Could not resolve center for &#FFFFFF" + region.id() + "&#FF5555."));
                    }
                    return true;
                }
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg &8- &7List regions"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg delete <name> &8- &7Delete a region"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg renew <name> &8- &7Update bounds from wand positions"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg info <name> &8- &7View region info"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg settings <name> &8- &7Open region settings"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg <name> center &8- &7Teleport to region center"));
                sender.sendMessage(TextUtil.parse("&#55AAFF/rg <name> set <spawn|afk|rtp|custom> &8- &7Change region type"));
            }
        }
        return true;
    }

    private void listRegions(CommandSender sender, GuardService guard) {
        List<GuardRegion> regions = guard.allRegions();
        if (regions.isEmpty()) {
            sender.sendMessage(TextUtil.parse("&#AAAAAA No regions defined."));
            return;
        }
        sender.sendMessage(TextUtil.parse("&#55AAFF&lRegions &8(" + regions.size() + "):"));
        for (GuardRegion region : regions) {
            String typeColor = switch (region.type()) {
                case AFK -> "&#55FF55";
                case RTP -> "&#FFAA00";
                case CUSTOM -> "&#FFAA00";
                default -> "&#55AAFF";
            };
            String bounds;
            if (region.wholeWorld()) {
                bounds = "whole world";
            } else if (region.cornerA() != null && region.cornerB() != null) {
                bounds = String.format("(%d,%d,%d) to (%d,%d,%d)",
                        region.cornerA().getBlockX(), region.cornerA().getBlockY(), region.cornerA().getBlockZ(),
                        region.cornerB().getBlockX(), region.cornerB().getBlockY(), region.cornerB().getBlockZ());
            } else {
                bounds = "no bounds";
            }
            sender.sendMessage(TextUtil.parse("  &8- &f" + region.id() + " " + typeColor + "[" + region.type().displayName() + "]"
                    + " &7in &f" + region.worldName() + " &8» &7" + bounds));
        }
    }

    private void showInfo(CommandSender sender, GuardRegion region) {
        String typeColor = switch (region.type()) {
            case AFK -> "&#55FF55";
            case RTP -> "&#FFAA00";
            default -> "&#55AAFF";
        };
        sender.sendMessage(TextUtil.parse("&#55AAFF&lRegion &f" + region.id()));
        sender.sendMessage(TextUtil.parse("  &7Type: " + typeColor + region.type().displayName()));
        sender.sendMessage(TextUtil.parse("  &7World: &f" + region.worldName()));
        if (region.wholeWorld()) {
            sender.sendMessage(TextUtil.parse("  &7Coverage: &fEntire world"));
        } else if (region.cornerA() != null && region.cornerB() != null) {
            sender.sendMessage(TextUtil.parse("  &7Pos1: &f" + region.cornerA().getBlockX()
                    + " " + region.cornerA().getBlockY() + " " + region.cornerA().getBlockZ()));
            sender.sendMessage(TextUtil.parse("  &7Pos2: &f" + region.cornerB().getBlockX()
                    + " " + region.cornerB().getBlockY() + " " + region.cornerB().getBlockZ()));
        }
        GuardService guard = plugin.getGuardService();
        if (guard != null) {
            sender.sendMessage(TextUtil.parse("  &7Double Jump: "
                    + (guard.settings(region.id()).doubleJump() ? "&#55FF55Enabled" : "&#FF5555Disabled")));
            sender.sendMessage(TextUtil.parse("  &7Spawn Effect: "
                    + (guard.settings(region.id()).spawnEffect() ? "&#55FF55Enabled" : "&#FF5555Disabled")));
            sender.sendMessage(TextUtil.parse("  &7Mob Spawning: "
                    + (guard.settings(region.id()).allowMobSpawn() ? "&#55FF55Enabled" : "&#FF5555Disabled")));
            org.bukkit.Location center = guard.resolveCenter(region);
            if (center != null) {
                sender.sendMessage(TextUtil.parse("  &7Center: &f"
                        + String.format("%.1f, %.1f, %.1f", center.getX(), center.getY(), center.getZ())));
            }
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(filter(List.of("list", "delete", "info", "renew", "settings", "setting", "set"), args[0]));
            GuardService guard = plugin.getGuardService();
            if (guard != null) {
                for (GuardRegion region : guard.allRegions()) {
                    if (region.id().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                        options.add(region.id());
                    }
                }
            }
            return options;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("delete") || sub.equals("del") || sub.equals("remove")
                    || sub.equals("info") || sub.equals("renew") || sub.equals("settings") || sub.equals("setting") || sub.equals("set")) {
                GuardService guard = plugin.getGuardService();
                if (guard == null) return List.of();
                List<String> ids = new ArrayList<>();
                for (GuardRegion r : guard.allRegions()) {
                    if (r.id().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        ids.add(r.id());
                    }
                }
                return ids;
            }
            GuardService guard = plugin.getGuardService();
            if (guard != null && guard.region(args[0]) != null) {
                List<String> regionSubs = new ArrayList<>();
                if ("center".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    regionSubs.add("center");
                }
                if ("set".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    regionSubs.add("set");
                }
                return regionSubs;
            }
        }
        if (args.length == 3 && guardRegion(args[0]) && "set".equalsIgnoreCase(args[1])) {
            return TabCompleteUtil.guardZoneTypes(TabCompleteUtil.arg(args, 2));
        }
        if (args.length == 3 && "set".equalsIgnoreCase(args[0])) {
            return TabCompleteUtil.guardZoneTypes(TabCompleteUtil.arg(args, 2));
        }
        if (args.length == 4 && guardRegion(args[0]) && "set".equalsIgnoreCase(args[1])) {
            return TabCompleteUtil.guardNotifyToggles(TabCompleteUtil.arg(args, 3));
        }
        return TabCompleteUtil.none();
    }

    private boolean guardRegion(String id) {
        GuardService guard = plugin.getGuardService();
        return guard != null && guard.region(id) != null;
    }

    private List<String> filter(List<String> options, String input) {
        String needle = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.startsWith(needle)) out.add(o);
        return out;
    }
}
