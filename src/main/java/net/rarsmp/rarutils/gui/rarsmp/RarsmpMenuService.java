package net.rarsmp.rarutils.gui.rarsmp;

import io.papermc.paper.dialog.Dialog;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.FileConfiguration;

public final class RarsmpMenuService {

    private final RarUtils plugin;
    private FileConfiguration config;

    public RarsmpMenuService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload(FileConfiguration config) {
        this.config = config;
    }

    public boolean isEnabled() {
        return config != null && config.getBoolean("enabled", true);
    }

    public void openMenu(Player player) {
        if (!isEnabled()) {
            return;
        }
        player.showDialog(RarsmpDialogFactory.createDialog(config));
    }
}
