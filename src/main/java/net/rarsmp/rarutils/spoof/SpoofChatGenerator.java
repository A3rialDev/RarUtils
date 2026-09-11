package net.rarsmp.rarutils.spoof;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Short, casual, believable chat lines for spoofed players. A rolling
 * no-repeat window keeps the last quarter of the pool from being reused, so
 * the same questions never show up back to back.
 */
final class SpoofChatGenerator {

    private static final String[] ITEMS = {
            "iron", "gold", "gunpowder", "emeralds", "obsidian", "xp bottles",
            "totems", "shulkers", "netherite scrap", "golden carrots", "ender pearls",
            "tnt", "elytra", "villager eggs", "diamond gear", "prot 4 books",
            "quartz", "slime balls", "honey blocks", "amethyst", "sea lanterns",
            "wither skulls", "blaze rods", "phantom membranes", "sponges", "name tags"
    };

    private static final String[] TEMPLATES = {
            // selling / trading
            "selling {num} stacks of {item} anyone need",
            "wts {item} cheap hmu",
            "anyone buying {item}?",
            "selling {item} for diamonds msg me",
            "who sells {item} at spawn",
            "trading {item} for {item2} anyone",
            "need {item} paying good",
            "buying {num} stacks {item}",
            "got way too much {item} taking offers",
            "ill trade my {item} for {item2} fair deal",
            "whos got {item} for sale",
            "paying double for {item} today only lol",
            // questions — varied topics so it never feels scripted
            "how do i claim land again",
            "whats the command for home",
            "anyone know when the next event is",
            "is there a shop at spawn?",
            "best y level for diamonds rn?",
            "how do i join the duel queue",
            "does anyone have a spare pickaxe lol",
            "how do i tp to my friend",
            "is the end open on this server",
            "wait how do you make a beacon again",
            "can someone help me with my base real quick",
            "whats the player shop command",
            "do villager trades reset here",
            "how big can a claim be",
            "can u have more than one home",
            "does keep inventory work in the nether",
            "anyone know a good seed for terrain",
            "how do the crates work",
            "what does the rar+ rank even give",
            "is there a mob grinder at spawn",
            "whens the border expanding",
            "how do i check my playtime",
            "can i lock chests here",
            "wheres the enchanting area",
            "does anyone else hear cave sounds constantly",
            // casual life
            "lag today or just me",
            "gg",
            "that duel was close ngl",
            "just died to a creeper bruh",
            "this base is taking me forever",
            "anyone wanna team",
            "im so poor rn lol",
            "spawn looks so clean",
            "finally got full netherite lets gooo",
            "who keeps stealing my crops lmao",
            "raid farm finally works",
            "almost fell in lava with my elytra",
            "afk for a bit",
            "back",
            "villagers scammed me again",
            "found a mesa biome like 2k out if anyone needs",
            "my dog just died im actually sad",
            "netherite hoe worth it or nah",
            "someone duel me im bored",
            "cant believe i lost that duel",
            "yo the event server is fun",
            "anyone else getting 200 ping rn",
            "just got a god apple from a crate w",
            "grinding levels at the ender farm",
            "wheres the pvp arena again",
            "just rtpd into a jungle lol",
            "rtp overworld put me in the middle of the ocean bruh",
            "doing /rtp brb",
            "rtpd next to a village today w",
            "my elytra broke mid flight rip",
            "3 hours of strip mining and one diamond",
            "finally finished my storage room",
            "pillagers raided my village while i was afk",
            "lost my stuff in the nether again",
            "this shulker organization is so satisfying",
            "trying speed bridging and failing lol",
            "who built that castle near spawn its insane",
            "just tamed 6 cats send help",
            "accidentally punched an iron golem bruh",
            "drowned dropped a trident W",
            "my crops got trampled again",
            "sold my whole inv for 4 diamonds worth it",
            "baby zombie chased me across the desert",
            "anyone at spawn rn",
            "server restart soon?",
            "got my first totem today",
            "the lobby parkour is rigged i swear",
            "duel me best of 3",
            "found a spawner 10 blocks from my base w"
    };

    // remember the last quarter of the pool — no template repeats inside that window
    private static final int NO_REPEAT_WINDOW = TEMPLATES.length / 4;
    private static final Deque<Integer> RECENT = new ArrayDeque<>();

    private SpoofChatGenerator() {
    }

    static synchronized String next() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int index;
        do {
            index = random.nextInt(TEMPLATES.length);
        } while (RECENT.contains(index));
        RECENT.addLast(index);
        while (RECENT.size() > NO_REPEAT_WINDOW) {
            RECENT.removeFirst();
        }

        String item = ITEMS[random.nextInt(ITEMS.length)];
        String item2 = ITEMS[random.nextInt(ITEMS.length)];
        return TEMPLATES[index]
                .replace("{num}", String.valueOf(random.nextInt(1, 7)))
                .replace("{item2}", item2)
                .replace("{item}", item);
    }
}
