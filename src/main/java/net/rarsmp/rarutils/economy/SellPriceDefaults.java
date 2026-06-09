package net.rarsmp.rarutils.economy;

import org.bukkit.Material;

import java.util.Locale;

public final class SellPriceDefaults {

    private SellPriceDefaults() {
    }

    public static double compute(Material material) {
        if (material == null || material.isAir() || !material.isItem()) {
            return 0.0;
        }
        String name = material.name();

        if (isUnsellable(name)) {
            return 0.0;
        }

        Double explicit = explicitPrices(name);
        if (explicit != null) {
            return explicit;
        }

        if (name.endsWith("_INGOT")) {
            return switch (name) {
                case "NETHERITE_INGOT" -> 280;
                case "GOLD_INGOT" -> 8;
                case "IRON_INGOT" -> 4;
                case "COPPER_INGOT" -> 2;
                default -> 3;
            };
        }
        if (name.startsWith("RAW_")) {
            return 2;
        }
        if (name.endsWith("_NUGGET")) {
            return 1;
        }
        if (name.endsWith("_BLOCK") && !name.contains("COMMAND")) {
            return 9;
        }
        if (name.endsWith("_ORE") || name.endsWith("_DEEPSLATE_ORE")) {
            return 5;
        }
        if (name.contains("SHULKER_BOX")) {
            return 22;
        }
        if (name.endsWith("_LOG") || name.endsWith("_STEM") || name.endsWith("_WOOD")) {
            return 1;
        }
        if (name.endsWith("_PLANKS") || name.endsWith("_HYPHAE")) {
            return 1;
        }
        if (name.endsWith("_LEAVES") || name.endsWith("_SAPLING")) {
            return 1;
        }
        if (name.contains("CONCRETE") || name.contains("TERRACOTTA") || name.endsWith("_WOOL")) {
            return 1;
        }
        if (name.contains("GLASS") || name.contains("CANDLE")) {
            return 1;
        }
        if (name.contains("CARPET") || name.contains("BANNER")) {
            return 1;
        }
        if (name.endsWith("_DOOR") || name.endsWith("_TRAPDOOR") || name.endsWith("_FENCE_GATE")) {
            return 1;
        }
        if (name.endsWith("_FENCE") || name.endsWith("_WALL")) {
            return 1;
        }
        if (name.endsWith("_STAIRS") || name.endsWith("_SLAB")) {
            return 1;
        }
        if (name.endsWith("_BUTTON") || name.endsWith("_PRESSURE_PLATE")) {
            return 1;
        }
        if (name.endsWith("_SIGN") || name.endsWith("_HANGING_SIGN")) {
            return 1;
        }
        if (name.endsWith("_BOAT") || name.endsWith("_CHEST_BOAT")) {
            return 3;
        }
        if (name.endsWith("_BED")) {
            return 2;
        }
        if (name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")) {
            return armorPrice(name);
        }
        if (name.endsWith("_SWORD") || name.endsWith("_AXE")
                || name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE")) {
            return toolPrice(name);
        }
        if (name.contains("POTION") || name.contains("SPLASH") || name.contains("LINGERING")) {
            return 4;
        }
        if (name.contains("ENCHANTED_BOOK")) {
            return 18;
        }
        if (name.endsWith("_SPAWN_EGG")) {
            return 5;
        }
        if (name.contains("MUSIC_DISC") || name.equals("DISC_FRAGMENT_5")) {
            return 12;
        }
        if (name.contains("CORAL") || name.contains("FAN")) {
            return 1;
        }
        if (name.contains("COPPER")) {
            return 1;
        }
        if (name.contains("AMETHYST")) {
            return 2;
        }
        if (name.contains("SCULK") || name.contains("ECHO")) {
            return 2;
        }
        if (name.contains("FROG") || name.contains("TADPOLE")) {
            return 2;
        }
        if (name.contains("SHERD") || name.contains("POTTERY")) {
            return 4;
        }
        if (material.isBlock()) {
            return 1;
        }
        return 1;
    }

    private static boolean isUnsellable(String name) {
        return name.equals("BEDROCK")
                || name.equals("BARRIER")
                || name.equals("STRUCTURE_VOID")
                || name.equals("JIGSAW")
                || name.equals("LIGHT")
                || name.equals("AIR")
                || name.equals("CAVE_AIR")
                || name.equals("VOID_AIR")
                || name.contains("COMMAND_BLOCK")
                || name.equals("REINFORCED_DEEPSLATE")
                || name.equals("END_PORTAL_FRAME")
                || name.equals("DRAGON_EGG")
                || name.equals("BUNDLE")
                || name.equals("KNOWLEDGE_BOOK")
                || name.equals("DEBUG_STICK")
                || name.equals("STRUCTURE_BLOCK")
                || name.equals("SPAWNER");
    }

    private static Double explicitPrices(String name) {
        return switch (name) {
            case "DIAMOND" -> 35.0;
            case "EMERALD" -> 28.0;
            case "NETHERITE_SCRAP" -> 65.0;
            case "ANCIENT_DEBRIS" -> 85.0;
            case "COAL" -> 1.0;
            case "CHARCOAL" -> 1.0;
            case "LAPIS_LAZULI" -> 1.0;
            case "REDSTONE" -> 1.0;
            case "QUARTZ" -> 2.0;
            case "AMETHYST_SHARD" -> 2.0;
            case "BLAZE_ROD" -> 6.0;
            case "GHAST_TEAR" -> 8.0;
            case "ENDER_PEARL" -> 6.0;
            case "SHULKER_SHELL" -> 18.0;
            case "ELYTRA" -> 450.0;
            case "TOTEM_OF_UNDYING" -> 350.0;
            case "TRIDENT" -> 55.0;
            case "ENCHANTED_GOLDEN_APPLE" -> 120.0;
            case "GOLDEN_APPLE" -> 45.0;
            case "GOLDEN_CARROT" -> 6.0;
            case "EXPERIENCE_BOTTLE" -> 12.0;
            case "NAME_TAG" -> 25.0;
            case "SADDLE" -> 18.0;
            case "HEART_OF_THE_SEA" -> 40.0;
            case "NAUTILUS_SHELL" -> 22.0;
            case "POPPY" -> 1.0;
            case "BEEF" -> 1.0;
            case "PORKCHOP" -> 1.0;
            case "CHICKEN" -> 1.0;
            case "MUTTON" -> 1.0;
            case "GOLD_NUGGET" -> 1.0;
            default -> null;
        };
    }

    private static double armorPrice(String name) {
        String tier = name.split("_")[0].toLowerCase(Locale.ROOT);
        return switch (tier) {
            case "netherite" -> 300;
            case "diamond" -> 45;
            case "iron" -> 8;
            case "golden" -> 6;
            case "chainmail" -> 5;
            case "leather" -> 3;
            case "turtle" -> 12;
            default -> 4;
        };
    }

    private static double toolPrice(String name) {
        String tier = name.split("_")[0].toLowerCase(Locale.ROOT);
        boolean isPick = name.endsWith("_PICKAXE");
        boolean isAxe = name.endsWith("_AXE");
        return switch (tier) {
            case "netherite" -> isPick ? 360 : isAxe ? 340 : 320;
            case "diamond" -> isPick ? 55 : isAxe ? 50 : 45;
            case "iron" -> isPick ? 8 : isAxe ? 7 : 6;
            case "golden" -> 5;
            case "stone" -> 2;
            case "wooden" -> 1;
            default -> 3;
        };
    }
}
