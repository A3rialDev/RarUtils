package net.rarsmp.rarutils.punish;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Keeps anticheat/plugin punishments out of the staff warn ladder.
 */
public final class AnticheatPunishHelper {

    public static final UUID CONSOLE_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
    public static final UUID ANTICHEAT_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final List<String> SYSTEM_STAFF_NAMES = List.of(
            "console", "anticheat", "security", "rarsus", "vulcan", "exploitfixer", "totemguard"
    );

    private static final List<String> REASON_MARKERS = List.of(
            "[rarsus]", "rarsus", "[vulcan]", "vulcan", "anticheat", "anti-cheat",
            "cheating", "cheat client", "kill aura", "silent aim", "unauthorized client",
            "suspicious activity", "suspicious client", "exploitfixer", "totemguard",
            "unfair advantage", "hack client", "meteor", "wurst"
    );

    private AnticheatPunishHelper() {
    }

    public static boolean isAnticheatInvocation(CommandSender sender, String reason) {
        if (matchesAnticheatReason(reason)) {
            return true;
        }
        return isSystemStaff(sender);
    }

    public static boolean isStaffWarnSource(UUID staffUuid, String staffName) {
        if (staffUuid != null && (staffUuid.equals(CONSOLE_UUID) || staffUuid.equals(ANTICHEAT_UUID))) {
            return false;
        }
        return !isSystemStaffName(staffName);
    }

    public static boolean matchesAnticheatReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return false;
        }
        String lower = reason.toLowerCase(Locale.ROOT);
        for (String marker : REASON_MARKERS) {
            if (lower.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSystemStaff(CommandSender sender) {
        if (sender instanceof ConsoleCommandSender) {
            return true;
        }
        return isSystemStaffName(sender.getName());
    }

    private static boolean isSystemStaffName(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String system : SYSTEM_STAFF_NAMES) {
            if (lower.equals(system) || lower.contains(system)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRealStaffPlayer(CommandSender sender) {
        return sender instanceof Player && !isSystemStaff(sender);
    }
}
