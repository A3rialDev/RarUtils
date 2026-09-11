package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.language.LanguageRenderContext;
import net.rarsmp.rarutils.language.LanguageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import net.rarsmp.rarutils.RarUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)(?:&#|#)([0-9a-f]{6})");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("(?i)(?:&#[0-9a-f]{6}|#[0-9a-f]{6}|&[0-9a-fklmnorx])");
    private static final Pattern PREFIX_TRIANGLE_SEPARATOR = Pattern.compile(
            "\\s*(?:&#888888|&#a0a0a0|&[87]|(?:&#[0-9a-f]{6}|&[0-9a-f]))?[▶⏩]\\uFE0F?",
            Pattern.CASE_INSENSITIVE);
    /** Gray triangle separator after bold prefix labels. Use {@code &7} — not {@code &8}. */
    public static final String PREFIX_TRIANGLE = "&7⏩";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private TextUtil() {
    }

    /** Uppercases visible label text in chat prefixes (e.g. Rtp → RTP). */
    public static String normalizePrefix(String input) {
        return normalizePrefixTriangle(stripEmojiVariationSelectors(uppercaseItemLabel(input)));
    }

    /** Forces prefix triangle separators to gray {@link #PREFIX_TRIANGLE} and strips emoji VS16. */
    public static String normalizePrefixTriangle(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        return PREFIX_TRIANGLE_SEPARATOR.matcher(stripEmojiVariationSelectors(input)).replaceAll("&r " + PREFIX_TRIANGLE);
    }

    /** @deprecated Use {@link #normalizePrefixTriangle(String)} — kept for callers that still use the old name. */
    @Deprecated
    public static String usePrefixTriangleEmoji(String input) {
        return normalizePrefixTriangle(input);
    }

    public static String stripEmojiVariationSelectors(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        return input.replace("\uFE0F", "");
    }

    public static String stripLegacyColors(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        return HEX_PATTERN.matcher(input).replaceAll("")
                .replaceAll("(?i)&[0-9a-fklmnorx]", "")
                .trim();
    }

    /**
     * Strips color/format codes but keeps leading/trailing whitespace intact. Used by the
     * translation pipeline so the space between two differently-colored segments (e.g.
     * "&7Teleporting in &#FF8900{seconds}s") survives translation instead of being trimmed away.
     */
    public static String stripLegacyColorsKeepEdges(String input) {
        if (input == null) {
            return "";
        }
        return HEX_PATTERN.matcher(input).replaceAll("")
                .replaceAll("(?i)&[0-9a-fklmnorx]", "");
    }

    public static String decorateFeatureTitle(String input) {
        return input;
    }

    public static Component parse(String input) {
        return parse(input, LanguageRenderContext.viewer());
    }

    public static Component parse(String input, Player viewer) {
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        String resolved = Glyphs.apply(localize(viewer, input));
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

    /** {@code %tinycaps:rarsmp.com%} → small-caps unicode from lowercase source. */
    public static String resolveTinyCaps(String text) {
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
            out.append(toTinyCaps(text.substring(contentStart, end).toLowerCase(java.util.Locale.ROOT)));
            searchFrom = end + 1;
        }
        return out.toString();
    }

    public static final String GUI_TITLE_COLOR = "&#252525";
    /** Lime-green used for confirm / accept buttons in GUIs. */
    public static final String GUI_CONFIRM_COLOR = "&#b5ff00";

    /** Uniform inventory title styling for every plugin GUI. */
    public static Component parseGuiTitle(String raw) {
        raw = localize(LanguageRenderContext.viewer(), raw);
        if (raw == null || raw.isBlank()) {
            return parse(GUI_TITLE_COLOR + " ▶");
        }
        String plain = LEGACY_CODE_PATTERN.matcher(raw).replaceAll("").trim();
        if (!plain.contains("▶")) {
            plain = "▶ " + plain;
        }
        // Every GUI title renders in tiny caps (letters only; digits, ▶, and the › breadcrumb
        // separator are left untouched).
        return parse(GUI_TITLE_COLOR + toTinyCaps(plain));
    }

    /** Parses GUI item lore; applies tiny caps to &8 headers and normalizes CLICK labels. */
    public static Component parseGuiLore(String input) {
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        input = Glyphs.apply(localize(LanguageRenderContext.viewer(), input));
        String normalized = normalizeGuiColors(normalizeGuiClickLabel(applyTinyCapsHeader(input)));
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
        return parseGuiLoreLine(input, lineIndex, false);
    }

    public static Component parseGuiLoreLine(String input, int lineIndex, boolean keepClickColors) {
        if (lineIndex == 0) {
            return parseGuiLore(input);
        }
        if (input == null || input.isEmpty() || input.equals("&")) {
            return Component.empty();
        }
        input = Glyphs.apply(localize(LanguageRenderContext.viewer(), input));
        String normalized = normalizeGuiColors(normalizeGuiClickLabel(input));
        // Every "CLICK to …" / "SHIFT-CLICK to …" action line is yellow across the whole plugin,
        // so confirm (was green) and cancel (was red) buttons match every other GUI.
        // keepClickColors opts a GUI out (e.g. /media, where CLICK matches the item-name color).
        if (!keepClickColors && isClickActionLine(normalized)) {
            normalized = forceYellowClickColors(normalized);
        }
        return LEGACY.deserialize(toLegacy(normalized)).decoration(TextDecoration.ITALIC, false);
    }

    private static boolean isClickActionLine(String line) {
        String upper = line.toUpperCase(Locale.ROOT);
        return upper.contains("&NCLICK") || upper.contains("&NSHIFT");
    }

    /** Recolors a click-action line's colors to yellow, preserving &l/&n/&r formatting. */
    private static String forceYellowClickColors(String line) {
        String result = HEX_PATTERN.matcher(line).replaceAll("&#FFFF00");
        return result.replaceAll("(?i)&[0-9a-f]", "&#FFFF00");
    }

    /** Maps legacy red/green and green hex shades to GUI palette colors. */
    private static String normalizeGuiColors(String input) {
        if (input == null || input.isEmpty()) {
            return input == null ? "" : input;
        }
        String result = input.replace("&c", "&#FF0000").replace("&C", "&#FF0000")
                .replace("&a", GUI_CONFIRM_COLOR).replace("&A", GUI_CONFIRM_COLOR)
                .replace("&2", GUI_CONFIRM_COLOR);

        Matcher matcher = HEX_PATTERN.matcher(result);
        StringBuilder out = new StringBuilder(result.length());
        int last = 0;
        while (matcher.find()) {
            out.append(result, last, matcher.start());
            String hex = matcher.group(1);
            if (isGuiGreenShade(hex)) {
                out.append(GUI_CONFIRM_COLOR);
            } else {
                out.append(matcher.group());
            }
            last = matcher.end();
        }
        out.append(result, last, result.length());
        return out.toString();
    }

    /** True for lime/green hex codes used in GUI accents (not yellow, cyan, blue, etc.). */
    private static boolean isGuiGreenShade(String hex) {
        if (hex == null || hex.length() != 6) {
            return false;
        }
        if ("b5ff00".equalsIgnoreCase(hex)) {
            return false;
        }
        int rgb = Integer.parseInt(hex, 16);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        if (max < 80) {
            return false;
        }
        if (r >= 180 && g >= 180 && b <= 120) {
            return false;
        }
        if (r >= 200 && g >= 100 && g <= 220 && b <= 100) {
            return false;
        }
        if (b >= g - 20 && b > r && b >= 120) {
            return false;
        }
        if (r >= 200 && g < 100 && b < 100) {
            return false;
        }
        if (r >= 150 && b >= 150 && g < Math.min(r, b) - 30) {
            return false;
        }
        if (Math.abs(r - g) < 25 && Math.abs(g - b) < 25 && max < 180) {
            return false;
        }
        return g >= 100 && g >= r && g >= b && (g - Math.max(r, b)) >= 15;
    }

    /** Bullet/arrow glyphs that mark a line as already decorated (click lines, pre-bulleted lines). */
    private static final String BULLET_GLYPHS = "▶▸❯»•▪★✦✔➤◆›✷✚☠⏵►▷⯈➜➔→⟶⇒";

    public static List<Component> parseGuiLoreList(List<String> lines) {
        return parseGuiLoreList(lines, false);
    }

    public static List<Component> parseGuiLoreList(List<String> lines, boolean keepClickColors) {
        List<Component> result = new ArrayList<>(lines.size());
        // Section-aware arrow injection: every detail line that sits under a "&<accent>Xxx:" header
        // gets a themed tiny "▸ " bullet (distinct from the larger "▶" used on CLICK lines, so they
        // don't read as double arrows). Applied centrally so ALL GUIs get it uniformly.
        String sectionAccent = null;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String decorated = line;
            if (line != null) {
                String plain = stripFormatting(line).trim();
                boolean spacer = plain.isEmpty();
                boolean darkHeader = startsWithCode(line, "&8") || startsWithCode(line, "&#888888");
                boolean hasBullet = containsAnyChar(line, BULLET_GLYPHS);
                if (spacer || darkHeader || hasBullet) {
                    sectionAccent = null; // a spacer, title header, or click line ends the section
                } else if (plain.endsWith(":")) {
                    sectionAccent = leadingColor(line); // "Information:" / "Status:" etc.
                } else if (sectionAccent != null) {
                    decorated = sectionAccent + "▸ " + line; // detail line inside a section
                }
            }
            result.add(parseGuiLoreLine(decorated, i, keepClickColors));
        }
        return result;
    }

    private static boolean startsWithCode(String line, String code) {
        return line != null && line.startsWith(code);
    }

    private static boolean containsAnyChar(String line, String chars) {
        for (int i = 0; i < line.length(); i++) {
            if (chars.indexOf(line.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** First leading color code of a line (hex or legacy), defaulting to white. */
    private static String leadingColor(String line) {
        int len = formattingLength(line, 0);
        if (len > 0) {
            return line.substring(0, len);
        }
        return "&#FFFFFF";
    }

    private static String normalizeGuiClickLabel(String input) {
        return input.replaceAll("(?i)(&n)Click(&r)", "$1CLICK$2");
    }

    /** Coinflip-style yellow click lore line. Action should start lowercase, e.g. {@code "to purchase"}. */
    public static String guiClickLine(String action) {
        return "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00" + action;
    }

    /** Green confirm click lore (duel / purchase confirm). */
    public static String guiConfirmClickLine(String action) {
        return GUI_CONFIRM_COLOR + "▶ " + GUI_CONFIRM_COLOR + "&l&nCLICK&r " + GUI_CONFIRM_COLOR + action;
    }

    public static String guiConfirmInformationHeader() {
        return GUI_CONFIRM_COLOR + "Information:";
    }

    /** Red cancel click lore. */
    public static String guiCancelClickLine(String action) {
        return "&#FF0000▶ &#FF0000&l&nCLICK&r &#FF0000" + action;
    }

    /** Yellow shift-click lore line. */
    public static String guiShiftClickLine(String action) {
        return "&#FFFF00▶ &#FFFF00&l&nSHIFT-CLICK&r &#FFFF00" + action;
    }

    /** Mouse-glyph lore line, e.g. {@code mouseLine(Glyphs.MOUSE_LEFT, "&#FFFF00", "open the crate")}. */
    public static String mouseLine(String glyph, String color, String action) {
        return color + glyph + " " + color + action;
    }

    /** Left-click lore line using the resource-pack mouse glyph. */
    public static String leftClickLine(String color, String action) {
        return mouseLine(Glyphs.MOUSE_LEFT, color, action);
    }

    /** Right-click lore line using the resource-pack mouse glyph. */
    public static String rightClickLine(String color, String action) {
        return mouseLine(Glyphs.MOUSE_RIGHT, color, action);
    }

    /** Sort/filter picker row: tiny filled square for every option; color shows selection. */
    public static String guiSortOptionLine(String accent, boolean active, String label) {
        if (active) {
            return accent + "▪ " + label;
        }
        return "&#FFFFFF▪ " + label;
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
        input = localize(LanguageRenderContext.viewer(), input);
        return parse(normalizeGuiColors(uppercaseItemLabel(input)));
    }

    /** Tiny-caps GUI item names (LingoJam-style), preserving color/format codes but skipping bold. */
    public static Component parseGuiTinyItemName(String input) {
        if (input == null || input.isBlank()) {
            return parse(input);
        }
        return parse(normalizeGuiColors(tinyCapItemLabel(input)));
    }

    public static String tinyCapItemLabel(String input) {
        if (input == null || input.isEmpty()) {
            return input == null ? "" : input;
        }
        StringBuilder out = new StringBuilder(input.length());
        int i = 0;
        while (i < input.length()) {
            int codeLen = formattingLength(input, i);
            if (codeLen > 0) {
                String code = input.substring(i, i + codeLen);
                if (!code.equals("&l") && !code.equals("&L") && !code.equalsIgnoreCase("<b>")) {
                    out.append(code);
                }
                i += codeLen;
                continue;
            }
            char c = input.charAt(i);
            if (Character.isLetter(c)) {
                out.append(toTinyCaps(String.valueOf(Character.toLowerCase(c))));
            } else {
                out.append(c);
            }
            i++;
        }
        return out.toString();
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
                parse(line.substring(rawStart, rawEnd), null),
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

    /**
     * Returns the last legacy or hex color code in a formatted string (LPC+ message color).
     */
    public static String extractLastLegacyColor(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String last = null;
        Matcher hex = HEX_PATTERN.matcher(input);
        while (hex.find()) {
            last = "&#" + hex.group(1).toLowerCase(Locale.ROOT);
        }
        Matcher legacy = Pattern.compile("(?i)&([0-9a-f])").matcher(input);
        while (legacy.find()) {
            last = "&" + Character.toLowerCase(legacy.group(1).charAt(0));
        }
        return last != null ? last : "";
    }

    private static String localize(Player viewer, String input) {
        if (viewer == null || input == null || input.isBlank()) {
            return input;
        }
        RarUtils plugin = (RarUtils) Bukkit.getPluginManager().getPlugin("RarUtils");
        if (plugin == null) {
            return input;
        }
        LanguageService languageService = plugin.getLanguageService();
        if (languageService == null) {
            return input;
        }
        if (input.indexOf('\n') >= 0) {
            String[] lines = input.split("\n", -1);
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) {
                    out.append('\n');
                }
                out.append(languageService.translatePlain(viewer, lines[i]));
            }
            return out.toString();
        }
        return languageService.translatePlain(viewer, input);
    }
}
