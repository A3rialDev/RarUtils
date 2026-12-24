package rar.teamtag;

import com.lunexstudios.lxteams.LxTeams;
import com.lunexstudios.lxteams.team.Team;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Coloured team names: stores the colours beside LxTeams, which keeps the plain name. */
public final class RarTeamTag extends JavaPlugin implements Listener {
    private static final Pattern CODES = Pattern.compile("&#[0-9a-fA-F]{6}|&[0-9a-fA-Fl-oL-OrR]");
    private record Look(String display, long created) {}

    private final Map<String, Look> looks = new ConcurrentHashMap<>();
    private final LegacyComponentSerializer text = LegacyComponentSerializer.builder().character('&').hexColors().build();
    private File file;
    private LxTeams teams;
    private volatile Geo geo;

    @Override
    public void onEnable() {
        teams = (LxTeams) Bukkit.getPluginManager().getPlugin("LxTeams");
        file = new File(getDataFolder(), "colors.yml");
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file);
        for (String key : saved.getKeys(false)) {
            looks.put(key, new Look(saved.getString(key + ".display", key), saved.getLong(key + ".created")));
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        new Tags().register();
        File ranges = new File(getDataFolder(), "dbip-country-lite.csv");
        Bukkit.getAsyncScheduler().runNow(this, task -> {
            try {
                geo = Geo.load(ranges.toPath());
                getLogger().info("Country database loaded (IP to Country Lite by DB-IP).");
            } catch (IOException e) {
                getLogger().warning("No country database, nametags show no country: " + e.getMessage());
            }
        });
    }

    static String plain(String raw) { return CODES.matcher(raw).replaceAll(""); }
    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

    private Team teamOf(Player player) { return teams.getTeamManager().getTeamByPlayer(player.getUniqueId()); }

    /** The colours the owner picked, or null when they picked none. */
    private String custom(Team team) {
        Look look = looks.get(key(team.getName()));
        // the creation time stops a new team from inheriting a disbanded team's colours
        if (look == null || look.created() != team.getCreatedAt() || !plain(look.display()).equalsIgnoreCase(team.getName())) {
            return null;
        }
        return look.display();
    }

    private void save(Team team, String display) {
        if (display == null) looks.remove(key(team.getName()));
        else looks.put(key(team.getName()), new Look(display, team.getCreatedAt()));
        YamlConfiguration out = new YamlConfiguration();
        looks.forEach((k, v) -> { out.set(k + ".display", v.display()); out.set(k + ".created", v.created()); });
        try { out.save(file); } catch (IOException e) { getLogger().warning("Could not save team colours: " + e.getMessage()); }
    }

    private void tell(Player player, String message) {
        player.sendMessage(text.deserialize("&#FF003E&lTEAMS &#888888▷ &r" + message));
    }

    private boolean isTeamCommand(String label) {
        Command command = Bukkit.getCommandMap().getCommand(label);
        return command instanceof PluginIdentifiableCommand owned && owned.getPlugin() == teams && command.getName().equals("team");
    }

    /** LxTeams' rename moves the team to its new key but leaves members pointing at the old one. */
    @SuppressWarnings("unchecked")
    private void relink() {
        try {
            var manager = teams.getTeamManager();
            var field = manager.getClass().getDeclaredField("playerToTeamKey");
            field.setAccessible(true);
            Map<java.util.UUID, String> index = (Map<java.util.UUID, String>) field.get(manager);
            for (Team team : manager.getAllTeams()) {
                for (java.util.UUID member : team.getMembers().keySet()) index.put(member, team.getKey());
            }
        } catch (ReflectiveOperationException e) {
            getLogger().warning("Could not repair team members: " + e.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void afterAnyTeamCommand(PlayerCommandPreprocessEvent event) {
        String label = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        Command command = Bukkit.getCommandMap().getCommand(label);
        if (command instanceof PluginIdentifiableCommand owned && owned.getPlugin() == teams) {
            Bukkit.getScheduler().runTask(this, this::relink);
        }
    }

    @EventHandler
    public void afterConsoleTeamCommand(org.bukkit.event.server.ServerCommandEvent event) {
        Bukkit.getScheduler().runTask(this, this::relink);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String[] args = event.getMessage().substring(1).trim().split(" +");
        if (args.length < 2 || !isTeamCommand(args[0].toLowerCase(Locale.ROOT))) return;
        String sub = args[1].toLowerCase(Locale.ROOT);
        Player player = event.getPlayer();
        if (sub.equals("color") || sub.equals("colour")) {
            event.setCancelled(true);
            recolor(player, args.length == 3 ? args[2] : null);
            return;
        }
        if (!(sub.equals("create") || sub.equals("rename")) || args.length < 3) return;
        if (Words.blocked(plain(String.join("", java.util.Arrays.copyOfRange(args, 2, args.length))))) {
            event.setCancelled(true);
            tell(player, "&cThat team name is not allowed.");
            return;
        }
        if (args.length != 3) return;
        String raw = args[2];
        String name = plain(raw);
        if (name.equals(raw)) return; // no colour codes: leave it to LxTeams
        if (name.contains("&") || name.contains("§") || raw.length() > 120) {
            event.setCancelled(true);
            tell(player, "&cThat colour code is not allowed. Use &f&&c0-f, &f&&cl/m/n/o or &f&&c#RRGGBB&c.");
            return;
        }
        Team before = teamOf(player);
        if (sub.equals("rename") && before != null && before.getName().equalsIgnoreCase(name)) {
            event.setCancelled(true);
            recolor(player, raw);
            return;
        }
        event.setMessage("/" + args[0] + " " + args[1] + " " + name);
        if (sub.equals("create") && before != null) return;
        player.getScheduler().runDelayed(this, task -> {
            Team now = teamOf(player);
            if (now != null && now.getName().equalsIgnoreCase(name)) {
                save(now, raw);
                tell(player, "&7Your chat tag: &8[" + raw + "&8]");
            }
        }, null, 2L);
    }

    private void recolor(Player player, String raw) {
        Team team = teamOf(player);
        if (team == null) { tell(player, "&cYou are not in a team."); return; }
        if (!"OWNER".equals(String.valueOf(team.getRole(player.getUniqueId())))) { tell(player, "&cOnly the team owner can change the colour."); return; }
        if (raw == null) { tell(player, "&7Usage: &f/team color &&cc&&cl" + team.getName() + " &7or &f/team color reset"); return; }
        if (raw.equalsIgnoreCase("reset")) { save(team, null); tell(player, "&7Team colour reset."); return; }
        String name = plain(raw);
        String display = name.isEmpty() ? raw + team.getName() : raw; // "&c&l" alone colours the current name
        if (raw.length() > 120 || !name.isEmpty() && !name.equalsIgnoreCase(team.getName())) {
            tell(player, "&cKeep the same letters as your team name: &f" + team.getName() + "&c.");
            return;
        }
        save(team, display);
        tell(player, "&7Your chat tag: &8[" + display + "&8]");
    }

    /**
     * The player's country by IP address, as a flag. The flags are glyphs in the server resource
     * pack (rarsmp:flags, U+E200 + first letter * 26 + second letter); white keeps them untinted.
     */
    private String country(OfflinePlayer player) {
        Player online = player == null ? null : player.getPlayer();
        Geo table = geo;
        if (online == null || table == null || online.getAddress() == null) return "";
        String code = table.country(online.getAddress().getAddress()).toLowerCase(Locale.ROOT);
        if (!code.matches("[a-z]{2}")) return "";
        char flag = (char) (0xE200 + (code.charAt(0) - 'a') * 26 + (code.charAt(1) - 'a'));
        return "&f" + flag + (char) 0xE1FF; // 3 px gap, from the pack
    }

    private final class Tags extends PlaceholderExpansion {
        @Override public String getIdentifier() { return "rarteam"; }
        @Override public String getAuthor() { return "RarSMP"; }
        @Override public String getVersion() { return "1.0"; }
        @Override public boolean persist() { return true; }
        @Override
        public String onRequest(OfflinePlayer player, String params) {
            if (params.equals("country")) return country(player);
            Team team = player == null ? null : teams.getTeamManager().getTeamByPlayer(player.getUniqueId());
            if (params.equals("board")) {
                String picked = team == null ? null : custom(team);
                // scoreboard and nametag: lime unless the clan picked a colour, never bold or styled
                return "&#55FF55" + (team == null ? "N/A" : picked != null ? picked.replaceAll("&[k-oK-OrR]", "") : team.getName());
            }
            if (team == null) return "";
            String own = team == null ? null : custom(team);
            return switch (params) {
                case "tag" -> " &8[" + (own != null ? own : "&7" + team.getName()) + "&8]&r";
                case "name" -> own != null ? own : "&7" + team.getName();
                default -> null;
            };
        }
    }
}
