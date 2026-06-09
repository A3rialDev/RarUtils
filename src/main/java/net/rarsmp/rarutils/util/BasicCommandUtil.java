package net.rarsmp.rarutils.util;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class BasicCommandUtil {

    private BasicCommandUtil() {
    }

    public static BasicCommand adapt(String label, @Nullable String permission, CommandExecutor executor, @Nullable TabCompleter tabCompleter) {
        Command stub = new Command(label) {
            @Override
            public boolean execute(CommandSender sender, String commandLabel, String[] args) {
                return false;
            }
        };
        return new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                executor.onCommand(source.getSender(), stub, label, args);
            }

            @Override
            public Collection<String> suggest(CommandSourceStack source, String[] args) {
                if (tabCompleter == null) {
                    return Collections.emptyList();
                }
                List<String> suggestions = tabCompleter.onTabComplete(source.getSender(), stub, label, args);
                return suggestions != null ? suggestions : Collections.emptyList();
            }

            @Override
            public @Nullable String permission() {
                return permission;
            }
        };
    }
}
