package net.rarsmp.rarutils.language;

import java.util.Locale;

/** Maps RarUtils language ids to {@link Locale} for built-in display names. */
public final class LanguageLocales {

    private LanguageLocales() {
    }

    public static Locale toLocale(String languageId) {
        if (languageId == null || languageId.isBlank()) {
            return Locale.ENGLISH;
        }
        String id = languageId.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (id) {
            case "en" -> Locale.ENGLISH;
            case "pt_br" -> Locale.forLanguageTag("pt-BR");
            case "zh_cn" -> Locale.forLanguageTag("zh-CN");
            case "zh_tw" -> Locale.forLanguageTag("zh-TW");
            default -> {
                int underscore = id.indexOf('_');
                if (underscore > 0 && underscore + 1 < id.length()) {
                    yield new Locale(id.substring(0, underscore), id.substring(underscore + 1).toUpperCase(Locale.ROOT));
                }
                yield new Locale(id);
            }
        };
    }

    /** Language name in the viewer's language, e.g. {@code es} shown to a French viewer → {@code Espagnol}. */
    public static String displayLanguageName(String languageId, String viewerLanguageId) {
        Locale target = toLocale(languageId);
        Locale viewer = toLocale(viewerLanguageId);
        String name = target.getDisplayLanguage(viewer);
        if (name == null || name.isBlank()) {
            return null;
        }
        name = name.trim();
        if (name.length() == 1) {
            return name.toUpperCase(viewer);
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
