package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class NameScrambleCommand implements CommandExecutor {

    private static final String SETTING_KEY = "name-scrambling";

    private final RarUtils plugin;

    public NameScrambleCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        boolean enabled = plugin.getPlayerSettingsService().toggle(player, SETTING_KEY);
        FileConfiguration config = plugin.getSettingsConfig();
        String messageKey = enabled ? SETTING_KEY + "-enabled" : SETTING_KEY + "-disabled";
        MessageUtil.sendSettingToggle(player, plugin.getSettingsGuiService().prefixForSetting(SETTING_KEY), enabled, config, messageKey);

        if (plugin.getNameTagService() instanceof NameTagService nameTagService) {
            nameTagService.refreshAppearance(player);
        }
        return true;
    }
}
