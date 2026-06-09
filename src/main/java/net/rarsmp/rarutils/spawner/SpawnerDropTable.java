package net.rarsmp.rarutils.spawner;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnerDropTable {

    private record DropEntry(Material material, int min, int max, double chance) {
    }

    private static final Map<EntityType, List<DropEntry>> TABLES = new EnumMap<>(EntityType.class);

    static {
        register(EntityType.IRON_GOLEM, List.of(
                new DropEntry(Material.IRON_INGOT, 3, 5, 1.0),
                new DropEntry(Material.POPPY, 0, 2, 0.35)
        ));
        register(EntityType.ZOMBIE, List.of(
                new DropEntry(Material.ROTTEN_FLESH, 0, 2, 1.0),
                new DropEntry(Material.IRON_INGOT, 1, 1, 0.025)
        ));
        register(EntityType.SKELETON, List.of(
                new DropEntry(Material.BONE, 0, 2, 1.0),
                new DropEntry(Material.ARROW, 0, 2, 1.0)
        ));
        register(EntityType.SPIDER, List.of(
                new DropEntry(Material.STRING, 0, 2, 1.0),
                new DropEntry(Material.SPIDER_EYE, 0, 1, 0.33)
        ));
        register(EntityType.CREEPER, List.of(
                new DropEntry(Material.GUNPOWDER, 0, 2, 1.0)
        ));
        register(EntityType.BLAZE, List.of(
                new DropEntry(Material.BLAZE_ROD, 0, 1, 1.0)
        ));
        register(EntityType.MAGMA_CUBE, List.of(
                new DropEntry(Material.MAGMA_CREAM, 0, 1, 1.0)
        ));
        register(EntityType.PIGLIN, List.of(
                new DropEntry(Material.GOLD_NUGGET, 0, 4, 1.0)
        ));
        register(EntityType.COW, List.of(
                new DropEntry(Material.LEATHER, 0, 2, 1.0),
                new DropEntry(Material.BEEF, 1, 3, 1.0)
        ));
        register(EntityType.PIG, List.of(
                new DropEntry(Material.PORKCHOP, 1, 3, 1.0)
        ));
        register(EntityType.CHICKEN, List.of(
                new DropEntry(Material.FEATHER, 0, 2, 1.0),
                new DropEntry(Material.CHICKEN, 1, 1, 1.0)
        ));
        register(EntityType.SHEEP, List.of(
                new DropEntry(Material.WHITE_WOOL, 1, 1, 1.0),
                new DropEntry(Material.MUTTON, 1, 2, 1.0)
        ));
    }

    private SpawnerDropTable() {
    }

    private static void register(EntityType type, List<DropEntry> entries) {
        TABLES.put(type, entries);
    }

    public static boolean supports(EntityType type) {
        return type != null && TABLES.containsKey(type);
    }

    public static List<EntityType> supportedTypes() {
        return List.copyOf(TABLES.keySet());
    }

    public static EntityType parseType(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String key = input.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (key.equals("GOLEM")) {
            key = "IRON_GOLEM";
        }
        try {
            EntityType type = EntityType.valueOf(key);
            return supports(type) ? type : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static List<String> supportedAliases() {
        List<String> aliases = new ArrayList<>();
        for (EntityType type : supportedTypes()) {
            if (type == EntityType.IRON_GOLEM) {
                aliases.add("golem");
            }
            aliases.add(type.name().toLowerCase(Locale.ROOT));
        }
        aliases.sort(String::compareToIgnoreCase);
        return aliases;
    }

    public static int xpFor(EntityType type) {
        return switch (type) {
            case IRON_GOLEM -> 10;
            case BLAZE, MAGMA_CUBE -> 8;
            case ZOMBIE, SKELETON, SPIDER, CREEPER -> 5;
            case PIGLIN -> 6;
            default -> 3;
        };
    }

    public static void rollDrops(SpawnerData spawner) {
        List<DropEntry> entries = TABLES.get(spawner.getEntityType());
        if (entries == null) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (DropEntry entry : entries) {
            if (random.nextDouble() > entry.chance()) {
                continue;
            }
            int amount = entry.min() == entry.max()
                    ? entry.min()
                    : random.nextInt(entry.min(), entry.max() + 1);
            if (amount <= 0) {
                continue;
            }
            addToStorage(spawner, new ItemStack(entry.material(), amount));
        }
        spawner.addStoredXp(xpFor(spawner.getEntityType()));
    }

    public static void addToStorage(SpawnerData spawner, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        for (ItemStack existing : spawner.getStorage()) {
            if (existing != null && existing.isSimilar(stack) && existing.getAmount() < existing.getMaxStackSize()) {
                int move = Math.min(stack.getAmount(), existing.getMaxStackSize() - existing.getAmount());
                existing.setAmount(existing.getAmount() + move);
                stack.setAmount(stack.getAmount() - move);
                if (stack.getAmount() <= 0) {
                    return;
                }
            }
        }
        spawner.getStorage().add(stack.clone());
    }
}
