package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnStashService {

    private static final Set<BlockFace> FRAME_FACES = EnumSet.of(
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

    private static final List<Material> DEFAULT_WALL_POOL = List.of(
            Material.DEEPSLATE,
            Material.COBBLED_DEEPSLATE,
            Material.STONE,
            Material.TUFF,
            Material.SMOOTH_BASALT,
            Material.CALCITE);

    private static final List<Material> DEFAULT_FLOOR_POOL = List.of(
            Material.CHEST,
            Material.BARREL,
            Material.CRAFTING_TABLE,
            Material.FURNACE,
            Material.BLAST_FURNACE,
            Material.SMITHING_TABLE,
            Material.ANVIL,
            Material.AMETHYST_BLOCK,
            Material.BUDDING_AMETHYST,
            Material.GOLD_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.IRON_ORE,
            Material.LANTERN,
            Material.SOUL_LANTERN);

    private static final List<Material> DEFAULT_WALL_DECOR_POOL = List.of(
            Material.TORCH,
            Material.SOUL_TORCH,
            Material.LANTERN,
            Material.AMETHYST_CLUSTER,
            Material.GLOW_LICHEN);

    private static final List<Material> DEFAULT_CONTAINER_POOL = List.of(
            Material.CHEST,
            Material.BARREL);

    private static final List<Material> DEFAULT_FRAME_ITEMS = List.of(
            Material.AMETHYST_SHARD,
            Material.DIAMOND,
            Material.GOLD_INGOT,
            Material.IRON_INGOT,
            Material.BONE,
            Material.EMERALD,
            Material.COAL,
            Material.LAPIS_LAZULI);

    private static final List<String> DEFAULT_LOOT_ITEMS = List.of(
            "DIAMOND:1-3",
            "GOLD_INGOT:2-12",
            "IRON_INGOT:4-24",
            "EMERALD:1-4",
            "AMETHYST_SHARD:4-16",
            "BONE:8-32",
            "ARROW:16-64",
            "COAL:16-48",
            "GOLDEN_APPLE:1-3",
            "LAPIS_LAZULI:8-24",
            "REDSTONE:8-32");

    private final RarUtils plugin;
    private final SpawnStashRepository repository;
    private BukkitTask expiryTask;

    public SpawnStashService(RarUtils plugin) {
        this.plugin = plugin;
        this.repository = new SpawnStashRepository(plugin);
    }

    public void load() {
        repository.load();
    }

    public void save() {
        scheduleSave();
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("spawn-stash", repository::save);
    }

    public void start() {
        stopExpiryTask();
        long interval = Math.max(20L, plugin.getSecurityConfig().getLong("spawn-stash.expiry-check-ticks", 200L));
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickExpiry, interval, interval);
        Bukkit.getScheduler().runTask(plugin, this::tickExpiry);
    }

    public void shutdown() {
        stopExpiryTask();
        repository.save();
    }

    private void stopExpiryTask() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
    }

    public SpawnStashRepository getRepository() {
        return repository;
    }

    private void tickExpiry() {
        List<Integer> expired = new ArrayList<>();
        for (SpawnStashData stash : repository.all()) {
            if (stash.isExpired()) {
                expired.add(stash.getId());
            }
        }
        for (int id : expired) {
            removeStash(id);
        }
        if (!expired.isEmpty()) {
            scheduleSave();
        }
    }

    public void removeStash(int id) {
        SpawnStashData stash = repository.get(id);
        if (stash == null) {
            return;
        }
        World world = Bukkit.getWorld(stash.getWorldName());
        if (world != null) {
            for (UUID frameId : stash.getFrameEntities()) {
                Entity entity = Bukkit.getEntity(frameId);
                if (entity != null) {
                    entity.remove();
                }
            }
            for (Map.Entry<String, String> entry : stash.getOriginalBlocks().entrySet()) {
                String[] parts = entry.getKey().split(",");
                if (parts.length != 3) {
                    continue;
                }
                try {
                    int x = Integer.parseInt(parts[0]);
                    int y = Integer.parseInt(parts[1]);
                    int z = Integer.parseInt(parts[2]);
                    Material material = Material.matchMaterial(entry.getValue());
                    if (material != null) {
                        world.getBlockAt(x, y, z).setType(material, false);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        repository.remove(id);
    }

    public Optional<SpawnStashData> spawnAt(Player player) {
        FileConfiguration config = plugin.getSecurityConfig();
        int maxStashes = config.getInt("spawn-stash.max-stashes", 128);
        if (repository.count() >= maxStashes) {
            return Optional.empty();
        }

        World world = player.getWorld();
        Random random = ThreadLocalRandom.current();
        int interiorSize = randomInteriorSize(config, random);
        Location feet = player.getLocation();
        Location center = new Location(world, feet.getBlockX(), feet.getBlockY(), feet.getBlockZ());

        if (!canCarve(center, interiorSize)) {
            return Optional.empty();
        }

        int spawners = randomSpawnerCount(config, random);
        long expiresAt = System.currentTimeMillis()
                + config.getLong("spawn-stash.expiry-minutes", 30L) * 60_000L;
        SpawnStashData stash = buildStash(center, interiorSize, spawners, expiresAt, random);
        if (stash != null) {
            repository.save();
            return Optional.of(stash);
        }
        return Optional.empty();
    }

    public int clearNear(Player player, int radius) {
        String worldName = player.getWorld().getName();
        int px = player.getLocation().getBlockX();
        int py = player.getLocation().getBlockY();
        int pz = player.getLocation().getBlockZ();
        int radiusSq = radius * radius;

        List<Integer> toRemove = new ArrayList<>();
        for (SpawnStashData stash : repository.all()) {
            if (!stash.getWorldName().equals(worldName)) {
                continue;
            }
            int dx = stash.getCenterX() - px;
            int dy = stash.getCenterY() - py;
            int dz = stash.getCenterZ() - pz;
            if (dx * dx + dy * dy + dz * dz <= radiusSq) {
                toRemove.add(stash.getId());
            }
        }

        for (int id : toRemove) {
            removeStash(id);
        }
        if (!toRemove.isEmpty()) {
            scheduleSave();
        }
        return toRemove.size();
    }

    private int randomInteriorSize(FileConfiguration config, Random random) {
        int min = config.getInt("spawn-stash.min-interior-size", 3);
        int max = config.getInt("spawn-stash.max-interior-size", 5);
        if (max < min) {
            max = min;
        }
        return min + random.nextInt(max - min + 1);
    }

    private int randomSpawnerCount(FileConfiguration config, Random random) {
        int min = config.getInt("spawn-stash.min-spawners", 1);
        int max = config.getInt("spawn-stash.max-spawners", 4);
        if (max < min) {
            max = min;
        }
        return min + random.nextInt(max - min + 1);
    }

    private boolean canCarve(Location center, int interiorSize) {
        World world = center.getWorld();
        int padding = 1;
        int total = interiorSize + padding * 2;
        for (int dx = 0; dx < total; dx++) {
            for (int dy = 0; dy < total; dy++) {
                for (int dz = 0; dz < total; dz++) {
                    Block block = world.getBlockAt(
                            center.getBlockX() - padding + dx,
                            center.getBlockY() - padding + dy,
                            center.getBlockZ() - padding + dz);
                    Material type = block.getType();
                    if (type.isAir() || type == Material.CAVE_AIR) {
                        continue;
                    }
                    if (!type.isSolid()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private SpawnStashData buildStash(Location center, int interior, int spawnerCount, long expiresAt, Random random) {
        FileConfiguration config = plugin.getSecurityConfig();
        World world = center.getWorld();
        int padding = 1;
        int total = interior + padding * 2;
        int baseX = center.getBlockX() - padding;
        int baseY = center.getBlockY() - padding;
        int baseZ = center.getBlockZ() - padding;

        List<Material> wallPool = materialPool(config.getStringList("spawn-stash.wall-materials"), DEFAULT_WALL_POOL);
        List<Material> floorPool = materialPool(config.getStringList("spawn-stash.floor-materials"), DEFAULT_FLOOR_POOL);
        List<Material> wallDecorPool = materialPool(config.getStringList("spawn-stash.wall-decor-materials"), DEFAULT_WALL_DECOR_POOL);
        List<Material> containerPool = materialPool(config.getStringList("spawn-stash.container-materials"), DEFAULT_CONTAINER_POOL);
        List<Material> frameItems = itemPool(config.getStringList("spawn-stash.frame-items"), DEFAULT_FRAME_ITEMS);
        List<LootEntry> lootPool = lootPool(config.getStringList("spawn-stash.loot-items"), DEFAULT_LOOT_ITEMS);
        EntityType spawnerType = randomSpawnerType(config, random);

        SpawnStashData stash = repository.createPending(
                world.getName(), center.getBlockX(), center.getBlockY(), center.getBlockZ(), spawnerCount, expiresAt);

        Set<String> spawnerSlots = new HashSet<>();

        for (int dx = 0; dx < total; dx++) {
            for (int dy = 0; dy < total; dy++) {
                for (int dz = 0; dz < total; dz++) {
                    int x = baseX + dx;
                    int y = baseY + dy;
                    int z = baseZ + dz;
                    Block block = world.getBlockAt(x, y, z);
                    snapshot(stash, block);

                    boolean interiorCell = dx >= padding && dy >= padding && dz >= padding
                            && dx < padding + interior && dy < padding + interior && dz < padding + interior;
                    if (interiorCell) {
                        block.setType(Material.AIR, false);
                    } else {
                        Material shell = pick(wallPool, random);
                        if (dy == padding && random.nextInt(4) == 0) {
                            shell = pick(wallPool, random);
                        }
                        block.setType(shell, false);
                        stash.trackBlock(x, y, z);
                    }
                }
            }
        }

        List<int[]> floorSlots = new ArrayList<>();
        for (int dx = 0; dx < interior; dx++) {
            for (int dz = 0; dz < interior; dz++) {
                floorSlots.add(new int[]{baseX + padding + dx, baseY + padding, baseZ + padding + dz});
            }
        }
        shuffle(floorSlots, random);

        int placedSpawners = 0;
        for (int[] slot : floorSlots) {
            if (placedSpawners >= spawnerCount) {
                break;
            }
            placeSpawner(world, stash, slot[0], slot[1], slot[2], spawnerType);
            spawnerSlots.add(SpawnStashData.blockKey(slot[0], slot[1], slot[2]));
            placedSpawners++;
        }

        int containerCount = randomRange(config.getInt("spawn-stash.min-containers", 1),
                config.getInt("spawn-stash.max-containers", 3), random);
        int containersPlaced = 0;
        for (int[] slot : floorSlots) {
            if (containersPlaced >= containerCount) {
                break;
            }
            String key = SpawnStashData.blockKey(slot[0], slot[1], slot[2]);
            if (spawnerSlots.contains(key)) {
                continue;
            }
            Material containerType = pick(containerPool, random);
            placeContainer(world, stash, slot[0], slot[1], slot[2], containerType, lootPool, random);
            spawnerSlots.add(key);
            containersPlaced++;
        }

        int floorDecorCount = randomRange(config.getInt("spawn-stash.min-floor-decor", 2),
                config.getInt("spawn-stash.max-floor-decor", 6), random);
        int floorDecorPlaced = 0;
        for (int[] slot : floorSlots) {
            if (floorDecorPlaced >= floorDecorCount) {
                break;
            }
            String key = SpawnStashData.blockKey(slot[0], slot[1], slot[2]);
            if (spawnerSlots.contains(key)) {
                continue;
            }
            Material floorMaterial = pick(floorPool, random);
            if (isContainerMaterial(floorMaterial)) {
                placeContainer(world, stash, slot[0], slot[1], slot[2], floorMaterial, lootPool, random);
            } else {
                placeDecorBlock(world, stash, slot[0], slot[1], slot[2], floorMaterial);
            }
            spawnerSlots.add(key);
            floorDecorPlaced++;
        }

        int wallDecorCount = randomRange(config.getInt("spawn-stash.min-wall-decor", 2),
                config.getInt("spawn-stash.max-wall-decor", 6), random);
        placeWallDecor(world, stash, baseX, baseY, baseZ, interior, padding, wallDecorPool, wallDecorCount, random);

        int frameCount = randomRange(config.getInt("spawn-stash.min-frames", 2),
                config.getInt("spawn-stash.max-frames", 8), random);
        placeFrames(world, stash, baseX, baseY, baseZ, total, interior, padding, frameItems, frameCount, random);
        return stash;
    }

    private void placeSpawner(World world, SpawnStashData stash, int x, int y, int z, EntityType type) {
        Block block = world.getBlockAt(x, y, z);
        snapshot(stash, block);
        block.setType(Material.SPAWNER, false);
        if (block.getState() instanceof CreatureSpawner spawner) {
            spawner.setSpawnedType(type);
            spawner.update(true, false);
        }
        stash.trackBlock(x, y, z);
    }

    private void placeDecorBlock(World world, SpawnStashData stash, int x, int y, int z, Material material) {
        Block block = world.getBlockAt(x, y, z);
        snapshot(stash, block);
        block.setType(material, false);
        stash.trackBlock(x, y, z);
    }

    private void placeContainer(World world, SpawnStashData stash, int x, int y, int z, Material material,
                                List<LootEntry> lootPool, Random random) {
        Block block = world.getBlockAt(x, y, z);
        snapshot(stash, block);
        block.setType(material, false);
        if (block.getState() instanceof Container container) {
            fillContainer(container.getInventory(), lootPool, random);
            container.update(true, false);
        }
        stash.trackBlock(x, y, z);
    }

    private void fillContainer(Inventory inventory, List<LootEntry> lootPool, Random random) {
        inventory.clear();
        if (lootPool.isEmpty()) {
            return;
        }
        int itemCount = 3 + random.nextInt(6);
        Set<Integer> usedSlots = new HashSet<>();
        for (int i = 0; i < itemCount; i++) {
            LootEntry entry = lootPool.get(random.nextInt(lootPool.size()));
            int slot = random.nextInt(inventory.getSize());
            int attempts = 0;
            while (usedSlots.contains(slot) && attempts < inventory.getSize()) {
                slot = random.nextInt(inventory.getSize());
                attempts++;
            }
            usedSlots.add(slot);
            inventory.setItem(slot, new ItemStack(entry.material(), entry.amount(random)));
        }
    }

    private void placeWallDecor(World world, SpawnStashData stash, int baseX, int baseY, int baseZ, int interior,
                                int padding, List<Material> wallDecorPool, int targetCount, Random random) {
        List<int[]> candidates = new ArrayList<>();
        int floorY = baseY + padding;
        int ceilingY = baseY + padding + interior - 1;
        for (int y = floorY + 1; y < ceilingY; y++) {
            for (int dx = 0; dx < interior; dx++) {
                candidates.add(new int[]{baseX + padding + dx, y, baseZ + padding - 1, 0});
                candidates.add(new int[]{baseX + padding + dx, y, baseZ + padding + interior, 2});
            }
            for (int dz = 0; dz < interior; dz++) {
                candidates.add(new int[]{baseX + padding - 1, y, baseZ + padding + dz, 1});
                candidates.add(new int[]{baseX + padding + interior, y, baseZ + padding + dz, 3});
            }
        }
        shuffle(candidates, random);

        int placed = 0;
        for (int[] candidate : candidates) {
            if (placed >= targetCount) {
                break;
            }
            int shellX = candidate[0];
            int y = candidate[1];
            int shellZ = candidate[2];
            BlockFace interiorFace = switch (candidate[3]) {
                case 0 -> BlockFace.SOUTH;
                case 2 -> BlockFace.NORTH;
                case 1 -> BlockFace.EAST;
                default -> BlockFace.WEST;
            };
            Block shell = world.getBlockAt(shellX, y, shellZ);
            if (shell.getType().isAir()) {
                continue;
            }
            Block air = shell.getRelative(interiorFace);
            if (!air.getType().isAir()) {
                continue;
            }
            Material decor = pick(wallDecorPool, random);
            snapshot(stash, air);
            if (decor == Material.TORCH || decor == Material.SOUL_TORCH) {
                placeWallTorch(air, interiorFace.getOppositeFace(), decor);
            } else if (decor == Material.LANTERN || decor == Material.SOUL_LANTERN) {
                air.setType(decor, false);
            } else {
                air.setType(decor, false);
            }
            stash.trackBlock(air.getX(), air.getY(), air.getZ());
            placed++;
        }
    }

    private void placeWallTorch(Block block, BlockFace attachmentFace, Material torchMaterial) {
        block.setType(torchMaterial, false);
        BlockData data = block.getBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(attachmentFace);
            block.setBlockData(directional, false);
        }
    }

    private void placeFrames(World world, SpawnStashData stash, int baseX, int baseY, int baseZ, int total,
                             int interior, int padding, List<Material> frameItems, int targetCount, Random random) {
        List<Location> candidates = new ArrayList<>();
        for (BlockFace face : FRAME_FACES) {
            for (int i = 0; i < interior; i++) {
                for (int height = 0; height < Math.max(1, interior - 1); height++) {
                    Location frameLoc = frameLocation(world, baseX, baseY, baseZ, total, interior, padding, face, i, height);
                    if (frameLoc != null) {
                        candidates.add(frameLoc);
                    }
                }
            }
        }
        shuffle(candidates, random);

        int placed = 0;
        for (Location frameLoc : candidates) {
            if (placed >= targetCount) {
                break;
            }
            BlockFace face = facingFromLocation(frameLoc, baseX, baseY, baseZ, total, padding);
            if (face == null) {
                continue;
            }
            Block attach = frameLoc.getBlock().getRelative(face.getOppositeFace());
            if (attach.getType().isAir()) {
                continue;
            }
            Material itemMaterial = pick(frameItems, random);
            ItemStack item = new ItemStack(itemMaterial, 1);
            ItemFrame frame = world.spawn(frameLoc, ItemFrame.class, spawned -> {
                spawned.setFacingDirection(face, true);
                spawned.setFixed(true);
                spawned.setInvulnerable(true);
                spawned.setVisible(false);
                spawned.setItem(item);
            });
            stash.trackFrame(frame.getUniqueId());
            stash.trackBlock(attach.getX(), attach.getY(), attach.getZ());
            placed++;
        }
    }

    private BlockFace facingFromLocation(Location frameLoc, int baseX, int baseY, int baseZ, int total, int padding) {
        double x = frameLoc.getX();
        double z = frameLoc.getZ();
        double north = baseZ + padding - 0.5;
        double south = baseZ + total - padding + 0.5;
        double west = baseX + padding - 0.5;
        double east = baseX + total - padding + 0.5;
        if (Math.abs(z - north) < 0.1) {
            return BlockFace.NORTH;
        }
        if (Math.abs(z - south) < 0.1) {
            return BlockFace.SOUTH;
        }
        if (Math.abs(x - west) < 0.1) {
            return BlockFace.WEST;
        }
        if (Math.abs(x - east) < 0.1) {
            return BlockFace.EAST;
        }
        return null;
    }

    private Location frameLocation(World world, int baseX, int baseY, int baseZ, int total, int interior, int padding,
                                   BlockFace face, int index, int heightOffset) {
        int y = baseY + padding + 1 + heightOffset;
        return switch (face) {
            case NORTH -> new Location(world, baseX + padding + index + 0.5, y + 0.5, baseZ + padding - 0.5);
            case SOUTH -> new Location(world, baseX + padding + index + 0.5, y + 0.5, baseZ + total - padding + 0.5);
            case WEST -> new Location(world, baseX + padding - 0.5, y + 0.5, baseZ + padding + index + 0.5);
            case EAST -> new Location(world, baseX + total - padding + 0.5, y + 0.5, baseZ + padding + index + 0.5);
            default -> null;
        };
    }

    private void snapshot(SpawnStashData stash, Block block) {
        stash.snapshotBlock(block.getX(), block.getY(), block.getZ(), block.getType().name());
    }

    private EntityType randomSpawnerType(FileConfiguration config, Random random) {
        List<String> types = config.getStringList("spawn-stash.spawner-types");
        if (types.isEmpty()) {
            return EntityType.SKELETON;
        }
        String picked = types.get(random.nextInt(types.size()));
        try {
            return EntityType.valueOf(picked.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return EntityType.SKELETON;
        }
    }

    private static int randomRange(int min, int max, Random random) {
        if (max < min) {
            max = min;
        }
        return min + random.nextInt(max - min + 1);
    }

    private static boolean isContainerMaterial(Material material) {
        return material == Material.CHEST || material == Material.BARREL
                || material == Material.TRAPPED_CHEST || material == Material.SHULKER_BOX;
    }

    private static Material pick(List<Material> pool, Random random) {
        return pool.get(random.nextInt(pool.size()));
    }

    private static List<LootEntry> lootPool(List<String> configured, List<String> defaults) {
        List<String> source = configured == null || configured.isEmpty() ? defaults : configured;
        List<LootEntry> entries = new ArrayList<>();
        for (String line : source) {
            LootEntry entry = LootEntry.parse(line);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return entries.isEmpty() ? defaults.stream().map(LootEntry::parse).filter(e -> e != null).toList() : entries;
    }

    private record LootEntry(Material material, int minAmount, int maxAmount) {
        int amount(Random random) {
            if (maxAmount <= minAmount) {
                return minAmount;
            }
            return minAmount + random.nextInt(maxAmount - minAmount + 1);
        }

        static LootEntry parse(String line) {
            if (line == null || line.isBlank()) {
                return null;
            }
            String[] parts = line.split(":", 2);
            Material material = Material.matchMaterial(parts[0].trim());
            if (material == null || material.isAir()) {
                return null;
            }
            int min = 1;
            int max = 1;
            if (parts.length == 2 && parts[1].contains("-")) {
                String[] range = parts[1].split("-", 2);
                try {
                    min = Integer.parseInt(range[0].trim());
                    max = Integer.parseInt(range[1].trim());
                } catch (NumberFormatException ignored) {
                    min = 1;
                    max = 1;
                }
            } else if (parts.length == 2) {
                try {
                    min = max = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException ignored) {
                    min = 1;
                    max = 1;
                }
            }
            if (min < 1) {
                min = 1;
            }
            if (max < min) {
                max = min;
            }
            return new LootEntry(material, min, max);
        }
    }

    private static List<Material> materialPool(List<String> configured, List<Material> defaults) {
        if (configured == null || configured.isEmpty()) {
            return defaults;
        }
        List<Material> materials = new ArrayList<>();
        for (String name : configured) {
            Material material = Material.matchMaterial(name);
            if (material != null && material.isBlock()) {
                materials.add(material);
            }
        }
        return materials.isEmpty() ? defaults : materials;
    }

    private static List<Material> itemPool(List<String> configured, List<Material> defaults) {
        if (configured == null || configured.isEmpty()) {
            return defaults;
        }
        List<Material> materials = new ArrayList<>();
        for (String name : configured) {
            Material material = Material.matchMaterial(name);
            if (material != null && material != Material.EMERALD && !material.isBlock()) {
                materials.add(material);
            }
        }
        return materials.isEmpty() ? defaults : materials;
    }

    private static <T> void shuffle(List<T> list, Random random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            T tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }
}
