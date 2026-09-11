package net.rarsmp.rarutils.spawner.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spawner.SpawnerDropTable;
import net.rarsmp.rarutils.spawner.SpawnerItems;
import net.rarsmp.rarutils.spawner.SpawnerService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SpawnersCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SpawnersCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSpawnersConfig(), "player-only");
            return true;
        }
        if (args.length == 0) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "command-usage");
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("give")) {
            return handleGive(player, args);
        }
        if (sub.equals("remove")) {
            return handleRemove(player);
        }

        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "command-usage");
        return true;
    }

    private boolean handleRemove(Player player) {
        if (!player.hasPermission("rarutils.spawners.clear")) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "no-permission");
            return true;
        }

        int cleared = plugin.getSpawnerService().clearNearby(player);
        if (cleared <= 0) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "clear-none");
            SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "clear-success",
                "{count}", String.valueOf(cleared));
        SoundUtil.play(player, plugin.getSpawnersConfig(), "success");
        return true;
    }

    private boolean handleGive(Player player, String[] args) {
        if (!player.hasPermission("rarutils.spawners.give")) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "give-usage");
            return true;
        }

        EntityType type = SpawnerDropTable.parseType(args[1]);
        if (type == null) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "give-invalid",
                    "{types}", formatTypeList());
            return true;
        }

        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
            } catch (NumberFormatException ex) {
                MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "give-usage");
                return true;
            }
        }
        amount = Math.max(1, Math.min(64, amount));

        ItemStack spawner = SpawnerItems.create(plugin, type, amount);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(spawner);
        if (!leftover.isEmpty()) {
            leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        }

        SpawnerService service = plugin.getSpawnerService();
        String typeName = service != null ? service.prettyEntityName(type) : type.name();
        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "give-success",
                "{amount}", String.valueOf(amount),
                "{type}", typeName);
        SoundUtil.play(player, plugin.getSpawnersConfig(), "success");
        return true;
    }

    private static String formatTypeList() {
        return String.join(", ", SpawnerDropTable.supportedAliases());
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> options = new java.util.ArrayList<>();
            if (sender.hasPermission("rarutils.spawners.give") && "give".startsWith(prefix)) {
                options.add("give");
            }
            if (sender.hasPermission("rarutils.spawners.clear") && "remove".startsWith(prefix)) {
                options.add("remove");
            }
            return options;
        }
        if (!sender.hasPermission("rarutils.spawners.give")) {
            return Collections.emptyList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return SpawnerDropTable.supportedAliases().stream()
                    .filter(name -> name.startsWith(prefix))
                    .toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return List.of("1", "16", "64");
        }
        return Collections.emptyList();
    }
}
