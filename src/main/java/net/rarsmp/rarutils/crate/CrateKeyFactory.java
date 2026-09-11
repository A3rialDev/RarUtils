package net.rarsmp.rarutils.crate;

import net.rarsmp.rarutils.util.Glyphs;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds crate key items and identifies them again afterwards.
 *
 * <p>Every key carries the crate id in its persistent data, which is what marks it as a
 * key — the display name is cosmetic and must never be trusted for identification.
 */
public final class CrateKeyFactory {

    /** Tiny-caps "virtual" suffix so players can tell the two key kinds apart at a glance. */
    private static final String VIRTUAL_SUFFIX = " &#888888(ᴠɪʀᴛᴜᴀʟ)";

    private final NamespacedKey crateIdKey;
    private final NamespacedKey virtualMarkerKey;

    public CrateKeyFactory(org.bukkit.plugin.Plugin plugin) {
        this.crateIdKey = new NamespacedKey(plugin, "crate_key_id");
        this.virtualMarkerKey = new NamespacedKey(plugin, "crate_key_virtual");
    }

    public NamespacedKey crateIdKey() {
        return crateIdKey;
    }

    /**
     * @param virtual true renders the display-only token shown in menus for a balance key;
     *                false builds the real, carryable physical key
     */
    public ItemStack create(String crateId, String crateDisplayName, CrateKeySettings settings,
                            int amount, boolean virtual) {
        ItemStack item = new ItemStack(settings.getMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        String name = settings.styledName() + (virtual ? VIRTUAL_SUFFIX : "");
        meta.displayName(TextUtil.parseGuiItemName(name));
        meta.lore(TextUtil.parseGuiLoreList(buildLore(crateDisplayName, settings, virtual)));

        meta.getPersistentDataContainer().set(crateIdKey, PersistentDataType.STRING,
                crateId.toLowerCase(Locale.ROOT));
        if (virtual) {
            meta.getPersistentDataContainer().set(virtualMarkerKey, PersistentDataType.BYTE, (byte) 1);
        }

        applyItemModel(meta, settings.getItemModel());
        item.setItemMeta(meta);
        item.setAmount(Math.max(1, Math.min(item.getMaxStackSize(), amount)));
        return item;
    }

    private List<String> buildLore(String crateDisplayName, CrateKeySettings settings, boolean virtual) {
        String accent = "&" + settings.getNameColor();
        List<String> lore = new ArrayList<>();
        lore.add("&8Crate Key");
        lore.add("&7");
        lore.add(accent + "Information:");
        lore.add("&#FFFFFFCrate: " + accent + crateDisplayName);
        lore.add("&#FFFFFFType: " + (virtual
                ? "&#888888Virtual &#FFFFFF(stored balance)"
                : "&#FFFFFFPhysical &#888888(keep it safe)"));
        lore.add("&7");
        lore.add(accent + "Where to use:");
        lore.add("&#FFFFFF" + Glyphs.CRATE + " " + settings.getWhereToUse());
        lore.add("&#FFFFFF" + Glyphs.KEY + " " + settings.getCommand());
        lore.add("&7");
        lore.add("&#FFFF00" + Glyphs.MOUSE_LEFT + " &#FFFF00Left-click the crate to open");
        lore.add("&#FFFF00" + Glyphs.MOUSE_RIGHT + " &#FFFF00Right-click to preview rewards");
        return lore;
    }

    /**
     * Binds the resource-pack model via the 1.21.4+ {@code minecraft:item_model} component.
     * Silently ignored on servers that predate it, leaving the vanilla texture.
     */
    private void applyItemModel(ItemMeta meta, String model) {
        if (model == null || model.isBlank()) {
            return;
        }
        try {
            NamespacedKey key = NamespacedKey.fromString(model.trim().toLowerCase(Locale.ROOT));
            if (key != null) {
                meta.setItemModel(key);
            }
        } catch (Throwable ignored) {
            // Older API: no item_model component, so the key just keeps its vanilla look.
        }
    }

    /** True when the stack is a real key for this crate (physical keys only). */
    public boolean isPhysicalKey(ItemStack item, String crateId) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        if (meta.getPersistentDataContainer().has(virtualMarkerKey, PersistentDataType.BYTE)) {
            return false;
        }
        String stored = meta.getPersistentDataContainer().get(crateIdKey, PersistentDataType.STRING);
        return stored != null && stored.equalsIgnoreCase(crateId);
    }

    /** Crate id this stack is a key for, or null. Used to block placement of any key. */
    public String crateIdOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        return meta == null ? null : meta.getPersistentDataContainer().get(crateIdKey, PersistentDataType.STRING);
    }

}
