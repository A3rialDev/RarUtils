package net.rarsmp.rarutils.kits;

import net.rarsmp.rarutils.RarUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class KitTabUtil {

    private KitTabUtil() {
    }

    public static List<String> matchKitIds(RarUtils plugin, String partial) {
        String needle = partial == null ? "" : partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (Kit kit : plugin.getKitService().getKits()) {
            String id = kit.getId();
            if (id.toLowerCase(Locale.ROOT).startsWith(needle)) {
                matches.add(id);
            }
        }
        return matches;
    }

    public static List<String> filterOptions(List<String> options, String partial) {
        String needle = partial == null ? "" : partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(needle)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
