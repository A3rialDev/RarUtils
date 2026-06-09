package net.rarsmp.rarutils.security.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.SpawnStashData;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class SpawnStashCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SpawnStashCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSecurityConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawnstash")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "no-permission");
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("list")) {
            var repo = plugin.getSpawnStashService().getRepository();
            sender.sendMessage(TextUtil.parse(TextUtil.normalizePrefix(plugin.getSecurityConfig().getString("prefix", ""))
                    + " Active fake stashes: " + repo.count()));
            for (SpawnStashData stash : repo.all()) {
                MessageUtil.sendFeature(sender, plugin.getSecurityConfig(), "stash-list-entry",
                        "{id}", String.valueOf(stash.getId()),
                        "{world}", stash.getWorldName(),
                        "{x}", String.valueOf(stash.getCenterX()),
                        "{y}", String.valueOf(stash.getCenterY()),
                        "{z}", String.valueOf(stash.getCenterZ()),
                        "{spawners}", String.valueOf(stash.getSpawnerCount()),
                        "{expiry}", String.valueOf(Math.max(1L, stash.millisUntilExpiry() / 60_000L)));
            }
            return true;
        }

        if (args.length >= 1) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-usage");
            return true;
        }

        Optional<SpawnStashData> stash = plugin.getSpawnStashService().spawnAt(player);
        if (stash.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-failed");
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-spawned");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("list");
        }
        return Collections.emptyList();
    }
}
