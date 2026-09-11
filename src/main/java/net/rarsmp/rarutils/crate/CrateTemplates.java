package net.rarsmp.rarutils.crate;

import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * The crate set seeded on first run so a fresh install has something to look at.
 *
 * <p>All five are virtual-key crates. The mythic one is wired to the RarSMP resource
 * pack: its gear carries {@code minecraft:item_model} ids and the armour additionally
 * carries an {@code equippable} asset id. Without the pack installed those items still
 * work, they just render as their plain vanilla base material.
 */
public final class CrateTemplates {

    public static final String NAMESPACE = "rarsmp";

    private CrateTemplates() {
    }

    /** One seeded crate: id, display name, key styling and the reward pool. */
    public record Template(String id, String displayName, String keyLabel, String keyColor,
                           String keyModel, double keyPrice, List<ItemStack> rewards) {
    }

    public static List<Template> all() {
        List<Template> out = new ArrayList<>();
        out.add(common());
        out.add(rare());
        out.add(epic());
        out.add(legendary());
        out.add(mythic());
        return out;
    }

    private static Template common() {
        List<ItemStack> rewards = List.of(
                simple(Material.IRON_INGOT, 16, "&#AAAAAAIron Cache"),
                simple(Material.GOLD_INGOT, 12, "&#AAAAAAGold Cache"),
                simple(Material.COAL_BLOCK, 8, "&#AAAAAACoal Block Bundle"),
                simple(Material.EXPERIENCE_BOTTLE, 16, "&#AAAAAAExperience Bottles"),
                simple(Material.COOKED_BEEF, 32, "&#AAAAAARation Pack"),
                simple(Material.OAK_LOG, 32, "&#AAAAAATimber Bundle"),
                enchanted(Material.IRON_PICKAXE, "&#AAAAAA&lMiner's Pick",
                        List.of("&#888888A dependable starter tool."),
                        new Ench(Enchantment.EFFICIENCY, 3), new Ench(Enchantment.UNBREAKING, 2)),
                simple(Material.ENDER_PEARL, 8, "&#AAAAAAEnder Pearls")
        );
        return new Template("common", "&#AAAAAACommon", "Common Key", "#AAAAAA",
                NAMESPACE + ":key_common", 1000.0, rewards);
    }

    private static Template rare() {
        List<ItemStack> rewards = List.of(
                simple(Material.DIAMOND, 8, "&#55AAFFDiamond Cache"),
                simple(Material.EMERALD, 16, "&#55AAFFEmerald Cache"),
                simple(Material.GOLDEN_APPLE, 8, "&#55AAFFGolden Apples"),
                simple(Material.SHULKER_BOX, 1, "&#55AAFFShulker Box"),
                enchanted(Material.DIAMOND_SWORD, "&#55AAFF&lTempered Blade",
                        List.of("&#888888Forged for a serious fight."),
                        new Ench(Enchantment.SHARPNESS, 4), new Ench(Enchantment.UNBREAKING, 3)),
                enchanted(Material.DIAMOND_PICKAXE, "&#55AAFF&lTempered Pick",
                        List.of("&#888888Cuts deepslate like butter."),
                        new Ench(Enchantment.EFFICIENCY, 4), new Ench(Enchantment.FORTUNE, 2)),
                simple(Material.DIAMOND_BLOCK, 2, "&#55AAFFDiamond Blocks"),
                simple(Material.ENCHANTED_GOLDEN_APPLE, 1, "&#55AAFFEnchanted Golden Apple")
        );
        return new Template("rare", "&#55AAFFRare", "Rare Key", "#55AAFF",
                NAMESPACE + ":key_rare", 5000.0, rewards);
    }

    private static Template epic() {
        List<ItemStack> rewards = List.of(
                simple(Material.NETHERITE_SCRAP, 4, "&#C084FCNetherite Scrap"),
                simple(Material.ANCIENT_DEBRIS, 4, "&#C084FCAncient Debris"),
                simple(Material.ENCHANTED_GOLDEN_APPLE, 4, "&#C084FCEnchanted Golden Apples"),
                simple(Material.ELYTRA, 1, "&#C084FCElytra"),
                enchanted(Material.BOW, "&#C084FC&lStormcaller",
                        List.of("&#888888Every shot lands like thunder."),
                        new Ench(Enchantment.POWER, 5), new Ench(Enchantment.INFINITY, 1),
                        new Ench(Enchantment.FLAME, 1)),
                simple(Material.TOTEM_OF_UNDYING, 2, "&#C084FCTotems of Undying"),
                simple(Material.NETHERITE_INGOT, 2, "&#C084FCNetherite Ingots"),
                simple(Material.BEACON, 1, "&#C084FCBeacon")
        );
        return new Template("epic", "&#C084FCEpic", "Epic Key", "#C084FC",
                NAMESPACE + ":key_epic", 15000.0, rewards);
    }

    private static Template legendary() {
        List<ItemStack> rewards = List.of(
                simple(Material.NETHERITE_BLOCK, 1, "&#FF9500Netherite Block"),
                enchanted(Material.NETHERITE_SWORD, "&#FF9500&lKingslayer",
                        List.of("&#888888Ends arguments permanently."),
                        new Ench(Enchantment.SHARPNESS, 5), new Ench(Enchantment.LOOTING, 3),
                        new Ench(Enchantment.UNBREAKING, 3), new Ench(Enchantment.MENDING, 1)),
                enchanted(Material.NETHERITE_PICKAXE, "&#FF9500&lVeinripper",
                        List.of("&#888888Strips a vein in one pass."),
                        new Ench(Enchantment.EFFICIENCY, 5), new Ench(Enchantment.FORTUNE, 3),
                        new Ench(Enchantment.MENDING, 1)),
                simple(Material.TOTEM_OF_UNDYING, 4, "&#FF9500Totems of Undying"),
                simple(Material.NETHERITE_INGOT, 6, "&#FF9500Netherite Ingots"),
                simple(Material.DRAGON_EGG, 1, "&#FF9500Dragon Egg"),
                simple(Material.BEACON, 2, "&#FF9500Beacons"),
                simple(Material.ENCHANTED_GOLDEN_APPLE, 8, "&#FF9500Enchanted Golden Apples")
        );
        return new Template("legendary", "&#FF9500Legendary", "Legendary Key", "#FF9500",
                NAMESPACE + ":key_legendary", 40000.0, rewards);
    }

    /** The custom-gear crate: Dragonforged armour set plus four modelled tools. */
    private static Template mythic() {
        List<ItemStack> rewards = List.of(
                armor(Material.NETHERITE_HELMET, "dragonforged_helmet", "&#FF3EB5&lDragonforged Helm",
                        new Ench(Enchantment.PROTECTION, 4), new Ench(Enchantment.RESPIRATION, 3),
                        new Ench(Enchantment.MENDING, 1)),
                armor(Material.NETHERITE_CHESTPLATE, "dragonforged_chestplate", "&#FF3EB5&lDragonforged Chestplate",
                        new Ench(Enchantment.PROTECTION, 4), new Ench(Enchantment.THORNS, 3),
                        new Ench(Enchantment.MENDING, 1)),
                armor(Material.NETHERITE_LEGGINGS, "dragonforged_leggings", "&#FF3EB5&lDragonforged Leggings",
                        new Ench(Enchantment.PROTECTION, 4), new Ench(Enchantment.UNBREAKING, 3),
                        new Ench(Enchantment.MENDING, 1)),
                armor(Material.NETHERITE_BOOTS, "dragonforged_boots", "&#FF3EB5&lDragonforged Boots",
                        new Ench(Enchantment.PROTECTION, 4), new Ench(Enchantment.FEATHER_FALLING, 4),
                        new Ench(Enchantment.DEPTH_STRIDER, 3), new Ench(Enchantment.MENDING, 1)),
                modelled(Material.NETHERITE_PICKAXE, "worldbreaker_pickaxe", "&#FF3EB5&lWorldbreaker",
                        List.of("&#888888Mountains are a formality."),
                        new Ench(Enchantment.EFFICIENCY, 5), new Ench(Enchantment.FORTUNE, 3),
                        new Ench(Enchantment.UNBREAKING, 3), new Ench(Enchantment.MENDING, 1)),
                modelled(Material.NETHERITE_SWORD, "soulreaper_sword", "&#FF3EB5&lSoulreaper",
                        List.of("&#888888It remembers every name."),
                        new Ench(Enchantment.SHARPNESS, 5), new Ench(Enchantment.LOOTING, 3),
                        new Ench(Enchantment.FIRE_ASPECT, 2), new Ench(Enchantment.MENDING, 1)),
                modelled(Material.NETHERITE_AXE, "tempest_axe", "&#FF3EB5&lTempest",
                        List.of("&#888888Splits shields and skulls alike."),
                        new Ench(Enchantment.SHARPNESS, 5), new Ench(Enchantment.EFFICIENCY, 5),
                        new Ench(Enchantment.MENDING, 1)),
                modelled(Material.NETHERITE_SHOVEL, "terraformer_shovel", "&#FF3EB5&lTerraformer",
                        List.of("&#888888Reshapes the land at will."),
                        new Ench(Enchantment.EFFICIENCY, 5), new Ench(Enchantment.UNBREAKING, 3),
                        new Ench(Enchantment.MENDING, 1))
        );
        return new Template("mythic", "&#FF3EB5Mythic", "Mythic Key", "#FF3EB5",
                NAMESPACE + ":key_mythic", 100000.0, rewards);
    }

    // ---- item builders ---------------------------------------------------

    private record Ench(Enchantment type, int level) {
    }

    private static ItemStack simple(Material material, int amount, String name) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack enchanted(Material material, String name, List<String> lore, Ench... enchants) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (lore != null && !lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            for (Ench ench : enchants) {
                meta.addEnchant(ench.type(), ench.level(), true);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Tool/weapon bound to a resource-pack model. */
    private static ItemStack modelled(Material material, String model, String name, List<String> lore,
                                      Ench... enchants) {
        ItemStack item = enchanted(material, name, lore, enchants);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            applyItemModel(meta, model);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Armour bound to both an inventory model and the worn-equipment texture set. */
    private static ItemStack armor(Material material, String model, String name, Ench... enchants) {
        ItemStack item = enchanted(material, name,
                List.of("&#888888Part of the Dragonforged set."), enchants);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        applyItemModel(meta, model);
        applyEquippableAsset(meta, "dragonforged");
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static void applyItemModel(ItemMeta meta, String model) {
        try {
            meta.setItemModel(new NamespacedKey(NAMESPACE, model));
        } catch (Throwable ignored) {
            // Pre-1.21.4 server: no item_model component, item keeps its vanilla texture.
        }
    }

    /**
     * Points the worn-armour texture at {@code rarsmp:<asset>} without disturbing the
     * slot the vanilla material already equips into.
     */
    private static void applyEquippableAsset(ItemMeta meta, String asset) {
        try {
            var equippable = meta.getEquippable();
            equippable.setModel(new NamespacedKey(NAMESPACE, asset));
            meta.setEquippable(equippable);
        } catch (Throwable ignored) {
            // Pre-1.21.2 server: no equippable component, armour renders vanilla.
        }
    }
}
