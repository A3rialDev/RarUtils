package net.rarsmp.rarutils.team;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class TeamService {

    private static final Pattern NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");
    private static final Pattern COLOR_PATTERN = Pattern.compile("[&#§]|(?i)\\\\x[0-9a-f]{6}");

    private final RarUtils plugin;
    private final Map<String, Team> teamsById = new LinkedHashMap<>();
    private final Map<UUID, String> teamByMember = new ConcurrentHashMap<>();
    private final Map<UUID, List<TeamInvite>> invitesByTarget = new ConcurrentHashMap<>();
    private final Map<String, ItemStack[]> enderChests = new ConcurrentHashMap<>();

    public TeamService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void reload() {
        load();
    }

    public void load() {
        teamsById.clear();
        teamByMember.clear();
        invitesByTarget.clear();
        enderChests.clear();

        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("teams", "data/teams.yml");
        ConfigurationSection teamsSection = config.getConfigurationSection("teams");
        if (teamsSection != null) {
            for (String key : teamsSection.getKeys(false)) {
                Team team = deserializeTeam(key, teamsSection.getConfigurationSection(key));
                if (team != null) {
                    teamsById.put(team.id(), team);
                    for (UUID member : team.members()) {
                        teamByMember.put(member, team.id());
                    }
                }
            }
        }

        for (Map<?, ?> raw : config.getMapList("invites")) {
            TeamInvite invite = deserializeInvite(raw);
            if (invite != null && teamsById.containsKey(invite.teamId())) {
                invitesByTarget.computeIfAbsent(invite.targetUuid(), ignored -> new ArrayList<>()).add(invite);
            }
        }

        ConfigurationSection ecSection = config.getConfigurationSection("enderchests");
        if (ecSection != null) {
            for (String teamId : ecSection.getKeys(false)) {
                List<Map<?, ?>> slots = ecSection.getMapList(teamId);
                ItemStack[] contents = new ItemStack[27];
                for (int i = 0; i < Math.min(27, slots.size()); i++) {
                    Object raw = slots.get(i);
                    if (raw instanceof Map<?, ?> map && !map.isEmpty()) {
                        @SuppressWarnings("unchecked")
                        ItemStack item = ItemStack.deserialize((Map<String, Object>) map);
                        contents[i] = item;
                    }
                }
                enderChests.put(teamId, contents);
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();

        ConfigurationSection teamsSection = yaml.createSection("teams");
        for (Team team : teamsById.values()) {
            serializeTeam(teamsSection.createSection(team.id()), team);
        }

        List<Map<String, Object>> inviteRecords = new ArrayList<>();
        for (List<TeamInvite> invites : invitesByTarget.values()) {
            for (TeamInvite invite : invites) {
                inviteRecords.add(serializeInvite(invite));
            }
        }
        yaml.set("invites", inviteRecords);

        ConfigurationSection ecSection = yaml.createSection("enderchests");
        for (Map.Entry<String, ItemStack[]> entry : enderChests.entrySet()) {
            List<Map<String, Object>> slots = new ArrayList<>(27);
            ItemStack[] contents = entry.getValue();
            for (int i = 0; i < 27; i++) {
                ItemStack item = contents != null && i < contents.length ? contents[i] : null;
                slots.add(item != null && !item.getType().isAir() ? item.serialize() : Map.of());
            }
            ecSection.set(entry.getKey(), slots);
        }

        plugin.getYamlBlobStore().saveYamlSync("teams", yaml);
    }

    public void saveAsync() {
        plugin.getAsyncExecutor().debouncedSave("teams", this::save);
    }

    public Optional<Team> getTeamByMember(UUID uuid) {
        String id = teamByMember.get(uuid);
        return id == null ? Optional.empty() : Optional.ofNullable(teamsById.get(id));
    }

    public Optional<Team> getTeamById(String teamId) {
        if (teamId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(teamsById.get(teamId.toLowerCase(Locale.ROOT)));
    }

    public String getTeamName(UUID uuid) {
        return getTeamByMember(uuid).map(Team::displayName).orElse(null);
    }

    public boolean isInTeam(UUID uuid) {
        return teamByMember.containsKey(uuid);
    }

    public List<TeamInvite> getInvitesFor(UUID targetUuid) {
        return new ArrayList<>(invitesByTarget.getOrDefault(targetUuid, List.of()));
    }

    public List<TeamInvite> getOutgoingInvites(String teamId) {
        List<TeamInvite> out = new ArrayList<>();
        for (List<TeamInvite> invites : invitesByTarget.values()) {
            for (TeamInvite invite : invites) {
                if (invite.teamId().equalsIgnoreCase(teamId)) {
                    out.add(invite);
                }
            }
        }
        out.sort(Comparator.comparingLong(TeamInvite::createdAt).reversed());
        return out;
    }

    public Optional<TeamInvite> findInvite(UUID targetUuid, String teamId) {
        String normalized = teamId.toLowerCase(Locale.ROOT);
        return getInvitesFor(targetUuid).stream()
                .filter(invite -> invite.teamId().equals(normalized))
                .findFirst();
    }

    public NameValidation validateName(String rawName) {
        FileConfiguration config = plugin.getTeamConfig();
        if (rawName == null || rawName.isBlank()) {
            return NameValidation.invalid("name-empty");
        }
        String trimmed = rawName.trim();
        if (trimmed.length() < 3 || trimmed.length() > 16) {
            return NameValidation.invalid("name-length");
        }
        if (!NAME_PATTERN.matcher(trimmed).matches()) {
            return NameValidation.invalid("name-chars");
        }
        if (COLOR_PATTERN.matcher(trimmed).find()) {
            return NameValidation.invalid("name-colors");
        }
        String id = trimmed.toLowerCase(Locale.ROOT);
        if (teamsById.containsKey(id)) {
            return NameValidation.invalid("name-taken");
        }
        ChatFilterService chatFilter = plugin.getChatFilterService();
        if (chatFilter != null) {
            Optional<String> blocked = chatFilter.findBlockedWord(trimmed);
            if (blocked.isPresent()) {
                return NameValidation.invalid("name-blocked");
            }
        }
        return NameValidation.valid(trimmed, id);
    }

    public boolean createTeam(Player owner, String displayName) {
        NameValidation validation = validateName(displayName);
        if (!validation.valid()) {
            MessageUtil.sendFeature(owner, plugin.getTeamConfig(), validation.messageKey());
            return false;
        }
        if (isInTeam(owner.getUniqueId())) {
            MessageUtil.sendFeature(owner, plugin.getTeamConfig(), "already-in-team");
            return false;
        }

        LinkedHashSet<UUID> members = new LinkedHashSet<>();
        members.add(owner.getUniqueId());
        Team team = new Team(validation.id(), validation.displayName(), owner.getUniqueId(), members, false, null);
        teamsById.put(team.id(), team);
        teamByMember.put(owner.getUniqueId(), team.id());
        enderChests.put(team.id(), new ItemStack[27]);
        saveAsync();

        MessageUtil.sendFeature(owner, plugin.getTeamConfig(), "team-created",
                "{team}", team.displayName());
        broadcastTeam(team, "team-created-broadcast", "player", owner.getName(), "team", team.displayName());
        return true;
    }

    public boolean invitePlayer(Player inviter, UUID targetUuid) {
        Optional<Team> teamOpt = getTeamByMember(inviter.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(inviter.getUniqueId())) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        if (team.members().size() >= maxMembers()) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "team-full", "{max}", String.valueOf(maxMembers()));
            return false;
        }
        if (targetUuid.equals(inviter.getUniqueId())) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "invite-self");
            return false;
        }
        if (isInTeam(targetUuid)) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "invite-already-member");
            return false;
        }
        if (findInvite(targetUuid, team.id()).isPresent()) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "invite-already-sent");
            return false;
        }

        Player target = Bukkit.getPlayer(targetUuid);
        if (target != null && plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(target, "team-invites", true)) {
            MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "offline");
            return false;
        }

        TeamInvite invite = new TeamInvite(team.id(), targetUuid, inviter.getUniqueId(), System.currentTimeMillis());
        invitesByTarget.computeIfAbsent(targetUuid, ignored -> new ArrayList<>()).add(invite);
        saveAsync();

        String targetName = resolveName(targetUuid);
        MessageUtil.sendFeature(inviter, plugin.getTeamConfig(), "invite-sent",
                "{player}", targetName, "{team}", team.displayName());

        if (target != null) {
            MessageUtil.sendFeature(target, plugin.getTeamConfig(), "invite-received",
                    "{team}", team.displayName(), "{player}", inviter.getName());
        }
        return true;
    }

    public boolean acceptInvite(Player player, String teamId) {
        Optional<TeamInvite> inviteOpt = findInvite(player.getUniqueId(), teamId);
        if (inviteOpt.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "invite-not-found");
            return false;
        }
        if (isInTeam(player.getUniqueId())) {
            removeInvite(player.getUniqueId(), teamId);
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "already-in-team");
            return false;
        }
        Optional<Team> teamOpt = getTeamById(teamId);
        if (teamOpt.isEmpty()) {
            removeInvite(player.getUniqueId(), teamId);
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "team-not-found");
            return false;
        }

        Team team = teamOpt.get();
        if (team.members().size() >= maxMembers()) {
            removeInvite(player.getUniqueId(), teamId);
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "team-full", "{max}", String.valueOf(maxMembers()));
            return false;
        }
        team.members().add(player.getUniqueId());
        teamByMember.put(player.getUniqueId(), team.id());
        removeInvite(player.getUniqueId(), teamId);
        saveAsync();

        MessageUtil.sendFeature(player, plugin.getTeamConfig(), "joined-team",
                "{team}", team.displayName());
        broadcastTeam(team, "member-joined-broadcast", player.getUniqueId(),
                "player", player.getName(), "team", team.displayName());
        return true;
    }

    public boolean declineInvite(Player player, String teamId) {
        if (removeInvite(player.getUniqueId(), teamId)) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "invite-declined");
            return true;
        }
        MessageUtil.sendFeature(player, plugin.getTeamConfig(), "invite-not-found");
        return false;
    }

    public boolean leaveTeam(Player player) {
        Optional<Team> teamOpt = getTeamByMember(player.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (team.isOwner(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "owner-cannot-leave");
            return false;
        }
        removeMember(team, player.getUniqueId());
        saveAsync();
        MessageUtil.sendFeature(player, plugin.getTeamConfig(), "left-team", "{team}", team.displayName());
        broadcastTeam(team, "member-left-broadcast", "player", player.getName(), "team", team.displayName());
        return true;
    }

    public boolean disbandTeam(Player owner) {
        Optional<Team> teamOpt = getTeamByMember(owner.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(owner, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(owner.getUniqueId())) {
            MessageUtil.sendFeature(owner, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        deleteTeam(team);
        MessageUtil.sendFeature(owner, plugin.getTeamConfig(), "team-disbanded", "{team}", team.displayName());
        return true;
    }

    public boolean kickMember(Player actor, UUID targetUuid) {
        Optional<Team> teamOpt = getTeamByMember(actor.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(actor.getUniqueId())) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        if (!team.isMember(targetUuid) || team.isOwner(targetUuid)) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "kick-invalid");
            return false;
        }
        removeMember(team, targetUuid);
        saveAsync();
        String targetName = resolveName(targetUuid);
        MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "member-kicked",
                "{player}", targetName);
        Player target = Bukkit.getPlayer(targetUuid);
        if (target != null) {
            MessageUtil.sendFeature(target, plugin.getTeamConfig(), "kicked-from-team",
                    "{team}", team.displayName());
        }
        broadcastTeam(team, "member-kicked-broadcast", "player", targetName, "team", team.displayName());
        return true;
    }

    public boolean transferOwner(Player actor, UUID newOwnerUuid) {
        Optional<Team> teamOpt = getTeamByMember(actor.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(actor.getUniqueId())) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        if (!team.isMember(newOwnerUuid) || team.isOwner(newOwnerUuid)) {
            MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "transfer-invalid");
            return false;
        }
        team.setOwnerUuid(newOwnerUuid);
        saveAsync();
        String newOwnerName = resolveName(newOwnerUuid);
        MessageUtil.sendFeature(actor, plugin.getTeamConfig(), "owner-transferred",
                "{player}", newOwnerName);
        broadcastTeam(team, "owner-transferred-broadcast", "player", newOwnerName, "team", team.displayName());
        return true;
    }

    public boolean setHome(Player player) {
        Optional<Team> teamOpt = getTeamByMember(player.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        team.setHome(TeamHome.fromLocation(player.getLocation()));
        saveAsync();
        MessageUtil.sendFeature(player, plugin.getTeamConfig(), "home-set", "{team}", team.displayName());
        return true;
    }

    public boolean setPvp(Player player, boolean enabled) {
        Optional<Team> teamOpt = getTeamByMember(player.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-in-team");
            return false;
        }
        Team team = teamOpt.get();
        if (!team.isOwner(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "not-owner");
            return false;
        }
        team.setPvpEnabled(enabled);
        saveAsync();
        MessageUtil.sendSettingToggle(player, plugin.getTeamConfig().getString("prefix", "&#55AAFF&lTEAM &#888888▶"),
                enabled, plugin.getTeamConfig(), enabled ? "pvp-enabled" : "pvp-disabled", "Team PvP");
        return true;
    }

    public void sendTeamChat(Player sender, String message) {
        Optional<Team> teamOpt = getTeamByMember(sender.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(sender, plugin.getTeamConfig(), "not-in-team");
            return;
        }
        Team team = teamOpt.get();
        FileConfiguration config = plugin.getTeamConfig();
        String format = config.getString("chat.format", "{prefix} &f{player}&7: &f{message}")
                .replace("{prefix}", config.getString("chat.prefix", "&#55AAFF&lTEAM &#888888▶"))
                .replace("{team}", team.displayName())
                .replace("{player}", sender.getName())
                .replace("{message}", message);
        var component = net.rarsmp.rarutils.util.TextUtil.parse(format);
        for (UUID memberUuid : team.members()) {
            Player member = Bukkit.getPlayer(memberUuid);
            if (member != null) {
                member.sendMessage(component);
            }
        }
    }

    public ItemStack[] getEnderChest(String teamId) {
        return enderChests.computeIfAbsent(teamId, ignored -> new ItemStack[27]).clone();
    }

    public void saveEnderChest(String teamId, ItemStack[] contents) {
        ItemStack[] copy = new ItemStack[27];
        for (int i = 0; i < 27; i++) {
            ItemStack item = contents != null && i < contents.length ? contents[i] : null;
            copy[i] = item != null ? item.clone() : null;
        }
        enderChests.put(teamId, copy);
        saveAsync();
    }

    public boolean canTeamDamage(UUID attacker, UUID victim) {
        Optional<Team> attackerTeam = getTeamByMember(attacker);
        Optional<Team> victimTeam = getTeamByMember(victim);
        if (attackerTeam.isEmpty() || victimTeam.isEmpty()) {
            return true;
        }
        if (!attackerTeam.get().id().equals(victimTeam.get().id())) {
            return true;
        }
        return attackerTeam.get().pvpEnabled();
    }

    public List<UUID> sortedMembers(Team team, TeamSort sort, String search) {
        List<UUID> members = new ArrayList<>(team.members());
        String needle = search == null ? "" : search.toLowerCase(Locale.ROOT);

        members.removeIf(uuid -> {
            if (needle.isBlank()) {
                return false;
            }
            String name = resolveName(uuid).toLowerCase(Locale.ROOT);
            return !name.contains(needle);
        });

        Comparator<UUID> comparator = switch (sort) {
            case NAME_A_TO_Z -> Comparator.comparing(uuid -> resolveName(uuid).toLowerCase(Locale.ROOT));
            case NAME_Z_TO_A -> Comparator.comparing((UUID uuid) -> resolveName(uuid).toLowerCase(Locale.ROOT)).reversed();
            case ONLINE_FIRST -> Comparator
                    .comparing((UUID uuid) -> Bukkit.getPlayer(uuid) != null).reversed()
                    .thenComparing(uuid -> resolveName(uuid).toLowerCase(Locale.ROOT));
        };
        members.sort(comparator);
        return members;
    }

    public int memberPageCount(Team team, TeamSort sort, String search, int pageSize) {
        List<UUID> others = otherMembers(team, sort, search);
        if (others.size() + 1 <= pageSize) {
            return 1;
        }
        return 1 + (int) Math.ceil((others.size() - (pageSize - 1)) / (double) pageSize);
    }

    public List<UUID> membersForGuiPage(Team team, TeamSort sort, String search, int page, int pageSize) {
        UUID owner = team.ownerUuid();
        List<UUID> others = otherMembers(team, sort, search);
        if (page <= 0) {
            List<UUID> firstPage = new ArrayList<>(Math.min(pageSize, others.size() + 1));
            firstPage.add(owner);
            int othersOnFirstPage = Math.max(0, pageSize - 1);
            for (int i = 0; i < Math.min(othersOnFirstPage, others.size()); i++) {
                firstPage.add(others.get(i));
            }
            return firstPage;
        }
        int skip = (pageSize - 1) + (page - 1) * pageSize;
        if (skip >= others.size()) {
            return List.of();
        }
        int end = Math.min(skip + pageSize, others.size());
        return new ArrayList<>(others.subList(skip, end));
    }

    private List<UUID> otherMembers(Team team, TeamSort sort, String search) {
        List<UUID> members = sortedMembers(team, sort, search);
        members.remove(team.ownerUuid());
        return members;
    }

    public String resolveName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        String spoofName = SpoofPlayerUtil.name(plugin, uuid);
        if (spoofName != null) {
            return spoofName;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        return offline.getName() != null ? offline.getName() : uuid.toString().substring(0, 8);
    }

    private void removeMember(Team team, UUID uuid) {
        team.members().remove(uuid);
        teamByMember.remove(uuid);
        if (team.members().isEmpty()) {
            deleteTeam(team);
        }
    }

    private void deleteTeam(Team team) {
        for (UUID member : team.memberSnapshot()) {
            teamByMember.remove(member);
            invitesByTarget.values().forEach(list -> list.removeIf(invite -> invite.teamId().equals(team.id())));
        }
        invitesByTarget.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        teamsById.remove(team.id());
        enderChests.remove(team.id());
        saveAsync();
    }

    private boolean removeInvite(UUID targetUuid, String teamId) {
        List<TeamInvite> invites = invitesByTarget.get(targetUuid);
        if (invites == null) {
            return false;
        }
        boolean removed = invites.removeIf(invite -> invite.teamId().equalsIgnoreCase(teamId));
        if (invites.isEmpty()) {
            invitesByTarget.remove(targetUuid);
        }
        if (removed) {
            saveAsync();
        }
        return removed;
    }

    private void broadcastTeam(Team team, String messageKey, String... replacements) {
        broadcastTeam(team, messageKey, null, replacements);
    }

    private void broadcastTeam(Team team, String messageKey, UUID excludeUuid, String... replacements) {
        FileConfiguration config = plugin.getTeamConfig();
        org.bukkit.configuration.ConfigurationSection section =
                config.getConfigurationSection("messages." + messageKey);
        if (section == null) {
            return;
        }
        String body = section.getString("message", "");
        if (body.isBlank()) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            String key = replacements[i];
            if (!key.startsWith("{")) {
                key = "{" + key + "}";
            }
            body = body.replace(key, replacements[i + 1]);
        }
        String formatted = MessageUtil.normalizeChatColors(
                MessageUtil.format(prefix, body), messageKey);
        var component = TextUtil.parse(formatted);
        for (UUID memberUuid : team.members()) {
            if (excludeUuid != null && excludeUuid.equals(memberUuid)) {
                continue;
            }
            Player member = Bukkit.getPlayer(memberUuid);
            if (member != null) {
                member.sendMessage(component);
            }
        }
    }

    private Team deserializeTeam(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        try {
            UUID owner = UUID.fromString(section.getString("owner"));
            LinkedHashSet<UUID> members = new LinkedHashSet<>();
            for (String raw : section.getStringList("members")) {
                members.add(UUID.fromString(raw));
            }
            if (!members.contains(owner)) {
                members.add(owner);
            }
            TeamHome home = null;
            ConfigurationSection homeSection = section.getConfigurationSection("home");
            if (homeSection != null && homeSection.getString("world") != null) {
                home = new TeamHome(
                        homeSection.getString("world"),
                        homeSection.getDouble("x"),
                        homeSection.getDouble("y"),
                        homeSection.getDouble("z"),
                        (float) homeSection.getDouble("yaw"),
                        (float) homeSection.getDouble("pitch")
                );
            }
            return new Team(
                    id,
                    section.getString("display-name", id),
                    owner,
                    members,
                    section.getBoolean("pvp", false),
                    home
            );
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void serializeTeam(ConfigurationSection section, Team team) {
        section.set("display-name", team.displayName());
        section.set("owner", team.ownerUuid().toString());
        section.set("members", team.members().stream().map(UUID::toString).toList());
        section.set("pvp", team.pvpEnabled());
        if (team.home() != null) {
            ConfigurationSection home = section.createSection("home");
            home.set("world", team.home().world());
            home.set("x", team.home().x());
            home.set("y", team.home().y());
            home.set("z", team.home().z());
            home.set("yaw", team.home().yaw());
            home.set("pitch", team.home().pitch());
        }
    }

    private TeamInvite deserializeInvite(Map<?, ?> raw) {
        try {
            return new TeamInvite(
                    String.valueOf(raw.get("team-id")).toLowerCase(Locale.ROOT),
                    UUID.fromString(String.valueOf(raw.get("target"))),
                    UUID.fromString(String.valueOf(raw.get("inviter"))),
                    Long.parseLong(String.valueOf(raw.get("created-at")))
            );
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private Map<String, Object> serializeInvite(TeamInvite invite) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("team-id", invite.teamId());
        map.put("target", invite.targetUuid().toString());
        map.put("inviter", invite.inviterUuid().toString());
        map.put("created-at", invite.createdAt());
        return map;
    }

    private int maxMembers() {
        return plugin.getTeamConfig().getInt("settings.max-members", 10);
    }

    public record NameValidation(boolean valid, String displayName, String id, String messageKey) {
        static NameValidation valid(String displayName, String id) {
            return new NameValidation(true, displayName, id, "");
        }

        static NameValidation invalid(String messageKey) {
            return new NameValidation(false, "", "", messageKey);
        }
    }
}
