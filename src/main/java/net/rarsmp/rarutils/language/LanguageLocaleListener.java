package net.rarsmp.rarutils.language;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLocaleChangeEvent;

public final class LanguageLocaleListener implements Listener {

    private final LanguageService languageService;

    public LanguageLocaleListener(LanguageService languageService) {
        this.languageService = languageService;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLocaleChange(PlayerLocaleChangeEvent event) {
        if (languageService.syncFromClientLocale(event.getPlayer())) {
            languageService.refreshAfterClientLocaleSync(event.getPlayer());
        } else {
            languageService.prewarmInBackground(event.getPlayer());
        }
    }
}
