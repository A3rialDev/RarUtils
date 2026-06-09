package net.rarsmp.rarutils;



import net.rarsmp.rarutils.command.AdminChatCommand;
import net.rarsmp.rarutils.command.AdminCommand;
import net.rarsmp.rarutils.command.AdminSettingsCommand;
import net.rarsmp.rarutils.command.AltsCommand;
import net.rarsmp.rarutils.command.ChatHistoryCommand;
import net.rarsmp.rarutils.command.ChatMonitorCommand;

import net.rarsmp.rarutils.command.ColorTestCommand;

import net.rarsmp.rarutils.command.CreativeCommand;

import net.rarsmp.rarutils.command.GamemodeCommand;

import net.rarsmp.rarutils.command.RtpCommand;
import net.rarsmp.rarutils.command.SpawnCommand;

import net.rarsmp.rarutils.command.RarCommand;

import net.rarsmp.rarutils.command.RarUtilsReloadCommand;

import net.rarsmp.rarutils.command.SettingsCommand;

import net.rarsmp.rarutils.command.StaffChatCommand;
import net.rarsmp.rarutils.command.StaffHistoryCommand;
import net.rarsmp.rarutils.command.DevModeCommand;
import net.rarsmp.rarutils.command.DevSettingsCommand;
import net.rarsmp.rarutils.command.StaffSettingsCommand;

import net.rarsmp.rarutils.command.SpectatorCommand;
import net.rarsmp.rarutils.command.SurvivalCommand;

import net.rarsmp.rarutils.command.GtpCommand;
import net.rarsmp.rarutils.command.PingCommand;
import net.rarsmp.rarutils.command.OfflineTeleportCommand;
import net.rarsmp.rarutils.command.TeleportCommand;
import net.rarsmp.rarutils.command.TpAutoCommand;
import net.rarsmp.rarutils.command.VanishCommand;

import net.rarsmp.rarutils.economy.EconomyJoinListener;
import net.rarsmp.rarutils.economy.EconomyRepository;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.economy.SellGuiListener;
import net.rarsmp.rarutils.economy.SellGuiService;
import net.rarsmp.rarutils.economy.command.MoneyCommand;
import net.rarsmp.rarutils.economy.command.PayCommand;
import net.rarsmp.rarutils.economy.EconomyHistoryGuiService;
import net.rarsmp.rarutils.economy.EconomyHistoryListener;
import net.rarsmp.rarutils.economy.EconomyHistoryService;
import net.rarsmp.rarutils.economy.command.EcoCommand;
import net.rarsmp.rarutils.economy.command.MoneyHistoryCommand;
import net.rarsmp.rarutils.economy.SellPriceService;
import net.rarsmp.rarutils.economy.ItemWorthService;
import net.rarsmp.rarutils.economy.WorthGuiService;
import net.rarsmp.rarutils.economy.WorthListener;
import net.rarsmp.rarutils.economy.command.SellCommand;
import net.rarsmp.rarutils.economy.command.WorthCommand;
import net.rarsmp.rarutils.integration.NameTagHandle;
import net.rarsmp.rarutils.integration.NameTagLoader;
import net.rarsmp.rarutils.crate.CrateSystem;
import net.rarsmp.rarutils.security.AntiDupeListener;
import net.rarsmp.rarutils.security.EntityLimiterListener;
import net.rarsmp.rarutils.security.ObfuscationService;
import net.rarsmp.rarutils.security.RedstoneLimiterListener;
import net.rarsmp.rarutils.security.SecurityMoveListener;
import net.rarsmp.rarutils.security.SecurityProtectionListener;
import net.rarsmp.rarutils.security.SpawnPlayerDecoyListener;
import net.rarsmp.rarutils.security.SpawnPlayerDecoyService;
import net.rarsmp.rarutils.security.SpawnStashService;
import net.rarsmp.rarutils.security.command.SpawnPlayerCommand;
import net.rarsmp.rarutils.security.command.SpawnStashCommand;
import net.rarsmp.rarutils.security.command.UnspawnPlayerCommand;
import net.rarsmp.rarutils.security.command.UnspawnStashCommand;
import net.rarsmp.rarutils.crossserver.CrossServerBorderListener;
import net.rarsmp.rarutils.crossserver.CrossServerJoinListener;
import net.rarsmp.rarutils.crossserver.CrossServerLoginListener;
import net.rarsmp.rarutils.crossserver.CrossServerParticleTask;
import net.rarsmp.rarutils.crossserver.CrossServerService;
import net.rarsmp.rarutils.crossserver.CrossServerSessionListener;
import net.rarsmp.rarutils.crossserver.CrossServerSessionService;
import net.rarsmp.rarutils.crossserver.CrossRegionChatService;
import net.rarsmp.rarutils.crossserver.CrossServerRtpService;
import net.rarsmp.rarutils.crossserver.ServerDisplayNameService;
import net.rarsmp.rarutils.crossserver.ServerStatusMonitorService;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.command.HideChatCommand;
import net.rarsmp.rarutils.command.ToggleMsgCommand;
import net.rarsmp.rarutils.command.ServerStatusDismissCommand;
import net.rarsmp.rarutils.crossserver.command.TpBorderCommand;
import net.rarsmp.rarutils.crate.ScheduledKeyAllService;
import net.rarsmp.rarutils.hook.RarUtilsPlaceholderExpansion;
import net.rarsmp.rarutils.social.PlayerPresenceListener;
import net.rarsmp.rarutils.social.PlayerPresenceService;
import net.rarsmp.rarutils.social.PrivateMessageService;
import net.rarsmp.rarutils.social.command.BlockCommand;
import net.rarsmp.rarutils.social.command.FindPlayerCommand;
import net.rarsmp.rarutils.social.command.MsgCommand;
import net.rarsmp.rarutils.social.command.ReplyCommand;
import net.rarsmp.rarutils.social.command.UnblockCommand;
import net.rarsmp.rarutils.social.command.WhereAmICommand;
import net.rarsmp.rarutils.spawner.SpawnerBlockListener;
import net.rarsmp.rarutils.spawner.SpawnerGuiListener;
import net.rarsmp.rarutils.spawner.SpawnerGuiService;
import net.rarsmp.rarutils.spawner.SpawnerService;
import net.rarsmp.rarutils.spawner.command.ClearSpawnersCommand;
import net.rarsmp.rarutils.spawner.command.SpawnersCommand;
import net.rarsmp.rarutils.shop.ShopGuiService;
import net.rarsmp.rarutils.shop.command.ShopCommand;
import net.rarsmp.rarutils.shop.ShopGuiListener;
import net.rarsmp.rarutils.guide.GuideGuiService;
import net.rarsmp.rarutils.guide.GuideGuiListener;
import net.rarsmp.rarutils.guide.command.GuideCommand;
import net.rarsmp.rarutils.coinflip.CoinflipService;
import net.rarsmp.rarutils.coinflip.CoinflipGuiService;
import net.rarsmp.rarutils.coinflip.CoinflipGuiListener;
import net.rarsmp.rarutils.coinflip.command.CoinflipCommand;
import net.rarsmp.rarutils.stats.LeaderboardGuiService;
import net.rarsmp.rarutils.stats.PlayerStatsListener;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import net.rarsmp.rarutils.stats.StatsGuiListener;
import net.rarsmp.rarutils.stats.StatsGuiService;
import net.rarsmp.rarutils.stats.command.LeaderboardsCommand;
import net.rarsmp.rarutils.stats.command.StatsCommand;
import net.rarsmp.rarutils.shardshop.AfkGuiListener;
import net.rarsmp.rarutils.shardshop.AfkGuiService;
import net.rarsmp.rarutils.shardshop.AfkRewardService;
import net.rarsmp.rarutils.shardshop.AfkTeleportService;
import net.rarsmp.rarutils.shardshop.AfkZoneListener;
import net.rarsmp.rarutils.shardshop.AfkZoneService;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.shardshop.ShardshopRepository;
import net.rarsmp.rarutils.shardshop.WorldGuardAfkHook;
import net.rarsmp.rarutils.shardshop.command.AfkCommand;
import net.rarsmp.rarutils.shardshop.command.SetAfkCommand;
import net.rarsmp.rarutils.shardshop.command.UnsetAfkCommand;
import net.rarsmp.rarutils.shardshop.command.ShardsCommand;
import net.rarsmp.rarutils.invsee.InventorySnapshotService;
import net.rarsmp.rarutils.invsee.InvRollbackGuiService;
import net.rarsmp.rarutils.invsee.InvSeeGuiService;
import net.rarsmp.rarutils.invsee.InvSeeHolder;
import net.rarsmp.rarutils.invsee.InvRollbackHolder;
import net.rarsmp.rarutils.invsee.InvSeeListener;
import net.rarsmp.rarutils.invsee.PlayerInventoryLayout;
import net.rarsmp.rarutils.invsee.command.InvRollbackCommand;
import net.rarsmp.rarutils.invsee.command.InvSeeCommand;
import net.rarsmp.rarutils.punish.PunishMessageService;
import net.rarsmp.rarutils.punish.PunishPresetManager;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.PunishmentListener;
import net.rarsmp.rarutils.punish.PunishmentManager;
import net.rarsmp.rarutils.punish.command.BanHistoryCommand;
import net.rarsmp.rarutils.punish.command.BanListCommand;
import net.rarsmp.rarutils.punish.command.CheckPunishCommand;
import net.rarsmp.rarutils.punish.command.DirectPunishCommand;
import net.rarsmp.rarutils.punish.command.KickAllCommand;
import net.rarsmp.rarutils.punish.command.PunishCommand;
import net.rarsmp.rarutils.punish.command.PunishmentsCommand;
import net.rarsmp.rarutils.punish.command.UnpunishCommand;

import net.rarsmp.rarutils.features.FeatureManager;

import net.rarsmp.rarutils.gui.AdminSettingsGuiService;
import net.rarsmp.rarutils.gui.ChatHistoryGuiService;
import net.rarsmp.rarutils.gui.ChatMonitorGuiService;
import net.rarsmp.rarutils.gui.GuiService;
import net.rarsmp.rarutils.gui.RtpGuiService;
import net.rarsmp.rarutils.gui.SpawnGuiService;

import net.rarsmp.rarutils.gui.SettingsGuiService;

import net.rarsmp.rarutils.gui.StaffHistoryGuiService;
import net.rarsmp.rarutils.gui.DevSettingsGuiService;
import net.rarsmp.rarutils.gui.StaffSettingsGuiService;

import net.rarsmp.rarutils.listener.AdminSettingsListener;
import net.rarsmp.rarutils.listener.ChatFilterListener;
import net.rarsmp.rarutils.listener.ChatHistoryListener;
import net.rarsmp.rarutils.listener.ChatMonitorListener;
import net.rarsmp.rarutils.listener.CombatListener;
import net.rarsmp.rarutils.listener.CommandCooldownListener;
import net.rarsmp.rarutils.listener.CommandBlockerListener;

import net.rarsmp.rarutils.listener.GuiProtectionListener;
import net.rarsmp.rarutils.listener.ClientJoinListener;
import net.rarsmp.rarutils.listener.DeathMessageListener;
import net.rarsmp.rarutils.listener.DeathScreenEnforcer;
import net.rarsmp.rarutils.listener.GuiListener;
import net.rarsmp.rarutils.listener.TeleportMoveListener;
import net.rarsmp.rarutils.listener.RtpGuiListener;
import net.rarsmp.rarutils.listener.RtpWorldBlockerListener;
import net.rarsmp.rarutils.listener.SpawnGuiListener;

import net.rarsmp.rarutils.home.HomeGuiListener;
import net.rarsmp.rarutils.home.HomeGuiService;
import net.rarsmp.rarutils.home.HomeRepository;
import net.rarsmp.rarutils.home.HomeService;
import net.rarsmp.rarutils.home.HomeTeleportService;
import net.rarsmp.rarutils.home.command.DelHomeCommand;
import net.rarsmp.rarutils.home.command.HadminCommand;
import net.rarsmp.rarutils.home.command.HomeCommand;
import net.rarsmp.rarutils.home.command.HomesCommand;
import net.rarsmp.rarutils.home.command.SetHomeCommand;

import net.rarsmp.rarutils.tpa.TpaGuiListener;
import net.rarsmp.rarutils.tpa.TpaGuiService;
import net.rarsmp.rarutils.tpa.TpaRequestService;
import net.rarsmp.rarutils.tpa.TpaTeleportService;
import net.rarsmp.rarutils.tpa.command.TpAcceptCommand;
import net.rarsmp.rarutils.tpa.command.TpaAutoCommand;
import net.rarsmp.rarutils.tpa.command.TpaCancelCommand;
import net.rarsmp.rarutils.tpa.command.TpaCommand;
import net.rarsmp.rarutils.tpa.command.TpaDenyCommand;
import net.rarsmp.rarutils.tpa.command.TpaHereCommand;

import net.rarsmp.rarutils.warp.WarpGuiListener;
import net.rarsmp.rarutils.warp.WarpGuiService;
import net.rarsmp.rarutils.warp.WarpRepository;
import net.rarsmp.rarutils.warp.WarpService;
import net.rarsmp.rarutils.warp.WarpTeleportService;
import net.rarsmp.rarutils.warp.command.DelWarpCommand;
import net.rarsmp.rarutils.warp.command.SetWarpCommand;
import net.rarsmp.rarutils.warp.command.WarpCommand;
import net.rarsmp.rarutils.warp.command.WarpsCommand;

import net.rarsmp.rarutils.util.AsyncExecutor;

import net.rarsmp.rarutils.listener.SettingsListener;

import net.rarsmp.rarutils.listener.SignSearchListener;
import net.rarsmp.rarutils.listener.VanishListener;

import net.rarsmp.rarutils.listener.StaffChatListener;
import net.rarsmp.rarutils.listener.StaffHistoryListener;
import net.rarsmp.rarutils.listener.DevModeListener;
import net.rarsmp.rarutils.listener.DevSettingsListener;
import net.rarsmp.rarutils.listener.CrossRegionChatListener;
import net.rarsmp.rarutils.listener.ServerStatusMonitorListener;
import net.rarsmp.rarutils.listener.StaffSettingsListener;

import net.rarsmp.rarutils.service.AltService;

import net.rarsmp.rarutils.service.AdminSettingsService;
import net.rarsmp.rarutils.service.LastLocationService;
import net.rarsmp.rarutils.service.RtpTeleportService;
import net.rarsmp.rarutils.service.SpawnTeleportService;
import net.rarsmp.rarutils.service.TeleportLockService;
import net.rarsmp.rarutils.rtp.RtpCooldownService;
import net.rarsmp.rarutils.rtp.RtpWorldToggleService;
import net.rarsmp.rarutils.spawn.SpawnCooldownService;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.service.ClearLagService;
import net.rarsmp.rarutils.service.CombatService;
import net.rarsmp.rarutils.service.CommandCooldownService;
import net.rarsmp.rarutils.service.CommandBlockerService;

import net.rarsmp.rarutils.service.DatabaseService;
import net.rarsmp.rarutils.storage.YamlBlobStore;

import net.rarsmp.rarutils.service.GamemodeGrantService;
import net.rarsmp.rarutils.service.LinkService;

import net.rarsmp.rarutils.service.PlayerSettingsService;

import net.rarsmp.rarutils.service.SignSearchService;
import net.rarsmp.rarutils.service.VanishService;

import net.rarsmp.rarutils.service.StaffChatService;
import net.rarsmp.rarutils.service.StaffHistoryService;
import net.rarsmp.rarutils.service.DeathMessageService;
import net.rarsmp.rarutils.service.DevModeService;
import net.rarsmp.rarutils.service.DevSettingsService;
import net.rarsmp.rarutils.service.StaffSettingsService;

import net.rarsmp.rarutils.util.BasicCommandUtil;

import net.rarsmp.rarutils.util.ConfigLoader;

import org.bukkit.GameMode;

import org.bukkit.command.CommandExecutor;

import org.bukkit.command.TabCompleter;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import org.jetbrains.annotations.Nullable;



import java.io.File;

import java.util.ArrayList;
import java.util.Collections;

import java.util.List;



public final class RarUtils extends JavaPlugin {



    private FileConfiguration commandsConfig;

    private FileConfiguration linksConfig;

    private FileConfiguration rulesConfig;

    private FileConfiguration staffHistoryConfig;

    private FileConfiguration invSeeConfig;

    private FileConfiguration altsConfig;

    private FileConfiguration settingsConfig;

    private FileConfiguration messagesConfig;

    private FileConfiguration clientJoinConfig;

    private FileConfiguration deathMessagesConfig;

    private FileConfiguration vanishConfig;

    private FileConfiguration chatFilterConfig;

    private FileConfiguration adminSettingsConfig;

    private FileConfiguration staffChatConfig;

    private FileConfiguration staffSettingsConfig;

    private FileConfiguration devSettingsConfig;

    private FileConfiguration devModeConfig;

    private FileConfiguration combatConfig;

    private FileConfiguration clearLagConfig;

    private FileConfiguration rtpConfig;

    private FileConfiguration spawnConfig;

    private FileConfiguration borderConfig;

    private FileConfiguration commonGuiConfig;

    private FileConfiguration warpsConfig;

    private FileConfiguration homesConfig;

    private FileConfiguration tpaConfig;

    private FileConfiguration economyConfig;

    private FileConfiguration economyHistoryConfig;

    private FileConfiguration spawnersConfig;

    private FileConfiguration shardshopConfig;

    private FileConfiguration socialConfig;

    private FileConfiguration shopConfig;

    private FileConfiguration guideConfig;

    private FileConfiguration coinflipConfig;

    private FileConfiguration statsConfig;

    private FileConfiguration leaderboardsConfig;

    private PlayerStatsService playerStatsService;

    private StatsGuiService statsGuiService;

    private LeaderboardGuiService leaderboardGuiService;




    private FeatureManager featureManager;

    private AsyncExecutor asyncExecutor;

    private DatabaseService databaseService;

    private YamlBlobStore yamlBlobStore;

    private LinkService linkService;

    private GuiService guiService;

    private SettingsGuiService settingsGuiService;

    private StaffHistoryService staffHistoryService;

    private StaffHistoryGuiService staffHistoryGuiService;

    private InventorySnapshotService inventorySnapshotService;

    private InvSeeGuiService invSeeGuiService;

    private InvRollbackGuiService invRollbackGuiService;

    private SignSearchService signSearchService;

    private AltService altService;

    private CommandBlockerService commandBlockerService;

    private CommandCooldownService commandCooldownService;

    private PlayerSettingsService playerSettingsService;

    private VanishService vanishService;

    private ChatFilterService chatFilterService;

    private ChatHistoryGuiService chatHistoryGuiService;

    private ChatMonitorGuiService chatMonitorGuiService;

    private AdminSettingsService adminSettingsService;

    private AdminSettingsGuiService adminSettingsGuiService;

    private StaffChatService staffChatService;

    private StaffSettingsService staffSettingsService;

    private StaffSettingsGuiService staffSettingsGuiService;

    private DevSettingsService devSettingsService;

    private DevSettingsGuiService devSettingsGuiService;

    private DevModeService devModeService;

    private DeathMessageService deathMessageService;

    private DeathScreenEnforcer deathScreenEnforcer;

    private CombatService combatService;

    private ClearLagService clearLagService;

    private GamemodeGrantService gamemodeGrantService;

    private LastLocationService lastLocationService;

    private RtpCooldownService rtpCooldownService;

    private RtpWorldToggleService rtpWorldToggleService;

    private RtpGuiService rtpGuiService;

    private RtpTeleportService rtpTeleportService;

    private TeleportLockService teleportLockService;

    private SpawnCooldownService spawnCooldownService;

    private SpawnGuiService spawnGuiService;

    private SpawnTeleportService spawnTeleportService;

    private WarpRepository warpRepository;

    private WarpService warpService;

    private WarpGuiService warpGuiService;

    private WarpTeleportService warpTeleportService;

    private HomeRepository homeRepository;

    private HomeService homeService;

    private HomeGuiService homeGuiService;

    private HomeTeleportService homeTeleportService;

    private TpaRequestService tpaRequestService;

    private TpaGuiService tpaGuiService;

    private TpaTeleportService tpaTeleportService;

    private TpaGuiListener tpaGuiListener;

    private EconomyRepository economyRepository;

    private EconomyService economyService;

    private SellGuiService sellGuiService;

    private SellGuiListener sellGuiListener;

    private SellPriceService sellPriceService;

    private ItemWorthService itemWorthService;

    private WorthGuiService worthGuiService;

    private WorthListener worthListener;

    private EconomyHistoryService economyHistoryService;

    private EconomyHistoryGuiService economyHistoryGuiService;

    private EconomyHistoryListener economyHistoryListener;

    private NameTagHandle nameTagService;

    private PunishmentManager punishmentManager;

    private PunishMessageService punishMessageService;

    private PunishPresetManager punishPresetManager;

    private PunishmentListener punishmentListener;

    private CrateSystem crateSystem;

    private ScheduledKeyAllService scheduledKeyAllService;

    private SpawnerService spawnerService;

    private ShopGuiService shopGuiService;

    private GuideGuiService guideGuiService;

    private CoinflipService coinflipService;

    private CoinflipGuiService coinflipGuiService;

    private SpawnerGuiService spawnerGuiService;

    private PlayerPresenceService playerPresenceService;

    private PrivateMessageService privateMessageService;

    private RedisService redisService;
    private CrossServerService crossServerService;
    private ServerStatusMonitorService serverStatusMonitorService;
    private CrossRegionChatService crossRegionChatService;
    private CrossServerRtpService crossServerRtpService;
    private CrossServerParticleTask crossServerParticleTask;
    private CrossServerSessionService crossServerSessionService;
    private ServerDisplayNameService serverDisplayNameService;

    private FileConfiguration securityConfig;

    private SpawnStashService spawnStashService;
    private SpawnPlayerDecoyService spawnPlayerDecoyService;

    private ObfuscationService obfuscationService;

    private EntityLimiterListener entityLimiterListener;

    private ShardBalanceService shardBalanceService;

    private ShardshopRepository shardshopRepository;

    private AfkTeleportService afkTeleportService;

    private AfkGuiService afkGuiService;

    private AfkRewardService afkRewardService;

    private WorldGuardAfkHook worldGuardAfkHook;

    private AfkZoneService afkZoneService;

    private RarUtilsPlaceholderExpansion placeholderExpansion;



    @Override
    public void onLoad() {
        worldGuardAfkHook = new WorldGuardAfkHook(this);
        String flagName = "rarutils-afk";
        File shardshopFile = new File(getDataFolder(), "utils/gameplay/shardshop.yml");
        if (shardshopFile.exists()) {
            flagName = YamlConfiguration.loadConfiguration(shardshopFile)
                    .getString("worldguard.custom-flag", flagName);
        }
        worldGuardAfkHook.tryRegisterFlag(flagName);
    }

    @Override

    public void onEnable() {

        saveDefaultConfig();

        reloadPluginConfigs();
        serverDisplayNameService = new ServerDisplayNameService(this);
        serverDisplayNameService.reload();



        featureManager = new FeatureManager(this);
        teleportLockService = new TeleportLockService(this);

        asyncExecutor = new AsyncExecutor(this);
        asyncExecutor.start();

        databaseService = new DatabaseService(this);

        databaseService.reload();

        databaseService.connect();

        yamlBlobStore = new YamlBlobStore(this);
        try {
            yamlBlobStore.connect();
        } catch (Exception ex) {
            getLogger().log(java.util.logging.Level.SEVERE, "Failed to open plugin data store", ex);
        }

        linkService = new LinkService(this);

        guiService = new GuiService(this);

        settingsGuiService = new SettingsGuiService(this);

        playerSettingsService = new PlayerSettingsService(this);

        staffHistoryService = new StaffHistoryService(this);

        staffHistoryService.load();

        staffHistoryGuiService = new StaffHistoryGuiService(this);

        inventorySnapshotService = new InventorySnapshotService(this);
        inventorySnapshotService.load();
        invSeeGuiService = new InvSeeGuiService(this);
        invRollbackGuiService = new InvRollbackGuiService(this);

        signSearchService = new SignSearchService(this);

        altService = new AltService(this);

        altService.load();

        commandBlockerService = new CommandBlockerService(this);

        commandCooldownService = new CommandCooldownService(this);

        vanishService = new VanishService(this);

        chatFilterService = new ChatFilterService(this);

        chatHistoryGuiService = new ChatHistoryGuiService(this);

        chatMonitorGuiService = new ChatMonitorGuiService(this, chatHistoryGuiService);

        adminSettingsService = new AdminSettingsService(this);

        adminSettingsGuiService = new AdminSettingsGuiService(this);

        staffChatService = new StaffChatService(this);

        staffSettingsService = new StaffSettingsService(this);

        staffSettingsGuiService = new StaffSettingsGuiService(this);

        devSettingsService = new DevSettingsService(this);

        devSettingsGuiService = new DevSettingsGuiService(this);

        if (featureManager.isEnabled("devmode")) {
            devModeService = new DevModeService(this);
        }

        deathMessageService = new DeathMessageService(this);
        deathScreenEnforcer = new DeathScreenEnforcer(this);

        combatService = new CombatService(this);

        if (featureManager.isEnabled("clearlag")) {

            clearLagService = new ClearLagService(this);

        }

        gamemodeGrantService = new GamemodeGrantService(this);

        lastLocationService = new LastLocationService(this);

        lastLocationService.load();

        if (featureManager.isEnabled("rtp")) {
            rtpCooldownService = new RtpCooldownService(this);
            rtpWorldToggleService = new RtpWorldToggleService(this);
            rtpGuiService = new RtpGuiService(this);
            rtpTeleportService = new RtpTeleportService(this);
        }

        if (featureManager.isEnabled("spawn")) {
            spawnCooldownService = new SpawnCooldownService(this);
            spawnGuiService = new SpawnGuiService(this);
            spawnTeleportService = new SpawnTeleportService(this);
        }

        if (featureManager.isEnabled("shardshop")) {
            if (worldGuardAfkHook == null) {
                worldGuardAfkHook = new WorldGuardAfkHook(this);
            }
            afkZoneService = new AfkZoneService(this, worldGuardAfkHook);
            shardBalanceService = new ShardBalanceService(this);
            shardBalanceService.load();
            shardshopRepository = new ShardshopRepository(this);
            shardshopRepository.bind(shardshopConfig);
            afkTeleportService = new AfkTeleportService(this);
            afkGuiService = new AfkGuiService(this);
            afkRewardService = new AfkRewardService(this);
            afkRewardService.start();
        }

        if (featureManager.isEnabled("warps")) {
            try {
                warpRepository = new WarpRepository(this, asyncExecutor);
                warpRepository.connect();
                warpService = new WarpService(this, warpRepository);
                warpService.loadWarps();
                warpGuiService = new WarpGuiService(this);
                warpTeleportService = new WarpTeleportService(this);
            } catch (Exception ex) {
                getLogger().severe("Failed to initialize warps: " + ex.getMessage());
            }
        }

        if (featureManager.isEnabled("homes")) {
            try {
                homeRepository = new HomeRepository(this, asyncExecutor);
                homeRepository.connect();
                homeService = new HomeService(this, homeRepository);
                homeService.preloadOnlinePlayers();
                homeGuiService = new HomeGuiService(this);
                homeTeleportService = new HomeTeleportService(this);
            } catch (Exception ex) {
                getLogger().severe("Failed to initialize homes: " + ex.getMessage());
            }
        }

        if (featureManager.isEnabled("tpa")) {
            tpaRequestService = new TpaRequestService(this);
            tpaRequestService.start();
            tpaGuiService = new TpaGuiService(this);
            tpaTeleportService = new TpaTeleportService(this);
            tpaGuiListener = new TpaGuiListener(this);
        }

        if (featureManager.isEnabled("economy")) {
            try {
                economyHistoryService = new EconomyHistoryService(this);
                economyHistoryService.load();
                economyHistoryGuiService = new EconomyHistoryGuiService(this);
                economyHistoryListener = new EconomyHistoryListener(this);
                economyRepository = new EconomyRepository(this, asyncExecutor);
                economyRepository.connect();
                economyService = new EconomyService(this, economyRepository);
                sellPriceService = new SellPriceService(this);
                itemWorthService = new ItemWorthService(this, sellPriceService);
                worthGuiService = new WorthGuiService(this);
                sellGuiService = new SellGuiService(this);
                sellGuiListener = new SellGuiListener(this);
                worthListener = new WorthListener(this);
                getLogger().info("Loaded " + sellPriceService.allPriced().size() + " sell prices.");
                for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                    economyService.loadPlayer(online);
                }
            } catch (Exception ex) {
                getLogger().severe("Failed to initialize economy: " + ex.getMessage());
            }
        }

        if (featureManager.isEnabled("shop") && economyService != null) {
            shopGuiService = new ShopGuiService(this);
        }

        if (featureManager.isEnabled("guide")) {
            guideGuiService = new GuideGuiService(this);
        }

        if (featureManager.isEnabled("stats")) {
            playerStatsService = new PlayerStatsService(this);
            statsGuiService = new StatsGuiService(this);
            leaderboardGuiService = new LeaderboardGuiService(this);
        }

        if (featureManager.isEnabled("coinflip") && economyService != null) {
            coinflipService = new CoinflipService(this);
            coinflipGuiService = new CoinflipGuiService(this);
        }

        if (featureManager.isEnabled("nametags")) {
            nameTagService = NameTagLoader.create(this);
            if (nameTagService != null) {
                try {
                    nameTagService.enable();
                } catch (Throwable ex) {
                    getLogger().severe("Failed to enable nametags: " + ex.getMessage());
                    nameTagService = null;
                }
            }
        }

        if (featureManager.isEnabled("punish")) {
            punishMessageService = new PunishMessageService(this);
            punishmentManager = new PunishmentManager(this);
            punishPresetManager = new PunishPresetManager(this);
            punishmentListener = new PunishmentListener(this);
        }

        if (featureManager.isEnabled("crates")) {
            crateSystem = new CrateSystem(this);
            scheduledKeyAllService = new ScheduledKeyAllService(this);
            scheduledKeyAllService.start();
        }

        if (featureManager.isEnabled("spawners")) {
            spawnerService = new SpawnerService(this);
            spawnerGuiService = new SpawnerGuiService(this);
            spawnerService.start();
        }

        if (featureManager.isEnabled("social")) {
            try {
                playerPresenceService = new PlayerPresenceService(this, asyncExecutor);
                playerPresenceService.start();
                privateMessageService = new PrivateMessageService(this);
            } catch (Exception ex) {
                getLogger().severe("Failed to initialize social features: " + ex.getMessage());
            }
        }

        startCrossServerServices();

        if (featureManager.isEnabled("security")) {
            spawnStashService = new SpawnStashService(this);
            spawnStashService.load();
            spawnStashService.start();
            spawnPlayerDecoyService = new SpawnPlayerDecoyService(this);
            spawnPlayerDecoyService.start();
            obfuscationService = new ObfuscationService(this);
            obfuscationService.start();
            entityLimiterListener = new EntityLimiterListener(this);
            entityLimiterListener.start();
        }

        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        registerPlaceholders();



        registerFeatures();

        getServer().getPluginManager().registerEvents(new GuiProtectionListener(), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        getServer().getPluginManager().registerEvents(new SettingsListener(this), this);

        getServer().getPluginManager().registerEvents(new StaffHistoryListener(this), this);

        if (featureManager.isEnabled("invsee")) {
            getServer().getPluginManager().registerEvents(new InvSeeListener(this), this);
        }

        getServer().getPluginManager().registerEvents(new SignSearchListener(this), this);

        getServer().getPluginManager().registerEvents(altService, this);

        getServer().getPluginManager().registerEvents(lastLocationService, this);

        if (featureManager.isEnabled("commandblocker")) {

            getServer().getPluginManager().registerEvents(new CommandBlockerListener(this), this);

        }

        if (featureManager.isEnabled("commandcooldown")) {

            getServer().getPluginManager().registerEvents(new CommandCooldownListener(this), this);

        }

        if (featureManager.isEnabled("clientjoin")) {

            getServer().getPluginManager().registerEvents(new ClientJoinListener(this), this);

        }

        if (featureManager.isEnabled("deathmessages")) {

            getServer().getPluginManager().registerEvents(new DeathMessageListener(this), this);
            getServer().getPluginManager().registerEvents(deathScreenEnforcer, this);
            deathScreenEnforcer.applyToAllWorlds();

        }

        if (featureManager.isEnabled("vanish")) {

            getServer().getPluginManager().registerEvents(new VanishListener(this), this);

        }

        if (featureManager.isEnabled("chatfilter")) {

            getServer().getPluginManager().registerEvents(new ChatFilterListener(this), this);

            getServer().getPluginManager().registerEvents(new ChatHistoryListener(this), this);

            getServer().getPluginManager().registerEvents(new ChatMonitorListener(this), this);

        }

        if (featureManager.isEnabled("adminsettings")) {

            getServer().getPluginManager().registerEvents(new AdminSettingsListener(this), this);

        }

        if (featureManager.isEnabled("staffchat")) {

            getServer().getPluginManager().registerEvents(new StaffChatListener(this), this);

        }

        if (featureManager.isEnabled("staffsettings")) {

            getServer().getPluginManager().registerEvents(new StaffSettingsListener(this), this);

        }

        if (featureManager.isEnabled("devsettings")) {

            getServer().getPluginManager().registerEvents(new DevSettingsListener(this), this);

        }

        if (featureManager.isEnabled("devmode")) {

            getServer().getPluginManager().registerEvents(new DevModeListener(this), this);

        }

        if (featureManager.isEnabled("combat")) {

            getServer().getPluginManager().registerEvents(new CombatListener(this), this);

        }

        if (featureManager.isEnabled("rtp")) {
            getServer().getPluginManager().registerEvents(new RtpGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new RtpWorldBlockerListener(this), this);
        }

        if (featureManager.isEnabled("spawn")) {
            getServer().getPluginManager().registerEvents(new SpawnGuiListener(this), this);
        }

        if (featureManager.isEnabled("shardshop") && afkRewardService != null) {
            getServer().getPluginManager().registerEvents(afkRewardService, this);
            getServer().getPluginManager().registerEvents(new AfkGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new AfkZoneListener(this), this);
        }

        if (featureManager.isEnabled("warps")) {
            getServer().getPluginManager().registerEvents(new WarpGuiListener(this), this);
        }

        if (featureManager.isEnabled("homes")) {
            getServer().getPluginManager().registerEvents(new HomeGuiListener(this), this);
        }

        if (featureManager.isEnabled("tpa")) {
            getServer().getPluginManager().registerEvents(tpaGuiListener, this);
        }

        if (featureManager.isEnabled("economy") && sellGuiListener != null) {
            getServer().getPluginManager().registerEvents(sellGuiListener, this);
            getServer().getPluginManager().registerEvents(worthListener, this);
            getServer().getPluginManager().registerEvents(new EconomyJoinListener(this), this);
            if (economyHistoryListener != null) {
                getServer().getPluginManager().registerEvents(economyHistoryListener, this);
            }
        }

        if (featureManager.isEnabled("shop") && shopGuiService != null) {
            getServer().getPluginManager().registerEvents(new ShopGuiListener(this), this);
        }

        if (featureManager.isEnabled("guide") && guideGuiService != null) {
            getServer().getPluginManager().registerEvents(new GuideGuiListener(this), this);
        }

        if (featureManager.isEnabled("coinflip") && coinflipGuiService != null) {
            getServer().getPluginManager().registerEvents(new CoinflipGuiListener(this), this);
        }

        if (featureManager.isEnabled("stats") && playerStatsService != null) {
            getServer().getPluginManager().registerEvents(new PlayerStatsListener(this), this);
            getServer().getPluginManager().registerEvents(new StatsGuiListener(this), this);
            for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                playerStatsService.loadPlayer(online);
            }
        }

        if (featureManager.isEnabled("nametags") && nameTagService != null) {
            // listeners registered inside NameTagService.enable()
        }

        if (featureManager.isEnabled("punish") && punishmentListener != null) {
            getServer().getPluginManager().registerEvents(punishmentListener, this);
        }

        if (featureManager.isEnabled("crates") && crateSystem != null) {
            getServer().getPluginManager().registerEvents(crateSystem, this);
        }

        if (featureManager.isEnabled("spawners") && spawnerService != null) {
            getServer().getPluginManager().registerEvents(new SpawnerGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new SpawnerBlockListener(this), this);
        }

        if (featureManager.isEnabled("social") && playerPresenceService != null) {
            getServer().getPluginManager().registerEvents(new PlayerPresenceListener(this), this);
        }

        if (featureManager.isEnabled("crossserver")) {
            getServer().getPluginManager().registerEvents(new CrossServerBorderListener(this), this);
            getServer().getPluginManager().registerEvents(new CrossServerJoinListener(this), this);
            getServer().getPluginManager().registerEvents(new CrossServerLoginListener(this), this);
            getServer().getPluginManager().registerEvents(new CrossServerSessionListener(this), this);
            getServer().getPluginManager().registerEvents(new ServerStatusMonitorListener(this), this);
            getServer().getPluginManager().registerEvents(new CrossRegionChatListener(this), this);
        }

        if (featureManager.isEnabled("security") && spawnStashService != null) {
            getServer().getPluginManager().registerEvents(new SecurityProtectionListener(this, obfuscationService), this);
            getServer().getPluginManager().registerEvents(new SecurityMoveListener(this), this);
            getServer().getPluginManager().registerEvents(new RedstoneLimiterListener(this), this);
            getServer().getPluginManager().registerEvents(entityLimiterListener, this);
            getServer().getPluginManager().registerEvents(new AntiDupeListener(this), this);
            if (spawnPlayerDecoyService != null) {
                getServer().getPluginManager().registerEvents(new SpawnPlayerDecoyListener(this), this);
            }
        }

        if (featureManager.isEnabled("rtp") || featureManager.isEnabled("spawn")
                || featureManager.isEnabled("warps") || featureManager.isEnabled("homes")
                || featureManager.isEnabled("tpa")) {
            getServer().getPluginManager().registerEvents(new TeleportMoveListener(this), this);
        }

        getLogger().info("RarUtils enabled.");

    }



    @Override

    public void onDisable() {

        if (asyncExecutor != null) {
            asyncExecutor.flushDebouncedSaves();
        }

        if (yamlBlobStore != null) {
            yamlBlobStore.close();
        }

        if (databaseService != null) {

            databaseService.disconnect();

        }

        if (combatService != null) {

            combatService.shutdown();

        }

        if (clearLagService != null) {

            clearLagService.shutdown();

        }

        if (devModeService != null) {

            devModeService.shutdown();

        }

        if (lastLocationService != null) {

            lastLocationService.shutdown();

        }

        if (rtpGuiService != null) {
            rtpGuiService.shutdown();
        }

        if (spawnGuiService != null) {
            spawnGuiService.shutdown();
        }

        if (afkRewardService != null) {
            afkRewardService.shutdown();
        }
        if (afkGuiService != null) {
            afkGuiService.shutdown();
        }
        if (afkTeleportService != null) {
            afkTeleportService.shutdown();
        }
        if (shardBalanceService != null) {
            shardBalanceService.save();
        }

        if (rtpCooldownService != null) {
            rtpCooldownService.clearAll();
        }

        if (spawnCooldownService != null) {
            spawnCooldownService.clearAll();
        }

        if (warpTeleportService != null) {
            warpTeleportService.shutdown();
        }
        if (warpService != null) {
            warpService.shutdown();
        }
        if (homeTeleportService != null) {
            homeTeleportService.shutdown();
        }
        if (homeService != null) {
            homeService.shutdown();
        }
        if (tpaTeleportService != null) {
            tpaTeleportService.shutdown();
        }
        if (tpaRequestService != null) {
            tpaRequestService.shutdown();
        }
        if (economyService != null) {
            economyService.shutdown();
        }
        if (nameTagService != null) {
            nameTagService.disable();
        }
        if (punishmentManager != null) {
            punishmentManager.saveSync();
        }
        if (crateSystem != null) {
            crateSystem.shutdown();
        }
        if (scheduledKeyAllService != null) {
            scheduledKeyAllService.shutdown();
        }
        if (spawnerService != null) {
            spawnerService.shutdown();
        }
        if (playerPresenceService != null) {
            playerPresenceService.shutdown();
        }
        if (privateMessageService != null) {
            privateMessageService.shutdown();
        }
        stopCrossServerServices();
        if (entityLimiterListener != null) {
            entityLimiterListener.stop();
        }
        if (obfuscationService != null) {
            obfuscationService.stop();
        }
        if (spawnStashService != null) {
            spawnStashService.shutdown();
        }
        if (playerStatsService != null) {
            playerStatsService.shutdown();
        }
        if (spawnPlayerDecoyService != null) {
            spawnPlayerDecoyService.shutdown();
        }
        if (inventorySnapshotService != null) {
            inventorySnapshotService.save();
        }
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, "BungeeCord");
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
            placeholderExpansion = null;
        }
        if (asyncExecutor != null) {
            asyncExecutor.shutdown();
        }

        getLogger().info("RarUtils disabled.");

    }



    @Override

    public void reloadConfig() {

        super.reloadConfig();

        reloadPluginConfigs();
        if (serverDisplayNameService == null) {
            serverDisplayNameService = new ServerDisplayNameService(this);
        }
        serverDisplayNameService.reload();

        if (databaseService != null) {
            databaseService.reload();
            restartCrossServerServices();
        }

        if (staffHistoryService != null) {

            staffHistoryService.load();

        }

        if (altService != null) {

            altService.load();

        }

        if (commandBlockerService != null) {

            commandBlockerService.reload();

        }

        if (commandCooldownService != null) {

            commandCooldownService.reload();

        }

        if (playerSettingsService != null) {

            playerSettingsService.load();

        }

        if (chatFilterService != null) {

            chatFilterService.reload();

            chatFilterService.loadStorage();

        }

        if (adminSettingsService != null) {

            adminSettingsService.load();

        }

        if (combatService != null) {

            combatService.reload();

        }

        if (clearLagService != null) {

            clearLagService.reload();

        }

        if (staffSettingsService != null) {

            staffSettingsService.load();

        }

        if (devSettingsService != null) {

            devSettingsService.load();

        }

        if (devModeService != null) {

            devModeService.reload();

        }

        if (lastLocationService != null) {

            lastLocationService.load();

        }

        if (punishMessageService != null) {
            punishMessageService.reload();
        }
        if (punishPresetManager != null) {
            punishPresetManager.load();
        }
        if (sellGuiListener != null) {
            sellGuiListener.reloadPrices();
        }
        if (sellPriceService != null) {
            sellPriceService.reload();
            getLogger().info("Loaded " + sellPriceService.allPriced().size() + " sell prices.");
        }
        if (economyHistoryService != null) {
            economyHistoryService.load();
        }
        if (nameTagService != null) {
            nameTagService.reload();
        }
        if (crateSystem != null) {
            crateSystem.reload();
        }
        if (scheduledKeyAllService != null) {
            scheduledKeyAllService.reload();
        }
        if (spawnerService != null) {
            spawnerService.reload();
        }
        if (privateMessageService != null) {
            privateMessageService.load();
        }
        if (deathScreenEnforcer != null) {
            deathScreenEnforcer.applyToAllWorlds();
        }

    }



    public void reloadPluginConfigs() {

        commandsConfig = ConfigLoader.load(this, "utils/commands/commands.yml");

        linksConfig = ConfigLoader.load(this, "utils/guis/links.yml");

        rulesConfig = ConfigLoader.load(this, "utils/guis/rules.yml");

        staffHistoryConfig = ConfigLoader.load(this, "utils/staff/staffhistory.yml");

        invSeeConfig = ConfigLoader.load(this, "utils/staff/invsee.yml");

        altsConfig = ConfigLoader.load(this, "utils/staff/alts.yml");

        settingsConfig = ConfigLoader.load(this, "utils/player/settings.yml");

        messagesConfig = ConfigLoader.load(this, "messages.yml");

        clientJoinConfig = ConfigLoader.load(this, "utils/player/clientjoin.yml");

        deathMessagesConfig = ConfigLoader.load(this, "utils/player/deathmessages.yml");

        vanishConfig = ConfigLoader.load(this, "utils/gameplay/vanish.yml");

        chatFilterConfig = ConfigLoader.load(this, "utils/gameplay/chatfilter.yml");

        adminSettingsConfig = ConfigLoader.load(this, "utils/admin/adminsettings.yml");

        staffChatConfig = ConfigLoader.load(this, "utils/staff/staffchat.yml");

        staffSettingsConfig = ConfigLoader.load(this, "utils/staff/staffsettings.yml");

        devSettingsConfig = ConfigLoader.load(this, "utils/dev/devsettings.yml");

        devModeConfig = ConfigLoader.load(this, "utils/dev/devmode.yml");

        combatConfig = ConfigLoader.load(this, "utils/gameplay/combat.yml");

        clearLagConfig = ConfigLoader.load(this, "utils/gameplay/clearlag.yml");

        rtpConfig = ConfigLoader.load(this, "utils/gameplay/rtp.yml");

        spawnConfig = ConfigLoader.load(this, "utils/gameplay/spawn.yml");

        borderConfig = ConfigLoader.load(this, "utils/gameplay/border.yml");

        commonGuiConfig = ConfigLoader.load(this, "utils/guis/common.yml");

        warpsConfig = ConfigLoader.load(this, "utils/gameplay/warps.yml");

        homesConfig = ConfigLoader.load(this, "utils/gameplay/homes.yml");

        tpaConfig = ConfigLoader.load(this, "utils/gameplay/tpa.yml");

        economyConfig = ConfigLoader.load(this, "utils/gameplay/economy.yml");

        economyHistoryConfig = ConfigLoader.load(this, "utils/gameplay/economy-history.yml");

        spawnersConfig = ConfigLoader.load(this, "utils/gameplay/spawners.yml");

        shardshopConfig = ConfigLoader.load(this, "utils/gameplay/shardshop.yml");
        if (shardshopRepository != null) {
            shardshopRepository.bind(shardshopConfig);
        }

        socialConfig = ConfigLoader.load(this, "utils/player/social.yml");

        shopConfig = ConfigLoader.load(this, "utils/gameplay/shop.yml");
        if (shopGuiService != null) {
            shopGuiService.reload();
        }

        guideConfig = ConfigLoader.load(this, "utils/guis/guide.yml");
        if (guideGuiService != null) {
            guideGuiService.reload();
        }

        coinflipConfig = ConfigLoader.load(this, "utils/gameplay/coinflip.yml");

        statsConfig = ConfigLoader.load(this, "utils/gameplay/stats.yml");
        leaderboardsConfig = ConfigLoader.load(this, "utils/gameplay/leaderboards.yml");

        if (rtpGuiService != null) {
            rtpGuiService.invalidateRegionCache();
        }

        securityConfig = ConfigLoader.load(this, "utils/gameplay/security.yml");

        if (serverDisplayNameService != null) {
            serverDisplayNameService.reload();
        }

    }



    private void registerFeatures() {

        RarUtilsReloadCommand reloadCommand = new RarUtilsReloadCommand(this);

        registerFeatureCommand("rarutils", "Reload RarUtils configs.", "rarutils.reload", reloadCommand, reloadCommand);



        if (featureManager.isEnabled("settings")) {
            registerFeatureCommand("settings", "Open your personal settings.", null,
                    new SettingsCommand(this), null);
            registerFeatureCommand("hidechat", "Toggle hiding public chat.", null,
                    new HideChatCommand(this), null);
            registerFeatureCommand("togglemsg", "Toggle private messages.", null,
                    new ToggleMsgCommand(this), null);
            if (!featureManager.isEnabled("tpa")) {
                registerFeatureCommand("tpauto", "Toggle teleport request auto-accept.", null,
                        new TpAutoCommand(this), null);
            }
        }

        if (featureManager.isEnabled("colortest")) {

            registerFeatureCommand("colortest", "Preview colors in the action bar.", "rarutils.colortest",

                    new ColorTestCommand(), null);

        }

        if (featureManager.isEnabled("discord")) {

            registerFeatureCommand("discord", "Send the Discord server link.", null,

                    new RarCommand(this, RarCommand.CommandType.DISCORD), null);

        }

        if (featureManager.isEnabled("store")) {

            registerFeatureCommand("store", "Open the server store GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.STORE), null);

        }

        if (featureManager.isEnabled("media")) {

            registerFeatureCommand("media", "Open the media rank GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.MEDIA), null);

        }

        if (featureManager.isEnabled("links")) {

            registerFeatureCommand("links", "Open social links GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.LINKS), null);

        }

        if (featureManager.isEnabled("rules")) {

            registerFeatureCommand("rules", "Open the server rules GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.RULES), null);

        }

        if (featureManager.isEnabled("gamemode")) {

            registerFeatureCommand("gmc", "Toggle creative mode.", "rarutils.gamemode",

                    new GamemodeCommand(this, GameMode.CREATIVE), null);

            registerFeatureCommand("gms", "Switch to survival mode.", "rarutils.gamemode",

                    new GamemodeCommand(this, GameMode.SURVIVAL), null);

            registerFeatureCommand("gmsp", "Toggle spectator mode.", "rarutils.gamemode",

                    new GamemodeCommand(this, GameMode.SPECTATOR), null);

        }

        if (featureManager.isEnabled("teleport")) {

            TeleportCommand teleport = new TeleportCommand(this);

            registerFeatureCommand("tp", "Teleport to a player, teleport a player to another, or use coordinates.", "rarutils.teleport", teleport, teleport);

        }

        if (featureManager.isEnabled("ping")) {

            PingCommand ping = new PingCommand(this);

            registerFeatureCommand("ping", "Check your ping or another player's ping.", "rarutils.ping", ping, ping);

        }

        if (featureManager.isEnabled("gtp")) {

            GtpCommand gtp = new GtpCommand(this);

            registerFeatureCommand("gtp", "Teleport to a player (supports offline).", "rarutils.gtp", gtp, gtp);

        }

        if (featureManager.isEnabled("otp")) {

            OfflineTeleportCommand otp = new OfflineTeleportCommand(this);

            registerFeatureCommand("otp", "Teleport to a player or coordinates (supports offline).", "rarutils.otp", otp, otp);

        }

        if (featureManager.isEnabled("creative")) {

            CreativeCommand creative = new CreativeCommand(this);

            registerFeatureCommand("creative", "Set a player to creative mode.", "rarutils.creative", creative, creative);

        }

        if (featureManager.isEnabled("spectator")) {

            SpectatorCommand spectator = new SpectatorCommand(this);

            registerFeatureCommand("spectator", "Set a player to spectator mode.", "rarutils.spectator", spectator, spectator);

        }

        if (featureManager.isEnabled("survival")) {

            SurvivalCommand survival = new SurvivalCommand(this);

            registerFeatureCommand("survival", "Set a player to survival mode.", "rarutils.survival", survival, survival);

        }

        if (featureManager.isEnabled("staffhistory")) {

            StaffHistoryCommand staffHistory = new StaffHistoryCommand(this);

            registerFeatureCommand("staffhistory", "View staff command history for a player.", "rarutils.staffhistory",

                    staffHistory, staffHistory);

        }

        if (featureManager.isEnabled("invsee")) {
            InvSeeCommand invSee = new InvSeeCommand(this);
            InvRollbackCommand invRollback = new InvRollbackCommand(this);
            registerFeatureCommand("invsee", "View and edit a player's inventory.", "rarutils.invsee", invSee, invSee);
            registerFeatureCommand("invrollback", "Rollback a player's inventory.", "rarutils.invrollback", invRollback, invRollback);
        }

        if (featureManager.isEnabled("alts")) {

            AltsCommand alts = new AltsCommand(this);

            registerFeatureCommand("alts", "View linked alt accounts for a player.", "rarutils.alts", alts, alts);

        }

        if (featureManager.isEnabled("vanish")) {

            registerFeatureCommand("vanish", "Toggle staff vanish.", "rarutils.vanish",

                    new VanishCommand(this), null);

        }

        if (featureManager.isEnabled("chatfilter")) {

            ChatHistoryCommand chatHistory = new ChatHistoryCommand(this);

            ChatMonitorCommand chatMonitor = new ChatMonitorCommand(this);

            registerFeatureCommand("chathistory", "View chat filter violations for a player.", "rarutils.chathistory",

                    chatHistory, chatHistory);

            registerFeatureCommand("chatmonitor", "Monitor blocked chat words.", "rarutils.chatmonitor",

                    chatMonitor, chatMonitor);

        }

        if (featureManager.isEnabled("adminsettings")) {

            AdminCommand admin = new AdminCommand(this);

            registerFeatureCommand("admin", "Admin tools.", "rarutils.admin",

                    admin, admin);

            registerFeatureCommand("adminsettings", "Open admin settings.", "rarutils.admin.settings",

                    new AdminSettingsCommand(this), null);

        }

        if (featureManager.isEnabled("staffchat")) {

            registerFeatureCommand("staffchat", "Toggle staff chat mode.", "rarutils.staffchat",

                    new StaffChatCommand(this), null);

            registerFeatureCommand("adminchat", "Toggle admin chat mode.", "rarutils.adminchat",

                    new AdminChatCommand(this), null);

        }

        if (featureManager.isEnabled("staffsettings")) {

            registerFeatureCommand("staffsettings", "Open staff settings.", "rarutils.staffsettings",

                    new StaffSettingsCommand(this), null);

        }

        if (featureManager.isEnabled("devsettings")) {

            registerFeatureCommand("devsettings", "Open developer settings.", "rarutils.devsettings",

                    new DevSettingsCommand(this), null);

        }

        if (featureManager.isEnabled("devmode")) {

            registerFeatureCommand("devmode", "Toggle developer stats overlay.", "rarutils.devmode",

                    new DevModeCommand(this), null);

        }

        if (featureManager.isEnabled("rtp")) {
            RtpCommand rtp = new RtpCommand(this);
            registerFeatureCommand("rtp", "Open the random teleport GUI.", "rarutils.rtp", rtp, rtp);
        }

        if (featureManager.isEnabled("spawn")) {
            SpawnCommand spawn = new SpawnCommand(this);
            registerFeatureCommand("spawn", "Teleport to spawn.", "rarutils.spawn", spawn, spawn);
        }

        if (featureManager.isEnabled("shardshop")) {
            AfkCommand afk = new AfkCommand(this);
            SetAfkCommand setAfk = new SetAfkCommand(this);
            UnsetAfkCommand unsetAfk = new UnsetAfkCommand(this);
            ShardsCommand shards = new ShardsCommand(this);
            registerFeatureCommand("afk", "Teleport to the AFK area.", "rarutils.afk", afk, afk);
            registerFeatureCommand("setafk", "Set AFK world or spawn.", "rarutils.afk.set", setAfk, setAfk);
            registerFeatureCommand("unsetafk", "Remove AFK world or spawn.", "rarutils.afk.set", unsetAfk, unsetAfk);
            registerFeatureCommand("shards", "Check your shard balance.", "rarutils.shards", shards, null);
        }

        if (featureManager.isEnabled("warps")) {
            SetWarpCommand setWarp = new SetWarpCommand(this);
            DelWarpCommand delWarp = new DelWarpCommand(this);
            WarpCommand warp = new WarpCommand(this);
            registerFeatureCommand("setwarp", "Set a server warp.", "rarutils.warp.set", setWarp, setWarp);
            registerFeatureCommand("delwarp", "Delete a server warp.", "rarutils.warp.delete", delWarp, delWarp);
            registerFeatureCommand("warp", "Teleport to a warp.", "rarutils.warp", warp, warp);
            registerFeatureCommand("warps", "List or open warps.", "rarutils.warps", new WarpsCommand(this), null);
        }

        if (featureManager.isEnabled("homes")) {
            HomeCommand home = new HomeCommand(this);
            SetHomeCommand setHome = new SetHomeCommand(this);
            DelHomeCommand delHome = new DelHomeCommand(this);
            HadminCommand hadmin = new HadminCommand(this);
            registerFeatureCommand("home", "Manage or teleport to homes.", "rarutils.home", home, home);
            registerFeatureCommand("homes", "Open the homes GUI.", "rarutils.homes", new HomesCommand(this), null);
            registerFeatureCommand("sethome", "Set a home.", "rarutils.home.set", setHome, setHome);
            registerFeatureCommand("delhome", "Delete a home.", "rarutils.home.delete", delHome, delHome);
            registerFeatureCommand("hadmin", "View a player's homes.", "rarutils.hadmin", hadmin, hadmin);
        }

        if (featureManager.isEnabled("tpa")) {
            TpaCommand tpa = new TpaCommand(this);
            TpaHereCommand tpaHere = new TpaHereCommand(this);
            TpAcceptCommand tpAccept = new TpAcceptCommand(this);
            TpaDenyCommand tpaDeny = new TpaDenyCommand(this);
            TpaCancelCommand tpaCancel = new TpaCancelCommand(this);
            registerFeatureCommand("tpa", "Request to teleport to a player.", "rarutils.tpa", tpa, tpa);
            registerFeatureCommand("tpahere", "Request a player teleport to you.", "rarutils.tpahere", tpaHere, tpaHere);
            registerFeatureCommand("tpaccept", "Accept a teleport request.", "rarutils.tpaccept", tpAccept, tpAccept);
            registerFeatureCommand("tpadeny", "Deny a teleport request.", "rarutils.tpadeny", tpaDeny, tpaDeny);
            registerFeatureCommand("tpacancel", "Cancel an outgoing teleport request.", "rarutils.tpacancel", tpaCancel, tpaCancel);
            registerFeatureCommand("tpauto", "Toggle TPA auto-accept.", "rarutils.tpauto", new TpaAutoCommand(this), null);
        }

        if (featureManager.isEnabled("economy")) {
            PayCommand pay = new PayCommand(this);
            EcoCommand eco = new EcoCommand(this);
            registerFeatureCommand("sell", "Open the sell GUI.", "rarutils.sell", new SellCommand(this), null);
            registerFeatureCommand("worth", "Check item sell prices.", "rarutils.worth", new WorthCommand(this), null);
            registerFeatureCommand("money", "Check your balance.", "rarutils.money", new MoneyCommand(this), null);
            registerFeatureCommand("pay", "Pay another player.", "rarutils.pay", pay, pay);
            registerFeatureCommand("eco", "Admin economy commands.", "rarutils.eco", eco, eco);
            registerFeatureCommand("moneyhistory", "View a player's money history.", "rarutils.moneyhistory", new MoneyHistoryCommand(this), new MoneyHistoryCommand(this));
        }

        if (featureManager.isEnabled("shop") && shopGuiService != null) {
            registerFeatureCommand("shop", "Open the server shop.", "rarutils.shop", new ShopCommand(this), null);
        }

        if (featureManager.isEnabled("guide") && guideGuiService != null) {
            registerFeatureCommand("guide", "Open the server guide.", "rarutils.guide", new GuideCommand(this), null);
        }

        if (featureManager.isEnabled("coinflip") && coinflipService != null) {
            CoinflipCommand coinflip = new CoinflipCommand(this);
            registerFeatureCommand("coinflip", "Create or join coinflips.", "rarutils.coinflip", coinflip, coinflip);
        }

        if (featureManager.isEnabled("stats") && statsGuiService != null) {
            StatsCommand stats = new StatsCommand(this);
            registerFeatureCommand("stats", "View player statistics.", "rarutils.stats", stats, stats);
            registerFeatureCommand("leaderboards", "View server leaderboards.", "rarutils.leaderboards",
                    new LeaderboardsCommand(this), null);
        }

        if (featureManager.isEnabled("punish")) {
            PunishCommand punish = new PunishCommand(this);
            registerFeatureCommand("punish", "Open punishment menu or punish players.", "rarutils.punish.use", punish, punish);
            DirectPunishCommand ban = new DirectPunishCommand(this, PunishType.BAN);
            DirectPunishCommand mute = new DirectPunishCommand(this, PunishType.MUTE);
            DirectPunishCommand warn = new DirectPunishCommand(this, PunishType.WARN);
            DirectPunishCommand kick = new DirectPunishCommand(this, PunishType.KICK);
            DirectPunishCommand blacklist = new DirectPunishCommand(this, PunishType.BLACKLIST);
            registerFeatureCommand("ban", "Ban a player.", "rarutils.punish.ban", ban, ban);
            registerFeatureCommand("mute", "Mute a player.", "rarutils.punish.mute", mute, mute);
            registerFeatureCommand("warn", "Warn a player.", "rarutils.punish.warn", warn, warn);
            registerFeatureCommand("kick", "Kick a player.", "rarutils.punish.kick", kick, kick);
            registerFeatureCommand("blacklist", "Blacklist a player.", "rarutils.punish.blacklist", blacklist, blacklist);
            UnpunishCommand unban = new UnpunishCommand(this, PunishType.BAN);
            UnpunishCommand unmute = new UnpunishCommand(this, PunishType.MUTE);
            CheckPunishCommand checkBan = new CheckPunishCommand(this, PunishType.BAN);
            CheckPunishCommand checkMute = new CheckPunishCommand(this, PunishType.MUTE);
            PunishmentsCommand punishments = new PunishmentsCommand(this);
            BanHistoryCommand banHistory = new BanHistoryCommand(this, PunishType.BAN);
            BanHistoryCommand muteHistory = new BanHistoryCommand(this, PunishType.MUTE);
            BanListCommand banList = new BanListCommand(this);
            registerFeatureCommand("unban", "Revoke an active ban.", "rarutils.punish.ban", unban, unban);
            registerFeatureCommand("unmute", "Revoke an active mute.", "rarutils.punish.mute", unmute, unmute);
            registerFeatureCommand("checkban", "Check if a player is banned.", "rarutils.punish.use", checkBan, checkBan);
            registerFeatureCommand("checkmute", "Check if a player is muted.", "rarutils.punish.use", checkMute, checkMute);
            registerFeatureCommand("punishments", "Manage punishments.", "rarutils.punish.use", punishments, punishments);
            registerFeatureCommand("banhistory", "View ban history.", "rarutils.punish.history", banHistory, banHistory);
            registerFeatureCommand("mutehistory", "View mute history.", "rarutils.punish.history", muteHistory, muteHistory);
            registerFeatureCommand("banlist", "View active bans.", "rarutils.punish.history", banList, null);
            registerFeatureCommand("kickall", "Kick all online players.", "rarutils.punish.kickall", new KickAllCommand(this), null);
        }

        if (featureManager.isEnabled("crates") && crateSystem != null) {
            registerFeatureCommand("crates", "Manage and use crates.", "rarutils.crates.use", crateSystem, crateSystem);
            registerFeatureCommand("keyhistory", "View crate key history.", "rarutils.crates.admin", crateSystem, crateSystem);
            registerFeatureCommand("keybalance", "View crate key balances.", "rarutils.crates.admin", crateSystem, crateSystem);
            registerFeatureCommand("takekeys", "Remove crate keys from a player.", "rarutils.crates.admin", crateSystem, crateSystem);
        }

        if (featureManager.isEnabled("spawners")) {
            SpawnersCommand spawners = new SpawnersCommand(this);
            registerFeatureCommand("spawners", "Spawner admin commands.", "rarutils.spawners.give", spawners, spawners);
            ClearSpawnersCommand clearSpawners = new ClearSpawnersCommand(this);
            registerFeatureCommand("clearspawners", "Clear nearby spawners.", "rarutils.spawners.clear",
                    clearSpawners, clearSpawners);
        }

        if (featureManager.isEnabled("social")) {
            FindPlayerCommand findPlayer = new FindPlayerCommand(this);
            MsgCommand msg = new MsgCommand(this);
            ReplyCommand reply = new ReplyCommand(this);
            BlockCommand block = new BlockCommand(this);
            UnblockCommand unblock = new UnblockCommand(this);
            registerFeatureCommand("findplayer", "Find which server a player is on.", "rarutils.findplayer", findPlayer, findPlayer);
            registerFeatureCommand("whereami", "Show the current server name.", "rarutils.whereami", new WhereAmICommand(this), null);
            registerFeatureCommand("msg", "Send a private message.", "rarutils.msg", msg, msg);
            registerFeatureCommand("tell", "Send a private message.", "rarutils.msg", msg, msg);
            registerFeatureCommand("w", "Send a private message.", "rarutils.msg", msg, msg);
            registerFeatureCommand("whisper", "Send a private message.", "rarutils.msg", msg, msg);
            registerFeatureCommand("r", "Reply to the last private message.", "rarutils.msg", reply, null);
            registerFeatureCommand("reply", "Reply to the last private message.", "rarutils.msg", reply, null);
            registerFeatureCommand("block", "Block a player from messaging you.", "rarutils.msg.block", block, block);
            registerFeatureCommand("bblock", "Block a player from messaging you.", "rarutils.msg.block", block, block);
            registerFeatureCommand("ignore", "Block a player from messaging you.", "rarutils.msg.block", block, block);
            registerFeatureCommand("unblock", "Unblock a player.", "rarutils.msg.block", unblock, unblock);
            registerFeatureCommand("unignore", "Unblock a player.", "rarutils.msg.block", unblock, unblock);
        }

        if (featureManager.isEnabled("crossserver")) {
            TpBorderCommand tpBorder = new TpBorderCommand(this);
            registerFeatureCommand("tpborder", "Teleport to the server border.", "rarutils.tpborder", tpBorder, tpBorder);
            registerFeatureCommand("rarutilsdismissstatus", "Dismiss a server status alert.", null,
                    new ServerStatusDismissCommand(this), null);
        }

        if (featureManager.isEnabled("security")) {
            SpawnStashCommand spawnStash = new SpawnStashCommand(this);
            UnspawnStashCommand unspawnStash = new UnspawnStashCommand(this);
            SpawnPlayerCommand spawnPlayer = new SpawnPlayerCommand(this);
            UnspawnPlayerCommand unspawnPlayer = new UnspawnPlayerCommand(this);
            registerFeatureCommand("spawnstash", "Spawn a fake x-ray bait stash.", "rarutils.spawnstash", spawnStash, spawnStash);
            registerFeatureCommand("unspawnstash", "Remove fake stashes near you.", "rarutils.spawnstash", unspawnStash, unspawnStash);
            registerFeatureCommand("spawnplayer", "Spawn a fake player decoy.", "rarutils.spawnplayer", spawnPlayer, spawnPlayer);
            registerFeatureCommand("unspawnplayer", "Remove fake player decoys near you.", "rarutils.spawnplayer", unspawnPlayer, unspawnPlayer);
        }

    }



    private void registerFeatureCommand(String label, String description, @Nullable String permission,

                                        CommandExecutor executor, @Nullable TabCompleter tabCompleter) {

        registerCommand(label, description, Collections.emptyList(),

                BasicCommandUtil.adapt(label, permission, executor, tabCompleter));

    }



    public FileConfiguration getCommandsConfig() {

        return commandsConfig;

    }



    public FileConfiguration getLinksConfig() {

        return linksConfig;

    }



    public FileConfiguration getRulesConfig() {

        return rulesConfig;

    }



    public FileConfiguration getStaffHistoryConfig() {

        return staffHistoryConfig;

    }

    public FileConfiguration getInvSeeConfig() {
        return invSeeConfig;
    }

    public InventorySnapshotService getInventorySnapshotService() {
        return inventorySnapshotService;
    }

    public InvSeeGuiService getInvSeeGuiService() {
        return invSeeGuiService;
    }

    public InvRollbackGuiService getInvRollbackGuiService() {
        return invRollbackGuiService;
    }

    public FileConfiguration getSettingsConfig() {

        return settingsConfig;

    }



    public FileConfiguration getMessagesConfig() {

        return messagesConfig;

    }



    public FileConfiguration getClientJoinConfig() {

        return clientJoinConfig;

    }



    public FileConfiguration getDeathMessagesConfig() {

        return deathMessagesConfig;

    }



    public DeathMessageService getDeathMessageService() {

        return deathMessageService;

    }



    public FileConfiguration getVanishConfig() {

        return vanishConfig;

    }



    public VanishService getVanishService() {

        return vanishService;

    }



    public FileConfiguration getChatFilterConfig() {

        return chatFilterConfig;

    }



    public ChatFilterService getChatFilterService() {

        return chatFilterService;

    }



    public ChatHistoryGuiService getChatHistoryGuiService() {

        return chatHistoryGuiService;

    }



    public ChatMonitorGuiService getChatMonitorGuiService() {

        return chatMonitorGuiService;

    }



    public FileConfiguration getAdminSettingsConfig() {

        return adminSettingsConfig;

    }



    public AdminSettingsService getAdminSettingsService() {

        return adminSettingsService;

    }



    public AdminSettingsGuiService getAdminSettingsGuiService() {

        return adminSettingsGuiService;

    }



    public FileConfiguration getStaffChatConfig() {

        return staffChatConfig;

    }



    public StaffChatService getStaffChatService() {

        return staffChatService;

    }



    public FileConfiguration getStaffSettingsConfig() {

        return staffSettingsConfig;

    }



    public StaffSettingsService getStaffSettingsService() {

        return staffSettingsService;

    }



    public StaffSettingsGuiService getStaffSettingsGuiService() {

        return staffSettingsGuiService;

    }



    public FileConfiguration getDevSettingsConfig() {

        return devSettingsConfig;

    }



    public DevSettingsService getDevSettingsService() {

        return devSettingsService;

    }



    public DevSettingsGuiService getDevSettingsGuiService() {

        return devSettingsGuiService;

    }



    public FileConfiguration getDevModeConfig() {

        return devModeConfig;

    }



    public DevModeService getDevModeService() {

        return devModeService;

    }



    public FileConfiguration getCombatConfig() {

        return combatConfig;

    }



    public CombatService getCombatService() {

        return combatService;

    }



    public FileConfiguration getClearLagConfig() {

        return clearLagConfig;

    }



    public ClearLagService getClearLagService() {

        return clearLagService;

    }



    public GamemodeGrantService getGamemodeGrantService() {

        return gamemodeGrantService;

    }



    public LastLocationService getLastLocationService() {

        return lastLocationService;

    }



    public StaffHistoryService getStaffHistoryService() {

        return staffHistoryService;

    }



    public StaffHistoryGuiService getStaffHistoryGuiService() {

        return staffHistoryGuiService;

    }



    public SettingsGuiService getSettingsGuiService() {

        return settingsGuiService;

    }



    public PlayerSettingsService getPlayerSettingsService() {

        return playerSettingsService;

    }



    public SignSearchService getSignSearchService() {

        return signSearchService;

    }



    public AltService getAltService() {

        return altService;

    }



    public FileConfiguration getAltsConfig() {

        return altsConfig;

    }



    public FeatureManager getFeatureManager() {

        return featureManager;

    }



    public LinkService getLinkService() {

        return linkService;

    }



    public GuiService getGuiService() {

        return guiService;

    }



    public CommandBlockerService getCommandBlockerService() {

        return commandBlockerService;

    }



    public CommandCooldownService getCommandCooldownService() {

        return commandCooldownService;

    }

    public FileConfiguration getRtpConfig() {
        return rtpConfig;
    }

    public RtpCooldownService getRtpCooldownService() {
        return rtpCooldownService;
    }

    public RtpWorldToggleService getRtpWorldToggleService() {
        return rtpWorldToggleService;
    }

    public RtpGuiService getRtpGuiService() {
        return rtpGuiService;
    }

    public RtpTeleportService getRtpTeleportService() {
        return rtpTeleportService;
    }

    public FileConfiguration getSpawnConfig() {
        return spawnConfig;
    }

    public SpawnCooldownService getSpawnCooldownService() {
        return spawnCooldownService;
    }

    public SpawnGuiService getSpawnGuiService() {
        return spawnGuiService;
    }

    public SpawnTeleportService getSpawnTeleportService() {
        return spawnTeleportService;
    }

    public TeleportLockService getTeleportLockService() {
        return teleportLockService;
    }

    public FileConfiguration getShardshopConfig() {
        return shardshopConfig;
    }

    public ShardBalanceService getShardBalanceService() {
        return shardBalanceService;
    }

    public ShardshopRepository getShardshopRepository() {
        return shardshopRepository;
    }

    public AfkTeleportService getAfkTeleportService() {
        return afkTeleportService;
    }

    public AfkGuiService getAfkGuiService() {
        return afkGuiService;
    }

    public AfkRewardService getAfkRewardService() {
        return afkRewardService;
    }

    public WorldGuardAfkHook getWorldGuardAfkHook() {
        return worldGuardAfkHook;
    }

    public AfkZoneService getAfkZoneService() {
        return afkZoneService;
    }

    public FileConfiguration getWarpsConfig() {
        return warpsConfig;
    }

    public WarpService getWarpService() {
        return warpService;
    }

    public WarpGuiService getWarpGuiService() {
        return warpGuiService;
    }

    public WarpTeleportService getWarpTeleportService() {
        return warpTeleportService;
    }

    public FileConfiguration getHomesConfig() {
        return homesConfig;
    }

    public HomeService getHomeService() {
        return homeService;
    }

    public HomeGuiService getHomeGuiService() {
        return homeGuiService;
    }

    public HomeTeleportService getHomeTeleportService() {
        return homeTeleportService;
    }

    public FileConfiguration getTpaConfig() {
        return tpaConfig;
    }

    public TpaRequestService getTpaRequestService() {
        return tpaRequestService;
    }

    public TpaGuiService getTpaGuiService() {
        return tpaGuiService;
    }

    public TpaTeleportService getTpaTeleportService() {
        return tpaTeleportService;
    }

    public TpaGuiListener getTpaGuiListener() {
        return tpaGuiListener;
    }

    public AsyncExecutor getAsyncExecutor() {
        return asyncExecutor;
    }

    public FileConfiguration getEconomyConfig() {
        return economyConfig;
    }

    public EconomyService getEconomyService() {
        return economyService;
    }

    public SellGuiService getSellGuiService() {
        return sellGuiService;
    }

    public SellGuiListener getSellGuiListener() {
        return sellGuiListener;
    }

    public SellPriceService getSellPriceService() {
        return sellPriceService;
    }

    public ItemWorthService getItemWorthService() {
        return itemWorthService;
    }

    public WorthGuiService getWorthGuiService() {
        return worthGuiService;
    }

    public FileConfiguration getEconomyHistoryConfig() {
        return economyHistoryConfig;
    }

    public EconomyHistoryService getEconomyHistoryService() {
        return economyHistoryService;
    }

    public EconomyHistoryGuiService getEconomyHistoryGuiService() {
        return economyHistoryGuiService;
    }

    public NameTagHandle getNameTagService() {
        return nameTagService;
    }

    public DatabaseService getDatabaseService() {
        return databaseService;
    }

    public YamlBlobStore getYamlBlobStore() {
        return yamlBlobStore;
    }

    public boolean isPunishBypass(Player player) {
        if (player == null || !player.hasPermission("rarutils.punish.bypass")) {
            return false;
        }
        return adminSettingsService.bypassesPunishments(player);
    }

    public boolean bypassesMutes(Player player) {
        if (player == null) {
            return false;
        }
        return adminSettingsService.bypassesMutes(player);
    }

    public PunishmentManager getPunishmentManager() {
        return punishmentManager;
    }

    public PunishMessageService getPunishMessageService() {
        return punishMessageService;
    }

    public PunishPresetManager getPunishPresetManager() {
        return punishPresetManager;
    }

    public PunishmentListener getPunishmentListener() {
        return punishmentListener;
    }

    public CrateSystem getCrateSystem() {
        return crateSystem;
    }

    public ScheduledKeyAllService getScheduledKeyAllService() {
        return scheduledKeyAllService;
    }

    public FileConfiguration getSpawnersConfig() {
        return spawnersConfig;
    }

    public FileConfiguration getShopConfig() {
        return shopConfig;
    }

    public ShopGuiService getShopGuiService() {
        return shopGuiService;
    }

    public FileConfiguration getGuideConfig() {
        return guideConfig;
    }

    public GuideGuiService getGuideGuiService() {
        return guideGuiService;
    }

    public FileConfiguration getCoinflipConfig() {
        return coinflipConfig;
    }

    public CoinflipService getCoinflipService() {
        return coinflipService;
    }

    public CoinflipGuiService getCoinflipGuiService() {
        return coinflipGuiService;
    }

    public FileConfiguration getStatsConfig() {
        return statsConfig;
    }

    public FileConfiguration getLeaderboardsConfig() {
        return leaderboardsConfig;
    }

    public PlayerStatsService getPlayerStatsService() {
        return playerStatsService;
    }

    public StatsGuiService getStatsGuiService() {
        return statsGuiService;
    }

    public LeaderboardGuiService getLeaderboardGuiService() {
        return leaderboardGuiService;
    }

    public SpawnerService getSpawnerService() {
        return spawnerService;
    }

    public SpawnerGuiService getSpawnerGuiService() {
        return spawnerGuiService;
    }

    public FileConfiguration getSocialConfig() {
        return socialConfig;
    }

    public PlayerPresenceService getPlayerPresenceService() {
        return playerPresenceService;
    }

    public PrivateMessageService getPrivateMessageService() {
        return privateMessageService;
    }

    public CrossServerService getCrossServerService() {
        return crossServerService;
    }

    public ServerStatusMonitorService getServerStatusMonitorService() {
        return serverStatusMonitorService;
    }

    public CrossRegionChatService getCrossRegionChatService() {
        return crossRegionChatService;
    }

    public RedisService getRedisService() {
        return redisService;
    }

    public CrossServerRtpService getCrossServerRtpService() {
        return crossServerRtpService;
    }

    public void startCrossServerServices() {
        if (!featureManager.isEnabled("crossserver")) {
            return;
        }
        stopCrossServerServices();
        crossServerSessionService = new CrossServerSessionService(this);
        try {
            redisService = new RedisService(this);
            redisService.connect();

            if (!databaseService.isCrossServerEnabled()) {
                return;
            }

            crossServerService = new CrossServerService(this, asyncExecutor);
            crossServerService.start();

            serverStatusMonitorService = new ServerStatusMonitorService(this);
            serverStatusMonitorService.start();

            crossRegionChatService = new CrossRegionChatService(this, asyncExecutor);
            crossRegionChatService.start();

            crossServerRtpService = new CrossServerRtpService(this);
            crossServerRtpService.start();

            crossServerParticleTask = new CrossServerParticleTask(this);
            crossServerParticleTask.runTaskTimer(this, 8L, 8L);
        } catch (Exception ex) {
            getLogger().severe("Failed to initialize cross-server features: " + ex.getMessage());
        }
    }

    public void stopCrossServerServices() {
        if (crossServerParticleTask != null) {
            crossServerParticleTask.cancel();
            crossServerParticleTask = null;
        }
        if (crossRegionChatService != null) {
            crossRegionChatService.shutdown();
            crossRegionChatService = null;
        }
        if (serverStatusMonitorService != null) {
            serverStatusMonitorService.shutdown();
            serverStatusMonitorService = null;
        }
        if (crossServerRtpService != null) {
            crossServerRtpService.shutdown();
            crossServerRtpService = null;
        }
        if (crossServerService != null) {
            crossServerService.shutdown();
            crossServerService = null;
        }
        if (redisService != null) {
            redisService.shutdown();
            redisService = null;
        }
        crossServerSessionService = null;
    }

    public void restartCrossServerServices() {
        getServer().getScheduler().runTask(this, this::startCrossServerServices);
    }

    public FileConfiguration getSecurityConfig() {
        return securityConfig;
    }

    public SpawnStashService getSpawnStashService() {
        return spawnStashService;
    }

    public SpawnPlayerDecoyService getSpawnPlayerDecoyService() {
        return spawnPlayerDecoyService;
    }

    public FileConfiguration getBorderConfig() {
        return borderConfig;
    }

    public FileConfiguration getCommonGuiConfig() {
        return commonGuiConfig;
    }

    public ServerDisplayNameService getServerDisplayNameService() {
        return serverDisplayNameService;
    }

    public CrossServerSessionService getCrossServerSessionService() {
        return crossServerSessionService;
    }

    public ObfuscationService getObfuscationService() {
        return obfuscationService;
    }

    public EntityLimiterListener getEntityLimiterListener() {
        return entityLimiterListener;
    }

    private void registerPlaceholders() {
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
        }
        placeholderExpansion = new RarUtilsPlaceholderExpansion(this);
        placeholderExpansion.register();
    }

    public List<String> getProxyServerNames() {
        if (serverDisplayNameService == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(serverDisplayNameService.knownServerIds());
    }

}


