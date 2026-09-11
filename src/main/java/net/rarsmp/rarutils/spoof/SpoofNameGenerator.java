package net.rarsmp.rarutils.spoof;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates believable, non-famous Minecraft usernames (max 16 chars).
 * Several independent strategies are mixed so the roster shows no shared
 * pattern — decorated styles (Itz/x/The...) are deliberately rare.
 *
 * Uniqueness is enforced on the starting stem, not just the full name:
 * no two names on the roster may begin with the same leading letters, so
 * "GoldenWolf" and "Golden_Duck" can never coexist.
 */
final class SpoofNameGenerator {

    private static final String[] WORD_A = {
            "Shadow", "Frost", "Ender", "Pixel", "Blaze", "Night", "Storm", "Iron",
            "Lava", "Sky", "Void", "Crimson", "Silent", "Turbo", "Cosmic", "Rusty",
            "Salty", "Sneaky", "Mystic", "Golden", "Broken", "Lucky", "Wavy", "Drift",
            "Nova", "Hyper", "Aqua", "Grim", "Dusty", "Swift", "Cloudy", "Spicy",
            "Sleepy", "Chill", "Mega", "Retro", "Neon", "Smoky", "Icy", "Wild",
            "Ashen", "Bitter", "Bold", "Brave", "Bronze", "Cedar", "Copper", "Coral",
            "Crooked", "Dapper", "Dizzy", "Ebon", "Faded", "Feral", "Fuzzy", "Gloomy",
            "Grumpy", "Hollow", "Humble", "Jade", "Jolly", "Lone", "Loud", "Maple",
            "Marble", "Misty", "Noble", "Obsidian", "Pale", "Prime", "Quiet", "Rapid",
            "Rogue", "Scarlet", "Shady", "Sharp", "Slick", "Solar", "Sour", "Static",
            "Steel", "Stray", "Sunny", "Thorn", "Tidal", "Vast", "Velvet", "Vivid",
            "Warped", "Zesty"
    };

    private static final String[] WORD_B = {
            "Wolf", "Panda", "Knight", "Miner", "Craft", "Slayer", "Ghost", "Falcon",
            "Reaper", "Bunny", "Creeper", "Wizard", "Fox", "Byte", "Blade", "Rogue",
            "Bear", "Otter", "Yeti", "Goblin", "Pirate", "Ninja", "Duck", "Moth",
            "Raven", "Tiger", "Viper", "Golem", "Wraith", "Squid", "Frog", "Hawk",
            "Cactus", "Melon", "Pickle", "Nugget", "Waffle", "Biscuit", "Noodle", "Taco",
            "Badger", "Bandit", "Beetle", "Bison", "Comet", "Cobra", "Crow", "Dagger",
            "Dingo", "Drake", "Ember", "Ferret", "Gecko", "Heron", "Hound", "Jackal",
            "Koala", "Lemur", "Llama", "Lynx", "Mango", "Mantis", "Moose", "Onion",
            "Osprey", "Parrot", "Pesto", "Phantom", "Puffin", "Quill", "Racoon", "Rhino",
            "Salmon", "Scout", "Shark", "Skunk", "Sloth", "Sparrow", "Stoat", "Toad",
            "Turtle", "Walrus", "Weasel", "Wombat"
    };

    private static final String[] FIRST_NAMES = {
            "Jonas", "Mia", "Leo", "Finn", "Emma", "Noah", "Luca", "Ben", "Max",
            "Theo", "Ella", "Sam", "Jake", "Tom", "Nick", "Alex", "Chris", "Ryan",
            "Tyler", "Kevin", "Erik", "Marco", "Felix", "Anton", "Oscar", "Milo",
            "Aaron", "Adrian", "Aiden", "Amber", "Andre", "Bella", "Bruno", "Caleb",
            "Carlos", "Clara", "Cole", "Daniel", "Dario", "Dylan", "Elias", "Emil",
            "Ethan", "Gavin", "Hanna", "Henry", "Hugo", "Ivan", "Jamie", "Jasper",
            "Joel", "Julia", "Kai", "Lars", "Liam", "Lily", "Logan", "Lukas",
            "Mateo", "Mats", "Nadia", "Nathan", "Nico", "Nina", "Owen", "Pablo",
            "Paula", "Robin", "Ruben", "Sofia", "Stefan", "Timo", "Victor", "Zoe"
    };

    private static final String[] HOBBY_SUFFIX = {
            "plays", "playz", "gaming", "craft", "mc", "gamer", "live", "tv",
            "pvp", "pro", "dev", "builds", "yt"
    };

    private static final String[] SYL_START = {
            "ka", "ve", "dra", "zor", "mal", "fen", "tor", "lux", "ny", "qua",
            "bre", "sol", "vex", "ori", "hal", "ren", "cy", "ash", "gor", "eli",
            "tha", "mor", "sel", "kri", "jun", "pel", "ost", "rav", "ulm", "yce",
            "bel", "dov", "gar", "hex", "ivo", "lok", "nem", "pyr", "sar", "wex"
    };
    private static final String[] SYL_MID = {
            "dri", "no", "va", "ler", "mi", "ra", "ze", "ko", "ta", "lu",
            "en", "ori", "an", "el", "os", "ir", "ul", "ex", "ar", "il",
            "eth", "om", "ur", "ay", "ov", "im", "es", "ol", "un", "av"
    };
    private static final String[] SYL_END = {
            "x", "n", "s", "th", "ric", "dor", "mus", "vik", "lo", "ra",
            "ne", "ss", "k", "z", "on", "is", "or", "ax", "um", "el",
            "ar", "us", "en", "yn", "eth", "os", "ir", "an", "ov", "ux"
    };

    private static final String[] STANDALONE = {
            "Crumble", "Fumble", "Drizzle", "Wobble", "Splinter", "Tangle", "Rumble",
            "Scatter", "Whisk", "Bramble", "Clutter", "Fidget", "Jumble", "Mumble",
            "Puddle", "Ripple", "Scribble", "Sizzle", "Toggle", "Wiggle",
            "Bumble", "Chuckle", "Crackle", "Dabble", "Doodle", "Flicker", "Gobble",
            "Grumble", "Hiccup", "Jingle", "Kettle", "Nibble", "Pebble", "Quibble",
            "Rattle", "Snuggle", "Sprocket", "Tumble", "Twiddle", "Waddle"
    };

    private SpoofNameGenerator() {
    }

    static String next(Set<String> taken) {
        Set<String> stems = new HashSet<>(taken.size());
        for (String existing : taken) {
            stems.add(stemOf(existing));
        }
        for (int attempt = 0; attempt < 256; attempt++) {
            String name = generate();
            if (name.length() >= 3 && name.length() <= 16
                    && !taken.contains(name.toLowerCase(Locale.ROOT))
                    && !stems.contains(stemOf(name))) {
                return name;
            }
        }
        // Syllable space is huge; brute-force one whose stem is still free.
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 512; attempt++) {
            String name = syllableName(random);
            if (name.length() >= 3 && name.length() <= 16
                    && !taken.contains(name.toLowerCase(Locale.ROOT))
                    && !stems.contains(stemOf(name))) {
                return name;
            }
        }
        String base = generate();
        if (base.length() > 12) {
            base = base.substring(0, 12);
        }
        return base + ThreadLocalRandom.current().nextInt(1000, 9999);
    }

    /**
     * Leading letters (decorations like x/_ stripped), lowercased, capped at 5.
     * Two names sharing a stem read as "starting the same" on the tab list.
     */
    private static String stemOf(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        int start = 0;
        while (start < lower.length() && !Character.isLetter(lower.charAt(start))) {
            start++;
        }
        int end = start;
        while (end < lower.length() && Character.isLetter(lower.charAt(end))) {
            end++;
        }
        String run = lower.substring(start, end);
        return run.length() > 5 ? run.substring(0, 5) : run;
    }

    private static String generate() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int strategy = random.nextInt(100);
        if (strategy < 24) {
            return wordCombo(random);
        }
        if (strategy < 44) {
            return syllableName(random);
        }
        if (strategy < 62) {
            return firstNameStyle(random);
        }
        if (strategy < 78) {
            return standaloneStyle(random);
        }
        if (strategy < 92) {
            return numberedWord(random);
        }
        return decorated(random); // rare: Itz / x / The / trailing underscore
    }

    /** ShadowFox, frostbyte, Wavy_Duck — plain two-word combos. */
    private static String wordCombo(ThreadLocalRandom random) {
        String a = WORD_A[random.nextInt(WORD_A.length)];
        String b = WORD_B[random.nextInt(WORD_B.length)];
        return switch (random.nextInt(4)) {
            case 0 -> a + b;
            case 1 -> a.toLowerCase(Locale.ROOT) + b.toLowerCase(Locale.ROOT);
            case 2 -> a + "_" + b;
            default -> a.toLowerCase(Locale.ROOT) + "_" + b.toLowerCase(Locale.ROOT);
        };
    }

    /** Vexoric, Kadrivax, malenor — invented pseudo-names from syllables. */
    private static String syllableName(ThreadLocalRandom random) {
        String start = SYL_START[random.nextInt(SYL_START.length)];
        String mid = random.nextBoolean() ? SYL_MID[random.nextInt(SYL_MID.length)] : "";
        String end = SYL_END[random.nextInt(SYL_END.length)];
        String name = start + mid + end;
        if (random.nextInt(3) == 0) {
            name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }
        if (random.nextInt(4) == 0) {
            name += random.nextInt(1, 100);
        }
        return name;
    }

    /** Jonas2009, mia_playz, TylerMC — first name plus digits or hobby tag. */
    private static String firstNameStyle(ThreadLocalRandom random) {
        String name = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
        return switch (random.nextInt(4)) {
            case 0 -> name + random.nextInt(1998, 2013);
            case 1 -> name.toLowerCase(Locale.ROOT) + "_" + HOBBY_SUFFIX[random.nextInt(HOBBY_SUFFIX.length)];
            case 2 -> name + HOBBY_SUFFIX[random.nextInt(HOBBY_SUFFIX.length)].toUpperCase(Locale.ROOT).charAt(0)
                    + HOBBY_SUFFIX[random.nextInt(HOBBY_SUFFIX.length)].substring(1);
            default -> name + random.nextInt(1, 100);
        };
    }

    /** Scribbles, Puddle42, wobblez — single quirky word variations. */
    private static String standaloneStyle(ThreadLocalRandom random) {
        String name = STANDALONE[random.nextInt(STANDALONE.length)];
        return switch (random.nextInt(4)) {
            case 0 -> name;
            case 1 -> name + "s";
            case 2 -> name.toLowerCase(Locale.ROOT) + "z";
            default -> name + random.nextInt(2, 100);
        };
    }

    /** Falcon77, creeper_9, Byte2010 — noun plus number. */
    private static String numberedWord(ThreadLocalRandom random) {
        String b = WORD_B[random.nextInt(WORD_B.length)];
        return switch (random.nextInt(3)) {
            case 0 -> b + random.nextInt(2, 100);
            case 1 -> b.toLowerCase(Locale.ROOT) + "_" + random.nextInt(1, 20);
            default -> b + random.nextInt(2000, 2013);
        };
    }

    /** Rare decorated styles so they stay the exception, not the pattern. */
    private static String decorated(ThreadLocalRandom random) {
        String a = WORD_A[random.nextInt(WORD_A.length)];
        String b = WORD_B[random.nextInt(WORD_B.length)];
        return switch (random.nextInt(4)) {
            case 0 -> "x" + a + b;
            case 1 -> "Itz" + b;
            case 2 -> "The" + a + b;
            default -> a + b + "_";
        };
    }
}
