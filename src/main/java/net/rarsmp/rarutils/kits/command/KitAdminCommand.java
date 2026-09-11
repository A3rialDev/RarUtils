package net.rarsmp.rarutils.kits.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.kits.Kit;
import net.rarsmp.rarutils.kits.KitGuiService;
import net.rarsmp.rarutils.kits.KitService;
import net.rarsmp.rarutils.kits.KitTabUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * /kitadmin rename <kit> <newName>
 * /kitadmin cooldown <kit> <seconds>
 * /kitadmin give <player> <kit>
 */
public final class KitAdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("rename", "cooldown", "list", "give");
    private static final List<String> COOLDOWN_PRESETS = List.of("60", "300", "600", "3600", "86400");

    private final RarUtils plugin;

    public KitAdminCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.kit.admin")) {
            sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "rename" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cUsage: &f/kitadmin rename <kit> <displayName>"));
                    return true;
                }
                Kit kit = plugin.getKitService().getKit(args[1]);
                if (kit == null) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cKit &f" + args[1] + " &cnot found."));
                    return true;
                }
                String newName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                kit.setDisplayName(newName);
                plugin.getKitService().save();
                sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aRenamed kit to &f" + newName));
            }
            case "cooldown" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cUsage: &f/kitadmin cooldown <kit> <seconds>"));
                    return true;
                }
                Kit kit = plugin.getKitService().getKit(args[1]);
                if (kit == null) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cKit &f" + args[1] + " &cnot found."));
                    return true;
                }
                try {
                    int seconds = Integer.parseInt(args[2]);
                    kit.setCooldownSeconds(seconds);
                    plugin.getKitService().save();
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aSet cooldown for &f" + kit.getDisplayName()
                            + " &ato &f" + seconds + "s&a."));
                } catch (NumberFormatException ex) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cInvalid number."));
                }
            }
            case "list" -> {
                sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&7Kits:"));
                for (Kit kit : plugin.getKitService().getKits()) {
                    sender.sendMessage(TextUtil.parse("  &8- &f" + kit.getId() + " &8» &r" + kit.getDisplayName()
                            + " &8(&7" + kit.getCooldownSeconds() + "s cooldown&8, &7" + kit.getPermission() + "&8)"));
                }
            }
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cUsage: &f/kitadmin give <player> <kit>"));
                    return true;
                }
                if (PlayerMatchUtil.hasMultipleMatches(args[1], plugin)) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cMultiple players match that name."));
                    return true;
                }
                Player target = PlayerMatchUtil.resolvePlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cPlayer not found."));
                    return true;
                }
                Kit kit = plugin.getKitService().getKit(args[2]);
                if (kit == null) {
                    sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cKit &f" + args[2] + " &cnot found."));
                    return true;
                }
                KitService.ClaimResult result = plugin.getKitService().adminGive(target, kit.getId());
                switch (result.getType()) {
                    case SUCCESS -> {
                        sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aGave kit &f" + kit.getDisplayName()
                                + " &ato &f" + target.getName() + "&a."));
                        target.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aYou received kit &f" + kit.getDisplayName() + "&a."));
                    }
                    case INVENTORY_FULL -> sender.sendMessage(TextUtil.parse(KitGuiService.prefix()
                            + "&c" + target.getName() + " &cdoes not have enough inventory space."));
                    case EMPTY -> sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cThat kit has no items."));
                    case ALREADY_CLAIMING -> sender.sendMessage(TextUtil.parse(KitGuiService.prefix()
                            + "&c" + target.getName() + " &cis already claiming a kit."));
                    default -> sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&cCould not give kit."));
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&7/kitadmin rename <kit> <name>"));
        sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&7/kitadmin cooldown <kit> <seconds>"));
        sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&7/kitadmin give <player> <kit>"));
        sender.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&7/kitadmin list"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.kit.admin")) {
            return List.of();
        }
        if (args.length <= 1) {
            return KitTabUtil.filterOptions(SUBCOMMANDS, args.length == 0 ? "" : args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("rename") || args[0].equalsIgnoreCase("cooldown"))) {
            return KitTabUtil.matchKitIds(plugin, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return PlayerMatchUtil.matchNames(args[1], plugin);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return KitTabUtil.matchKitIds(plugin, args[2]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("cooldown")) {
            return KitTabUtil.filterOptions(COOLDOWN_PRESETS, args[2]);
        }
        return List.of();
    }
}
