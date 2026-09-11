package net.rarsmp.rarutils.nametag.entity;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.nametag.entity.trait.TraitHolder;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.tofaa.entitylib.meta.display.TextDisplayMeta;
import me.tofaa.entitylib.wrapper.WrapperEntity;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.function.Consumer;

public class NameTagEntity {
    private final @NotNull TraitHolder traits = new TraitHolder(this);
    private final @NotNull Entity bukkitEntity;
    private final @NotNull WrapperEntity passenger;
    private float cachedViewRange = -1f;
    private boolean passengerHidden = false;

    public NameTagEntity(@NotNull Entity entity) {
        this.bukkitEntity = entity;
        this.passenger = new WrapperEntity(EntityTypes.TEXT_DISPLAY);

        initialize();
    }

    public void initialize() {
        if (!(bukkitEntity instanceof Player player)) {
            Location location = updateLocation();
            this.passenger.spawn(location);
            return;
        }
        if (!player.isOnline()) {
            return;
        }

        Location location = updateLocation();
        this.passenger.spawn(location);

        if (NameTagService.getInstance().shouldShowSelf(player)) {
            this.passenger.addViewer(player.getUniqueId());
            sendPassengerPacket(player);
        }
    }

    public boolean isInvisible() {
        boolean hasInvisibilityEffect = bukkitEntity instanceof LivingEntity e
            && e.hasPotionEffect(PotionEffectType.INVISIBILITY);

        return bukkitEntity.isInvisible() || hasInvisibilityEffect;
    }

    public void updateVisibility() {
        updateVisibility(isInvisible());
    }

    public void updateVisibility(final boolean isInvisible) {
        if (passengerHidden) {
            return;
        }
        modify((meta) -> {
            if (isInvisible && !meta.isInvisible()) {
                this.cachedViewRange = meta.getViewRange();
                meta.setViewRange(0f);
            } else if (!isInvisible && meta.isInvisible()) {
                meta.setViewRange(this.cachedViewRange);
            }
        });
    }

    public @NotNull TraitHolder getTraits() {
        return traits;
    }

    public void modify(Consumer<TextDisplayMeta> consumer) {
        this.passenger.consumeEntityMeta(TextDisplayMeta.class, consumer);
    }

    public @NotNull TextDisplayMeta getMeta() {
        return this.passenger.getEntityMeta(TextDisplayMeta.class);
    }

    public void sendPassengerPacket(Player target) {
        if (passengerHidden || !passenger.isSpawned()) {
            return;
        }
        PacketEvents.getAPI()
            .getPlayerManager()
            .sendPacket(target, getPassengersPacket());
    }

    public boolean isPassengerHidden() {
        return passengerHidden;
    }

    /** Hides the nametag immediately (vanilla death behaviour — no floating tag). */
    public void hidePassenger() {
        passengerHidden = true;
        getTraits().getTrait(net.rarsmp.rarutils.nametag.entity.trait.RefreshTrait.class)
                .ifPresent(trait -> trait.setPaused(true));

        if (!passenger.isSpawned()) {
            return;
        }

        int tagEntityId = passenger.getEntityId();
        int vehicleId = bukkitEntity.getEntityId();

        int[] realPassengers = bukkitEntity.getPassengers().stream()
                .mapToInt(Entity::getEntityId)
                .filter(id -> id != tagEntityId)
                .toArray();

        PacketWrapper<?> detachPacket = new WrapperPlayServerSetPassengers(vehicleId, realPassengers);
        PacketWrapper<?> destroyPacket = new WrapperPlayServerDestroyEntities(tagEntityId);

        var playerManager = PacketEvents.getAPI().getPlayerManager();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            playerManager.sendPacket(viewer, detachPacket);
            playerManager.sendPacket(viewer, destroyPacket);
            passenger.removeViewer(viewer.getUniqueId());
        }

        passenger.despawn();
        NameTagService.getInstance().getEntityManager().removeLastSentPassengersCache(vehicleId);
    }

    /** Re-attaches the nametag after respawn. */
    public void showPassenger() {
        if (!(bukkitEntity instanceof Player player) || !player.isOnline()) {
            passengerHidden = false;
            return;
        }

        passengerHidden = false;
        getTraits().getTrait(net.rarsmp.rarutils.nametag.entity.trait.RefreshTrait.class)
                .ifPresent(trait -> trait.setPaused(false));

        if (!passenger.isSpawned()) {
            Location location = updateLocation();
            passenger.spawn(location);
        } else {
            updateLocation();
        }

        broadcastPassengerToViewers();
        updateVisibility();
    }

    private void broadcastPassengerToViewers() {
        if (passengerHidden || !passenger.isSpawned()) {
            return;
        }

        NameTagService service = NameTagService.getInstance();
        Player owner = (Player) bukkitEntity;

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(owner)) {
                if (service.shouldShowSelf(owner)) {
                    passenger.addViewer(viewer.getUniqueId());
                    sendPassengerPacket(viewer);
                }
                continue;
            }
            passenger.addViewer(viewer.getUniqueId());
            sendPassengerPacket(viewer);
        }
    }

    public PacketWrapper<?> getPassengersPacket() {
        if (passengerHidden || !passenger.isSpawned()) {
            return new WrapperPlayServerSetPassengers(bukkitEntity.getEntityId(), bukkitEntity.getPassengers()
                    .stream()
                    .mapToInt(Entity::getEntityId)
                    .toArray());
        }

        int[] previousPackets = NameTagService.getInstance()
            .getEntityManager()
            .getLastSentPassengers(getBukkitEntity().getEntityId())
            .orElseGet(() -> {
                int[] bukkitPassengers = this.bukkitEntity.getPassengers()
                    .stream()
                    .mapToInt(Entity::getEntityId)
                    .toArray();

                int[] passengers = Arrays.copyOf(bukkitPassengers, bukkitPassengers.length + 1);
                passengers[passengers.length - 1] = getPassenger().getEntityId();

                return passengers;
            });

        return new WrapperPlayServerSetPassengers(bukkitEntity.getEntityId(), previousPackets);
    }

    public @NotNull Entity getBukkitEntity() {
        return bukkitEntity;
    }

    public @NotNull WrapperEntity getPassenger() {
        return passenger;
    }

    public @NotNull Location updateLocation() {
        if (!(bukkitEntity instanceof Player player) || !player.isOnline() || passengerHidden) {
            return this.passenger.getLocation();
        }

        org.bukkit.Location bukkitLocation = player.getLocation();
        bukkitLocation.setY(player.getBoundingBox().getMaxY());

        Location location = SpigotConversionUtil.fromBukkitLocation(bukkitLocation);

        location.setYaw(0f);
        location.setPitch(0f);

        this.passenger.setLocation(location);

        return location;
    }

    /** Detaches from the player and despawns the text display for every online viewer. */
    public void destroy() {
        if (!this.passenger.isSpawned()) {
            this.getTraits().destroy();
            return;
        }

        int tagEntityId = this.passenger.getEntityId();
        int vehicleId = this.bukkitEntity.getEntityId();

        int[] realPassengers = this.bukkitEntity.getPassengers().stream()
                .mapToInt(Entity::getEntityId)
                .filter(id -> id != tagEntityId)
                .toArray();

        PacketWrapper<?> detachPacket = new WrapperPlayServerSetPassengers(vehicleId, realPassengers);
        PacketWrapper<?> destroyPacket = new WrapperPlayServerDestroyEntities(tagEntityId);

        var playerManager = PacketEvents.getAPI().getPlayerManager();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            playerManager.sendPacket(viewer, detachPacket);
            playerManager.sendPacket(viewer, destroyPacket);
        }

        this.passenger.despawn();
        this.getTraits().destroy();
    }
}
