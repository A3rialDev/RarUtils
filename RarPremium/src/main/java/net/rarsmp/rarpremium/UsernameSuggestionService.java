package net.rarsmp.rarpremium;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Suggests free Minecraft usernames derived from a taken premium name. */
public final class UsernameSuggestionService {

    private static final int MAX_NAME_LENGTH = 16;
    private static final int MAX_CANDIDATES_CHECKED = 48;

    private final Function<String, Boolean> isPremiumName;

    public UsernameSuggestionService(Function<String, Boolean> isPremiumName) {
        this.isPremiumName = isPremiumName;
    }

    public List<String> suggest(String base, int count) {
        List<String> candidates = buildCandidates(base);
        List<String> available = new ArrayList<>();
        for (String candidate : candidates) {
            if (available.size() >= count || available.size() >= MAX_CANDIDATES_CHECKED) {
                break;
            }
            if (isAvailable(candidate) && !containsIgnoreCase(available, candidate)) {
                available.add(candidate);
            }
        }
        return available;
    }

    private boolean isAvailable(String name) {
        if (name == null || name.length() < 3 || name.length() > MAX_NAME_LENGTH) {
            return false;
        }
        return !Boolean.TRUE.equals(isPremiumName.apply(name));
    }

    private List<String> buildCandidates(String base) {
        String stem = stem(base);
        String displayStem = displayStem(base, stem);
        int suffixRoom = MAX_NAME_LENGTH - displayStem.length();
        Set<String> out = new LinkedHashSet<>();

        if (suffixRoom >= 6) {
            for (int i = 0; i < 16; i++) {
                addCandidate(out, displayStem + randomDigits(Math.min(suffixRoom, 8)));
            }
        }
        if (suffixRoom >= 4) {
            int[] fixed = {randomInt(1000, 9999), randomInt(10000, 99999), randomInt(100000, 999999),
                    randomInt(1000000, 9999999), randomInt(10, 99), randomInt(100, 999)};
            for (int number : fixed) {
                addCandidate(out, displayStem + number);
            }
        }
        if (suffixRoom >= 3) {
            for (int i = 0; i < 10; i++) {
                addCandidate(out, displayStem + "_" + randomDigits(Math.min(suffixRoom - 1, 4)));
            }
        }
        if (suffixRoom >= 4) {
            addCandidate(out, displayStem + "_." + randomInt(1, 9));
            addCandidate(out, displayStem + "_" + randomInt(1, 9));
        }
        return new ArrayList<>(out);
    }

    private static String randomDigits(int maxLen) {
        int len = Math.max(2, Math.min(maxLen, 2 + (int) (Math.random() * Math.max(1, maxLen - 1))));
        StringBuilder digits = new StringBuilder(len);
        digits.append(1 + (int) (Math.random() * 9));
        for (int i = 1; i < len; i++) {
            digits.append((int) (Math.random() * 10));
        }
        return digits.toString();
    }

    private void addCandidate(Set<String> out, String candidate) {
        if (candidate == null) {
            return;
        }
        String trimmed = candidate.length() > MAX_NAME_LENGTH
                ? candidate.substring(0, MAX_NAME_LENGTH)
                : candidate;
        if (trimmed.length() >= 3 && trimmed.matches("[A-Za-z0-9_]+")) {
            out.add(trimmed);
        }
    }

    private String stem(String base) {
        String cleaned = base == null ? "" : base.replaceAll("[^A-Za-z0-9_]", "");
        cleaned = cleaned.replaceAll("[_0-9]+$", "");
        if (cleaned.length() < 3) {
            cleaned = base == null ? "Player" : (base.replaceAll("[^A-Za-z0-9]", "") + "Pl");
            if (cleaned.length() < 3) {
                cleaned = "Player";
            }
        }
        int maxStem = MAX_NAME_LENGTH - 2;
        if (cleaned.length() > maxStem) {
            cleaned = cleaned.substring(0, maxStem);
        }
        return cleaned;
    }

    private static String displayStem(String base, String stem) {
        if (stem.isBlank()) {
            return stem;
        }
        return Character.toUpperCase(stem.charAt(0)) + stem.substring(1);
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String entry : list) {
            if (entry.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    private static int randomInt(int min, int max) {
        return min + (int) (Math.random() * (max - min + 1));
    }
}
