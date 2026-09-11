package net.rarsmp.rarutils.language;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class LanguageJoinListener implements Listener {

    private final RarUtils plugin;

    public LanguageJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        LanguageService languageService = plugin.getLanguageService();
        if (languageService != null) {
            languageService.applyClientLocaleOnJoin(event.getPlayer());
        }
    }
}
