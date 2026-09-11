package net.rarsmp.rarutils.shardshop.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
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
import java.util.regex.Pattern;
import java.util.stream.IntStream;

public final class SetAfkCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    private final RarUtils plugin;

    public SetAfkCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getShardshopConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.afk.set")) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "no-permission-set");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("world")) {
            if (plugin.getShardshopRepository().setAfkWorld(player)) {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-world-set",
                        "{world}", player.getWorld().getName());
            }
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("remove")) {
            if (args.length < 2) {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "usage-afk-remove");
                return true;
            }
            String removeName = args[1].toLowerCase(Locale.ROOT);
            if (plugin.getShardshopRepository().unsetAfkPoint(removeName)) {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-unset-spawn",
                        "{name}", removeName);
            } else {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-not-found", "{spawn}", removeName);
            }
            return true;
        }

        String name;
        if (args.length == 0) {
            name = plugin.getShardshopRepository().nextAfkPointId();
        } else if (args.length == 2 && args[0].equalsIgnoreCase("location")) {
            name = args[1].toLowerCase(Locale.ROOT);
        } else if (args.length == 1) {
            name = args[0].toLowerCase(Locale.ROOT);
        } else {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "usage-setafk");
            return true;
        }

        if (!VALID_NAME.matcher(name).matches()) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "invalid-name");
            return true;
        }

        if (plugin.getShardshopRepository().setAfkPoint(player, name)) {
            List<String> regions = plugin.getWorldGuardAfkHook().getRegionIdsAt(player.getLocation());
            if (!regions.isEmpty()) {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-spawn-set-region",
                        "{name}", name,
                        "{world}", player.getWorld().getName(),
                        "{region}", regions.getFirst());
            } else {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-spawn-set",
                        "{name}", name,
                        "{world}", player.getWorld().getName());
            }
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.afk.set")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filterStartsWith(args[0], setAfkFirstArgSuggestions());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
            return filterStartsWith(args[1], locationNameSuggestions());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("location")) {
            return filterStartsWith(args[1], locationNameSuggestions());
        }
        return Collections.emptyList();
    }

    private List<String> setAfkFirstArgSuggestions() {
        List<String> options = new ArrayList<>();
        options.add("world");
        options.add("location");
        options.add("remove");
        options.addAll(locationNameSuggestions());
        return options;
    }

    private List<String> locationNameSuggestions() {
        List<String> options = new ArrayList<>(plugin.getAfkTeleportService().getPointIds());
        IntStream.rangeClosed(1, 9)
                .mapToObj(String::valueOf)
                .filter(id -> !options.contains(id))
                .forEach(options::add);
        return options;
    }

    private static List<String> filterStartsWith(String typed, List<String> options) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
