package net.rarsmp.rarutils.tab;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.LuckPermsHook;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Built-in tablist + scoreboard (replaces the TAB plugin): animated header and
 * footer, sidebar scoreboard, LuckPerms-formatted and group-sorted tablist
 * names. Cross-server entries and the spectator fix live in
 * {@link GlobalTabListService} (requires PacketEvents).
 */
public final class TabService implements Listener {

    private static final String OBJECTIVE_NAME = "rartab";

    private final RarUtils plugin;
    private final TabText text;
    private FileConfiguration config;

    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Map<UUID, Map<String, String>> sortAssignments = new HashMap<>();
    private final Set<UUID> scoreboardHidden = ConcurrentHashMap.newKeySet();
    private final List<Integer> taskIds = new ArrayList<>();

    private List<String> headerLines = List.of();
    private List<String> footerLines = List.of();
    private List<String> sidebarLines = List.of();
    private String sidebarTitle = "";
    private boolean sidebarEnabled;
    private boolean namesEnabled;
    // no &r after the prefix — every rank prefix ends in its color so the
    // username inherits the rank color instead of rendering white
    private String nameFormat = "%luckperms_prefix%{name}%luckperms_suffix%";
    private List<String> sortingGroups = List.of();
    private GlobalTabListService globalList;

    public TabService(RarUtils plugin) {
        this.plugin = plugin;
        this.text = new TabText(plugin);
    }

    public boolean isEnabled() {
        return config != null && config.getBoolean("enabled", true);
    }

    public TabText text() {
        return text;
    }

    public void enable() {
        reload();
        if (!isEnabled()) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        if (Bukkit.getPluginManager().getPlugin("packetevents") != null
                && net.rarsmp.rarutils.integration.PacketEventsSupport.isOnClasspath()
                && config.getBoolean("global-playerlist.enabled", true)) {
            try {
                globalList = new GlobalTabListService(plugin, this);
                globalList.start();
                text.setNetworkOnlineSupplier(() -> globalList.networkOnlineCount() + spoofCount());
            } catch (Throwable ex) {
                plugin.getLogger().log(Level.WARNING, "Could not start global tablist (PacketEvents)", ex);
                globalList = null;
            }
        }
        if (globalList == null) {
            text.setNetworkOnlineSupplier(() -> Bukkit.getOnlinePlayers().size() + spoofCount());
        }

        long headerTicks = Math.max(2L, config.getLong("refresh.header-footer-ticks", 10L));
        taskIds.add(Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::refreshHeaderFooter, 20L, headerTicks));
        long boardTicks = Math.max(2L, config.getLong("refresh.scoreboard-ticks", 10L));
        taskIds.add(Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::refreshSidebars, 25L, boardTicks));
        long nameTicks = Math.max(20L, config.getLong("refresh.tablist-names-seconds", 1L) * 20L);
        taskIds.add(Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::refreshNamesAndSorting, 20L, nameTicks));

        for (Player player : Bukkit.getOnlinePlayers()) {
            setupPlayer(player);
        }
        plugin.getLogger().info("Built-in tab enabled (header/footer, scoreboard, sorted names"
                + (globalList != null ? ", global playerlist)" : ")"));
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/player/tab.yml");
        headerLines = config.getStringList("header");
        footerLines = config.getStringList("footer");
        sidebarEnabled = config.getBoolean("scoreboard.enabled", true);
        sidebarTitle = config.getString("scoreboard.title", "&#FF9500&lRARSMP");
        sidebarLines = config.getStringList("scoreboard.lines");
        namesEnabled = config.getBoolean("tablist-names.enabled", true);
        nameFormat = config.getString("tablist-names.format", nameFormat);
        sortingGroups = config.getStringList("tablist-names.sorting-groups").stream()
                .map(group -> group.toLowerCase(Locale.ROOT)).toList();

        Map<String, TabText.TabAnimation> animations = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("animations");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection anim = section.getConfigurationSection(key);
                if (anim == null) {
                    continue;
                }
                animations.put(key, new TabText.TabAnimation(
                        anim.getLong("interval-ms", 1000L),
                        anim.getStringList("frames"),
                        anim.getString("group", null)));
            }
        }
        text.setAnimations(animations);
        text.setSeason(config.getInt("season", 2));
        if (globalList != null) {
            globalList.reload(config);
        }
    }

    public void shutdown() {
        taskIds.forEach(Bukkit.getScheduler()::cancelTask);
        taskIds.clear();
        if (globalList != null) {
            globalList.shutdown();
            globalList = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        boards.clear();
        sortAssignments.clear();
    }

    public void setScoreboardVisible(Player player, boolean visible) {
        UUID uuid = player.getUniqueId();
        if (visible) {
            scoreboardHidden.remove(uuid);
            Scoreboard board = boards.get(uuid);
            if (board != null) {
                player.setScoreboard(board);
            }
            return;
        }
        scoreboardHidden.add(uuid);
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    private boolean wantsScoreboard(Player player) {
        if (plugin.getPlayerSettingsService() == null) {
            return true;
        }
        return plugin.getPlayerSettingsService().getBooleanOrDefault(player, "scoreboards", true);
    }

    public boolean toggleScoreboard(Player player) {
        UUID uuid = player.getUniqueId();
        if (scoreboardHidden.remove(uuid)) {
            Scoreboard board = boards.get(uuid);
            if (board != null) {
                player.setScoreboard(board);
            }
            return true;
        }
        scoreboardHidden.add(uuid);
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        return false;
    }

    GlobalTabListService globalList() {
        return globalList;
    }

    private int spoofCount() {
        return plugin.getSpoofPlayerService() != null ? plugin.getSpoofPlayerService().count() : 0;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        setupPlayer(player);
        scheduleInstantTabRefresh(player);
        if (globalList != null) {
            globalList.handleJoin(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        boards.remove(uuid);
        sortAssignments.remove(uuid);
        scoreboardHidden.remove(uuid);
        if (globalList != null) {
            globalList.handleQuit(event.getPlayer());
        }
    }

    private void setupPlayer(Player player) {
        if (sidebarEnabled) {
            setupScoreboard(player);
        }
        refreshNamesAndSorting();
    }

    private void setupScoreboard(Player player) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY,
                text.render(player, sidebarTitle));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        boards.put(player.getUniqueId(), board);
        if (!wantsScoreboard(player)) {
            scoreboardHidden.add(player.getUniqueId());
        }
        if (!scoreboardHidden.contains(player.getUniqueId())) {
            player.setScoreboard(board);
        }
        refreshSidebar(player, board);
    }

    /** Re-apply tab names for a few ticks after join while LuckPerms finishes loading. */
    private void scheduleInstantTabRefresh(Player player) {
        if (!namesEnabled) {
            return;
        }
        Runnable refresh = () -> {
            if (player.isOnline()) {
                refreshPlayerAppearance(player);
            }
        };
        Bukkit.getScheduler().runTask(plugin, refresh);
        // each refresh is a full O(viewers x targets) sorting pass — three
        // staggered retries are enough to cover LuckPerms finishing its load
        for (long delay : new long[] {2L, 5L, 10L}) {
            Bukkit.getScheduler().runTaskLater(plugin, refresh, delay);
        }
    }

    private void refreshHeaderFooter() {
        if (headerLines.isEmpty() && footerLines.isEmpty()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPlayerListHeaderAndFooter(joinLines(player, headerLines), joinLines(player, footerLines));
        }
    }

    private Component joinLines(Player player, List<String> lines) {
        Component result = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                result = result.append(Component.newline());
            }
            result = result.append(text.renderTab(player, lines.get(i)));
        }
        return result;
    }

    private void refreshSidebars() {
        if (!sidebarEnabled) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Scoreboard board = boards.get(player.getUniqueId());
            if (board != null && !scoreboardHidden.contains(player.getUniqueId())) {
                refreshSidebar(player, board);
            }
        }
    }

    private void refreshSidebar(Player player, Scoreboard board) {
        Objective objective = board.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            return;
        }
        objective.displayName(text.render(player, sidebarTitle));
        int size = sidebarLines.size();
        for (int i = 0; i < size; i++) {
            Score score = objective.getScore("rt_line_" + i);
            score.setScore(size - i);
            score.customName(text.render(player, sidebarLines.get(i)));
        }
        for (int i = size; i < 20; i++) {
            board.resetScores("rt_line_" + i);
        }
    }

    private void refreshNamesAndSorting() {
        if (!namesEnabled) {
            return;
        }
        Map<String, Integer> groupIndexCache = new HashMap<>();
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());

        for (Player target : online) {
            if (isHiddenFromTab(target)) {
                continue;
            }
            String resolved = text.resolve(target, nameFormat.replace("{name}", target.getName()));
            String stripped = resolved.replaceAll("%[A-Za-z0-9_:,\\-\\. ]+%", "");
            if (net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(TabText.parseLegacy(stripped)).isBlank()) {
                stripped = LuckPermsHook.getPrefix(target) + target.getName() + LuckPermsHook.getSuffix(target);
            }
            target.playerListName(text.renderLegacy(target, stripped));
        }
        // With the custom nametag plates active, the vanilla name above the
        // head must be hidden or both render at once — run the team pass even
        // without sorting groups so every player lands in a hidden-name team.
        boolean hideVanillaName = plugin.getNameTagService() != null;
        if (sortingGroups.isEmpty() && !hideVanillaName) {
            return;
        }
        for (Player target : online) {
            groupIndexCache.computeIfAbsent(target.getName(), name -> sortIndex(target));
        }
        List<net.rarsmp.rarutils.spoof.SpoofPlayerService.SpoofPlayer> spoofBots =
                plugin.getSpoofPlayerService() != null
                        ? plugin.getSpoofPlayerService().list()
                        : List.of();
        for (Player viewer : online) {
            Scoreboard board = boards.get(viewer.getUniqueId());
            if (board == null) {
                continue;
            }
            Map<String, String> assigned = sortAssignments.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>());
            // spoofed players have no real entity, but their tab entries must
            // land in the same sorting teams or the client floats them to the top
            for (net.rarsmp.rarutils.spoof.SpoofPlayerService.SpoofPlayer bot : spoofBots) {
                int index = sortingGroups.indexOf(bot.rankKey().toLowerCase(Locale.ROOT));
                int sortKey = teamSortKey(index >= 0 ? index : sortingGroups.size());
                String teamName = tabTeamName(bot.name(), sortKey);
                if (teamName.equals(assigned.get(bot.name()))) {
                    continue;
                }
                Team team = board.getTeam(teamName);
                if (team == null) {
                    team = board.registerNewTeam(teamName);
                    team.prefix(Component.empty());
                    team.suffix(Component.empty());
                }
                if (!team.hasEntry(bot.name())) {
                    team.addEntry(bot.name());
                }
                assigned.put(bot.name(), teamName);
            }
            for (Player target : online) {
                if (isHiddenFromTab(target)) {
                    continue;
                }
                int sortKey = teamSortKey(groupIndexCache.getOrDefault(target.getName(), sortingGroups.size()));
                String teamName = tabTeamName(target.getName(), sortKey);
                String current = assigned.get(target.getName());
                if (teamName.equals(current)) {
                    Team existing = board.getTeam(teamName);
                    if (existing != null) {
                        applyTabRankMeta(existing, target);
                    }
                    continue;
                }
                if (current != null) {
                    Team old = board.getTeam(current);
                    if (old != null) {
                        old.removeEntry(target.getName());
                    }
                }
                Team team = board.getTeam(teamName);
                if (team == null) {
                    team = board.registerNewTeam(teamName);
                }
                applyTabRankMeta(team, target);
                if (hideVanillaName
                        && team.getOption(Team.Option.NAME_TAG_VISIBILITY) != Team.OptionStatus.NEVER) {
                    team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
                }
                team.addEntry(target.getName());
                assigned.put(target.getName(), teamName);
            }
        }
    }

    private void applyTabRankMeta(Team team, Player target) {
        // Tab rank is rendered via playerListName; teams are only used for sort order.
        team.prefix(net.kyori.adventure.text.Component.empty());
        team.suffix(net.kyori.adventure.text.Component.empty());
    }

    private String tabTeamName(String name, int sortKey) {
        int maxNameLen = 13;
        if (name.length() > maxNameLen) {
            name = name.substring(0, maxNameLen);
        }
        return ("r" + String.format("%02d", sortKey) + name).substring(0, Math.min(16, 3 + name.length()));
    }

    private int teamSortKey(int groupIndex) {
        // Team names sort ascending in the tablist, so the first group in
        // sorting-groups (owner) must get the LOWEST key. Unknown groups
        // (index == size) land after everything else.
        return Math.min(groupIndex, sortingGroups.size());
    }

    private int sortIndex(Player player) {
        // Some servers/LuckPerms setups use contexts where the "primary group"
        // does not equal the expected tab rank plate. Sort by:
        // 1) primary group (fast path)
        // 2) if not found, any LuckPerms group that exists in sorting-groups
        String group = LuckPermsHook.getPrimaryGroup(player.getUniqueId());
        if (group != null) {
            int index = sortingGroups.indexOf(group.toLowerCase(Locale.ROOT));
            if (index >= 0) {
                return index;
            }
        }

        int best = sortingGroups.size();
        for (String g : LuckPermsHook.getGroups(player)) {
            if (g == null) {
                continue;
            }
            int idx = sortingGroups.indexOf(g.toLowerCase(Locale.ROOT));
            if (idx >= 0 && idx < best) {
                best = idx;
            }
        }
        return best;
    }

    public void refreshPlayerLocalizedUi(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        player.sendPlayerListHeaderAndFooter(joinLines(player, headerLines), joinLines(player, footerLines));
        Scoreboard board = boards.get(player.getUniqueId());
        if (board != null && !scoreboardHidden.contains(player.getUniqueId())) {
            refreshSidebar(player, board);
        }
        refreshPlayerAppearance(player);
    }

    public void refreshPlayerAppearance(Player target) {
        if (target == null || !target.isOnline() || !namesEnabled) {
            return;
        }
        String name = target.getName();
        for (Map<String, String> assigned : sortAssignments.values()) {
            assigned.remove(name);
        }
        refreshNamesAndSorting();
        Scoreboard board = boards.get(target.getUniqueId());
        if (board != null && !scoreboardHidden.contains(target.getUniqueId())) {
            refreshSidebar(target, board);
        }
    }

    private boolean isHiddenFromTab(Player player) {
        if (plugin.getVanishService() != null && plugin.getVanishService().isVanished(player)) {
            return true;
        }
        return plugin.getSpectatorHideService() != null && plugin.getSpectatorHideService().isHidden(player);
    }
}
