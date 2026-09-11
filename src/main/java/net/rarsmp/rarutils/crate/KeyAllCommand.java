package net.rarsmp.rarutils.crate;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class KeyAllCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public KeyAllCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("rarutils.crates.admin")) {
            player.sendMessage(ChatUtils.permissionDenied());
            return true;
        }

        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null) {
            return true;
        }

        if (args.length == 0) {
            crates.runConfiguredKeyAll(player);
            return true;
        }

        if (args.length == 1 && isNumeric(args[0])) {
            crates.runKeyAllWithAmount(player, Integer.parseInt(args[0]));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("set".equals(sub)) {
            if (args.length < 2) {
                crates.sendKeyAllUsage(player);
                return true;
            }
            crates.setKeyAllCrate(player, args[1]);
            return true;
        }

        if ("settimer".equals(sub) || "time".equals(sub)) {
            if (args.length < 2) {
                crates.showKeyAllTimer(player);
                return true;
            }
            if ("time".equals(sub)) {
                crates.setKeyAllTimeHours(player, args[1]);
            } else {
                crates.setKeyAllTimer(player, args[1]);
            }
            return true;
        }

        crates.sendKeyAllUsage(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.crates.admin")) {
            return Collections.emptyList();
        }
        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>(List.of("set", "settimer", "time", "1", "2", "3", "5", "10", "25", "50", "100"));
            return options.stream().filter(o -> o.startsWith(prefix)).toList();
        }

        if (args.length == 2 && "set".equalsIgnoreCase(args[0])) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return crates.crateIds().stream()
                    .filter(id -> id.startsWith(prefix))
                    .toList();
        }

        if (args.length == 2 && ("settimer".equalsIgnoreCase(args[0]) || "time".equalsIgnoreCase(args[0]))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>(List.of("off", "disable", "1", "2", "3", "6", "12", "24", "15", "30", "60", "120"));
            return options.stream().filter(o -> o.startsWith(prefix)).toList();
        }

        return Collections.emptyList();
    }

    private boolean isNumeric(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
