package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class BypassGuardCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public BypassGuardCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player staff)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (!staff.hasPermission("rarutils.guard.admin")) {
            staff.sendMessage(TextUtil.parse("&#FF5555You do not have permission."));
            return true;
        }

        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            staff.sendMessage(TextUtil.parse("&#FF5555Guard system is disabled."));
            return true;
        }

        if (args.length == 0) {
            guard.clearBypass(staff, staff);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "user" -> handleUser(staff, guard, args);
            case "remove", "revoke" -> handleRemove(staff, guard, args);
            case "clear" -> handleClear(staff, guard, args);
            default -> handleGrant(staff, guard, args);
        };
    }

    private boolean handleUser(Player staff, GuardService guard, String[] args) {
        if (args.length < 2) {
            staff.sendMessage(TextUtil.parse("&#FF5555Usage: /bypassguard user <player>"));
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[1]);
        if (target == null) {
            MessageUtil.sendPlayerNotFound(staff, "&#FF5555Player not found");
            return true;
        }
        if (args.length >= 3 && isRevokeToken(args[2])) {
            guard.revokeUserBypass(staff, target);
            return true;
        }
        guard.grantUserBypass(staff, target);
        return true;
    }

    private boolean handleRemove(Player staff, GuardService guard, String[] args) {
        if (args.length < 2) {
            staff.sendMessage(TextUtil.parse("&#FF5555Usage: /bypassguard remove <player> [region|world]"));
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[1]);
        if (target == null) {
            MessageUtil.sendPlayerNotFound(staff, "&#FF5555Player not found");
            return true;
        }
        if (args.length < 3) {
            guard.clearBypass(staff, target);
            return true;
        }
        guard.revokeBypass(staff, target, joinScope(args, 2));
        return true;
    }

    private boolean handleClear(Player staff, GuardService guard, String[] args) {
        if (args.length < 2) {
            staff.sendMessage(TextUtil.parse("&#FF5555Usage: /bypassguard clear <player>"));
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[1]);
        if (target == null) {
            MessageUtil.sendPlayerNotFound(staff, "&#FF5555Player not found");
            return true;
        }
        guard.clearBypass(staff, target);
        return true;
    }

    private boolean handleGrant(Player staff, GuardService guard, String[] args) {
        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target == null) {
            MessageUtil.sendPlayerNotFound(staff, "&#FF5555Player not found");
            return true;
        }
        if (args.length == 1) {
            guard.clearBypass(staff, target);
            return true;
        }
        guard.grantBypass(staff, target, joinScope(args, 1));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.guard.admin")) {
            return TabCompleteUtil.none();
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return TabCompleteUtil.none();
        }

        if (args.length == 1) {
            return TabCompleteUtil.merge(
                    TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "user", "remove", "revoke", "clear"),
                    TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 0), plugin));
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "user", "remove", "revoke", "clear" -> TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 1), plugin);
                default -> TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 1), plugin);
            };
        }

        if (args.length == 3 && "user".equals(sub)) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 2), "remove", "revoke", "off");
        }

        UUID targetUuid = resolveUuid(args[1]);
        if (targetUuid != null && args.length >= 3) {
            if ("remove".equals(sub) || "revoke".equals(sub)) {
                return TabCompleteUtil.guardBypassScopes(guard, targetUuid, joinScope(args, 2));
            }
            if (!List.of("user", "clear").contains(sub)) {
                return TabCompleteUtil.guardBypassScopes(guard, targetUuid, joinScope(args, 1));
            }
        }
        return TabCompleteUtil.none();
    }

    private static UUID resolveUuid(String name) {
        Player online = PlayerMatchUtil.resolvePlayer(name);
        return online != null ? online.getUniqueId() : null;
    }

    private static boolean isRevokeToken(String token) {
        if (token == null) {
            return false;
        }
        String lower = token.toLowerCase(Locale.ROOT);
        return "remove".equals(lower) || "revoke".equals(lower) || "off".equals(lower);
    }

    private static String joinScope(String[] args, int from) {
        return String.join(" ", java.util.Arrays.copyOfRange(args, from, args.length)).trim();
    }
}
