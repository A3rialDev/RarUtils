package net.rarsmp.rarutils.crate.effects;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crate.CrateSystem;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CrateSettingsGuiService {

    private static final int SIZE = 45;
    private static final int INFO_SLOT = 4;
    private static final int EFFECTS_TOGGLE_SLOT = 20;
    private static final int ANIMATION_TOGGLE_SLOT = 11;
    private static final int ANIMATION_DURATION_SLOT = 13;
    private static final int ANIMATION_HEIGHT_SLOT = 15;
    private static final int AURA_AMOUNT_SLOT = 22;
    private static final int AURA_TOGGLE_SLOT = 29;
    private static final int AURA_PARTICLE_SLOT = 31;
    private static final int AURA_COLOR_SLOT = 33;
    private static final int CLOSE_SLOT = 40;

    private final RarUtils plugin;

    public CrateSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String crateId) {
        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null || !crates.hasCrate(crateId)) {
            return;
        }
        CrateEffectsSettings effects = crates.getEffects(crateId);
        if (effects == null) {
            return;
        }

        FileConfiguration config = crates.getConfig();
        String accent = config.getString("settings.effects.gui.accent", "&#E8B923");
        String title = config.getString("settings.effects.gui.title", "&8{crate} Settings")
                .replace("{crate}", crates.displayName(crateId));

        CrateSettingsHolder holder = new CrateSettingsHolder(crateId);
        Inventory inventory = Bukkit.createInventory(holder, SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        GuiUtil.applyOutlineFillers(inventory, filler());

        inventory.setItem(INFO_SLOT, infoItem(crates.displayName(crateId), effects, accent));
        inventory.setItem(EFFECTS_TOGGLE_SLOT, toggleItem(
                Material.REDSTONE_TORCH,
                "All Effects",
                effects.isEffectsEnabled(),
                accent,
                List.of(
                        "Master switch for this crate.",
                        "Off = basic crate: no animation,",
                        "no aura, reward given instantly."),
                "to toggle"));
        inventory.setItem(ANIMATION_TOGGLE_SLOT, toggleItem(
                Material.FIREWORK_ROCKET,
                "Purchase Animation",
                effects.isAnimationEnabled(),
                accent,
                overridable(effects, "Floating reward above the crate", "when a player buys a key."),
                "to toggle"));
        inventory.setItem(ANIMATION_DURATION_SLOT, stepItem(
                Material.CLOCK,
                "Animation Duration",
                accent,
                List.of("How long the floating reward plays."),
                "Duration",
                effects.getAnimationDurationTicks() + " ticks",
                "to add 2 ticks | Shift to remove 2"));
        inventory.setItem(AURA_AMOUNT_SLOT, stepItem(
                Material.NETHER_STAR,
                "Aura Amount",
                accent,
                List.of("Particle count per aura pulse."),
                "Amount",
                String.valueOf(effects.getAuraAmount()),
                "to add 1 | Shift to remove 1"));
        inventory.setItem(ANIMATION_HEIGHT_SLOT, stepItem(
                Material.FEATHER,
                "Float Height",
                accent,
                List.of("How high the reward floats above the crate."),
                "Height",
                String.format(Locale.US, "%.1f blocks", effects.getAnimationFloatHeight()),
                "to add 0.2 | Shift to remove 0.2"));
        inventory.setItem(AURA_TOGGLE_SLOT, toggleItem(
                Material.GLOWSTONE_DUST,
                "Crate Aura",
                effects.isAuraEnabled(),
                accent,
                overridable(effects, "Colored particles hover", "around the crate block."),
                "to toggle"));
        inventory.setItem(AURA_PARTICLE_SLOT, stepItem(
                Material.BLAZE_POWDER,
                "Aura Particle",
                accent,
                List.of("Particle type used for the crate aura."),
                "Particle",
                effects.getAuraParticle(),
                "to cycle"));
        inventory.setItem(AURA_COLOR_SLOT, colorItem(
                Material.ORANGE_DYE,
                "Aura Color",
                accent,
                effects.getAuraColor()));
        inventory.setItem(CLOSE_SLOT, closeItem(accent));

        player.openInventory(inventory);
    }

    public Integer actionSlot(int slot) {
        return switch (slot) {
            case EFFECTS_TOGGLE_SLOT, ANIMATION_TOGGLE_SLOT, ANIMATION_DURATION_SLOT, ANIMATION_HEIGHT_SLOT,
                 AURA_TOGGLE_SLOT, AURA_PARTICLE_SLOT, AURA_COLOR_SLOT, AURA_AMOUNT_SLOT, CLOSE_SLOT -> slot;
            default -> null;
        };
    }

    public void handleClick(Player player, String crateId, int slot, boolean shift) {
        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null) {
            return;
        }
        CrateEffectsSettings effects = crates.getEffects(crateId);
        if (effects == null) {
            return;
        }
        FileConfiguration config = crates.getConfig();
        List<String> particles = config.getStringList("settings.effects.aura-particles");
        if (particles.isEmpty()) {
            particles = List.of("DUST", "END_ROD", "PORTAL", "ENCHANT", "TOTEM", "FLAME", "WITCH", "HEART");
        }
        List<String> colors = config.getStringList("settings.effects.aura-colors");
        if (colors.isEmpty()) {
            colors = List.of("FF9500", "E8B923", "55FF55", "FF5555", "55AAFF", "C084FC", "FFFFFF");
        }

        switch (slot) {
            case EFFECTS_TOGGLE_SLOT -> effects.setEffectsEnabled(!effects.isEffectsEnabled());
            case ANIMATION_TOGGLE_SLOT -> effects.setAnimationEnabled(!effects.isAnimationFlag());
            case ANIMATION_DURATION_SLOT -> effects.setAnimationDurationTicks(
                    effects.getAnimationDurationTicks() + (shift ? -2 : 2));
            case ANIMATION_HEIGHT_SLOT -> effects.setAnimationFloatHeight(
                    effects.getAnimationFloatHeight() + (shift ? -0.2 : 0.2));
            case AURA_TOGGLE_SLOT -> effects.setAuraEnabled(!effects.isAuraFlag());
            case AURA_PARTICLE_SLOT -> effects.setAuraParticle(cycle(particles, effects.getAuraParticle()));
            case AURA_COLOR_SLOT -> effects.setAuraColor(cycle(colors, effects.getAuraColor()));
            case AURA_AMOUNT_SLOT -> effects.setAuraAmount(effects.getAuraAmount() + (shift ? -1 : 1));
            case CLOSE_SLOT -> {
                player.closeInventory();
                return;
            }
            default -> {
                return;
            }
        }
        crates.saveEffects(crateId, effects);
        open(player, crateId);
    }

    private static String cycle(List<String> options, String current) {
        if (options.isEmpty()) {
            return current;
        }
        String normalized = current == null ? "" : normalizeColorKey(current);
        int index = -1;
        for (int i = 0; i < options.size(); i++) {
            if (normalizeColorKey(options.get(i)).equalsIgnoreCase(normalized)) {
                index = i;
                break;
            }
        }
        return options.get((index + 1) % options.size());
    }

    private static String normalizeColorKey(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("#", "").replace("&#", "").trim().toUpperCase(Locale.ROOT);
    }

    /** Info lines plus a note when the master switch is suppressing this effect. */
    private static List<String> overridable(CrateEffectsSettings effects, String... lines) {
        List<String> out = new ArrayList<>(List.of(lines));
        if (!effects.isEffectsEnabled()) {
            out.add("Forced off by All Effects.");
        }
        return out;
    }

    private ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parse(" "));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack infoItem(String displayName, CrateEffectsSettings effects, String accent) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Crate Effects");
        lore.add("&7");
        lore.add(accent + "Information:");
        lore.add("&#FFFFFFCrate: " + accent + displayName);
        lore.add("&#FFFFFFAll effects: " + statusValue(effects.isEffectsEnabled()));
        lore.add("&#FFFFFFAnimation: " + statusValue(effects.isAnimationEnabled()));
        lore.add("&#FFFFFFAura: " + statusValue(effects.isAuraEnabled()));
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add("&#FFFFFFDuration: &#FFFFFF" + effects.getAnimationDurationTicks() + " ticks");
        lore.add("&#FFFFFFAura color: " + colorSwatch(effects.getAuraColor()));
        lore.add("&7");
        lore.add("&#888888Buying again cancels the current animation.");
        return named(Material.BOOK, accent + "&lCrate Settings", lore);
    }

    private ItemStack toggleItem(Material material, String label, boolean enabled, String accent,
                                 List<String> infoLines, String clickAction) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Crate Effects");
        lore.add("&7");
        lore.add(accent + "Information:");
        for (String line : infoLines) {
            lore.add("&#FFFFFF" + line);
        }
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add("&#FFFFFFStatus: " + statusValue(enabled));
        lore.add("&7");
        lore.add(TextUtil.guiClickLine(clickAction));
        String nameColor = enabled ? "&#55FF55" : "&#FF5555";
        return named(material, nameColor + "&l" + label, lore);
    }

    private ItemStack stepItem(Material material, String label, String accent, List<String> infoLines,
                               String settingLabel, String settingValue, String clickAction) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Crate Effects");
        lore.add("&7");
        lore.add(accent + "Information:");
        for (String line : infoLines) {
            lore.add("&#FFFFFF" + line);
        }
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add("&#FFFFFF" + settingLabel + ": &#FFFFFF" + settingValue);
        lore.add("&7");
        lore.add(TextUtil.guiClickLine(clickAction));
        return named(material, accent + "&l" + label, lore);
    }

    private ItemStack colorItem(Material material, String label, String accent, String colorHex) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Crate Effects");
        lore.add("&7");
        lore.add(accent + "Information:");
        lore.add("&#FFFFFFColor for DUST-style aura particles.");
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add("&#FFFFFFCurrent: " + colorSwatch(colorHex));
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle color"));
        return named(material, accent + "&l" + label, lore);
    }

    private ItemStack closeItem(String accent) {
        List<String> lore = List.of(
                "&8Crate Effects",
                "&7",
                "&#FF5555Information:",
                "&#FFFFFFClose this menu.",
                "&7",
                TextUtil.guiClickLine("to close"));
        return named(Material.BARRIER, "&#FF5555&lClose", lore);
    }

    private static String statusValue(boolean enabled) {
        return enabled ? "&#55FF55Enabled" : "&#FF5555Disabled";
    }

    private static String colorSwatch(String colorHex) {
        String hex = normalizeColorKey(colorHex);
        if (hex.isBlank()) {
            hex = "FF9500";
        }
        return "&#" + hex + "████ &#FFFFFF#" + hex;
    }

    private ItemStack named(Material material, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
            item.setItemMeta(meta);
        }
        return item;
    }
}
