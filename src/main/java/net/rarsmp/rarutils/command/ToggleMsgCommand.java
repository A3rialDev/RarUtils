package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ToggleMsgCommand implements CommandExecutor {

    private static final String SETTING_KEY = "disable-msg";

    private final RarUtils plugin;

    public ToggleMsgCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        boolean disabled = plugin.getPlayerSettingsService().toggle(player, SETTING_KEY);
        FileConfiguration config = plugin.getSettingsConfig();
        String messageKey = disabled ? SETTING_KEY + "-enabled" : SETTING_KEY + "-disabled";
        MessageUtil.sendSettingToggle(player, plugin.getSettingsGuiService().prefixForSetting(SETTING_KEY), !disabled, config, messageKey);
        return true;
    }
}
