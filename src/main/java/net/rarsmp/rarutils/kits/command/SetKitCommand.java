package net.rarsmp.rarutils.kits.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.kits.Kit;
import net.rarsmp.rarutils.kits.KitGuiService;
import net.rarsmp.rarutils.kits.KitTabUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SetKitCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SetKitCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /setkit.");
            return true;
        }
        if (!player.hasPermission("rarutils.kit.admin")) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cUsage: &f/setkit <kit>"));
            return true;
        }
        String kitId = args[0].toLowerCase();
        Kit kit = plugin.getKitService().getKit(kitId);
        if (kit == null) {
            player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cKit &f" + kitId + " &cnot found."));
            return true;
        }

        Map<Integer, ItemStack> items = new HashMap<>();
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null && !contents[i].getType().isAir()) {
                items.put(i, contents[i].clone());
            }
        }
        kit.setItems(items);
        plugin.getKitService().save();
        player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aKit &f" + kit.getDisplayName()
                + " &aupdated with your inventory!"));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.kit.admin")) {
            return List.of();
        }
        if (args.length <= 1) {
            return KitTabUtil.matchKitIds(plugin, args.length == 0 ? "" : args[0]);
        }
        return List.of();
    }
}
