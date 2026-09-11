package net.rarsmp.rarutils.util;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CommandCooldownService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class BasicCommandUtil {

    private BasicCommandUtil() {
    }

    public static BasicCommand adapt(RarUtils plugin, String label, @Nullable String permission,
                                     CommandExecutor executor, @Nullable TabCompleter tabCompleter) {
        Command stub = new Command(label) {
            @Override
            public boolean execute(CommandSender sender, String commandLabel, String[] args) {
                return false;
            }
        };
        return new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (sender instanceof Player player && shouldApplyCooldown(plugin)) {
                    CommandCooldownService cooldown = plugin.getCommandCooldownService();
                    if (cooldown != null && cooldown.isTracked(label)) {
                        if (cooldown.isOnCooldown(player, label)) {
                            cooldown.notifyCooldown(player, cooldown.remainingSeconds(player, label));
                            return;
                        }
                    }
                }

                executor.onCommand(sender, stub, label, args);

                if (sender instanceof Player player && shouldApplyCooldown(plugin)) {
                    CommandCooldownService cooldown = plugin.getCommandCooldownService();
                    if (cooldown != null && cooldown.isTracked(label)
                            && cooldown.isEnabled() && !cooldown.canBypass(player)) {
                        cooldown.record(player, label);
                        cooldown.markRecordedThisDispatch();
                    }
                }
            }

            @Override
            public Collection<String> suggest(CommandSourceStack source, String[] args) {
                if (tabCompleter == null) {
                    return Collections.emptyList();
                }
                List<String> suggestions = tabCompleter.onTabComplete(
                        source.getSender(), stub, label, TabCompleteUtil.normalizeSuggestArgs(args));
                return suggestions != null ? suggestions : Collections.emptyList();
            }

            @Override
            public @Nullable String permission() {
                return permission;
            }
        };
    }

    private static boolean shouldApplyCooldown(RarUtils plugin) {
        return plugin.getFeatureManager().isEnabled("commandcooldown")
                && plugin.getCommandCooldownService() != null;
    }
}
