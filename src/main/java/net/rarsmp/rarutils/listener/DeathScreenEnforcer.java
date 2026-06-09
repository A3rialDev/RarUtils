package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * Keeps the vanilla death screen by forcing {@code doImmediateRespawn} off on every world.
 */
public final class DeathScreenEnforcer implements Listener {

    private final RarUtils plugin;

    public DeathScreenEnforcer(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void applyToAllWorlds() {
        if (!isEnabled()) {
            return;
        }
        for (World world : plugin.getServer().getWorlds()) {
            apply(world);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }

    @EventHandler
    public void onWorldInit(WorldInitEvent event) {
        apply(event.getWorld());
    }

    private void apply(World world) {
        if (!isEnabled() || world == null) {
            return;
        }
        try {
            world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, false);
        } catch (IllegalArgumentException ignored) {
            // Older forks without this gamerule
        }
    }

    private boolean isEnabled() {
        if (!plugin.getFeatureManager().isEnabled("deathmessages")) {
            return false;
        }
        return plugin.getDeathMessagesConfig().getBoolean("death-screen.disable-immediate-respawn", true);
    }
}
