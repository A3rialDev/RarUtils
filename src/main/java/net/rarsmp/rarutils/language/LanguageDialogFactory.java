package net.rarsmp.rarutils.language;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class LanguageDialogFactory {

    private LanguageDialogFactory() {
    }

    public static Dialog create(RarUtils plugin, Player player, LanguageService languageService) {
        FileConfiguration config = plugin.getLanguageConfig();
        List<LanguageDefinition> languages = languageService.registry().languages();
        int columns = Math.max(1, config.getInt("dialog.columns", 1));
        String current = languageService.getLanguage(player);

        List<DialogBody> body = new ArrayList<>();
        for (String line : config.getStringList("dialog.body")) {
            if (line == null || line.isBlank()) {
                continue;
            }
            String resolved = languageService.translatePlain(player, line.replace("{player}", player.getName()));
            body.add(DialogBody.plainMessage(TextUtil.parse(resolved, null), 300));
        }

        List<ActionButton> actions = new ArrayList<>();
        for (LanguageDefinition language : languages) {
            actions.add(languageButton(plugin, languageService, player, language, current));
        }

        String title = languageService.translatePlain(player, config.getString("dialog.title", "&8Language"));
        DialogBase base = DialogBase.builder(TextUtil.parse(title, null))
                .canCloseWithEscape(true)
                .body(body)
                .build();

        return Dialog.create(builder -> builder.empty()
                .base(base)
                .type(DialogType.multiAction(actions, null, columns)));
    }

    private static ActionButton languageButton(RarUtils plugin, LanguageService languageService,
                                               Player viewer, LanguageDefinition language,
                                               String currentLanguage) {
        boolean selected = language.id().equalsIgnoreCase(currentLanguage);
        String choiceLabel = languageService.languageChoiceLabel(viewer, language);
        Component text = TextUtil.parse(selected
                ? "&#b5ff00&l✔ " + choiceLabel
                : "&#FFFFFF" + choiceLabel);
        Component label = LanguageSkulls.headComponent(language)
                .append(Component.space())
                .append(text);
        Component tooltip = TextUtil.parse("&#FFFF00Select &#FFFFFF" + choiceLabel);
        return ActionButton.builder(label)
                .tooltip(tooltip)
                .width(220)
                .action(DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player clicker) || !clicker.isOnline()) {
                        return;
                    }
                    LanguageRenderContext.track(clicker);
                    LanguageGuiService guiService = plugin.getLanguageGuiService();
                    if (language.id().equalsIgnoreCase(languageService.getLanguage(clicker))) {
                        if (guiService != null) {
                            guiService.playAlreadySelectedSound(clicker);
                        }
                        return;
                    }
                    languageService.setLanguage(clicker, language.id(), () -> {
                        if (guiService != null) {
                            guiService.playSelectSound(clicker);
                            guiService.open(clicker);
                        }
                    });
                }, callbackOptions()))
                .build();
    }

    private static ClickCallback.Options callbackOptions() {
        return ClickCallback.Options.builder()
                .uses(ClickCallback.UNLIMITED_USES)
                .lifetime(Duration.ofMinutes(15))
                .build();
    }
}
