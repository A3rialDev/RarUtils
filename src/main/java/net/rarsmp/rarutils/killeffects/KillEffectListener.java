package net.rarsmp.rarutils.killeffects;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public final class KillEffectListener implements Listener {

    private final RarUtils plugin;

    public KillEffectListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }
        PlayerKillEffectService service = plugin.getPlayerKillEffectService();
        KillEffectAnimator animator = plugin.getKillEffectAnimator();
        if (service == null || animator == null) {
            return;
        }
        String selected = service.getSelectedId(killer.getUniqueId());
        if (selected == null || selected.isBlank()) {
            return;
        }
        // A player could theoretically lose ownership between equip and kill (admin reset).
        if (!service.owns(killer.getUniqueId(), selected)) {
            return;
        }
        service.registry().get(selected).ifPresent(effect -> animator.play(effect, victim.getLocation()));
    }
}
