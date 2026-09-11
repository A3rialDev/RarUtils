package net.rarsmp.rarutils.monitor;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MonitorReturnService implements Listener {

    public record ReturnContext(UUID targetUuid, String targetName) {
    }

    private final RarUtils plugin;
    private final Map<UUID, ReturnContext> returns = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public MonitorReturnService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markReturn(Player viewer, UUID targetUuid, String targetName) {
        returns.put(viewer.getUniqueId(), new ReturnContext(targetUuid, targetName));
    }

    public void clearReturn(Player viewer) {
        returns.remove(viewer.getUniqueId());
    }

    public void markNavigating(Player viewer) {
        navigating.put(viewer.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player viewer) {
        return navigating.remove(viewer.getUniqueId()) != null;
    }

    public Optional<ReturnContext> peekReturn(Player viewer) {
        return Optional.ofNullable(returns.get(viewer.getUniqueId()));
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof MonitorHolder) {
            if (!consumeNavigating(player)) {
                clearReturn(player);
            }
            return;
        }
        if (consumeNavigating(player)) {
            return;
        }
        ReturnContext context = returns.get(player.getUniqueId());
        if (context == null || plugin.getMonitorGuiService() == null) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (!returns.containsKey(player.getUniqueId())) {
                return;
            }
            if (player.getOpenInventory().getType() != InventoryType.CRAFTING) {
                return;
            }
            returns.remove(player.getUniqueId());
            plugin.getMonitorGuiService().open(player, context.targetUuid(), context.targetName());
        }, 1L);
    }
}
