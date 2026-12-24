package net.rarsmp.rarevents;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The arrival on the map: every fighter comes up out of the ground on a 3x3 platform, three blocks,
 * while the title counts 5 to 1. The shafts are real holes that are filled back in afterwards.
 */
public final class Rise extends BukkitRunnable implements Listener {
    private static final int DEPTH = 3, TICKS = 100;
    private static final Map<UUID, Location> queued = new LinkedHashMap<>();
    private static Rise running;

    private final Plugin plugin;
    private final Map<UUID, Location> riders = new LinkedHashMap<>();
    private final Map<UUID, BlockDisplay> platforms = new LinkedHashMap<>();
    private final Map<Block, BlockData> holes = new LinkedHashMap<>();
    private int tick;

    private Rise(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Joining or waiting players stay where they are while an event is only scheduled. */
    static boolean island(Player player, Location island, Enum<?> phase) {
        return !phase.name().equals("SCHEDULED") && player.teleport(island);
    }

    /** The lobby's own pings stop for the last five seconds; the ticks belong to the elevator. */
    static void ping(EventManager events, Sound sound, float volume, float pitch, long left) {
        if (left > 5) events.soundAll(sound, volume, pitch);
    }

    static void add(Player player, Location spot) {
        queued.put(player.getUniqueId(), spot.clone());
    }

    static void begin(Plugin plugin) {
        if (running != null) running.finish(false);
        Rise rise = new Rise(plugin);
        rise.riders.putAll(queued);
        queued.clear();
        running = rise;
        Bukkit.getPluginManager().registerEvents(rise, plugin);
        rise.open();
        rise.runTaskTimer(plugin, 0L, 1L);
    }

    private void open() {
        for (Map.Entry<UUID, Location> entry : riders.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Location spot = entry.getValue();
            if (player == null) continue;
            List<Block> shaft = new ArrayList<>();
            boolean safe = true;
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    for (int y = 1; y <= DEPTH; y++) {
                        Block block = spot.getBlock().getRelative(x, -y, z);
                        if (block.getState() instanceof TileState) safe = false;
                        shaft.add(block);
                    }
            if (safe) for (Block block : shaft) {
                holes.putIfAbsent(block, block.getBlockData());
                block.setType(Material.AIR, false);
            }
            World world = spot.getWorld();
            BlockDisplay platform = world.spawn(at(spot, -DEPTH - 0.25), BlockDisplay.class, display -> {
                display.setBlock(Material.LIGHT_BLUE_CONCRETE.createBlockData());
                display.setTransformation(new Transformation(new Vector3f(-1.5f, 0f, -1.5f), new Quaternionf(),
                        new Vector3f(3f, 0.25f, 3f), new Quaternionf()));
                display.setTeleportDuration(2);
                display.setPersistent(false);
                display.addScoreboardTag("rarevents");
            });
            platforms.put(entry.getKey(), platform);
            player.setInvulnerable(true);
            player.setAllowFlight(true);
            player.setFlying(true);
            player.playSound(player, Sound.ENTITY_MINECART_RIDING, 1f, 1f); // the lift
        }
    }

    private static Location at(Location spot, double offset) {
        Location result = spot.clone().add(0, offset, 0);
        result.setYaw(0f);
        result.setPitch(0f);
        return result;
    }

    @Override
    public void run() {
        double offset = -DEPTH + DEPTH * Math.min(1.0, tick / (double) TICKS);
        for (UUID id : new ArrayList<>(riders.keySet())) {
            Player player = Bukkit.getPlayer(id);
            Location spot = riders.get(id);
            // gone, or taken somewhere else (event ended): leave them alone from here on
            if (player == null || !player.getWorld().equals(spot.getWorld())
                    || player.getLocation().distanceSquared(spot) > 64) {
                release(id);
                continue;
            }
            Location look = player.getLocation();
            Location next = spot.clone().add(0, offset, 0);
            next.setYaw(look.getYaw());
            next.setPitch(look.getPitch());
            player.teleport(next);
            BlockDisplay platform = platforms.get(id);
            if (platform != null) platform.teleport(at(spot, offset - 0.25));
            if (tick % 20 == 0) {
                if (tick < TICKS) {
                    title(player, "&#33A7FF" + (5 - tick / 20), "", 1100);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1f);
                } else title(player, "&#FF4040Fight", "&fLast one standing wins", 1500);
            }
        }
        if (tick == TICKS) // the roar belongs to "Fight", not to the arrival
            for (Player player : Bukkit.getOnlinePlayers())
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        if (tick++ >= TICKS) finish(true);
    }

    private static void title(Player player, String big, String small, long stay) {
        LegacyComponentSerializer legacy = LegacyComponentSerializer.builder().character('&').hexColors().build();
        player.showTitle(Title.title(legacy.deserialize(big), legacy.deserialize(small),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(stay), Duration.ofMillis(200))));
    }

    private void release(UUID id) {
        riders.remove(id);
        BlockDisplay platform = platforms.remove(id);
        if (platform != null) platform.remove();
        Player player = Bukkit.getPlayer(id);
        if (player != null) free(player);
    }

    private static void free(Player player) {
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setFallDistance(0f);
        player.setInvulnerable(false);
        player.stopSound(Sound.ENTITY_MINECART_RIDING);
    }

    /** Puts everyone on top, fills the shafts back in and stops. */
    private void finish(boolean onTop) {
        for (UUID id : new ArrayList<>(riders.keySet())) release(id);
        holes.forEach((block, data) -> block.setBlockData(data, false));
        holes.clear();
        HandlerList.unregisterAll(this);
        cancel();
        running = null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Location spot = riders.get(id);
        if (spot == null) return;
        event.getPlayer().teleport(spot);
        release(id);
    }

    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        if (event.getPlugin() == plugin) finish(true);
    }
}
