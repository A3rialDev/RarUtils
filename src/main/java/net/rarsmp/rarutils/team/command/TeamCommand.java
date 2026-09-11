package net.rarsmp.rarutils.team.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.team.Team;
import net.rarsmp.rarutils.team.TeamHolder;
import net.rarsmp.rarutils.team.TeamSort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class TeamCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TeamCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        FileConfiguration config = plugin.getTeamConfig();
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, config, "player-only");
            return true;
        }
        if (plugin.getTeamService() == null || plugin.getTeamGuiService() == null) {
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
            plugin.getTeamGuiService().openMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "create" -> handleCreate(player);
            case "invite" -> handleInvite(player, args);
            case "invites" -> {
                plugin.getTeamGuiService().openInvites(player, 0);
                yield true;
            }
            case "join" -> handleJoin(player, args);
            case "chat", "c" -> handleChat(player, args);
            case "home" -> {
                plugin.getTeamTeleportService().beginHomeTeleport(player);
                yield true;
            }
            case "sethome" -> {
                plugin.getTeamService().setHome(player);
                yield true;
            }
            case "ec", "enderchest" -> handleEnderChest(player);
            case "pvp" -> handlePvp(player, args);
            case "leave" -> {
                if (!plugin.getTeamService().isInTeam(player.getUniqueId())) {
                    SoundUtil.play(player, config, "fail");
                    MessageUtil.sendFeature(player, config, "not-in-team");
                    yield true;
                }
                plugin.getTeamGuiService().openConfirm(player, TeamHolder.ConfirmAction.LEAVE,
                        teamId(player).orElse(""), null);
                yield true;
            }
            case "disband" -> {
                if (!plugin.getTeamService().isInTeam(player.getUniqueId())) {
                    SoundUtil.play(player, config, "fail");
                    MessageUtil.sendFeature(player, config, "not-in-team");
                    yield true;
                }
                plugin.getTeamGuiService().openConfirm(player, TeamHolder.ConfirmAction.DISBAND,
                        teamId(player).orElse(""), null);
                yield true;
            }
            case "delete" -> {
                if (!plugin.getTeamService().isInTeam(player.getUniqueId())) {
                    SoundUtil.play(player, config, "fail");
                    MessageUtil.sendFeature(player, config, "not-in-team");
                    yield true;
                }
                plugin.getTeamGuiService().openConfirm(player, TeamHolder.ConfirmAction.DELETE,
                        teamId(player).orElse(""), null);
                yield true;
            }
            case "admin" -> handleAdmin(player, args);
            case "help" -> {
                sendHelp(player);
                yield true;
            }
            default -> {
                sendHelp(player);
                yield true;
            }
        };
    }

    private void sendHelp(Player player) {
        for (String line : plugin.getTeamConfig().getStringList("help.lines")) {
            player.sendMessage(TextUtil.parse(line));
        }
    }

    private boolean handleCreate(Player player) {
        if (plugin.getTeamService().isInTeam(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "already-in-team");
            return true;
        }
        plugin.getTeamSignService().openCreateTeam(player);
        return true;
    }

    private boolean handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "invite-usage");
            return true;
        }
        UUID targetUuid = resolveInviteTargetUuid(args[1]);
        if (targetUuid == null) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "player-not-found");
            return true;
        }
        plugin.getTeamService().invitePlayer(player, targetUuid);
        return true;
    }

    private UUID resolveInviteTargetUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }
        // spoofed players receive team invites like anyone else — they just never accept
        if (plugin.getSpoofPlayerService() != null) {
            var bot = SpoofPlayerUtil.find(plugin, input);
            if (bot != null) {
                return bot.uuid();
            }
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline.getUniqueId();
        }
        return null;
    }

    private boolean handleJoin(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "join-usage");
            return true;
        }
        plugin.getTeamService().acceptInvite(player, args[1]);
        return true;
    }

    private boolean handleChat(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "chat-usage");
            return true;
        }
        String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        plugin.getTeamService().sendTeamChat(player, message);
        return true;
    }

    private boolean handleEnderChest(Player player) {
        Optional<String> teamId = teamId(player);
        if (teamId.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-in-team");
            return true;
        }
        plugin.getTeamGuiService().openEnderChest(player, teamId.get());
        return true;
    }

    private boolean handlePvp(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "pvp-usage");
            return true;
        }
        boolean enabled = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
        if (!args[1].equalsIgnoreCase("on") && !args[1].equalsIgnoreCase("off")
                && !args[1].equalsIgnoreCase("true") && !args[1].equalsIgnoreCase("false")) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "pvp-usage");
            return true;
        }
        plugin.getTeamService().setPvp(player, enabled);
        return true;
    }

    private boolean handleAdmin(Player player, String[] args) {
        if (!player.hasPermission("rarutils.team.admin")) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "admin-usage");
            return true;
        }
        String query = args[1];
        if (args.length >= 3 && args[1].equalsIgnoreCase("info")) {
            query = args[2];
        }

        UUID targetUuid = resolveUuid(query);
        if (targetUuid == null) {
            Optional<Team> team = plugin.getTeamService().getTeamById(query);
            if (team.isPresent()) {
                sendAdminTeamInfo(player, team.get());
                return true;
            }
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "admin-not-found");
            return true;
        }

        String targetName = resolveName(targetUuid, query);
        Optional<Team> team = plugin.getTeamService().getTeamByMember(targetUuid);
        if (team.isEmpty()) {
            MessageUtil.sendPrefixed(player, plugin.getTeamConfig().getString("prefix"),
                    plugin.getTeamConfig().getString("messages.admin-no-team", "{prefix} &f{player} is not in a team.")
                            .replace("{player}", targetName));
            return true;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("gui")) {
            plugin.getTeamGuiService().openAdmin(player, targetUuid, targetName);
            return true;
        }
        sendAdminTeamInfo(player, team.get(), targetName);
        return true;
    }

    private void sendAdminTeamInfo(Player viewer, Team team) {
        sendAdminTeamInfo(viewer, team, null);
    }

    private void sendAdminTeamInfo(Player viewer, Team team, String playerName) {
        FileConfiguration config = plugin.getTeamConfig();
        String body = config.getString("messages.admin-team-info.message",
                        "{prefix} &fTeam &#55AAFF{team} &7— &f{members} members, owner &a{owner}, PvP &f{pvp}, home &f{home}")
                .replace("{prefix}", "")
                .replace("{team}", team.displayName())
                .replace("{members}", String.valueOf(team.members().size()))
                .replace("{owner}", plugin.getTeamService().resolveName(team.ownerUuid()))
                .replace("{pvp}", team.pvpEnabled() ? "On" : "Off")
                .replace("{home}", team.hasHome() ? "Set" : "None");
        if (playerName != null) {
            body = body.replace("{player}", playerName);
        }
        MessageUtil.sendPrefixed(viewer, config.getString("prefix"), body);
    }

    private Optional<String> teamId(Player player) {
        return plugin.getTeamService().getTeamByMember(player.getUniqueId()).map(Team::id);
    }

    private UUID resolveUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline.getUniqueId();
        }
        return null;
    }

    private String resolveName(UUID uuid, String fallback) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        return offline.getName() != null ? offline.getName() : fallback;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "menu", "create", "invite", "invites", "join",
                    "chat", "home", "sethome", "ec", "enderchest", "pvp", "leave", "disband", "delete", "admin");
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("invite")) {
                return PlayerMatchUtil.matchNames(args[1], plugin);
            }
            if (args[0].equalsIgnoreCase("join")) {
                return plugin.getTeamService().getInvitesFor(((Player) sender).getUniqueId()).stream()
                        .map(invite -> invite.teamId())
                        .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
            if (args[0].equalsIgnoreCase("pvp")) {
                return TabCompleteUtil.filter(args[1], "on", "off");
            }
            if (args[0].equalsIgnoreCase("admin")) {
                return TabCompleteUtil.filter(args[1], "info", "gui");
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")) {
            return PlayerMatchUtil.matchNames(args[2], plugin);
        }
        return Collections.emptyList();
    }
}
