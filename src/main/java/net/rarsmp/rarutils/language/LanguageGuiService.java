package net.rarsmp.rarutils.language;



import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.util.GuiUtil;

import net.rarsmp.rarutils.util.TextUtil;

import org.bukkit.Bukkit;

import org.bukkit.Material;

import org.bukkit.Sound;

import org.bukkit.configuration.file.FileConfiguration;

import org.bukkit.entity.Player;

import org.bukkit.inventory.Inventory;

import org.bukkit.inventory.ItemStack;

import org.bukkit.inventory.meta.ItemMeta;

import org.bukkit.inventory.meta.SkullMeta;



import java.util.ArrayList;

import java.util.List;

import java.util.Locale;



public final class LanguageGuiService {



    private final RarUtils plugin;



    public LanguageGuiService(RarUtils plugin) {

        this.plugin = plugin;

    }



    public void open(Player player) {

        LanguageService languageService = plugin.getLanguageService();

        if (languageService == null || player == null || !player.isOnline()) {

            return;

        }

        languageService.prewarmUi(player, () -> show(player, languageService));

    }



    private void show(Player player, LanguageService languageService) {

        if (!player.isOnline()) {

            return;

        }

        FileConfiguration config = plugin.getLanguageConfig();

        if (config.getBoolean("dialog.enabled", true)) {

            LanguageRenderContext.withViewer(player, () ->

                    player.showDialog(LanguageDialogFactory.create(plugin, player, languageService)));

            return;

        }

        openChest(player, languageService);

    }



    private void openChest(Player player, LanguageService languageService) {

        LanguageRenderContext.withViewer(player, () -> {

            FileConfiguration config = plugin.getLanguageConfig();

            int size = config.getInt("gui.size", 54);

            LanguageGuiHolder holder = new LanguageGuiHolder();

            Inventory inventory = Bukkit.createInventory(holder, size,

                    TextUtil.parseGuiTitle(config.getString("gui.title", "&8Language")));

            holder.bind(inventory);



            Material fillerMaterial = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));

            if (fillerMaterial == null) {

                fillerMaterial = Material.GRAY_STAINED_GLASS_PANE;

            }

            GuiUtil.fill(inventory, fillerMaterial);



            List<Integer> slots = config.getIntegerList("gui.content-slots");

            if (slots.isEmpty()) {

                slots = List.of(4, 5, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,

                        28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43);

            }

            List<LanguageDefinition> languages = languageService.registry().languages();

            List<String> slotLanguages = new ArrayList<>();

            String currentLanguage = languageService.getLanguage(player);

            for (int i = 0; i < languages.size() && i < slots.size(); i++) {

                LanguageDefinition language = languages.get(i);

                int slot = slots.get(i);

                inventory.setItem(slot, buildLanguageItem(player, languageService, language, currentLanguage));

                slotLanguages.add(String.valueOf(slot));

                slotLanguages.add(language.id());

            }

            holder.setSlotLanguages(slotLanguages);



            int closeSlot = config.getInt("gui.controls.close-slot", 49);

            inventory.setItem(closeSlot, buildCloseItem(config));

            player.openInventory(inventory);

        });

    }



    private ItemStack buildLanguageItem(Player viewer, LanguageService languageService,

                                        LanguageDefinition language, String currentLanguage) {

        boolean selected = language.id().equalsIgnoreCase(currentLanguage);

        String label = languageService.languageChoiceLabel(viewer, language);

        ItemStack stack = LanguageSkulls.createItem(language, label, selected);

        if (selected) {

            SkullMeta meta = (SkullMeta) stack.getItemMeta();

            if (meta != null) {

                meta.lore(List.of(TextUtil.parseGuiLore("&#b5ff00✔ Selected")));

                stack.setItemMeta(meta);

            }

        }

        return stack;

    }



    private ItemStack buildCloseItem(FileConfiguration config) {

        Material material = Material.matchMaterial(

                config.getString("gui.items.close.material", "BARRIER"));

        if (material == null) {

            material = Material.BARRIER;

        }

        ItemStack stack = new ItemStack(material);

        ItemMeta meta = stack.getItemMeta();

        if (meta == null) {

            return stack;

        }

        meta.displayName(TextUtil.parseGuiItemName(

                config.getString("gui.items.close.name", "&#FF5555&lClose")));

        List<String> loreLines = config.getStringList("gui.items.close.lore");

        if (!loreLines.isEmpty()) {

            meta.lore(loreLines.stream().map(TextUtil::parseGuiLore).toList());

        }

        stack.setItemMeta(meta);

        return stack;

    }



    void playSelectSound(Player player) {

        playConfiguredSound(player, "select");

    }



    void playAlreadySelectedSound(Player player) {

        playConfiguredSound(player, "already-selected");

    }



    void playUiClickSound(Player player) {

        playConfiguredSound(player, "ui-click");

    }



    private void playConfiguredSound(Player player, String key) {

        FileConfiguration config = plugin.getLanguageConfig();

        String soundName = config.getString("sounds." + key, "UI_BUTTON_CLICK");

        Sound sound;

        try {

            sound = Sound.valueOf(soundName.toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException ex) {

            return;

        }

        float volume = (float) config.getDouble("sounds.volume", 1.0);

        float pitch = (float) config.getDouble("sounds.pitch", 1.0);

        player.playSound(player.getLocation(), sound, volume, pitch);

    }

}


