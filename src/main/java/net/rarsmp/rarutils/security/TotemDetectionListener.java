package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TotemDetectionListener implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Long> lastDamageMs = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastTotemMs = new ConcurrentHashMap<>();

    public TotemDetectionListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        lastDamageMs.put(player.getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTotem(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        long sinceDamage = now - lastDamageMs.getOrDefault(id, 0L);
        long sinceLastTotem = now - lastTotemMs.getOrDefault(id, 0L);
        lastTotemMs.put(id, now);

        if (sinceDamage > 500L) {
            flag(player, "Totem without recent damage");
            return;
        }
        if (sinceLastTotem > 0L && sinceLastTotem < 1200L) {
            flag(player, "Rapid totem usage");
        }
    }

    private void flag(Player player, String reason) {
        if (plugin.getSuspicionService() != null) {
            plugin.getSuspicionService().flag(player, reason);
        }
    }
}
