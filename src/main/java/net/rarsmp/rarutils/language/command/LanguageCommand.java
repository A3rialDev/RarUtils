package net.rarsmp.rarutils.language.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.language.LanguageDefinition;
import net.rarsmp.rarutils.language.LanguageGuiService;
import net.rarsmp.rarutils.language.LanguageService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class LanguageCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public LanguageCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getLanguageConfig(), "player-only");
            return true;
        }
        LanguageService languageService = plugin.getLanguageService();
        LanguageGuiService guiService = plugin.getLanguageGuiService();
        if (languageService == null || guiService == null) {
            return true;
        }
        if (args.length == 0) {
            guiService.open(player);
            return true;
        }
        if ("close".equalsIgnoreCase(args[0])) {
            return true;
        }
        String code = languageService.registry().normalize(args[0]);
        LanguageDefinition language = languageService.registry().get(code);
        if (language == null) {
            MessageUtil.sendFeature(player, plugin.getLanguageConfig(), "language-unknown",
                    "{language}", args[0]);
            guiService.open(player);
            return true;
        }
        languageService.setLanguage(player, language.id());
        guiService.open(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        LanguageService languageService = plugin.getLanguageService();
        if (languageService == null) {
            return List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (LanguageDefinition language : languageService.registry().languages()) {
                if (language.id().startsWith(prefix)) {
                    out.add(language.id());
                }
            }
            return out;
        }
        return List.of();
    }
}
