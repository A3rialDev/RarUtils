package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.punish.PunishType;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Tab completion for /ban and /mute (suggest online players, not a "<player>" placeholder). */
public final class PunishDirectTabCompleter {
    public static final String REASON_HINT = "<reason>";
    public static final String TIME_HINT = "<time>";

    private PunishDirectTabCompleter() {
    }

    public static List<String> complete(PunishType type, String[] args) {
        if (type != PunishType.BAN && type != PunishType.MUTE) {
            return Collections.emptyList();
        }

        // Arg #0 = target player name.
        // Suggest online players so staff doesn't see "<player>" in tab completion.
        if (args.length == 0) {
            return Bukkit.getOnlinePlayers()
                    .stream()
                    .map(Player::getName)
                    .collect(Collectors.toList());
        }
        if (args.length == 1) {
            String typed = args[0] == null ? "" : args[0];
            String lower = typed.toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers()
                    .stream()
                    .map(Player::getName)
                    .filter(name -> name != null && name.toLowerCase(Locale.ROOT).startsWith(lower))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return hint(REASON_HINT, args[1]);
        }
        if (args.length >= 3) {
            return hint(TIME_HINT, args[args.length - 1]);
        }
        return Collections.emptyList();
    }

    private static List<String> hint(String hint, String prefix) {
        String typed = prefix == null ? "" : prefix;
        if (hint.toLowerCase(Locale.ROOT).startsWith(typed.toLowerCase(Locale.ROOT))) {
            return List.of(hint);
        }
        return Collections.emptyList();
    }
}
