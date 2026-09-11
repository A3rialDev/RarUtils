package net.rarsmp.rargate.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Locale;
import java.util.regex.Pattern;

public final class TextUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)(?:&#|#)([0-9a-f]{6})");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private TextUtil() {
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        String resolved = input;
        boolean tinyCaps = resolved.contains("%tinycaps:");
        if (tinyCaps) {
            resolved = resolveTinyCaps(stripBoldCodes(resolved));
        }
        Component component = LEGACY.deserialize(toLegacy(resolved)).decoration(TextDecoration.ITALIC, false);
        if (tinyCaps) {
            component = component.decoration(TextDecoration.BOLD, false);
        }
        return component;
    }

    private static String stripBoldCodes(String input) {
        return input.replaceAll("(?i)&l", "").replaceAll("(?i)<b>", "");
    }

    /** {@code %tinycaps:rarsmp.com%} → small-caps unicode, lowercase source (no caps lock). */
    private static String resolveTinyCaps(String text) {
        String marker = "%tinycaps:";
        int searchFrom = 0;
        StringBuilder out = new StringBuilder();
        while (true) {
            int start = text.indexOf(marker, searchFrom);
            if (start < 0) {
                out.append(text.substring(searchFrom));
                break;
            }
            out.append(text, searchFrom, start);
            int contentStart = start + marker.length();
            int end = text.indexOf('%', contentStart);
            if (end < 0) {
                out.append(text.substring(start));
                break;
            }
            out.append(toTinyCaps(text.substring(contentStart, end).toLowerCase(Locale.ROOT)));
            searchFrom = end + 1;
        }
        return out.toString();
    }

    public static String toTinyCaps(String input) {
        if (input == null || input.isEmpty()) {
            return input == null ? "" : input;
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isLetter(c)) {
                out.append(tinyCap(Character.toLowerCase(c)));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static char tinyCap(char lower) {
        return switch (lower) {
            case 'a' -> '\u1D00';
            case 'b' -> '\u0299';
            case 'c' -> '\u1D04';
            case 'd' -> '\u1D05';
            case 'e' -> '\u1D07';
            case 'f' -> '\uA730';
            case 'g' -> '\u0262';
            case 'h' -> '\u029C';
            case 'i' -> '\u026A';
            case 'j' -> '\u1D0A';
            case 'k' -> '\u1D0B';
            case 'l' -> '\u029F';
            case 'm' -> '\u1D0D';
            case 'n' -> '\u0274';
            case 'o' -> '\u1D0F';
            case 'p' -> '\u1D18';
            case 'q' -> '\u01EB';
            case 'r' -> '\u0280';
            case 's' -> '\uA731';
            case 't' -> '\u1D1B';
            case 'u' -> '\u1D1C';
            case 'v' -> '\u1D20';
            case 'w' -> '\u1D21';
            case 'x' -> 'x';
            case 'y' -> '\u028F';
            case 'z' -> '\u1D22';
            default -> lower;
        };
    }

    private static String toLegacy(String input) {
        return HEX_PATTERN.matcher(input).replaceAll(match -> {
            String hex = match.group(1);
            return "&x&" + hex.charAt(0) + "&" + hex.charAt(1)
                    + "&" + hex.charAt(2) + "&" + hex.charAt(3)
                    + "&" + hex.charAt(4) + "&" + hex.charAt(5);
        });
    }
}
