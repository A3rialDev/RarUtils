package net.rarsmp.rarutils.gui.rarsmp;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.keys.DialogKeys;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

public final class RarsmpDialogFactory {

    public static final TypedKey<Dialog> MAIN_MENU_KEY = DialogKeys.create(Key.key("rarutils", "main_menu"));

    private RarsmpDialogFactory() {
    }

    public static void configureRegistryEntry(DialogRegistryEntry.Builder builder) {
        builder
                .base(buildBase(null))
                .type(buildType(null, defaultButtons()));
    }

    public static Dialog createDialog(FileConfiguration config) {
        return Dialog.create(builder -> builder
                .empty()
                .base(buildBase(config))
                .type(buildType(config, loadButtons(config))));
    }

    private static DialogBase buildBase(FileConfiguration config) {
        String title = config != null
                ? config.getString("title", "&#FF8C42&lRarSMP")
                : "&#FF8C42&lRarSMP";
        String pauseButton = config != null
                ? config.getString("pause-button", "&#FF8C42RarSMP")
                : "&#FF8C42RarSMP";
        DialogBase.Builder base = DialogBase.builder(TextUtil.parse(title))
                .externalTitle(TextUtil.parse(pauseButton))
                .canCloseWithEscape(true);
        List<DialogBody> body = loadBody(config);
        if (!body.isEmpty()) {
            base.body(body);
        }
        return base.build();
    }

    private static List<DialogBody> loadBody(FileConfiguration config) {
        List<String> lines = config != null
                ? config.getStringList("body")
                : defaultBodyLines();
        if (lines.isEmpty()) {
            lines = defaultBodyLines();
        }
        List<DialogBody> body = new ArrayList<>();
        for (String line : lines) {
            body.add(DialogBody.plainMessage(TextUtil.parse(line)));
        }
        return body;
    }

    private static List<String> defaultBodyLines() {
        return List.of(
                "&fWelcome to the server!",
                "&fHere are some useful commands to get started:",
                "",
                "&f/spawn &7- Return to spawn",
                "&f/rtp &7- Random teleport",
                "&f/afk &7- Toggle AFK mode",
                "&f/settings &7- Toggle your player settings",
                "&f/rules &7- View the server rules",
                "",
                "&7Click a button below to use a command."
        );
    }

    private static DialogType buildType(FileConfiguration config, List<ActionButton> buttons) {
        int columns = config != null ? config.getInt("columns", 2) : 2;
        return DialogType.multiAction(buttons, null, Math.max(1, columns));
    }

    private static List<ActionButton> defaultButtons() {
        List<MenuButton> defaults = List.of(
                new MenuButton("spawn", true, "Spawn", "&f", "spawn", "Return to spawn"),
                new MenuButton("teleport", true, "Teleport", "&f", "rtp", "Random teleport"),
                new MenuButton("afk", true, "AFK", "&f", "afk", "Go to the AFK area"),
                new MenuButton("settings", true, "Settings", "&f", "settings", "Toggle your player settings"),
                new MenuButton("homes", true, "Homes", "&f", "homes", "Manage your homes"),
                new MenuButton("leaderboards", true, "Leaderboards", "&f", "lb", "View leaderboards"),
                new MenuButton("profile", true, "Profile", "&f", "profile", "View your profile"),
                new MenuButton("rules", true, "Rules", "&f", "rules", "View the server rules")
        );
        return defaults.stream().filter(MenuButton::enabled).map(RarsmpDialogFactory::toActionButton).toList();
    }

    private static List<ActionButton> loadButtons(FileConfiguration config) {
        if (config == null) {
            return defaultButtons();
        }
        ConfigurationSection section = config.getConfigurationSection("buttons");
        if (section == null) {
            return defaultButtons();
        }
        List<ActionButton> buttons = new ArrayList<>();
        for (String key : section.getKeys(false)) {
            ConfigurationSection button = section.getConfigurationSection(key);
            if (button == null || !button.getBoolean("enabled", true)) {
                continue;
            }
            buttons.add(toActionButton(new MenuButton(
                    key,
                    true,
                    button.getString("label", key),
                    button.getString("color", "&f"),
                    button.getString("command", key),
                    button.getString("tooltip", "")
            )));
        }
        if (buttons.isEmpty()) {
            return defaultButtons();
        }
        return buttons;
    }

    private static ActionButton toActionButton(MenuButton button) {
        Component label = TextUtil.parse(button.color() + button.label());
        Component tooltip = button.tooltip().isBlank()
                ? null
                : TextUtil.parse(button.tooltip());
        String command = button.command().startsWith("/")
                ? button.command().substring(1)
                : button.command();
        return ActionButton.builder(label)
                .tooltip(tooltip)
                .width(150)
                .action(DialogAction.staticAction(ClickEvent.runCommand(command)))
                .build();
    }

    private record MenuButton(
            String id,
            boolean enabled,
            String label,
            String color,
            String command,
            String tooltip
    ) {
    }
}
