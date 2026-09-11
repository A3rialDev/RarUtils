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
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnStashService {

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

    private static final List<Material> DEFAULT_WALL_ORE_POOL = List.of(
            Material.COAL_ORE,
            Material.DEEPSLATE_COAL_ORE,
            Material.IRON_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.COPPER_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.GOLD_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.LAPIS_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.REDSTONE_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.DIAMOND_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE,
            Material.DEEPSLATE_EMERALD_ORE);

    private static final List<Material> DEFAULT_CONTAINER_POOL = List.of(
            Material.CHEST,
            Material.BARREL);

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
        Location center = findScatterCenter(player.getLocation(), config, random);
        if (center == null) {
            return Optional.empty();
        }

        int spawners = Math.min(2, randomSpawnerCount(config, random));
        long expiresAt = System.currentTimeMillis()
                + config.getLong("spawn-stash.expiry-minutes", 30L) * 60_000L;
        SpawnStashData stash = buildStash(center, 0, spawners, expiresAt, random);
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

    private SpawnStashData buildStash(Location center, int ignoredInterior, int spawnerCount, long expiresAt, Random random) {
        FileConfiguration config = plugin.getSecurityConfig();
        World world = center.getWorld();
        int baseX = center.getBlockX();
        int baseY = center.getBlockY();
        int baseZ = center.getBlockZ();
        EntityType spawnerType = randomSpawnerType(config, random);

        SpawnStashData stash = repository.createPending(
                world.getName(), baseX, baseY, baseZ, spawnerCount, expiresAt);

        int[][] layouts = switch (random.nextInt(5)) {
            case 0 -> new int[][]{{0, 0}, {2, 0}};
            case 1 -> new int[][]{{0, 0}, {1, 2}};
            case 2 -> new int[][]{{0, 0}, {-1, 1}};
            case 3 -> new int[][]{{0, 0}};
            default -> new int[][]{{1, 0}, {2, 1}};
        };

        int targetSpawners = Math.max(1, Math.min(spawnerCount, layouts.length));
        Set<String> occupied = new HashSet<>();

        for (int i = 0; i < targetSpawners; i++) {
            int[] offset = layouts[i];
            int x = baseX + offset[0];
            int z = baseZ + offset[1];
            int y = findSurfaceY(world, x, baseY, z);
            if (y < world.getMinHeight() || y > world.getMaxHeight()) {
                continue;
            }
            placeSpawner(world, stash, x, y, z, spawnerType);
            occupied.add(SpawnStashData.blockKey(x, y, z));
        }

        if (occupied.isEmpty()) {
            repository.remove(stash.getId());
            return null;
        }

        placeScatterDecor(world, stash, baseX, baseY, baseZ, occupied, random);
        return stash;
    }

    private Location findScatterCenter(Location origin, FileConfiguration config, Random random) {
        World world = origin.getWorld();
        int attempts = config.getInt("spawn-stash.scatter-attempts", 12);
        int minDistance = config.getInt("spawn-stash.scatter-min-distance", 6);
        int maxDistance = config.getInt("spawn-stash.scatter-max-distance", 18);

        for (int attempt = 0; attempt < attempts; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = minDistance + random.nextInt(Math.max(1, maxDistance - minDistance + 1));
            int x = origin.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = origin.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            int y = findSurfaceY(world, x, origin.getBlockY(), z);
            if (y < world.getMinHeight() || y > world.getMaxHeight()) {
                continue;
            }
            Block below = world.getBlockAt(x, y - 1, z);
            Block at = world.getBlockAt(x, y, z);
            if (!below.getType().isSolid() || !at.isEmpty()) {
                continue;
            }
            return new Location(world, x, y, z);
        }
        return null;
    }

    private int findSurfaceY(World world, int x, int anchorY, int z) {
        for (int y = anchorY + 2; y >= anchorY - 4; y--) {
            if (y <= world.getMinHeight()) {
                continue;
            }
            Block below = world.getBlockAt(x, y - 1, z);
            Block at = world.getBlockAt(x, y, z);
            if (below.getType().isSolid() && at.isEmpty()) {
                return y;
            }
        }
        return anchorY;
    }

    private void placeScatterDecor(World world, SpawnStashData stash, int baseX, int baseY, int baseZ,
                                   Set<String> occupied, Random random) {
        Material[] decorOptions = {
                Material.BARREL,
                Material.FLOWER_POT,
                Material.AMETHYST_CLUSTER,
                Material.CRAFTING_TABLE,
                Material.CHEST
        };
        int[][] offsets = {{-1, 0}, {0, -1}, {1, 1}, {2, -1}, {-2, 1}};
        int decorCount = 1 + random.nextInt(2);

        for (int[] offset : offsets) {
            if (decorCount <= 0) {
                break;
            }
            int x = baseX + offset[0];
            int z = baseZ + offset[1];
            int y = findSurfaceY(world, x, baseY, z);
            String key = SpawnStashData.blockKey(x, y, z);
            if (occupied.contains(key)) {
                continue;
            }
            Material material = decorOptions[random.nextInt(decorOptions.length)];
            if (material == Material.BARREL || material == Material.CHEST) {
                placeContainer(world, stash, x, y, z, material,
                        List.of(new LootEntry(Material.AMETHYST_SHARD, 1, 3)), random);
            } else if (material == Material.FLOWER_POT) {
                placeDecorBlock(world, stash, x, y, z, Material.FLOWER_POT);
            } else {
                placeDecorBlock(world, stash, x, y, z, material);
            }
            occupied.add(key);
            decorCount--;
        }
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

    private void placeWallOres(World world, SpawnStashData stash, int baseX, int baseY, int baseZ, int interior,
                               int padding, List<Material> orePool, int targetCount, Random random) {
        List<int[]> candidates = wallShellCandidates(baseX, baseY, baseZ, interior, padding);
        shuffle(candidates, random);

        int placed = 0;
        for (int[] candidate : candidates) {
            if (placed >= targetCount) {
                break;
            }
            Block shell = world.getBlockAt(candidate[0], candidate[1], candidate[2]);
            if (shell.getType().isAir() || isOreBlock(shell.getType())) {
                continue;
            }
            Material ore = pick(orePool, random);
            snapshot(stash, shell);
            shell.setType(ore, false);
            stash.trackBlock(shell.getX(), shell.getY(), shell.getZ());
            placed++;
        }
    }

    private static List<int[]> wallShellCandidates(int baseX, int baseY, int baseZ, int interior, int padding) {
        List<int[]> candidates = new ArrayList<>();
        int floorY = baseY + padding;
        int ceilingY = baseY + padding + interior - 1;
        for (int y = floorY + 1; y < ceilingY; y++) {
            for (int dx = 0; dx < interior; dx++) {
                candidates.add(new int[]{baseX + padding + dx, y, baseZ + padding - 1});
                candidates.add(new int[]{baseX + padding + dx, y, baseZ + padding + interior});
            }
            for (int dz = 0; dz < interior; dz++) {
                candidates.add(new int[]{baseX + padding - 1, y, baseZ + padding + dz});
                candidates.add(new int[]{baseX + padding + interior, y, baseZ + padding + dz});
            }
        }
        return candidates;
    }

    private static boolean isOreBlock(Material material) {
        String name = material.name();
        return name.endsWith("_ORE") || name.contains("RAW_");
    }

    private void placeWallDecor(World world, SpawnStashData stash, int baseX, int baseY, int baseZ, int interior,
                                int padding, List<Material> wallDecorPool, int targetCount, Random random) {
        List<int[]> candidates = new ArrayList<>();
        for (int[] shell : wallShellCandidates(baseX, baseY, baseZ, interior, padding)) {
            BlockFace interiorFace = interiorFaceForShell(shell[0], shell[1], shell[2], baseX, baseY, baseZ, interior, padding);
            if (interiorFace != null) {
                candidates.add(new int[]{shell[0], shell[1], shell[2], faceOrdinal(interiorFace)});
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
            BlockFace interiorFace = faceFromOrdinal(candidate[3]);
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
            } else {
                air.setType(decor, false);
            }
            stash.trackBlock(air.getX(), air.getY(), air.getZ());
            placed++;
        }
    }

    private static BlockFace interiorFaceForShell(int shellX, int shellY, int shellZ, int baseX, int baseY, int baseZ,
                                                  int interior, int padding) {
        if (shellZ == baseZ + padding - 1) {
            return BlockFace.SOUTH;
        }
        if (shellZ == baseZ + padding + interior) {
            return BlockFace.NORTH;
        }
        if (shellX == baseX + padding - 1) {
            return BlockFace.EAST;
        }
        if (shellX == baseX + padding + interior) {
            return BlockFace.WEST;
        }
        return null;
    }

    private static int faceOrdinal(BlockFace face) {
        return switch (face) {
            case SOUTH -> 0;
            case NORTH -> 2;
            case EAST -> 1;
            default -> 3;
        };
    }

    private static BlockFace faceFromOrdinal(int ordinal) {
        return switch (ordinal) {
            case 0 -> BlockFace.SOUTH;
            case 2 -> BlockFace.NORTH;
            case 1 -> BlockFace.EAST;
            default -> BlockFace.WEST;
        };
    }

    private void placeWallTorch(Block block, BlockFace attachmentFace, Material torchMaterial) {
        block.setType(torchMaterial, false);
        BlockData data = block.getBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(attachmentFace);
            block.setBlockData(directional, false);
        }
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

    private static List<String> configuredOrFallback(FileConfiguration config, String primary, String fallback) {
        List<String> primaryList = config.getStringList(primary);
        if (primaryList != null && !primaryList.isEmpty()) {
            return primaryList;
        }
        List<String> fallbackList = config.getStringList(fallback);
        return fallbackList == null ? List.of() : fallbackList;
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

    private static <T> void shuffle(List<T> list, Random random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            T tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }
}
