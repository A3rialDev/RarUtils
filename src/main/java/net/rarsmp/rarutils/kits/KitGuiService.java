package net.rarsmp.rarutils.kits;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class KitGuiService {

    public static final String PREFIX = "&#FF8C42&lKITS &#888888▶ &r";

    public static final int PREVIEW_SIZE = KitPreviewLayout.SIZE;
    public static final int PREVIEW_BACK_SLOT = KitPreviewLayout.BACK_SLOT;

    public static String prefix() {
        return TextUtil.normalizePrefix(PREFIX);
    }

    private static final int[] KIT_SLOTS = {11, 12, 13, 14, 15};
    private static final int GUI_ROWS = 3;
    private static final int GUI_SIZE = GUI_ROWS * 9;
    private static final Pattern LEGACY_COLOR_PATTERN = Pattern.compile("(?i)(?:&#|#)[0-9a-f]{6}|&[0-9a-fklmnorx]");

    private record KitTheme(
            String accent,
            String lockedAccent,
            Material shulker,
            Material lockedShulker
    ) {
    }

    private static final KitTheme[] KIT_THEMES = {
            new KitTheme("FF7777", "FFAAAA", Material.RED_SHULKER_BOX, Material.PINK_SHULKER_BOX),
            new KitTheme("FFAA22", "FFCC66", Material.ORANGE_SHULKER_BOX, Material.YELLOW_SHULKER_BOX),
            new KitTheme("FFEE33", "FFFF88", Material.YELLOW_SHULKER_BOX, Material.YELLOW_SHULKER_BOX),
            new KitTheme("D4FF33", "EEFF88", Material.LIME_SHULKER_BOX, Material.LIME_SHULKER_BOX),
            new KitTheme("77CCFF", "BBEEFF", Material.LIGHT_BLUE_SHULKER_BOX, Material.CYAN_SHULKER_BOX),
            new KitTheme("FF88FF", "FFBBFF", Material.MAGENTA_SHULKER_BOX, Material.PINK_SHULKER_BOX),
            new KitTheme("CC88FF", "EEBBFF", Material.PURPLE_SHULKER_BOX, Material.MAGENTA_SHULKER_BOX)
    };

    private final RarUtils plugin;

    public KitGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openKitList(Player player) {
        Inventory inv = Bukkit.createInventory(new KitGuiHolder(),
                GUI_SIZE, TextUtil.parseGuiTitle("Kits"));

        fillBorder(inv);

        List<Kit> kitList = new ArrayList<>(plugin.getKitService().getKits());
        for (int i = 0; i < Math.min(kitList.size(), KIT_SLOTS.length); i++) {
            Kit kit = kitList.get(i);
            inv.setItem(KIT_SLOTS[i], buildKitIcon(player, kit, i));
        }

        player.openInventory(inv);
    }

    public void openPreview(Player player, String kitId) {
        Kit kit = plugin.getKitService().getKit(kitId);
        if (kit == null) {
            return;
        }

        Inventory inv = Bukkit.createInventory(new KitPreviewHolder(kitId),
                PREVIEW_SIZE, TextUtil.parseGuiTitle("Kits Preview"));

        for (Map.Entry<Integer, ItemStack> entry : KitPreviewLayout.mapItems(kit).entrySet()) {
            inv.setItem(entry.getKey(), entry.getValue());
        }
        inv.setItem(PREVIEW_BACK_SLOT, buildPreviewBackButton());

        player.openInventory(inv);
    }

    public int previewBackSlot() {
        return PREVIEW_BACK_SLOT;
    }

    private ItemStack buildPreviewBackButton() {
        ItemStack item = new ItemStack(Material.GUSTER_BANNER_PATTERN);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName("&#FF0000&lGO BACK"));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Description",
                    "&7",
                    "&#FF6969Information:",
                    "&#FFFFFFClick here to go",
                    "&#FFFFFFback to the kits menu",
                    "&7",
                    TextUtil.guiClickLine("to go back")
            )));
            item.setItemMeta(meta);
        }
        return item;
    }

    public void openEdit(Player player, String kitId) {
        Kit kit = plugin.getKitService().getKit(kitId);
        if (kit == null) return;

        Inventory inv = Bukkit.createInventory(new KitEditHolder(kitId),
                54, TextUtil.parseGuiTitle("Edit Kit " + kit.getDisplayName()));

        for (Map.Entry<Integer, ItemStack> entry : kit.getItems().entrySet()) {
            int slot = entry.getKey();
            if (slot < 54) {
                inv.setItem(slot, entry.getValue().clone());
            }
        }

        player.openInventory(inv);
    }

    public ItemStack buildKitIcon(Player player, Kit kit) {
        int index = kitIndex(kit);
        return buildKitIcon(player, kit, index);
    }

    public ItemStack buildKitIcon(Player player, Kit kit, int kitIndex) {
        long remaining = plugin.getKitService().getRemainingMs(player, kit.getId());
        boolean onCooldown = remaining > 0;
        boolean hasPermission = plugin.getKitService().hasKitPermission(player, kit.getId());
        boolean canClaim = hasPermission && !onCooldown;

        KitTheme theme = themeForIndex(kitIndex);
        String accent = canClaim ? theme.accent() : theme.lockedAccent();
        Material icon = canClaim ? theme.shulker() : theme.lockedShulker();

        ItemStack item = new ItemStack(icon);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(TextUtil.parseGuiItemName(themeDisplayName(kit.getDisplayName(), canClaim, theme)));

        List<Component> lore = new ArrayList<>();
        lore.add(TextUtil.parseGuiLore("&8Kits"));
        lore.add(TextUtil.parseGuiLore("&7"));
        lore.add(TextUtil.parseGuiLore("&#" + accent + "Kit Information:"));

        if (!hasPermission) {
            lore.add(TextUtil.parseGuiLore("&#FFFFFFStatus: &#FF6666&lLocked"));
            lore.add(TextUtil.parseGuiLore("&#FFAAAAYou don't have permission for this kit"));
        } else if (onCooldown) {
            lore.add(TextUtil.parseGuiLore("&#FFFFFFStatus: &#FFAA00&lOn Cooldown"));
            lore.add(TextUtil.parseGuiLore("&#FFDD66Wait: &#FFFFFF" + formatTime(remaining)));
        } else {
            lore.add(TextUtil.parseGuiLore("&#FFFFFFStatus: &#" + theme.accent() + "&lAvailable"));
        }
        lore.add(TextUtil.parseGuiLore("&7"));
        if (canClaim) {
            lore.add(TextUtil.parseGuiLore(TextUtil.guiClickLine("to claim")));
        }
        lore.add(TextUtil.parseGuiLore(TextUtil.guiClickLine("to preview")));

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static KitTheme themeForIndex(int kitIndex) {
        return KIT_THEMES[Math.floorMod(kitIndex, KIT_THEMES.length)];
    }

    private static String themeDisplayName(String configured, boolean canClaim, KitTheme theme) {
        if (configured == null || configured.isBlank()) {
            return configured;
        }
        String plain = LEGACY_COLOR_PATTERN.matcher(configured).replaceAll("").trim();
        boolean bold = configured.toLowerCase().contains("&l");
        String color = canClaim ? theme.accent() : theme.lockedAccent();
        StringBuilder rebuilt = new StringBuilder("&#").append(color);
        if (bold) {
            rebuilt.append("&l");
        }
        rebuilt.append(plain);
        return rebuilt.toString();
    }

    private int kitIndex(Kit kit) {
        int index = 0;
        for (Kit candidate : plugin.getKitService().getKits()) {
            if (candidate.getId().equalsIgnoreCase(kit.getId())) {
                return index;
            }
            index++;
        }
        return 0;
    }

    private void fillBorder(Inventory inv) {
        ItemStack filler = buildFiller();
        int size = inv.getSize();
        int rows = size / 9;
        for (int slot = 0; slot < size; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                inv.setItem(slot, filler);
            }
        }
        for (int slot = 0; slot < size; slot++) {
            if (inv.getItem(slot) == null) {
                inv.setItem(slot, filler);
            }
        }
    }

    private ItemStack buildFiller() {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.space());
            glass.setItemMeta(meta);
        }
        return glass;
    }

    public static String formatTime(long ms) {
        long hours = TimeUnit.MILLISECONDS.toHours(ms);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60;
        long seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }
}
