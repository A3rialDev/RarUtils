package net.rarsmp.rarutils.nametag.entity;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.retrooper.packetevents.util.Vector3f;
import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.nametag.event.NameTagEntityCreateEvent;
import me.tofaa.entitylib.meta.display.AbstractDisplayMeta;
import me.tofaa.entitylib.meta.display.TextDisplayMeta;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public class NameTagEntityManager {

    private final Cache<UUID, NameTagEntity> nameTagCache = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofMinutes(1))
        .removalListener(this::handleRemoval)
        .build();

    private final ConcurrentHashMap<Integer, NameTagEntity> nameTagEntityByEntityId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, NameTagEntity> nameTagEntityByPassengerEntityId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, int[]> lastSentPassengers = new ConcurrentHashMap<>();

    private @NotNull BiConsumer<Entity, TextDisplayMeta> defaultProvider = (entity, meta) -> {
        meta.setText(entity.name());
        meta.setTranslation(new Vector3f(0f, 0.2f, 0f));
        meta.setBillboardConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
        meta.setViewRange(50f);
    };

    public @NotNull NameTagEntity getOrCreateNameTagEntity(@NotNull Entity entity) {
        if (entity instanceof Player player && !player.isOnline()) {
            NameTagEntity existing = nameTagCache.getIfPresent(entity.getUniqueId());
            if (existing != null) {
                return existing;
            }
            throw new IllegalStateException("Cannot create nametag for offline player " + player.getName());
        }

        NameTagEntity tagEntity = nameTagCache.get(entity.getUniqueId(), uuid -> {
            NameTagEntity newlyCreated = new NameTagEntity(entity);

            newlyCreated.getPassenger().consumeEntityMeta(TextDisplayMeta.class, meta ->
                defaultProvider.accept(entity, meta)
            );

            Bukkit.getPluginManager().callEvent(new NameTagEntityCreateEvent(newlyCreated));

            nameTagEntityByEntityId.put(entity.getEntityId(), newlyCreated);
            nameTagEntityByPassengerEntityId.put(newlyCreated.getPassenger().getEntityId(), newlyCreated);

            return newlyCreated;
        });
        return Objects.requireNonNull(tagEntity, "Cache.get(…) unexpectedly returned null for UUID " + entity.getUniqueId());
    }

    public @Nullable NameTagEntity removeEntity(@NotNull Entity entity) {
        lastSentPassengers.remove(entity.getEntityId());
        nameTagCache.invalidate(entity.getUniqueId());

        final NameTagEntity removed = nameTagEntityByEntityId.remove(entity.getEntityId());
        if (removed != null) {
            nameTagEntityByPassengerEntityId.remove(removed.getPassenger().getEntityId());
        }
        return removed;
    }

    public @Nullable NameTagEntity getNameTagEntity(@NotNull Entity entity) {
        NameTagEntity cached = nameTagCache.getIfPresent(entity.getUniqueId());
        if (cached != null) {
            return cached;
        }
        // Fallback to the non-evicting id map: Caffeine's async removal listener leaves a
        // brief window where the cache is empty for a still-online player (re-put pending).
        // Without this, a death in that window would skip cleanup and leave a floating tag.
        return nameTagEntityByEntityId.get(entity.getEntityId());
    }

    public @Nullable NameTagEntity getNameTagEntityByUUID(UUID uuid) {
        return nameTagCache.getIfPresent(uuid);
    }

    public @Nullable NameTagEntity getNameTagEntityById(int entityId) {
        return nameTagEntityByEntityId.get(entityId);
    }

    public @Nullable NameTagEntity getNameTagEntityByTagEntityId(int tagEntityId) {
        return nameTagEntityByPassengerEntityId.get(tagEntityId);
    }

    public @NotNull Map<UUID, NameTagEntity> getMappedEntities() {
        return nameTagCache.asMap();
    }

    public @NotNull Collection<NameTagEntity> getAllEntities() {
        return nameTagCache.asMap().values();
    }

    public void setDefaultProvider(@NotNull BiConsumer<Entity, TextDisplayMeta> consumer) {
        this.defaultProvider = consumer;
    }

    public void setLastSentPassengers(int entityId, int[] passengers) {
        this.lastSentPassengers.put(entityId, passengers);
    }

    public void removeLastSentPassengersCache(int entityId) {
        this.lastSentPassengers.remove(entityId);
    }

    public @NotNull Optional<int[]> getLastSentPassengers(int entityId) {
        return Optional.ofNullable(this.lastSentPassengers.get(entityId));
    }

    public int getCacheSize() {
        return nameTagCache.asMap().size();
    }

    public int getEntityIdMapSize() {
        return nameTagEntityByEntityId.size();
    }

    public int getPassengerIdMapSize() {
        return nameTagEntityByPassengerEntityId.size();
    }

    public int getLastSentPassengersSize() {
        return lastSentPassengers.size();
    }

    private void handleRemoval(UUID uuid, NameTagEntity tagEntity, RemovalCause cause) {
        if (cause != RemovalCause.EXPIRED || tagEntity == null) return;

        Entity entity = tagEntity.getBukkitEntity();

        if (entity instanceof Player player) {
            if (!player.isOnline()) {
                tagEntity.destroy();
                removeEntity(entity);
            } else {
                this.nameTagCache.put(uuid, tagEntity);
            }
        } else {
            Bukkit.getScheduler().runTask(NameTagService.getInstance().getPlugin(), () -> {
                if (Bukkit.getEntity(uuid) == null) {
                    tagEntity.destroy();
                    removeEntity(entity);
                } else {
                    this.nameTagCache.put(uuid, tagEntity);
                }
            });
        }
    }
}
