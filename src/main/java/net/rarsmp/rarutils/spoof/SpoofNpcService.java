package net.rarsmp.rarutils.spoof;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Physical bodies for spoofed players: packet-only player entities that stand
 * around spawn, wear random gear, and wander like real players. No server
 * entity exists — clients render them, the server never ticks them.
 */
final class SpoofNpcService {

    private static final AtomicInteger ENTITY_IDS = new AtomicInteger(900_000_000);

    private static final ItemType[] SWORDS = {
            ItemTypes.WOODEN_SWORD, ItemTypes.STONE_SWORD, ItemTypes.IRON_SWORD,
            ItemTypes.GOLDEN_SWORD, ItemTypes.DIAMOND_SWORD, ItemTypes.IRON_AXE, ItemTypes.BOW
    };
    private static final ItemType[][] ARMOR_SETS = {
            {},
            {ItemTypes.LEATHER_HELMET, ItemTypes.LEATHER_CHESTPLATE, ItemTypes.LEATHER_LEGGINGS, ItemTypes.LEATHER_BOOTS},
            {ItemTypes.CHAINMAIL_HELMET, ItemTypes.CHAINMAIL_CHESTPLATE, ItemTypes.CHAINMAIL_LEGGINGS, ItemTypes.CHAINMAIL_BOOTS},
            {ItemTypes.IRON_HELMET, ItemTypes.IRON_CHESTPLATE, ItemTypes.IRON_LEGGINGS, ItemTypes.IRON_BOOTS},
            {ItemTypes.GOLDEN_HELMET, ItemTypes.GOLDEN_CHESTPLATE, ItemTypes.GOLDEN_LEGGINGS, ItemTypes.GOLDEN_BOOTS},
            {ItemTypes.DIAMOND_HELMET, ItemTypes.DIAMOND_CHESTPLATE, ItemTypes.DIAMOND_LEGGINGS, ItemTypes.DIAMOND_BOOTS}
    };
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HELMET, EquipmentSlot.CHEST_PLATE, EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS
    };

    private final class NpcBody {
        final UUID botUuid;
        final int entityId;
        final List<Equipment> equipment;
        double x;
        double y;
        double z;
        double targetX;
        double targetZ;
        float yaw;
        int waitTicks;

        NpcBody(UUID botUuid, int entityId, Location start, List<Equipment> equipment) {
            this.botUuid = botUuid;
            this.entityId = entityId;
            this.equipment = equipment;
            this.x = start.getX();
            this.y = start.getY();
            this.z = start.getZ();
            this.targetX = x;
            this.targetZ = z;
            this.waitTicks = ThreadLocalRandom.current().nextInt(20, 120);
        }
    }

    private final RarUtils plugin;
    private final Map<UUID, NpcBody> bodies = new ConcurrentHashMap<>();
    private Location anchor;
    private BukkitTask moveTask;

    SpoofNpcService(RarUtils plugin) {
        this.plugin = plugin;
    }

    int bodyCount() {
        return bodies.size();
    }

    /**
     * (Re)spawn bodies around the default spawn point. Only a random subset of
     * bots gets a body — the rest read as "out exploring" (they did /rtp
     * overworld), which is what a real online list looks like.
     */
    void spawnAll(List<SpoofPlayerService.SpoofPlayer> bots, int maxBodies, double bodyChance) {
        despawnAll();
        anchor = resolveAnchor();
        if (anchor == null) {
            plugin.getLogger().warning("Spoof NPCs: no default spawn point found, bodies disabled.");
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<SpoofPlayerService.SpoofPlayer> shuffled = new ArrayList<>(bots);
        java.util.Collections.shuffle(shuffled);
        int spawned = 0;
        for (SpoofPlayerService.SpoofPlayer bot : shuffled) {
            if (spawned >= maxBodies) {
                break;
            }
            if (random.nextDouble() > bodyChance) {
                continue;
            }
            spawnOne(bot);
            spawned++;
        }
        ensureMoveTask();
    }

    boolean hasBody(UUID botUuid) {
        return bodies.containsKey(botUuid);
    }

    void spawnOne(SpoofPlayerService.SpoofPlayer bot) {
        if (anchor == null || bodies.containsKey(bot.uuid())) {
            return;
        }
        Location start = scatter(anchor, ThreadLocalRandom.current().nextDouble(2.0, 14.0));
        NpcBody body = new NpcBody(bot.uuid(), ENTITY_IDS.getAndIncrement(), start, randomEquipment());
        bodies.put(bot.uuid(), body);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            sendSpawn(viewer, body);
        }
        ensureMoveTask();
    }

    /** One bot "rtps away" and another "comes back to spawn" — gentle churn. */
    void churn(List<SpoofPlayerService.SpoofPlayer> bots, int maxBodies) {
        if (anchor == null || bots.isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<UUID> withBody = new ArrayList<>(bodies.keySet());
        if (!withBody.isEmpty() && random.nextBoolean()) {
            despawn(withBody.get(random.nextInt(withBody.size())));
        }
        if (bodies.size() < maxBodies) {
            List<SpoofPlayerService.SpoofPlayer> without = bots.stream()
                    .filter(bot -> !bodies.containsKey(bot.uuid()))
                    .toList();
            if (!without.isEmpty()) {
                spawnOne(without.get(random.nextInt(without.size())));
            }
        }
    }

    void despawn(UUID botUuid) {
        NpcBody body = bodies.remove(botUuid);
        if (body == null) {
            return;
        }
        WrapperPlayServerDestroyEntities destroy = new WrapperPlayServerDestroyEntities(body.entityId);
        broadcast(destroy);
        stopTaskIfIdle();
    }

    void despawnAll() {
        if (bodies.isEmpty()) {
            return;
        }
        int[] ids = bodies.values().stream().mapToInt(body -> body.entityId).toArray();
        broadcast(new WrapperPlayServerDestroyEntities(ids));
        bodies.clear();
        stopTaskIfIdle();
    }

    void showToPlayer(Player viewer) {
        for (NpcBody body : bodies.values()) {
            sendSpawn(viewer, body);
        }
    }

    private Location resolveAnchor() {
        if (plugin.getSpawnTeleportService() != null) {
            Location spawn = plugin.getSpawnTeleportService().defaultSpawnLocation();
            if (spawn != null) {
                return spawn.clone();
            }
        }
        World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        return world != null ? world.getSpawnLocation() : null;
    }

    private Location scatter(Location center, double radius) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = random.nextDouble(Math.PI * 2);
        double x = center.getX() + Math.cos(angle) * radius;
        double z = center.getZ() + Math.sin(angle) * radius;
        return new Location(center.getWorld(), x, groundY(center, x, z), z);
    }

    private double groundY(Location center, double x, double z) {
        World world = center.getWorld();
        if (world == null) {
            return center.getY();
        }
        int highest = world.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1;
        // roofs/trees over spawn produce absurd heights — stay near the anchor
        if (Math.abs(highest - center.getY()) > 6) {
            return center.getY();
        }
        return highest;
    }

    private List<Equipment> randomEquipment() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Equipment> equipment = new ArrayList<>(5);
        ItemType[] armor = ARMOR_SETS[random.nextInt(ARMOR_SETS.length)];
        for (int i = 0; i < armor.length; i++) {
            if (random.nextInt(10) < 8) { // mismatched pieces look more human
                equipment.add(new Equipment(ARMOR_SLOTS[i],
                        ItemStack.builder().type(armor[i]).amount(1).build()));
            }
        }
        if (random.nextInt(10) < 7) {
            equipment.add(new Equipment(EquipmentSlot.MAIN_HAND,
                    ItemStack.builder().type(SWORDS[random.nextInt(SWORDS.length)]).amount(1).build()));
        }
        return equipment;
    }

    private void sendSpawn(Player viewer, NpcBody body) {
        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(
                body.entityId,
                Optional.of(body.botUuid),
                EntityTypes.PLAYER,
                new Vector3d(body.x, body.y, body.z),
                0f,
                body.yaw,
                body.yaw,
                0,
                Optional.empty());
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, spawn);
        if (!body.equipment.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                    new WrapperPlayServerEntityEquipment(body.entityId, body.equipment));
        }
    }

    private void ensureMoveTask() {
        if (moveTask != null && !moveTask.isCancelled()) {
            return;
        }
        moveTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickMovement, 4L, 4L);
    }

    private void stopTaskIfIdle() {
        if (bodies.isEmpty() && moveTask != null) {
            moveTask.cancel();
            moveTask = null;
        }
    }

    private void tickMovement() {
        if (bodies.isEmpty() || anchor == null || Bukkit.getOnlinePlayers().isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (NpcBody body : bodies.values()) {
            if (body.waitTicks > 0) {
                body.waitTicks -= 4;
                if (random.nextInt(20) == 0) { // idle look-around
                    body.yaw += random.nextInt(-45, 46);
                    broadcast(new WrapperPlayServerEntityHeadLook(body.entityId, body.yaw));
                }
                continue;
            }
            double dx = body.targetX - body.x;
            double dz = body.targetZ - body.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < 0.4) {
                double radius = random.nextDouble(2.0, 14.0);
                double angle = random.nextDouble(Math.PI * 2);
                body.targetX = anchor.getX() + Math.cos(angle) * radius;
                body.targetZ = anchor.getZ() + Math.sin(angle) * radius;
                body.waitTicks = random.nextInt(40, 240);
                continue;
            }
            double step = Math.min(0.55, distance);
            body.x += dx / distance * step;
            body.z += dz / distance * step;
            body.y = groundY(anchor, body.x, body.z);
            body.yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;

            com.github.retrooper.packetevents.protocol.world.Location location =
                    new com.github.retrooper.packetevents.protocol.world.Location(
                            body.x, body.y, body.z, body.yaw, 0f);
            broadcast(new WrapperPlayServerEntityTeleport(body.entityId, location, true));
            broadcast(new WrapperPlayServerEntityHeadLook(body.entityId, body.yaw));
        }
    }

    private void broadcast(PacketWrapper<?> packet) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
        }
    }
}
