package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)(?:&#|#)([0-9a-f]{6})");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("(?i)(?:&#[0-9a-f]{6}|#[0-9a-f]{6}|&[0-9a-fklmnorx])");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private TextUtil() {
    }

    /** Uppercases visible label text in chat prefixes (e.g. Rtp → RTP). */
    public static String normalizePrefix(String input) {
        return uppercaseItemLabel(input);
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        return LEGACY.deserialize(toLegacy(input)).decoration(TextDecoration.ITALIC, false);
    }

    /** Parses GUI item lore; applies tiny caps to &8 headers and normalizes CLICK labels. */
    public static Component parseGuiLore(String input) {
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        String normalized = normalizeGuiClickLabel(applyTinyCapsHeader(input));
        return LEGACY.deserialize(toLegacy(normalized)).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> parseList(List<String> lines) {
        List<Component> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(parse(line));
        }
        return result;
    }

    public static Component parseGuiLoreLine(String input, int lineIndex) {
        if (lineIndex == 0) {
            return parseGuiLore(input);
        }
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        String normalized = normalizeGuiClickLabel(input);
        return LEGACY.deserialize(toLegacy(normalized)).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> parseGuiLoreList(List<String> lines) {
        List<Component> result = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            result.add(parseGuiLoreLine(lines.get(i), i));
        }
        return result;
    }

    private static String normalizeGuiClickLabel(String input) {
        return input.replaceAll("(?i)(&n)Click(&r)", "$1CLICK$2");
    }

    private static final String[] GUI_LORE_HEADER_PREFIXES = {"&8", "&#888888"};

    /** Converts gray GUI lore headers to tiny caps (e.g. &8Random Teleport → ʀᴀɴᴅᴏᴍ ᴛᴇʟᴇᴘᴏʀᴛ). */
    private static String applyTinyCapsHeader(String input) {
        for (String prefix : GUI_LORE_HEADER_PREFIXES) {
            if (!input.startsWith(prefix)) {
                continue;
            }
            String label = input.substring(prefix.length());
            if (label.isEmpty() || label.indexOf('&') >= 0 || label.indexOf('{') >= 0) {
                return input;
            }
            String lower = label.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("information") || lower.contains("status") || lower.endsWith(":")) {
                return input;
            }
            if (lower.contains("afk")) {
                return prefix + label;
            }
            return prefix + toTinyCaps(label);
        }
        return input;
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

    /** Uppercases visible text for GUI item names; lore and other text should use {@link #parse(String)}. */
    public static Component parseGuiItemName(String input) {
        if (input == null || input.isBlank()) {
            return parse(input);
        }
        return parse(uppercaseItemLabel(input));
    }

    public static String uppercaseItemLabel(String input) {
        if (input == null || input.isEmpty()) {
            return input == null ? "" : input;
        }
        StringBuilder out = new StringBuilder(input.length());
        int i = 0;
        while (i < input.length()) {
            int codeLen = formattingLength(input, i);
            if (codeLen > 0) {
                out.append(input, i, i + codeLen);
                i += codeLen;
                continue;
            }
            char c = input.charAt(i);
            out.append(Character.isLetter(c) ? Character.toUpperCase(c) : c);
            i++;
        }
        return out.toString();
    }

    public static String normalizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return "https://example.com";
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        return "https://" + url;
    }

    public static Component parseLinkLine(
            String line,
            String linkText,
            String copyValue,
            String openUrl,
            Component hover,
            String clickAction
    ) {
        String displayText = resolveDisplayText(line, linkText, copyValue);
        if (displayText == null) {
            return parse(line);
        }

        int plainStart = stripFormatting(line).indexOf(displayText);
        if (plainStart < 0) {
            return parse(line);
        }

        int plainEnd = plainStart + displayText.length();
        int rawStart = rawIndexForPlainIndex(line, plainStart);
        int rawEnd = rawIndexForPlainIndex(line, plainEnd);
        if (rawStart < 0 || rawEnd < rawStart) {
            return parse(line);
        }

        Component before = parse(line.substring(0, rawStart));
        Component link = asClickableLink(
                parse(line.substring(rawStart, rawEnd)),
                copyValue,
                openUrl,
                hover,
                clickAction
        );
        Component after = parse(line.substring(rawEnd));
        return Component.text().append(before).append(link).append(after).build();
    }

    private static Component asClickableLink(
            Component styled,
            String copyValue,
            String openUrl,
            Component hover,
            String clickAction
    ) {
        ClickEvent click = buildClickEvent(clickAction, copyValue, openUrl);
        HoverEvent<Component> hoverEvent = HoverEvent.showText(hover);
        Style style = extractStyle(styled);
        String content = PlainTextComponentSerializer.plainText().serialize(styled);

        return Component.text(content, style)
                .decoration(TextDecoration.ITALIC, false)
                .clickEvent(click)
                .hoverEvent(hoverEvent);
    }

    private static ClickEvent buildClickEvent(String clickAction, String copyValue, String openUrl) {
        if ("copy".equalsIgnoreCase(clickAction)) {
            return ClickEvent.clickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, copyValue);
        }
        return ClickEvent.openUrl(normalizeUrl(openUrl));
    }

    private static Style extractStyle(Component component) {
        if (component instanceof TextComponent textComponent) {
            if (!textComponent.content().isEmpty()) {
                return textComponent.style();
            }
            Style merged = textComponent.style();
            for (Component child : textComponent.children()) {
                Style childStyle = extractStyle(child);
                if (!PlainTextComponentSerializer.plainText().serialize(child).isEmpty()) {
                    return merged.merge(childStyle, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
                }
            }
        }
        for (Component child : component.children()) {
            Style style = extractStyle(child);
            if (style != Style.empty()) {
                return style;
            }
        }
        return component.style();
    }

    private static String resolveDisplayText(String line, String linkText, String copyValue) {
        String plain = stripFormatting(line);
        if (linkText != null && !linkText.isEmpty() && plain.contains(linkText)) {
            return linkText;
        }
        if (copyValue != null && !copyValue.isEmpty() && plain.contains(copyValue)) {
            return copyValue;
        }
        int underlineIndex = line.indexOf("&n");
        if (underlineIndex >= 0) {
            String afterUnderline = line.substring(underlineIndex + 2);
            String candidate = stripFormatting(afterUnderline);
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return null;
    }

    private static String stripFormatting(String input) {
        String legacy = toLegacy(input);
        String withoutHex = HEX_PATTERN.matcher(legacy).replaceAll("");
        return LEGACY_CODE_PATTERN.matcher(withoutHex).replaceAll("");
    }

    private static int rawIndexForPlainIndex(String raw, int plainIndex) {
        int plainCount = 0;
        int i = 0;
        while (i < raw.length()) {
            if (plainCount == plainIndex) {
                return i;
            }
            int codeLength = formattingLength(raw, i);
            if (codeLength > 0) {
                i += codeLength;
                continue;
            }
            plainCount++;
            i++;
        }
        return plainCount == plainIndex ? raw.length() : -1;
    }

    private static int formattingLength(String raw, int index) {
        if (index >= raw.length()) {
            return 0;
        }
        if (raw.charAt(index) != '&' && raw.charAt(index) != '#') {
            return 0;
        }
        Matcher hex = HEX_PATTERN.matcher(raw);
        hex.region(index, raw.length());
        if (hex.lookingAt()) {
            return hex.end() - index;
        }
        if (raw.charAt(index) == '&' && index + 1 < raw.length()) {
            char code = Character.toLowerCase(raw.charAt(index + 1));
            if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f') || "klmnor".indexOf(code) >= 0) {
                return 2;
            }
            if (code == 'x' && index + 13 < raw.length()) {
                return 14;
            }
        }
        return 0;
    }

    private static String toLegacy(String input) {
        Matcher matcher = HEX_PATTERN.matcher(input);
        StringBuilder output = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("&x");
            for (char c : hex.toCharArray()) {
                replacement.append('&').append(c);
            }
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(output);
        return output.toString();
    }
}
