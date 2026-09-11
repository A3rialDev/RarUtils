package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

public final class NightVisionCommand implements CommandExecutor {

    private final RarUtils plugin;

    public NightVisionCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection section = config.getConfigurationSection("nightvision");
        String prefix = TextUtil.normalizePrefix(section != null
                ? section.getString("prefix", "&#FFFF55&lNIGHT VISION &#888888▶")
                : "&#FFFF55&lNIGHT VISION &#888888▶");

        if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            MessageUtil.sendPrefixed(player, prefix, message(section, "disabled",
                    "{prefix} &#FF5555Night vision &#FFFFFFdisabled."));
        } else {
            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.NIGHT_VISION,
                    PotionEffect.INFINITE_DURATION,
                    0,
                    false,
                    false,
                    false
            ));
            MessageUtil.sendPrefixed(player, prefix, message(section, "enabled",
                    "{prefix} &#55FF55Night vision &#FFFFFFenabled."));
        }
        return true;
    }

    private static String message(ConfigurationSection section, String key, String fallback) {
        if (section == null) {
            return fallback;
        }
        return section.getString("messages." + key, fallback);
    }
}
