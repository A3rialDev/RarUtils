package rar.teamtag;

import java.util.Locale;
import java.util.regex.Pattern;

/** Offensive team names. Digits, underscores and repeated letters do not get around it. */
final class Words {
    private static final Pattern ANYWHERE = Pattern.compile(
        "n+[i]+g{2,}(e+r|a|u+h)|n+i+g+(a+h*|u+h)$|f+a+g{2,}|f+a+g+o+t|r+e+t+a+r+d|k+i+k+e|c+h+i+n+k|t+r+a+n{2,}y|"
        + "f+u+c+k|s+h+i+t|b+i+t+c+h|c+u+n+t|w+h+o+r+e|s+l+u+t|p+o+r+n|h+i+t+l+e+r|n+a+z+i|p+e+d+o+p+h|"
        + "h+u+r+e+n+s+o+h+n|w+i+c+h+s+e+r|f+o+t{2,}e");
    private static final Pattern WHOLE = Pattern.compile("k+y+s+|r+a+p+e+|r+a+p+i+s+t+|p+e+d+o+|f+a+g+s?|n+i+g+");

    static boolean blocked(String name) {
        StringBuilder out = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            switch (c) {
                case '0' -> out.append('o');
                case '1' -> out.append('i');
                case '3' -> out.append('e');
                case '4' -> out.append('a');
                case '5' -> out.append('s');
                case '7' -> out.append('t');
                default -> { if (c >= 'a' && c <= 'z') out.append(c); }
            }
        }
        String text = out.toString();
        return ANYWHERE.matcher(text).find() || WHOLE.matcher(text).matches();
    }
}
