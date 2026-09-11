package net.rarsmp.rarutils.team;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class TeamGuiService {

    private final RarUtils plugin;

    public TeamGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openMenu(Player player) {
        TeamService service = plugin.getTeamService();
        if (service.isInTeam(player.getUniqueId())) {
            service.getTeamByMember(player.getUniqueId()).ifPresent(team ->
                    openMain(player, team.id(), 0, TeamSort.NAME_A_TO_Z, ""));
        } else {
            openNoTeam(player);
        }
    }

    public void openNoTeam(Player player) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamHolder holder = new TeamHolder(TeamHolder.View.NO_TEAM);
        Inventory inventory = Bukkit.createInventory(holder, 27,
                TextUtil.parseGuiTitle(config.getString("gui.no-team.title", "&8Teams")));
        holder.bind(inventory);

        inventory.setItem(config.getInt("gui.no-team.create-slot", 15),
                controlItem(config, "gui.no-team.create"));
        inventory.setItem(config.getInt("gui.no-team.invites-slot", 11),
                controlItem(config, "gui.no-team.invites"));

        player.openInventory(inventory);
    }

    public void openInvites(Player player, int page) {
        openInvites(player, page, TeamHolder.InviteScope.RECEIVED);
    }

    public void openInvites(Player player, int page, TeamHolder.InviteScope scope) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();
        List<TeamInvite> invites = scope == TeamHolder.InviteScope.OUTGOING
                ? service.getTeamByMember(player.getUniqueId())
                .map(team -> service.getOutgoingInvites(team.id()))
                .orElse(List.of())
                : service.getInvitesFor(player.getUniqueId());

        int pageSize = config.getInt("gui.invites.content-slots", 36);
        int totalPages = Math.max(1, (invites.size() + pageSize - 1) / pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * pageSize;
        int end = Math.min(start + pageSize, invites.size());

        String titleKey = scope == TeamHolder.InviteScope.OUTGOING
                ? "gui.invites.outgoing-title"
                : "gui.invites.title";
        String titleRaw = config.getString(titleKey, "&8Team Invites {page}/{pages}")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        TeamHolder holder = new TeamHolder(TeamHolder.View.INVITES, "", safePage, TeamSort.NAME_A_TO_Z, "",
                null, scope, null, null, null);
        Inventory inventory = Bukkit.createInventory(holder, 45, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        for (int i = start; i < end; i++) {
            TeamInvite invite = invites.get(i);
            inventory.setItem(i - start, inviteHead(config, invite, scope));
        }

        putInviteControls(inventory, config, safePage, totalPages);
        player.openInventory(inventory);
    }

    public void openInviteConfirm(Player player, String teamId) {
        FileConfiguration config = plugin.getTeamConfig();
        Optional<Team> teamOpt = plugin.getTeamService().getTeamById(teamId);
        String teamName = teamOpt.map(Team::displayName).orElse(teamId);

        TeamHolder holder = new TeamHolder(TeamHolder.View.INVITE_CONFIRM, teamId, 0, TeamSort.NAME_A_TO_Z, "",
                null, TeamHolder.InviteScope.RECEIVED, TeamHolder.ConfirmAction.ACCEPT_INVITE, null, null);
        String titleRaw = config.getString("gui.invite-confirm.title", "&8Join {team}?")
                .replace("{team}", teamName);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        Map<String, String> placeholders = Map.of("{team}", teamName);
        inventory.setItem(config.getInt("gui.confirm.cancel-slot", 11),
                confirmItem(config, "gui.confirm.cancel", placeholders));
        inventory.setItem(config.getInt("gui.confirm.confirm-slot", 15),
                confirmItem(config, "gui.confirm.confirm", placeholders));

        player.openInventory(inventory);
    }

    public void openMain(Player player, String teamId, int page, TeamSort sort, String search) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();
        Optional<Team> teamOpt = service.getTeamById(teamId);
        if (teamOpt.isEmpty()) {
            openNoTeam(player);
            return;
        }
        Team team = teamOpt.get();
        if (!team.isMember(player.getUniqueId())) {
            openNoTeam(player);
            return;
        }

        int pageSize = config.getInt("gui.main.content-slots", 45);
        List<UUID> pageMembers = service.membersForGuiPage(team, sort, search, page, pageSize);
        int totalPages = service.memberPageCount(team, sort, search, pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        if (safePage != page) {
            pageMembers = service.membersForGuiPage(team, sort, search, safePage, pageSize);
        }

        String titleRaw = config.getString("gui.main.title", "&8Team");

        TeamHolder holder = new TeamHolder(TeamHolder.View.MAIN, teamId, safePage, sort, search,
                null, TeamHolder.InviteScope.RECEIVED, null, null, null);
        Inventory inventory = Bukkit.createInventory(holder, 54, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        for (int i = 0; i < pageMembers.size() && i < pageSize; i++) {
            inventory.setItem(i, memberHead(config, service, team, pageMembers.get(i)));
        }

        putMainControls(inventory, config, team, sort, search);
        player.openInventory(inventory);
    }

    public void openMemberEdit(Player player, String teamId, UUID targetMember) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();
        String targetName = service.resolveName(targetMember);

        TeamHolder holder = new TeamHolder(TeamHolder.View.MEMBER_EDIT, teamId, 0, TeamSort.NAME_A_TO_Z, "",
                targetMember, TeamHolder.InviteScope.RECEIVED, null, null, null);
        String titleRaw = config.getString("gui.member-edit.title", "&8Edit {player}")
                .replace("{player}", targetName);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        Map<String, String> placeholders = Map.of("{player}", targetName);
        inventory.setItem(config.getInt("gui.member-edit.leader-slot", 12),
                controlItem(config, "gui.member-edit.leader", placeholders));
        inventory.setItem(config.getInt("gui.member-edit.kick-slot", 14),
                controlItem(config, "gui.member-edit.kick", placeholders));
        inventory.setItem(config.getInt("gui.member-edit.back-slot", 18),
                controlItem(config, "gui.member-edit.back", placeholders));

        player.openInventory(inventory);
    }

    public void openConfirm(Player player, TeamHolder.ConfirmAction action, String teamId, UUID targetMember) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();

        if ((action == TeamHolder.ConfirmAction.DISBAND || action == TeamHolder.ConfirmAction.DELETE)
                && !service.isInTeam(player.getUniqueId())) {
            SoundUtil.play(player, config, "fail");
            MessageUtil.sendFeature(player, config, "not-in-team");
            return;
        }

        Optional<Team> teamOpt = service.getTeamById(teamId);
        if (teamOpt.isEmpty() && action != TeamHolder.ConfirmAction.ACCEPT_INVITE) {
            SoundUtil.play(player, config, "fail");
            MessageUtil.sendFeature(player, config, "not-in-team");
            return;
        }

        String teamName = teamOpt.map(Team::displayName).orElse(teamId);
        String targetName = targetMember != null ? service.resolveName(targetMember) : "";

        TeamHolder holder = new TeamHolder(TeamHolder.View.CONFIRM, teamId, 0, TeamSort.NAME_A_TO_Z, "",
                targetMember, TeamHolder.InviteScope.RECEIVED, action, null, null);
        String titleKey = "gui.confirm.titles." + action.name().toLowerCase();
        String titleRaw = config.getString(titleKey, "&8Confirm")
                .replace("{team}", teamName)
                .replace("{player}", targetName);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        Map<String, String> placeholders = Map.of("{team}", teamName, "{player}", targetName);
        inventory.setItem(config.getInt("gui.confirm.info-slot", 13),
                confirmInfoItem(config, teamOpt.orElse(null), placeholders));
        inventory.setItem(config.getInt("gui.confirm.cancel-slot", 11),
                confirmItem(config, "gui.confirm.cancel", placeholders));
        inventory.setItem(config.getInt("gui.confirm.confirm-slot", 15),
                confirmItem(config, "gui.confirm.confirm", placeholders));

        player.openInventory(inventory);
    }

    public void openEnderChest(Player player, String teamId) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();
        Optional<Team> teamOpt = service.getTeamById(teamId);
        if (teamOpt.isEmpty() || !teamOpt.get().isMember(player.getUniqueId())) {
            MessageUtil.sendFeature(player, config, "not-in-team");
            return;
        }
        Team team = teamOpt.get();
        TeamHolder holder = new TeamHolder(TeamHolder.View.ENDERCHEST, teamId, 0, TeamSort.NAME_A_TO_Z, "",
                null, TeamHolder.InviteScope.RECEIVED, null, null, null);
        String titleRaw = config.getString("gui.enderchest.title", "&8{team} Ender Chest")
                .replace("{team}", team.displayName());
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        ItemStack[] contents = service.getEnderChest(teamId);
        for (int i = 0; i < 27; i++) {
            ItemStack item = contents[i];
            if (item != null) {
                inventory.setItem(i, item.clone());
            }
        }

        player.openInventory(inventory);
    }

    public void openAdmin(Player viewer, UUID targetUuid, String targetName) {
        FileConfiguration config = plugin.getTeamConfig();
        TeamService service = plugin.getTeamService();
        Optional<Team> teamOpt = service.getTeamByMember(targetUuid);
        String teamName = teamOpt.map(Team::displayName).orElse(config.getString("defaults.no-team", "None"));
        String teamId = teamOpt.map(Team::id).orElse("");

        TeamHolder holder = new TeamHolder(TeamHolder.View.ADMIN, teamId, 0, TeamSort.NAME_A_TO_Z, "",
                null, TeamHolder.InviteScope.RECEIVED, null, targetUuid, targetName);
        String titleRaw = config.getString("gui.admin.title", "&8Team: {player}")
                .replace("{player}", targetName);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        Map<String, String> placeholders = Map.of(
                "{player}", targetName,
                "{team}", teamName,
                "{members}", teamOpt.map(t -> String.valueOf(t.members().size())).orElse("0"),
                "{owner}", teamOpt.map(t -> service.resolveName(t.ownerUuid())).orElse("—"),
                "{pvp}", teamOpt.map(t -> t.pvpEnabled() ? "On" : "Off").orElse("—"),
                "{home}", teamOpt.map(t -> t.hasHome() ? "Set" : "None").orElse("None")
        );
        inventory.setItem(config.getInt("gui.admin.info-slot", 13),
                controlItem(config, "gui.admin.info", placeholders));

        viewer.openInventory(inventory);
    }

    public int noTeamCreateSlot() {
        return plugin.getTeamConfig().getInt("gui.no-team.create-slot", 15);
    }

    public int noTeamInvitesSlot() {
        return plugin.getTeamConfig().getInt("gui.no-team.invites-slot", 11);
    }

    public boolean isNoTeamDecorationSlot(int slot) {
        return false;
    }

    public int invitesPrevSlot() {
        return plugin.getTeamConfig().getInt("gui.invites.prev-slot", 39);
    }

    public int invitesCloseSlot() {
        return plugin.getTeamConfig().getInt("gui.invites.close-slot", 40);
    }

    public int invitesNextSlot() {
        return plugin.getTeamConfig().getInt("gui.invites.next-slot", 41);
    }

    public int mainSearchSlot() {
        return plugin.getTeamConfig().getInt("gui.main.search-slot", 51);
    }

    public int mainSortSlot() {
        return plugin.getTeamConfig().getInt("gui.main.sort-slot", 48);
    }

    public int mainHomeSlot() {
        return plugin.getTeamConfig().getInt("gui.main.home-slot", 50);
    }

    public int mainPvpSlot() {
        return plugin.getTeamConfig().getInt("gui.main.pvp-slot", 47);
    }

    public int mainInvitesSlot() {
        return plugin.getTeamConfig().getInt("gui.main.invites-slot", 53);
    }

    public int mainCloseSlot() {
        return plugin.getTeamConfig().getInt("gui.main.close-slot", 45);
    }

    public int mainInfoSlot() {
        return plugin.getTeamConfig().getInt("gui.main.info-slot", 49);
    }

    public int memberKickSlot() {
        return plugin.getTeamConfig().getInt("gui.member-edit.kick-slot", 14);
    }

    public int memberLeaderSlot() {
        return plugin.getTeamConfig().getInt("gui.member-edit.leader-slot", 12);
    }

    public int memberBackSlot() {
        return plugin.getTeamConfig().getInt("gui.member-edit.back-slot", 18);
    }

    public int confirmCancelSlot() {
        return plugin.getTeamConfig().getInt("gui.confirm.cancel-slot", 11);
    }

    public int confirmConfirmSlot() {
        return plugin.getTeamConfig().getInt("gui.confirm.confirm-slot", 15);
    }

    public int mainContentSlots() {
        return plugin.getTeamConfig().getInt("gui.main.content-slots", 45);
    }

    public int invitesContentSlots() {
        return plugin.getTeamConfig().getInt("gui.invites.content-slots", 36);
    }

    private void putInviteControls(Inventory inventory, FileConfiguration config, int page, int totalPages) {
        if (page > 0) {
            inventory.setItem(invitesPrevSlot(), controlItem(config, "gui.invites.previous"));
        }
        inventory.setItem(invitesCloseSlot(), GuiCloseItems.build(plugin));
        if (page + 1 < totalPages) {
            inventory.setItem(invitesNextSlot(), controlItem(config, "gui.invites.next"));
        }
    }

    private void putMainControls(Inventory inventory, FileConfiguration config, Team team, TeamSort sort, String search) {
        TeamService service = plugin.getTeamService();
        Map<String, String> placeholders = Map.of(
                "team", team.displayName(),
                "sort", sort.displayName(),
                "search", search.isBlank() ? "None" : search,
                "pvp_state", pvpStateLabel(team.pvpEnabled()),
                "home_state", homeStateLabel(team.hasHome()),
                "members", String.valueOf(team.members().size()),
                "owner", service.resolveName(team.ownerUuid()),
                "home", team.hasHome() ? "Set" : "None"
        );
        inventory.setItem(mainCloseSlot(), GuiCloseItems.build(plugin));
        inventory.setItem(mainSearchSlot(), controlItem(config, "gui.main.search", placeholders));
        inventory.setItem(mainSortSlot(), sortItem(config, sort));
        inventory.setItem(mainPvpSlot(), controlItem(config, "gui.main.pvp", placeholders));
        inventory.setItem(mainInfoSlot(), controlItem(config, "gui.main.info", placeholders));
        inventory.setItem(mainHomeSlot(), controlItem(config, "gui.main.home", placeholders));
        inventory.setItem(mainInvitesSlot(), controlItem(config, "gui.main.invites", placeholders));
    }

    private ItemStack sortItem(FileConfiguration config, TeamSort active) {
        String accent = config.getString("gui.colors.accent", "55AAFF");
        String accentTag = "&#" + accent;
        ConfigurationSection section = config.getConfigurationSection("gui.main.sort");
        Material material = Material.HOPPER;
        String name = accentTag + "&lSort Members";
        if (section != null) {
            material = Material.matchMaterial(section.getString("material", "HOPPER"));
            if (material == null) {
                material = Material.HOPPER;
            }
            name = section.getString("name", name);
        }
        List<String> lore = new ArrayList<>();
        lore.add("&8Team");
        lore.add("&7");
        lore.add(accentTag + "Settings:");
        for (TeamSort option : TeamSort.guiOptions()) {
            lore.add(TextUtil.guiSortOptionLine(accentTag, option == active, option.shortLabel()));
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle"));
        return namedItem(material, name, lore);
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (lore != null && !lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack inviteHead(FileConfiguration config, TeamInvite invite, TeamHolder.InviteScope scope) {
        TeamService service = plugin.getTeamService();
        UUID headUuid = scope == TeamHolder.InviteScope.OUTGOING ? invite.targetUuid() : invite.inviterUuid();
        String headName = service.resolveName(headUuid);
        Optional<Team> teamOpt = service.getTeamById(invite.teamId());
        String teamName = teamOpt.map(Team::displayName).orElse(invite.teamId());

        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(headUuid));
        String accent = config.getString("gui.colors.accent", "55AAFF");
        meta.displayName(TextUtil.parseGuiItemName("&#" + accent + "&l" + teamName));

        List<String> template = scope == TeamHolder.InviteScope.OUTGOING
                ? config.getStringList("gui.invites.outgoing-entry-lore")
                : config.getStringList("gui.invites.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8Invite",
                    "&7",
                    "&#FFFF00Information:",
                    "&fTeam: &7{team}",
                    "&fFrom: &7{player}",
                    "&7",
                    "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to manage"
            );
        }
        List<Component> lore = new ArrayList<>(template.size());
        for (String line : template) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{team}", teamName)
                    .replace("{player}", headName)
                    .replace("{accent}", accent)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack memberHead(FileConfiguration config, TeamService service, Team team, UUID memberUuid) {
        String name = service.resolveName(memberUuid);
        boolean online = Bukkit.getPlayer(memberUuid) != null;
        String accent = config.getString("gui.colors.accent", "55AAFF");
        String statusColor = online
                ? config.getString("gui.colors.online", "55FF55")
                : config.getString("gui.colors.offline", "FF0000");

        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(memberUuid));
        String prefix = team.isOwner(memberUuid) ? config.getString("gui.main.owner-prefix", "&#FFD700★ ") : "";
        meta.displayName(TextUtil.parseGuiItemName(prefix + "&#" + accent + "&l" + name));

        List<String> template = config.getStringList("gui.main.member-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8Member",
                    "&7",
                    "&fPlayer: &#{status_color}● &f{player}",
                    "&7",
                    "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to edit"
            );
        }
        List<Component> lore = new ArrayList<>(template.size());
        for (String line : template) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{player}", name)
                    .replace("{status_color}", statusColor)
                    .replace("{accent}", accent)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack controlItem(FileConfiguration config, String path) {
        return controlItem(config, path, Map.of());
    }

    private ItemStack controlItem(FileConfiguration config, String path, Map<String, String> placeholders) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            return new ItemStack(Material.PAPER);
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String accent = config.getString("gui.colors.accent", "55AAFF");
        meta.displayName(TextUtil.parseGuiItemName(apply(section.getString("name", "&fControl"), placeholders, accent)));
        List<Component> lore = new ArrayList<>();
        for (String line : section.getStringList("lore")) {
            lore.add(TextUtil.parseGuiLore(apply(line, placeholders, accent)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack confirmItem(FileConfiguration config, String path, Map<String, String> placeholders) {
        return controlItem(config, path, placeholders);
    }

    private ItemStack confirmInfoItem(FileConfiguration config, Team team, Map<String, String> placeholders) {
        ConfigurationSection section = config.getConfigurationSection("gui.confirm.info");
        Material material = Material.BOOK;
        String name = "&#55AAFF&l{team}";
        List<String> lore = List.of(
                "&8Team",
                "&7",
                "&#55AAFFInformation:",
                "&fTeam: &#55AAFF{team}",
                "&fMembers: &7{members}",
                "&fOwner: &7{owner}"
        );
        if (section != null) {
            material = Material.matchMaterial(section.getString("material", "BOOK"));
            if (material == null) {
                material = Material.BOOK;
            }
            name = section.getString("name", name);
            if (!section.getStringList("lore").isEmpty()) {
                lore = section.getStringList("lore");
            }
        }
        String accent = config.getString("gui.colors.accent", "55AAFF");
        Map<String, String> resolved = new HashMap<>(placeholders);
        if (team != null) {
            resolved.put("{members}", String.valueOf(team.members().size()));
            resolved.put("{owner}", plugin.getTeamService().resolveName(team.ownerUuid()));
        } else {
            resolved.put("{members}", "0");
            resolved.put("{owner}", "—");
        }
        resolved.put("{accent}", accent);
        return namedItem(material, apply(name, resolved, accent), lore.stream()
                .map(line -> apply(line, resolved, accent))
                .toList());
    }

    private String apply(String input, Map<String, String> placeholders, String accent) {
        String result = input.replace("{accent}", accent);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("{") && key.endsWith("}")) {
                result = result.replace(key, entry.getValue());
            } else {
                result = result.replace("{" + key + "}", entry.getValue());
            }
        }
        return result;
    }

    private String pvpStateLabel(boolean enabled) {
        return enabled ? "&#55FF55ON" : "&#FF0000OFF";
    }

    private String homeStateLabel(boolean hasHome) {
        return hasHome ? "&#55FF55Set" : "&#FF0000Not set";
    }
}
