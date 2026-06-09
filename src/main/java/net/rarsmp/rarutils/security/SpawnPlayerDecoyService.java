package net.rarsmp.rarutils.security;

import com.github.retrooper.packetevents.util.Vector3f;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import me.tofaa.entitylib.meta.display.AbstractDisplayMeta;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.nametag.entity.NameTagEntity;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnPlayerDecoyService {

    private final RarUtils plugin;
    private final NamespacedKey decoyKey;
    private final Map<Integer, SpawnPlayerDecoyData> decoysById = new HashMap<>();
    private final Map<UUID, Integer> idByEntity = new HashMap<>();
    private int nextId = 1;
    private BukkitTask expiryTask;

    public SpawnPlayerDecoyService(RarUtils plugin) {
        this.plugin = plugin;
        this.decoyKey = new NamespacedKey(plugin, "decoy-player");
    }

    public void start() {
        FileConfiguration config = plugin.getSecurityConfig();
        long interval = Math.max(20L, config.getLong("spawn-player.expiry-check-ticks", 20L));
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, this::expireDecoys, interval, interval);
    }

    public void shutdown() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
        for (SpawnPlayerDecoyData decoy : new ArrayList<>(decoysById.values())) {
            despawn(decoy.id());
        }
    }

    public NamespacedKey decoyKey() {
        return decoyKey;
    }

    public boolean isDecoy(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(decoyKey, PersistentDataType.BYTE);
    }

    public Optional<SpawnPlayerDecoyData> spawnAt(Player player) {
        FileConfiguration config = plugin.getSecurityConfig();
        int max = Math.max(1, config.getInt("spawn-player.max-decoys", 64));
        if (decoysById.size() >= max) {
            return Optional.empty();
        }

        Location location = player.getLocation().clone();
        World world = location.getWorld();
        if (world == null) {
            return Optional.empty();
        }

        String name = pickRandomName(config);
        long lifetimeMs = Math.max(5L, config.getLong("spawn-player.lifetime-seconds", 30L)) * 1000L;
        long expiresAt = System.currentTimeMillis() + lifetimeMs;

        Mannequin mannequin = world.spawn(location, Mannequin.class, entity -> {
            entity.setProfile(ResolvableProfile.resolvableProfile()
                    .name(name)
                    .uuid(UUID.randomUUID())
                    .build());
            entity.setImmovable(true);
            entity.setInvulnerable(true);
            entity.setAI(false);
            entity.setSilent(true);
            entity.setCollidable(true);
            entity.setGravity(true);
            entity.setPose(Pose.SNEAKING);
            entity.getPersistentDataContainer().set(decoyKey, PersistentDataType.BYTE, (byte) 1);
            clearVanillaNameplate(entity);
        });

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Entity entity = world.getEntity(mannequin.getUniqueId());
            if (entity instanceof Mannequin decoy) {
                configureNameplate(decoy, name);
            }
        }, 1L);

        int id = nextId++;
        SpawnPlayerDecoyData data = new SpawnPlayerDecoyData(id, mannequin.getUniqueId(), name, location, expiresAt);
        decoysById.put(id, data);
        idByEntity.put(mannequin.getUniqueId(), id);
        return Optional.of(data);
    }

    public void refreshNameplatesFor(Player viewer) {
        World world = viewer.getWorld();
        for (SpawnPlayerDecoyData decoy : decoysById.values()) {
            if (!decoy.worldName().equalsIgnoreCase(world.getName())) {
                continue;
            }
            Entity entity = world.getEntity(decoy.entityId());
            if (entity instanceof Mannequin mannequin && viewer.canSee(mannequin)) {
                sendPluginNameplate(mannequin, decoy.displayName(), viewer);
            }
        }
    }

    public boolean despawn(int id) {
        SpawnPlayerDecoyData data = decoysById.remove(id);
        if (data == null) {
            return false;
        }
        idByEntity.remove(data.entityId());
        for (World world : Bukkit.getWorlds()) {
            Entity entity = world.getEntity(data.entityId());
            if (entity != null) {
                detachPluginNameplate(entity);
                entity.remove();
                return true;
            }
        }
        return true;
    }

    private void configureNameplate(Mannequin entity, String name) {
        if (resolveNameTagService() != null) {
            clearVanillaNameplate(entity);
            attachPluginNameplate(entity, name);
            return;
        }
        applyVanillaNameplate(entity, name);
    }

    private void clearVanillaNameplate(Mannequin entity) {
        entity.setDescription(null);
        entity.customName(null);
        entity.setCustomNameVisible(false);
    }

    /** Mannequin customName is the nameplate; description is a separate line below it. */
    private void applyVanillaNameplate(Mannequin entity, String name) {
        Component label = Component.text(name);
        entity.setDescription(null);
        entity.customName(label);
        entity.setCustomNameVisible(true);
    }

    private void attachPluginNameplate(Mannequin mannequin, String name) {
        NameTagService nameTags = resolveNameTagService();
        if (nameTags == null) {
            return;
        }
        NameTagEntity tag = nameTags.getEntityManager().getOrCreateNameTagEntity(mannequin);
        Component label = Component.text(name);
        tag.modify(meta -> {
            meta.setText(label);
            meta.setTranslation(new Vector3f(0f, 0.25f, 0f));
            meta.setBillboardConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
            meta.setSeeThrough(false);
            meta.setShadow(true);
            meta.setViewRange(64f);
            meta.setTextOpacity((byte) -1);
        });
        tag.updateLocation();
        World world = mannequin.getWorld();
        if (world == null) {
            return;
        }
        for (Player viewer : world.getPlayers()) {
            if (viewer.canSee(mannequin)) {
                sendPluginNameplate(mannequin, name, viewer);
            }
        }
    }

    private void sendPluginNameplate(Mannequin mannequin, String name, Player viewer) {
        NameTagService nameTags = resolveNameTagService();
        if (nameTags == null) {
            return;
        }
        NameTagEntity tag = nameTags.getEntityManager().getNameTagEntity(mannequin);
        if (tag == null) {
            attachPluginNameplate(mannequin, name);
            tag = nameTags.getEntityManager().getNameTagEntity(mannequin);
        }
        if (tag == null) {
            return;
        }
        tag.updateLocation();
        tag.getPassenger().addViewer(viewer.getUniqueId());
        tag.sendPassengerPacket(viewer);
    }

    private void detachPluginNameplate(Entity entity) {
        NameTagService nameTags = resolveNameTagService();
        if (nameTags == null) {
            return;
        }
        NameTagEntity tag = nameTags.getEntityManager().getNameTagEntity(entity);
        if (tag == null) {
            return;
        }
        tag.destroy();
        nameTags.getEntityManager().removeEntity(entity);
    }

    private NameTagService resolveNameTagService() {
        if (!(plugin.getNameTagService() instanceof NameTagService nameTagService)) {
            return null;
        }
        return nameTagService;
    }

    public int clearNear(Player player, double radius) {
        Location center = player.getLocation();
        if (center.getWorld() == null) {
            return 0;
        }
        double radiusSquared = radius * radius;
        int removed = 0;
        for (SpawnPlayerDecoyData decoy : new ArrayList<>(decoysById.values())) {
            if (!decoy.worldName().equalsIgnoreCase(center.getWorld().getName())) {
                continue;
            }
            double dx = decoy.x() + 0.5 - center.getX();
            double dy = decoy.y() + 0.5 - center.getY();
            double dz = decoy.z() + 0.5 - center.getZ();
            if ((dx * dx) + (dy * dy) + (dz * dz) <= radiusSquared) {
                if (despawn(decoy.id())) {
                    removed++;
                }
            }
        }
        return removed;
    }

    public List<SpawnPlayerDecoyData> all() {
        return List.copyOf(decoysById.values());
    }

    private void expireDecoys() {
        long now = System.currentTimeMillis();
        for (SpawnPlayerDecoyData decoy : new ArrayList<>(decoysById.values())) {
            if (decoy.expiresAtMillis() <= now) {
                despawn(decoy.id());
            }
        }
    }

    private String pickRandomName(FileConfiguration config) {
        List<String> names = config.getStringList("spawn-player.names");
        if (names.isEmpty()) {
            names = List.of("Dream", "DrDonut", "Technoblade", "PewDiePie", "TommyInnit", "Tubbo", "Ranboo");
        }
        return names.get(ThreadLocalRandom.current().nextInt(names.size()));
    }
}
