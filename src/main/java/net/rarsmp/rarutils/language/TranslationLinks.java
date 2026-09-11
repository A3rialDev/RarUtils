package net.rarsmp.rarutils.language;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps static URLs/domains intact while surrounding message text is translated. */
final class TranslationLinks {

    private static final Pattern STATIC_LINK = Pattern.compile(
            "(?i)(?:https?://)?(?:"
                    + "(?:discord\\.gg|discord\\.com/invite)/[\\w-]+|"
                    + "(?:[\\w-]+\\.)*rarsmp\\.(?:com|net)(?:/[\\w\\-./%?=&+]*)?|"
                    + "store\\.rarsmp\\.(?:net|com)(?:/[\\w\\-./%?=&+]*)?|"
                    + "tiktok\\.com/@[\\w.]+|"
                    + "twitch\\.tv/[\\w/]+|"
                    + "youtube\\.com/[\\w@./?&=-]+|"
                    + "apply\\.rarsmp\\.[\\w./?&=-]+"
                    + ")");

    private TranslationLinks() {
    }

    static boolean containsStaticLink(String text) {
        return text != null && STATIC_LINK.matcher(text).find();
    }

    static boolean isStaticLink(String text) {
        if (text == null) {
            return false;
        }
        String stripped = text.strip();
        return !stripped.isEmpty() && STATIC_LINK.matcher(stripped).matches();
    }

    static String translatePreservingLinks(String text, Function<String, String> translatePart) {
        if (text == null || text.isEmpty() || !containsStaticLink(text)) {
            return translatePart.apply(text);
        }
        Matcher matcher = STATIC_LINK.matcher(text);
        StringBuilder out = new StringBuilder(text.length() + 16);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                out.append(translatePart.apply(text.substring(last, matcher.start())));
            }
            out.append(matcher.group());
            last = matcher.end();
        }
        if (last < text.length()) {
            out.append(translatePart.apply(text.substring(last)));
        }
        return out.toString();
    }

    static List<String> splitAroundLinks(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        if (!containsStaticLink(text)) {
            return List.of(text);
        }
        Matcher matcher = STATIC_LINK.matcher(text);
        List<String> parts = new ArrayList<>();
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                parts.add(text.substring(last, matcher.start()));
            }
            parts.add(matcher.group());
            last = matcher.end();
        }
        if (last < text.length()) {
            parts.add(text.substring(last));
        }
        return parts;
    }
}
