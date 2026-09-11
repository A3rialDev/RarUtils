package net.rarsmp.rarutils.language;

/** Keeps leading/trailing spaces intact when translation APIs trim or color codes split text runs. */
final class TranslationWhitespace {

    private TranslationWhitespace() {
    }

    /** Visible text sent to the translator (no leading/trailing whitespace). */
    static String core(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int start = 0;
        int end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    /** Re-applies the original edge whitespace around a translated core string. */
    static String preserveEdges(String original, String translated) {
        if (original == null || translated == null) {
            return translated;
        }
        int start = 0;
        int end = original.length();
        while (start < end && Character.isWhitespace(original.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(original.charAt(end - 1))) {
            end--;
        }
        return original.substring(0, start) + translated + original.substring(end);
    }
}
