package net.rarsmp.rarutils.security.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.SpawnPlayerDecoyData;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SpawnPlayerCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SpawnPlayerCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSecurityConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawnplayer")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "no-permission");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("list")) {
            var decoys = plugin.getSpawnPlayerDecoyService().all();
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-list-header",
                    "{count}", String.valueOf(decoys.size()));
            for (SpawnPlayerDecoyData decoy : decoys) {
                MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-list-entry",
                        "{id}", String.valueOf(decoy.id()),
                        "{name}", decoy.displayName(),
                        "{world}", decoy.worldName(),
                        "{x}", String.valueOf(decoy.x()),
                        "{y}", String.valueOf(decoy.y()),
                        "{z}", String.valueOf(decoy.z()),
                        "{seconds}", String.valueOf(decoy.remainingSeconds()));
            }
            return true;
        }

        Optional<SpawnPlayerDecoyData> spawned = plugin.getSpawnPlayerDecoyService().spawnAt(player);
        if (spawned.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-failed");
            return true;
        }
        SpawnPlayerDecoyData decoy = spawned.get();
        MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-spawned",
                "{name}", decoy.displayName(),
                "{seconds}", String.valueOf(decoy.remainingSeconds()));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if ("list".startsWith(prefix)) {
                return List.of("list");
            }
        }
        return Collections.emptyList();
    }
}
