package net.rarsmp.rarutils;



import net.rarsmp.rarutils.command.AdminChatCommand;
import net.rarsmp.rarutils.command.AdminCommand;
import net.rarsmp.rarutils.command.AdminSettingsCommand;
import net.rarsmp.rarutils.command.AltsCommand;
import net.rarsmp.rarutils.command.ChatHistoryCommand;
import net.rarsmp.rarutils.command.ChatMonitorCommand;

import net.rarsmp.rarutils.command.ColorTestCommand;

import net.rarsmp.rarutils.command.CreativeCommand;

import net.rarsmp.rarutils.command.FlyCommand;
import net.rarsmp.rarutils.command.GamemodeCommand;

import net.rarsmp.rarutils.command.RtpCommand;
import net.rarsmp.rarutils.command.SpawnCommand;
import net.rarsmp.rarutils.command.StorePurchaseCommand;

import net.rarsmp.rarutils.command.RarCommand;

import net.rarsmp.rarutils.command.RarUtilsReloadCommand;

import net.rarsmp.rarutils.command.ScoreboardCommand;
import net.rarsmp.rarutils.command.SettingsCommand;
import net.rarsmp.rarutils.language.LanguageGuiListener;
import net.rarsmp.rarutils.language.LanguageGuiService;
import net.rarsmp.rarutils.language.LanguageContextListener;
import net.rarsmp.rarutils.language.LanguageJoinListener;
import net.rarsmp.rarutils.language.LanguageLocaleListener;
import net.rarsmp.rarutils.language.LanguageService;
import net.rarsmp.rarutils.language.command.LanguageCommand;

import net.rarsmp.rarutils.command.StaffChatCommand;
import net.rarsmp.rarutils.command.MonitorCommand;
import net.rarsmp.rarutils.command.StaffHistoryCommand;
import net.rarsmp.rarutils.command.DevModeCommand;
import net.rarsmp.rarutils.command.DevSettingsCommand;
import net.rarsmp.rarutils.command.StaffSettingsCommand;

import net.rarsmp.rarutils.command.SpectatorCommand;
import net.rarsmp.rarutils.command.SurvivalCommand;

import net.rarsmp.rarutils.command.GtpCommand;
import net.rarsmp.rarutils.command.PingCommand;
import net.rarsmp.rarutils.command.ServerSwitchCommand;
import net.rarsmp.rarutils.command.OfflineTeleportCommand;
import net.rarsmp.rarutils.command.TeleportCommand;
import net.rarsmp.rarutils.command.TpAutoCommand;
import net.rarsmp.rarutils.command.SfmodeCommand;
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
import net.rarsmp.rarutils.security.ExploitFixerListener;
import net.rarsmp.rarutils.security.ExploitFixerService;
import net.rarsmp.rarutils.security.HackClientBlockerListener;
import net.rarsmp.rarutils.security.HackClientBlockerService;
import net.rarsmp.rarutils.security.AntiFreecamBootstrap;
import net.rarsmp.rarutils.security.AntiFreecamListener;
import net.rarsmp.rarutils.security.AntiPlayerEspListener;
import net.rarsmp.rarutils.security.AntiPlayerEspService;
import net.rarsmp.rarutils.security.AntiFreecamService;
import net.rarsmp.rarutils.security.AntiSeedCrackListener;
import net.rarsmp.rarutils.security.AntiSeedCrackService;
import net.rarsmp.rarutils.security.EntityLimiterListener;
import net.rarsmp.rarutils.security.ObfuscationService;
import net.rarsmp.rarutils.security.PluginHiderBootstrap;
import net.rarsmp.rarutils.security.PluginHiderListener;
import net.rarsmp.rarutils.security.PluginHiderService;
import net.rarsmp.rarutils.security.RedstoneLimiterListener;
import net.rarsmp.rarutils.security.SecurityMoveListener;
import net.rarsmp.rarutils.security.SecurityOpStateListener;
import net.rarsmp.rarutils.security.SecurityProtectionListener;
import net.rarsmp.rarutils.security.SpawnPlayerDecoyListener;
import net.rarsmp.rarutils.security.SpawnPlayerDecoyService;
import net.rarsmp.rarutils.security.SpawnStashService;
import net.rarsmp.rarutils.security.TotemDetectionListener;
import net.rarsmp.rarutils.guard.BypassGuardCommand;
import net.rarsmp.rarutils.guard.GuardCommand;
import net.rarsmp.rarutils.guard.GuardDeathListener;
import net.rarsmp.rarutils.guard.CombatSafeZoneBarrierService;
import net.rarsmp.rarutils.guard.CombatSafeZoneListener;
import net.rarsmp.rarutils.guard.GuardListener;
import net.rarsmp.rarutils.guard.GuardService;
import net.rarsmp.rarutils.guard.GuardDoubleJumpListener;
import net.rarsmp.rarutils.guard.GuardRegionSettingsGuiService;
import net.rarsmp.rarutils.guard.GuardRegionSettingsListener;
import net.rarsmp.rarutils.guard.GuardMobSpawnListener;
import net.rarsmp.rarutils.guard.GuardHungerListener;
import net.rarsmp.rarutils.guard.GuardSpawnCenterListener;
import net.rarsmp.rarutils.guard.GuardSpawnEffectListener;
import net.rarsmp.rarutils.guard.GuardZoneNotifyListener;
import net.rarsmp.rarutils.guard.GuardZonePresenceListener;
import net.rarsmp.rarutils.guard.RtpZoneService;
import net.rarsmp.rarutils.portal.PortalZoneCommand;
import net.rarsmp.rarutils.portal.PortalZoneListener;
import net.rarsmp.rarutils.portal.PortalZoneService;
import net.rarsmp.rarutils.portal.PortalZoneSettingsGuiService;
import net.rarsmp.rarutils.portal.PortalZoneSettingsListener;
import net.rarsmp.rarutils.portal.PortalZoneTeleportService;
import net.rarsmp.rarutils.sus.AnticheatSusListener;
import net.rarsmp.rarutils.sus.ActivityPatternSusListener;
import net.rarsmp.rarutils.sus.RelogDetectionListener;
import net.rarsmp.rarutils.sus.RtpSusListener;
import net.rarsmp.rarutils.sus.RtpSusTracker;
import net.rarsmp.rarutils.sus.SusGuiListener;
import net.rarsmp.rarutils.sus.SusGuiService;
import net.rarsmp.rarutils.sus.SuspicionService;
import net.rarsmp.rarutils.vulcan.VulcanEnforcementListener;
import net.rarsmp.rarutils.vulcan.VulcanIntegrationService;
import net.rarsmp.rarutils.vulcan.SilentAimDetectorListener;
import net.rarsmp.rarutils.vulcan.VulcanViolationResetListener;
import net.rarsmp.rarutils.voicechat.VoiceChatIntegration;
import net.rarsmp.rarutils.voicechat.command.VoiceModCommand;
import net.rarsmp.rarutils.voicechat.command.VoiceTermsCommand;
import net.rarsmp.rarutils.command.SusCommand;
import net.rarsmp.rarutils.service.FlyService;
import net.rarsmp.rarutils.service.GamemodeAccessService;
import net.rarsmp.rarutils.service.SpectatorHideService;
import net.rarsmp.rarutils.service.TimedAnnouncementService;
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
import net.rarsmp.rarutils.crossserver.ServerPingService;
import net.rarsmp.rarutils.crossserver.CrossServerInventoryListener;
import net.rarsmp.rarutils.crossserver.CrossServerInventoryService;
import net.rarsmp.rarutils.crossserver.CrossServerLimboService;
import net.rarsmp.rarutils.crossserver.ServerStatusMonitorService;
import net.rarsmp.rarutils.listener.ServerRestartListener;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.command.HideChatCommand;
import net.rarsmp.rarutils.command.NameScrambleCommand;
import net.rarsmp.rarutils.command.NightVisionCommand;
import net.rarsmp.rarutils.command.ToggleMsgCommand;
import net.rarsmp.rarutils.command.ServerStatusDismissCommand;
import net.rarsmp.rarutils.crossserver.ServerAccess;
import net.rarsmp.rarutils.crossserver.command.ServerCommand;
import net.rarsmp.rarutils.crossserver.command.ServerMoveCommand;
import net.rarsmp.rarutils.crossserver.command.TpBorderCommand;
import net.rarsmp.rarutils.crate.KeyAllCommand;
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
import net.rarsmp.rarutils.spawner.SpawnerItems;
import net.rarsmp.rarutils.spawner.SpawnerService;
import net.rarsmp.rarutils.spawner.command.ClearSpawnersCommand;
import net.rarsmp.rarutils.spawner.command.SpawnersCommand;
import net.rarsmp.rarutils.shop.ShopGuiService;
import net.rarsmp.rarutils.shop.command.ShopCommand;
import net.rarsmp.rarutils.shop.ShopGuiListener;
import net.rarsmp.rarutils.guide.GuideGuiService;
import net.rarsmp.rarutils.guide.GuideGuiListener;
import net.rarsmp.rarutils.guide.command.GuideCommand;
import net.rarsmp.rarutils.quests.QuestProgressListener;
import net.rarsmp.rarutils.quests.QuestRegistry;
import net.rarsmp.rarutils.quests.QuestRepository;
import net.rarsmp.rarutils.quests.QuestService;
import net.rarsmp.rarutils.quests.QuestsGuiListener;
import net.rarsmp.rarutils.quests.QuestsGuiService;
import net.rarsmp.rarutils.quests.command.QuestsCommand;
import net.rarsmp.rarutils.rewards.RewardRegistry;
import net.rarsmp.rarutils.rewards.RewardRepository;
import net.rarsmp.rarutils.rewards.RewardService;
import net.rarsmp.rarutils.rewards.RewardsGuiListener;
import net.rarsmp.rarutils.rewards.RewardsGuiService;
import net.rarsmp.rarutils.rewards.command.RewardsCommand;
import net.rarsmp.rarutils.coinflip.CoinflipService;
import net.rarsmp.rarutils.coinflip.CoinflipGuiService;
import net.rarsmp.rarutils.coinflip.CoinflipGuiListener;
import net.rarsmp.rarutils.coinflip.command.CoinflipCommand;
import net.rarsmp.rarutils.bounty.BountyGuiListener;
import net.rarsmp.rarutils.bounty.BountyGuiService;
import net.rarsmp.rarutils.bounty.BountyListener;
import net.rarsmp.rarutils.bounty.BountyService;
import net.rarsmp.rarutils.bounty.command.BountiesCommand;
import net.rarsmp.rarutils.bounty.command.BountyCommand;
import net.rarsmp.rarutils.team.TeamGuiService;
import net.rarsmp.rarutils.team.TeamListener;
import net.rarsmp.rarutils.team.TeamService;
import net.rarsmp.rarutils.team.TeamSignListener;
import net.rarsmp.rarutils.team.TeamSignService;
import net.rarsmp.rarutils.team.TeamTeleportService;
import net.rarsmp.rarutils.team.command.TeamCommand;
import net.rarsmp.rarutils.duel.DuelChatService;
import net.rarsmp.rarutils.duel.DuelArenaService;
import net.rarsmp.rarutils.duel.DuelGuiListener;
import net.rarsmp.rarutils.duel.DuelGuiService;
import net.rarsmp.rarutils.duel.DuelListener;
import net.rarsmp.rarutils.duel.DuelReplayListener;
import net.rarsmp.rarutils.duel.DuelReplayPlaybackService;
import net.rarsmp.rarutils.duel.DuelReplayRecorder;
import net.rarsmp.rarutils.duel.DuelService;
import net.rarsmp.rarutils.duel.DuelStatsService;
import net.rarsmp.rarutils.duel.DuelSpectateGuiListener;
import net.rarsmp.rarutils.duel.DuelSpectateGuiService;
import net.rarsmp.rarutils.duel.DuelSpectateSignListener;
import net.rarsmp.rarutils.duel.DuelSpectateSignService;
import net.rarsmp.rarutils.duel.DuelSpectatorListener;
import net.rarsmp.rarutils.duel.DuelSpectatorService;
import net.rarsmp.rarutils.duel.command.DrawCommand;
import net.rarsmp.rarutils.duel.command.DuelCommand;
import net.rarsmp.rarutils.duel.command.LeaveCommand;
import net.rarsmp.rarutils.duel.command.QueueCommand;
import net.rarsmp.rarutils.duel.command.SpectateCommand;
import net.rarsmp.rarutils.discord.DiscordLogService;
import net.rarsmp.rarutils.goliath.GoliathService;
import net.rarsmp.rarutils.goliath.command.ApiCommand;
import net.rarsmp.rarutils.goliath.command.MatchReplayCommand;
import net.rarsmp.rarutils.stats.KillstreakService;
import net.rarsmp.rarutils.stats.LeaderboardGuiService;
import net.rarsmp.rarutils.stats.LeaderboardRankAnnouncementService;
import net.rarsmp.rarutils.stats.PlayerStatsListener;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import net.rarsmp.rarutils.stats.LeaderboardGuiListener;
import net.rarsmp.rarutils.stats.StatsGuiListener;
import net.rarsmp.rarutils.stats.StatsGuiService;
import net.rarsmp.rarutils.stats.command.LeaderboardsCommand;
import net.rarsmp.rarutils.stats.command.PlaytimeCommand;
import net.rarsmp.rarutils.stats.command.StatsCommand;
import net.rarsmp.rarutils.shardshop.AfkGuiListener;
import net.rarsmp.rarutils.shardshop.AfkGuiService;
import net.rarsmp.rarutils.shardshop.AfkIdleListener;
import net.rarsmp.rarutils.shardshop.AfkIdleService;
import net.rarsmp.rarutils.shardshop.AfkRewardService;
import net.rarsmp.rarutils.shardshop.AfkTeleportService;
import net.rarsmp.rarutils.shardshop.AfkZoneEffectListener;
import net.rarsmp.rarutils.shardshop.AfkZoneListener;
import net.rarsmp.rarutils.shardshop.AfkZoneService;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.shardshop.ShardshopRepository;
import net.rarsmp.rarutils.shardshop.WorldGuardAfkHook;
import net.rarsmp.rarutils.shardshop.command.AfkCommand;
import net.rarsmp.rarutils.shardshop.command.SetAfkCommand;
import net.rarsmp.rarutils.shardshop.command.UnsetAfkCommand;
import net.rarsmp.rarutils.shardshop.command.ShardsCommand;
import net.rarsmp.rarutils.shardshop.command.ShardAdminCommand;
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
import net.rarsmp.rarutils.punish.MuteCommunicationListener;
import net.rarsmp.rarutils.punish.MuteEnforcementService;
import net.rarsmp.rarutils.punish.PunishmentListener;
import net.rarsmp.rarutils.punish.PunishmentEscalationService;
import net.rarsmp.rarutils.punish.PunishmentManager;
import net.rarsmp.rarutils.punish.WarnEscalationService;
import net.rarsmp.rarutils.punish.command.BanHistoryCommand;
import net.rarsmp.rarutils.punish.command.BanListCommand;
import net.rarsmp.rarutils.punish.command.CheckIdentifierCommand;
import net.rarsmp.rarutils.punish.command.CheckPunishCommand;
import net.rarsmp.rarutils.punish.command.DirectPunishCommand;
import net.rarsmp.rarutils.punish.command.KickAllCommand;
import net.rarsmp.rarutils.punish.command.PunishCommand;
import net.rarsmp.rarutils.punish.command.PunishmentsCommand;
import net.rarsmp.rarutils.punish.command.UnpunishCommand;

import net.rarsmp.rarutils.features.FeatureManager;
import net.rarsmp.rarutils.kits.KitGuiListener;
import net.rarsmp.rarutils.kits.KitGuiService;
import net.rarsmp.rarutils.kits.KitService;
import net.rarsmp.rarutils.kits.command.EditKitCommand;
import net.rarsmp.rarutils.kits.command.KitAdminCommand;
import net.rarsmp.rarutils.kits.command.KitCommand;
import net.rarsmp.rarutils.kits.command.SetKitCommand;

import net.rarsmp.rarutils.gui.AdminSettingsGuiService;
import net.rarsmp.rarutils.gui.ChatHistoryGuiService;
import net.rarsmp.rarutils.gui.ChatMonitorGuiService;
import net.rarsmp.rarutils.gui.GuiService;
import net.rarsmp.rarutils.gui.rarsmp.RarsmpMenuService;
import net.rarsmp.rarutils.gui.RtpGuiService;
import net.rarsmp.rarutils.gui.SpawnGuiService;

import net.rarsmp.rarutils.gui.SettingsGuiService;

import net.rarsmp.rarutils.gui.MonitorGuiService;
import net.rarsmp.rarutils.gui.StaffHistoryGuiService;
import net.rarsmp.rarutils.gui.DevSettingsGuiService;
import net.rarsmp.rarutils.gui.StaffSettingsGuiService;

import net.rarsmp.rarutils.listener.AdminSettingsListener;
import net.rarsmp.rarutils.freemoney.FreeMoneyGuiListener;
import net.rarsmp.rarutils.freemoney.FreeMoneyGuiService;
import net.rarsmp.rarutils.freemoney.FreeMoneyService;
import net.rarsmp.rarutils.freemoney.command.FreeMoneyCommand;
import net.rarsmp.rarutils.market.MarketGuiListener;
import net.rarsmp.rarutils.market.MarketGuiService;
import net.rarsmp.rarutils.market.MarketService;
import net.rarsmp.rarutils.market.command.MarketCommand;
import net.rarsmp.rarutils.chat.ChatPauseService;
import net.rarsmp.rarutils.chatcolors.ChatColorRegistry;
import net.rarsmp.rarutils.chatcolors.ChatColorsGuiListener;
import net.rarsmp.rarutils.chatcolors.ChatColorsGuiService;
import net.rarsmp.rarutils.chatcolors.PlayerChatColorService;
import net.rarsmp.rarutils.chatcolors.command.ChatColorsCommand;
import net.rarsmp.rarutils.tags.PlayerTagService;
import net.rarsmp.rarutils.tags.TagRegistry;
import net.rarsmp.rarutils.tags.TagsGuiListener;
import net.rarsmp.rarutils.tags.TagsGuiService;
import net.rarsmp.rarutils.tags.command.TagsCommand;
import net.rarsmp.rarutils.killeffects.KillEffectAnimator;
import net.rarsmp.rarutils.killeffects.KillEffectListener;
import net.rarsmp.rarutils.killeffects.KillEffectRegistry;
import net.rarsmp.rarutils.killeffects.KillEffectsGuiListener;
import net.rarsmp.rarutils.killeffects.KillEffectsGuiService;
import net.rarsmp.rarutils.killeffects.PlayerKillEffectService;
import net.rarsmp.rarutils.killeffects.command.KillEffectsCommand;
import net.rarsmp.rarutils.shardshop.ShardshopGuiListener;
import net.rarsmp.rarutils.shardshop.ShardshopGuiService;
import net.rarsmp.rarutils.shardshop.command.ShardshopCommand;
import net.rarsmp.rarutils.shardshop.command.CosmeticShopCommand;
import net.rarsmp.rarutils.shardshop.command.TagshopCommand;
import net.rarsmp.rarutils.listener.ChatFilterListener;
import net.rarsmp.rarutils.listener.ChatFormatListener;
import net.rarsmp.rarutils.listener.ChatHistoryListener;
import net.rarsmp.rarutils.listener.ChatMonitorListener;
import net.rarsmp.rarutils.listener.AntiCrystalListener;
import net.rarsmp.rarutils.listener.CombatListener;
import net.rarsmp.rarutils.listener.CommandCooldownListener;
import net.rarsmp.rarutils.listener.CommandBlockerListener;

import net.rarsmp.rarutils.listener.GuiProtectionListener;
import net.rarsmp.rarutils.listener.JoinMessageListener;
import net.rarsmp.rarutils.listener.ClientJoinListener;
import net.rarsmp.rarutils.listener.DeathMessageListener;
import net.rarsmp.rarutils.listener.DeathScreenEnforcer;
import net.rarsmp.rarutils.listener.FlyEnforcerListener;
import net.rarsmp.rarutils.listener.GuiListener;
import net.rarsmp.rarutils.listener.TeleportMoveListener;
import net.rarsmp.rarutils.listener.RtpGuiListener;
import net.rarsmp.rarutils.rtpqueue.RtpQueueGuiListener;
import net.rarsmp.rarutils.rtpqueue.RtpQueueGuiService;
import net.rarsmp.rarutils.rtpqueue.RtpQueueListener;
import net.rarsmp.rarutils.rtpqueue.RtpQueueService;
import net.rarsmp.rarutils.rtpqueue.command.RtpQueueCommand;
import net.rarsmp.rarutils.listener.RtpWorldBlockerListener;
import net.rarsmp.rarutils.listener.SpawnGuiListener;
import net.rarsmp.rarutils.listener.SpawnTeleportListener;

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
import net.rarsmp.rarutils.warp.WarpShortcutListener;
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
import net.rarsmp.rarutils.listener.SfmodeListener;
import net.rarsmp.rarutils.listener.VanishListener;

import net.rarsmp.rarutils.listener.StaffChatListener;
import net.rarsmp.rarutils.listener.MonitorListener;
import net.rarsmp.rarutils.monitor.MonitorReturnService;
import net.rarsmp.rarutils.listener.StaffHistoryListener;
import net.rarsmp.rarutils.listener.DevModeListener;
import net.rarsmp.rarutils.listener.DevSettingsListener;
import net.rarsmp.rarutils.listener.SettingsAccessListener;
import net.rarsmp.rarutils.listener.CrossRegionChatListener;
import net.rarsmp.rarutils.listener.ChatPauseListener;
import net.rarsmp.rarutils.listener.ServerStatusMonitorListener;
import net.rarsmp.rarutils.listener.StaffSettingsListener;

import net.rarsmp.rarutils.service.AltService;

import net.rarsmp.rarutils.service.AdminSettingsService;
import net.rarsmp.rarutils.service.LastLocationService;
import net.rarsmp.rarutils.service.RtpTeleportService;
import net.rarsmp.rarutils.service.ServerShutdownAnnounceService;
import net.rarsmp.rarutils.service.SpawnTeleportService;
import net.rarsmp.rarutils.service.TeleportLockService;
import net.rarsmp.rarutils.rtp.RtpCooldownService;
import net.rarsmp.rarutils.rtp.RtpWorldToggleService;
import net.rarsmp.rarutils.spawn.SpawnCooldownService;
import net.rarsmp.rarutils.spawn.SpawnJoinListener;
import net.rarsmp.rarutils.spawn.SpawnRepository;
import net.rarsmp.rarutils.spawn.command.SetSpawnCommand;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.service.ClearLagService;
import net.rarsmp.rarutils.service.CombatService;
import net.rarsmp.rarutils.service.CommandCooldownService;
import net.rarsmp.rarutils.service.PeakPlayerService;
import net.rarsmp.rarutils.service.CommandBlockerService;

import net.rarsmp.rarutils.service.DatabaseService;
import net.rarsmp.rarutils.storage.YamlBlobStore;

import net.rarsmp.rarutils.service.GamemodeGrantService;
import net.rarsmp.rarutils.service.GamemodeSpeedService;
import net.rarsmp.rarutils.service.LinkService;
import net.rarsmp.rarutils.service.StorePurchaseAnnouncementService;

import net.rarsmp.rarutils.service.PlayerSettingsService;

import net.rarsmp.rarutils.service.SignSearchService;
import net.rarsmp.rarutils.service.SfmodeService;
import net.rarsmp.rarutils.service.VanishService;

import net.rarsmp.rarutils.service.StaffChatService;
import net.rarsmp.rarutils.service.StaffHistoryService;
import net.rarsmp.rarutils.service.DeathMessageService;
import net.rarsmp.rarutils.service.DevModeService;
import net.rarsmp.rarutils.service.DevSettingsService;
import net.rarsmp.rarutils.service.StaffSettingsService;

import net.rarsmp.rarutils.util.BasicCommandUtil;

import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.EmptyTabCompleter;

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

    private FileConfiguration monitorConfig;

    private FileConfiguration invSeeConfig;

    private FileConfiguration altsConfig;

    private FileConfiguration settingsConfig;

    private FileConfiguration languageConfig;

    private FileConfiguration messagesConfig;

    private FileConfiguration clientJoinConfig;

    private FileConfiguration deathMessagesConfig;

    private FileConfiguration vanishConfig;

    private FileConfiguration sfmodeConfig;

    private FileConfiguration chatFilterConfig;

    private FileConfiguration chatConfig;

    private ChatPauseService chatPauseService;

    private FileConfiguration tagsConfig;

    private FileConfiguration killEffectsConfig;

    private FileConfiguration chatColorsConfig;

    private FileConfiguration questsConfig;

    private FileConfiguration rewardsConfig;

    private FileConfiguration freeMoneyConfig;

    private FileConfiguration marketConfig;

    private FileConfiguration adminSettingsConfig;

    private FileConfiguration staffChatConfig;

    private FileConfiguration staffSettingsConfig;

    private FileConfiguration devSettingsConfig;

    private FileConfiguration devModeConfig;

    private FileConfiguration combatConfig;

    private FileConfiguration clearLagConfig;

    private FileConfiguration rtpConfig;

    private FileConfiguration rtpQueueConfig;

    private FileConfiguration spawnConfig;

    private FileConfiguration borderConfig;

    private FileConfiguration crossServerStatusConfig;

    private FileConfiguration commonGuiConfig;

    private FileConfiguration rarsmpMenuConfig;

    private FileConfiguration warpsConfig;

    private FileConfiguration spoofConfig;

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

    private FileConfiguration bountiesConfig;

    private FileConfiguration teamConfig;

    private FileConfiguration duelConfig;

    private FileConfiguration goliathConfig;

    private FileConfiguration statsConfig;

    private FileConfiguration leaderboardsConfig;

    private PlayerStatsService playerStatsService;

    private PeakPlayerService peakPlayerService;

    private StatsGuiService statsGuiService;

    private LeaderboardGuiService leaderboardGuiService;

    private LeaderboardRankAnnouncementService leaderboardRankAnnouncementService;

    private KillstreakService killstreakService;




    private FeatureManager featureManager;
    private net.rarsmp.rarutils.service.ThemeService themeService;
    private net.rarsmp.rarutils.feather.FeatherService featherService;
    private net.rarsmp.rarutils.tab.TabService tabService;
    private net.rarsmp.rarutils.service.LuckPermsAppearanceBridge luckPermsAppearanceBridge;
    private KitService kitService;
    private KitGuiService kitGuiService;

    private AsyncExecutor asyncExecutor;

    private DatabaseService databaseService;

    private YamlBlobStore yamlBlobStore;

    private LinkService linkService;
    private StorePurchaseAnnouncementService storePurchaseAnnouncementService;

    private GuiService guiService;

    private RarsmpMenuService rarsmpMenuService;

    private SettingsGuiService settingsGuiService;

    private StaffHistoryService staffHistoryService;

    private StaffHistoryGuiService staffHistoryGuiService;

    private MonitorGuiService monitorGuiService;

    private MonitorReturnService monitorReturnService;

    private InventorySnapshotService inventorySnapshotService;

    private InvSeeGuiService invSeeGuiService;

    private InvRollbackGuiService invRollbackGuiService;

    private SignSearchService signSearchService;

    private AltService altService;

    private CommandBlockerService commandBlockerService;

    private CommandCooldownService commandCooldownService;

    private PlayerSettingsService playerSettingsService;
    private LanguageService languageService;
    private LanguageGuiService languageGuiService;
    private net.rarsmp.rarutils.player.RandomCoordsService randomCoordsService;
    private net.rarsmp.rarutils.spoof.SpoofPlayerService spoofPlayerService;

    private VanishService vanishService;

    private SfmodeService sfmodeService;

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

    private GamemodeSpeedService gamemodeSpeedService;

    private GamemodeAccessService gamemodeAccessService;

    private FlyService flyService;

    private FlyEnforcerListener flyEnforcerListener;

    private GuardDoubleJumpListener guardDoubleJumpListener;

    private SpectatorHideService spectatorHideService;

    private TimedAnnouncementService timedAnnouncementService;

    private GuardService guardService;

    private GuardRegionSettingsGuiService guardRegionSettingsGuiService;

    private CombatSafeZoneBarrierService combatSafeZoneBarrierService;

    private RtpZoneService rtpZoneService;

    private PortalZoneService portalZoneService;

    private PortalZoneTeleportService portalZoneTeleportService;

    private PortalZoneSettingsGuiService portalZoneSettingsGuiService;

    private SuspicionService suspicionService;

    private SusGuiService susGuiService;

    private RtpSusTracker rtpSusTracker;

    private ActivityPatternSusListener activityPatternSusListener;

    private LastLocationService lastLocationService;

    private RtpCooldownService rtpCooldownService;

    private RtpWorldToggleService rtpWorldToggleService;

    private RtpGuiService rtpGuiService;

    private RtpTeleportService rtpTeleportService;

    private RtpQueueService rtpQueueService;

    private RtpQueueGuiService rtpQueueGuiService;

    private TeleportLockService teleportLockService;

    private SpawnCooldownService spawnCooldownService;

    private SpawnGuiService spawnGuiService;

    private SpawnTeleportService spawnTeleportService;

    private SpawnRepository spawnRepository;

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
    private net.rarsmp.rarutils.punish.PunishmentBypassService punishmentBypassService;

    private WarnEscalationService warnEscalationService;
    private PunishmentEscalationService punishmentEscalationService;

    private PunishMessageService punishMessageService;

    private PunishPresetManager punishPresetManager;

    private PunishmentListener punishmentListener;

    private MuteEnforcementService muteEnforcementService;

    private CrateSystem crateSystem;

    private ScheduledKeyAllService scheduledKeyAllService;

    private SpawnerService spawnerService;

    private ShopGuiService shopGuiService;

    private ShardshopGuiService shardshopGuiService;

    private TagRegistry tagRegistry;

    private PlayerTagService playerTagService;

    private TagsGuiService tagsGuiService;

    private KillEffectRegistry killEffectRegistry;

    private PlayerKillEffectService playerKillEffectService;

    private KillEffectsGuiService killEffectsGuiService;

    private KillEffectAnimator killEffectAnimator;

    private ChatColorRegistry chatColorRegistry;

    private PlayerChatColorService playerChatColorService;

    private ChatColorsGuiService chatColorsGuiService;

    private QuestRegistry questRegistry;
    private QuestRepository questRepository;
    private QuestService questService;
    private QuestsGuiService questsGuiService;

    private RewardRegistry rewardRegistry;
    private RewardRepository rewardRepository;
    private RewardService rewardService;
    private RewardsGuiService rewardsGuiService;

    private FreeMoneyService freeMoneyService;

    private FreeMoneyGuiService freeMoneyGuiService;

    private MarketService marketService;

    private MarketGuiService marketGuiService;

    private GuideGuiService guideGuiService;

    private CoinflipService coinflipService;

    private CoinflipGuiService coinflipGuiService;

    private BountyService bountyService;

    private BountyGuiService bountyGuiService;

    private TeamService teamService;

    private TeamGuiService teamGuiService;

    private TeamSignService teamSignService;

    private TeamTeleportService teamTeleportService;

    private DuelService duelService;

    private DuelGuiService duelGuiService;

    private DuelArenaService duelArenaService;

    private DuelStatsService duelStatsService;

    private DuelReplayRecorder duelReplayRecorder;

    private DuelReplayPlaybackService duelReplayPlaybackService;

    private DuelSpectatorService duelSpectatorService;

    private DuelSpectateGuiService duelSpectateGuiService;

    private DuelSpectateSignService duelSpectateSignService;

    private GoliathService goliathService;

    private DiscordLogService discordLogService;

    private SpawnerGuiService spawnerGuiService;

    private PlayerPresenceService playerPresenceService;

    private PrivateMessageService privateMessageService;

    private RedisService redisService;
    private CrossServerService crossServerService;
    private CrossServerInventoryService crossServerInventoryService;
    private ServerStatusMonitorService serverStatusMonitorService;
    private CrossServerLimboService crossServerLimboService;
    private ServerPingService serverPingService;
    private CrossRegionChatService crossRegionChatService;
    private CrossServerRtpService crossServerRtpService;
    private CrossServerParticleTask crossServerParticleTask;
    private CrossServerSessionService crossServerSessionService;
    private ServerDisplayNameService serverDisplayNameService;

    private FileConfiguration securityConfig;

    private FileConfiguration guardConfig;

    private FileConfiguration portalZonesConfig;

    private FileConfiguration susConfig;

    private FileConfiguration voiceModerationConfig;

    private VoiceChatIntegration voiceChatIntegration;

    private VulcanIntegrationService vulcanIntegrationService;

    private FileConfiguration announcementsConfig;

    private SpawnStashService spawnStashService;
    private SpawnPlayerDecoyService spawnPlayerDecoyService;

    private ObfuscationService obfuscationService;
    private AntiPlayerEspService antiPlayerEspService;
    private AntiFreecamService antiFreecamService;
    private AntiFreecamBootstrap antiFreecamBootstrap;
    private AntiSeedCrackService antiSeedCrackService;
    private ExploitFixerService exploitFixerService;
    private PluginHiderService pluginHiderService;
    private PluginHiderBootstrap pluginHiderBootstrap;

    private HackClientBlockerService hackClientBlockerService;
    private net.rarsmp.rarutils.toast.ToastService toastService;

    private net.rarsmp.rarutils.totemguard.TotemGuardService totemGuardService;

    private net.rarsmp.rarutils.bag.BagGuiService bagGuiService;

    private EntityLimiterListener entityLimiterListener;

    private ShardBalanceService shardBalanceService;

    private ShardshopRepository shardshopRepository;

    private AfkTeleportService afkTeleportService;

    private AfkGuiService afkGuiService;

    private AfkRewardService afkRewardService;
    private AfkIdleService afkIdleService;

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

        themeService = new net.rarsmp.rarutils.service.ThemeService(this);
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
        if (featureManager.isEnabled("store")) {
            storePurchaseAnnouncementService = new StorePurchaseAnnouncementService(this);
        }

        guiService = new GuiService(this);

        if (rarsmpMenuService == null) {
            rarsmpMenuService = new RarsmpMenuService(this);
        }
        rarsmpMenuService.reload(rarsmpMenuConfig);

        settingsGuiService = new SettingsGuiService(this);

        playerSettingsService = new PlayerSettingsService(this);
        if (featureManager.isEnabled("language")) {
            languageService = new LanguageService(this);
            languageGuiService = new LanguageGuiService(this);
        }
        randomCoordsService = new net.rarsmp.rarutils.player.RandomCoordsService(this);

        staffHistoryService = new StaffHistoryService(this);

        staffHistoryService.load();

        staffHistoryGuiService = new StaffHistoryGuiService(this);

        monitorGuiService = new MonitorGuiService(this);

        monitorReturnService = new MonitorReturnService(this);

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
        sfmodeService = new SfmodeService(this);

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
        gamemodeSpeedService = new GamemodeSpeedService(this);
        gamemodeAccessService = new GamemodeAccessService(this);
        if (featureManager.isEnabled("fly") || featureManager.isEnabled("gamemode")) {
            flyService = new FlyService(this);
            flyEnforcerListener = new FlyEnforcerListener(this);
            getServer().getPluginManager().registerEvents(flyEnforcerListener, this);
        }
        spectatorHideService = new SpectatorHideService(this);
        getServer().getPluginManager().registerEvents(spectatorHideService, this);

        if (featureManager.isEnabled("announcements")) {
            timedAnnouncementService = new TimedAnnouncementService(this);
            timedAnnouncementService.start();
        }

        if (featureManager.isEnabled("guard")) {
            guardService = new GuardService(this);
            guardRegionSettingsGuiService = new GuardRegionSettingsGuiService(this);
            rtpZoneService = new RtpZoneService(this);
            rtpZoneService.start();
        }

        if (featureManager.isEnabled("portal-zones")) {
            portalZoneService = new PortalZoneService(this);
            portalZoneTeleportService = new PortalZoneTeleportService(this);
            portalZoneSettingsGuiService = new PortalZoneSettingsGuiService(this);
        }

        if (featureManager.isEnabled("sus")) {
            suspicionService = new SuspicionService(this);
            susGuiService = new SusGuiService(this);
            rtpSusTracker = new RtpSusTracker(this);
        }

        lastLocationService = new LastLocationService(this);

        lastLocationService.load();

        if (featureManager.isEnabled("rtp")) {
            rtpCooldownService = new RtpCooldownService(this);
            rtpWorldToggleService = new RtpWorldToggleService(this);
            rtpGuiService = new RtpGuiService(this);
            rtpTeleportService = new RtpTeleportService(this);
        }

        if (featureManager.isEnabled("rtpqueue") && rtpTeleportService != null && rtpGuiService != null) {
            rtpQueueService = new RtpQueueService(this);
            rtpQueueGuiService = new RtpQueueGuiService(this);
        }

        if (featureManager.isEnabled("spawn")) {
            spawnCooldownService = new SpawnCooldownService(this);
            spawnGuiService = new SpawnGuiService(this);
            spawnTeleportService = new SpawnTeleportService(this);
            spawnRepository = new SpawnRepository(this);
            spawnRepository.bind(spawnConfig);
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
            afkIdleService = new AfkIdleService(this);
            afkIdleService.start();
            shardshopGuiService = new ShardshopGuiService(this);
        }

        if (featureManager.isEnabled("tags")) {
            tagRegistry = new TagRegistry(this);
            playerTagService = new PlayerTagService(this, tagRegistry);
            tagsGuiService = new TagsGuiService(this);
        }

        if (featureManager.isEnabled("killeffects")) {
            killEffectRegistry = new KillEffectRegistry(this);
            playerKillEffectService = new PlayerKillEffectService(this, killEffectRegistry);
            killEffectsGuiService = new KillEffectsGuiService(this);
            killEffectAnimator = new KillEffectAnimator(this);
        }

        if (featureManager.isEnabled("chatcolors")) {
            chatColorRegistry = new ChatColorRegistry(this);
            playerChatColorService = new PlayerChatColorService(this, chatColorRegistry);
            chatColorsGuiService = new ChatColorsGuiService(this);
        }

        if (featureManager.isEnabled("quests")) {
            questRegistry = new QuestRegistry(this);
            questRegistry.reload();
            questRepository = new QuestRepository(this);
            questRepository.load();
            questService = new QuestService(this, questRegistry, questRepository);
            questService.start();
            questsGuiService = new QuestsGuiService(this);

            rewardRegistry = new RewardRegistry(this);
            rewardRegistry.reload();
            rewardRepository = new RewardRepository(this);
            rewardRepository.load();
            rewardService = new RewardService(this, rewardRegistry, rewardRepository);
            rewardsGuiService = new RewardsGuiService(this);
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

        if (featureManager.isEnabled("freemoney")) {
            if (shardBalanceService == null) {
                shardBalanceService = new ShardBalanceService(this);
                shardBalanceService.load();
            }
            freeMoneyService = new FreeMoneyService(this);
            freeMoneyGuiService = new FreeMoneyGuiService(this);
        }

        if (featureManager.isEnabled("market")) {
            marketService = new MarketService(this);
            marketGuiService = new MarketGuiService(this);
        }

        if (featureManager.isEnabled("shop") && economyService != null) {
            shopGuiService = new ShopGuiService(this);
        }

        if (featureManager.isEnabled("guide")) {
            guideGuiService = new GuideGuiService(this);
        }

        if (featureManager.isEnabled("stats")) {
            playerStatsService = new PlayerStatsService(this);
            peakPlayerService = new PeakPlayerService(this);
            statsGuiService = new StatsGuiService(this);
            leaderboardGuiService = new LeaderboardGuiService(this);
            leaderboardRankAnnouncementService = new LeaderboardRankAnnouncementService(this);
            killstreakService = new KillstreakService(this);
        }

        if (featureManager.isEnabled("coinflip")) {
            if (economyService == null) {
                getLogger().warning("Coinflip is enabled but economy failed to load — set features.economy: true in config.yml");
            } else {
                coinflipService = new CoinflipService(this);
                coinflipGuiService = new CoinflipGuiService(this);
            }
        }

        if (featureManager.isEnabled("bounties") && economyService != null) {
            bountyService = new BountyService(this);
            bountyGuiService = new BountyGuiService(this);
        }

        if (featureManager.isEnabled("team")) {
            teamService = new TeamService(this);
            teamGuiService = new TeamGuiService(this);
            teamSignService = new TeamSignService(this);
            teamTeleportService = new TeamTeleportService(this);
        }

        if (featureManager.isEnabled("duel")) {
            DuelChatService duelChatService = new DuelChatService(this);
            duelArenaService = new DuelArenaService(this);
            duelStatsService = new DuelStatsService(this);
            duelReplayRecorder = new DuelReplayRecorder(this);
            duelReplayPlaybackService = new DuelReplayPlaybackService(this);
            duelSpectatorService = new DuelSpectatorService(this);
            duelSpectateGuiService = new DuelSpectateGuiService(this);
            duelSpectateSignService = new DuelSpectateSignService(this);
            duelService = new DuelService(this, duelChatService);
            duelGuiService = new DuelGuiService(this);
        }

        if (featureManager.isEnabled("goliath")) {
            goliathService = new GoliathService(this);
            goliathService.enable();
        }

        if (featureManager.isEnabled("goliath") || featureManager.isEnabled("punish") || featureManager.isEnabled("chatfilter")) {
            discordLogService = new DiscordLogService(this,
                    goliathService != null ? goliathService.getWebhookService() : null);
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
            punishmentBypassService = new net.rarsmp.rarutils.punish.PunishmentBypassService(this);
            warnEscalationService = new WarnEscalationService(this);
            punishmentEscalationService = new PunishmentEscalationService(this);
            punishPresetManager = new PunishPresetManager(this);
            punishmentListener = new PunishmentListener(this);
            muteEnforcementService = new MuteEnforcementService(this);
            muteEnforcementService.start();
        }

        if (featureManager.isEnabled("crates")) {
            crateSystem = new CrateSystem(this);
            scheduledKeyAllService = new ScheduledKeyAllService(this);
            scheduledKeyAllService.start();
        }

        if (featureManager.isEnabled("spawners")) {
            SpawnerItems.init(this);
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
            obfuscationService = new ObfuscationService(this);
            obfuscationService.start();
            antiPlayerEspService = new AntiPlayerEspService(this);
            antiPlayerEspService.start();
            antiSeedCrackService = new AntiSeedCrackService(this);
            exploitFixerService = new ExploitFixerService(this);
            hackClientBlockerService = new HackClientBlockerService(this);
            toastService = new net.rarsmp.rarutils.toast.ToastService(this);
            totemGuardService = new net.rarsmp.rarutils.totemguard.TotemGuardService(this);
            bagGuiService = new net.rarsmp.rarutils.bag.BagGuiService(this);
            pluginHiderService = new PluginHiderService(this);
            pluginHiderService.reload();
            getServer().getPluginManager().registerEvents(new PluginHiderListener(pluginHiderService), this);
            entityLimiterListener = new EntityLimiterListener(this);
            entityLimiterListener.start();
            if (net.rarsmp.rarutils.integration.PacketEventsSupport.isOnClasspath()) {
                try {
                    spawnPlayerDecoyService = new SpawnPlayerDecoyService(this);
                    spawnPlayerDecoyService.start();
                    antiFreecamService = new AntiFreecamService(this);
                    antiFreecamBootstrap = new AntiFreecamBootstrap(this, antiFreecamService);
                    antiFreecamBootstrap.start();
                    pluginHiderBootstrap = new PluginHiderBootstrap(this, pluginHiderService);
                    pluginHiderBootstrap.start();
                } catch (Throwable ex) {
                    getLogger().log(java.util.logging.Level.WARNING,
                            "Packet-based security features disabled (decoys, anti-freecam, plugin hider packets)", ex);
                }
            } else if (net.rarsmp.rarutils.integration.PacketEventsSupport.isInstalled()) {
                getLogger().warning(
                        "PacketEvents is installed but not on RarUtils classpath — restart the server after updating RarUtils.");
            }
        }

        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        kitService = new KitService(this);
        kitService.load();
        kitGuiService = new KitGuiService(this);

        registerPlaceholders();



        registerFeatures();

        if (featureManager.isEnabled("vulcan-integration")) {
            vulcanIntegrationService = new VulcanIntegrationService(this);
        }

        if (featureManager.isEnabled("voice-moderation")) {
            voiceChatIntegration = new VoiceChatIntegration(this);
            voiceChatIntegration.enable();
        }

        getServer().getPluginManager().registerEvents(new KitGuiListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiProtectionListener(), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        getServer().getPluginManager().registerEvents(new SettingsListener(this), this);
        getServer().getPluginManager().registerEvents(new JoinMessageListener(this), this);

        getServer().getPluginManager().registerEvents(new StaffHistoryListener(this), this);

        if (featureManager.isEnabled("monitor")) {
            getServer().getPluginManager().registerEvents(new MonitorListener(this), this);
            getServer().getPluginManager().registerEvents(monitorReturnService, this);
        }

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

        if (featureManager.isEnabled("sfmode")) {

            getServer().getPluginManager().registerEvents(new SfmodeListener(this), this);

        }

        if (featureManager.isEnabled("chatfilter")) {

            getServer().getPluginManager().registerEvents(new ChatFilterListener(this), this);

            getServer().getPluginManager().registerEvents(new ChatHistoryListener(this), this);

            getServer().getPluginManager().registerEvents(new ChatMonitorListener(this), this);

        }

        if (featureManager.isEnabled("chatformat")) {
            getServer().getPluginManager().registerEvents(new ChatFormatListener(this), this);
        }

        if (featureManager.isEnabled("language")) {
            getServer().getPluginManager().registerEvents(new LanguageJoinListener(this), this);
            getServer().getPluginManager().registerEvents(new LanguageContextListener(), this);
            getServer().getPluginManager().registerEvents(new LanguageGuiListener(this), this);
            if (languageService != null) {
                getServer().getPluginManager().registerEvents(new LanguageLocaleListener(languageService), this);
            }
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

        if (featureManager.isEnabled("adminsettings") || featureManager.isEnabled("devsettings")) {

            getServer().getPluginManager().registerEvents(new SettingsAccessListener(this), this);

        }

        if (featureManager.isEnabled("devmode")) {

            getServer().getPluginManager().registerEvents(new DevModeListener(this), this);

        }

        if (featureManager.isEnabled("combat")) {

            getServer().getPluginManager().registerEvents(new CombatListener(this), this);
            getServer().getPluginManager().registerEvents(new AntiCrystalListener(this), this);

        }

        if (featureManager.isEnabled("rtp")) {
            getServer().getPluginManager().registerEvents(new RtpGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new RtpWorldBlockerListener(this), this);
        }

        if (featureManager.isEnabled("rtpqueue") && rtpQueueService != null) {
            getServer().getPluginManager().registerEvents(new RtpQueueGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new RtpQueueListener(this), this);
        }

        if (featureManager.isEnabled("spawn")) {
            getServer().getPluginManager().registerEvents(new SpawnGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new SpawnTeleportListener(this), this);
            getServer().getPluginManager().registerEvents(new SpawnJoinListener(this), this);
        }

        if (featureManager.isEnabled("shardshop") && afkRewardService != null) {
            getServer().getPluginManager().registerEvents(afkRewardService, this);
            getServer().getPluginManager().registerEvents(new AfkIdleListener(this), this);
            getServer().getPluginManager().registerEvents(new AfkGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new AfkZoneListener(this), this);
            getServer().getPluginManager().registerEvents(new AfkZoneEffectListener(this), this);
            if (shardshopGuiService != null) {
                getServer().getPluginManager().registerEvents(new ShardshopGuiListener(this), this);
            }
        }

        if (featureManager.isEnabled("tags") && tagsGuiService != null) {
            getServer().getPluginManager().registerEvents(new TagsGuiListener(this), this);
        }

        if (featureManager.isEnabled("killeffects") && killEffectsGuiService != null) {
            getServer().getPluginManager().registerEvents(new KillEffectsGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new KillEffectListener(this), this);
        }

        if (featureManager.isEnabled("chatcolors") && chatColorsGuiService != null) {
            getServer().getPluginManager().registerEvents(new ChatColorsGuiListener(this), this);
        }

        if (featureManager.isEnabled("quests") && questsGuiService != null) {
            getServer().getPluginManager().registerEvents(new QuestsGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new QuestProgressListener(this), this);
        }

        if (featureManager.isEnabled("quests") && rewardsGuiService != null) {
            getServer().getPluginManager().registerEvents(new RewardsGuiListener(this), this);
        }

        if (featureManager.isEnabled("freemoney") && freeMoneyGuiService != null) {
            getServer().getPluginManager().registerEvents(new FreeMoneyGuiListener(this), this);
        }
        if (featureManager.isEnabled("market") && marketGuiService != null) {
            getServer().getPluginManager().registerEvents(new MarketGuiListener(this), this);
        }

        if (featureManager.isEnabled("warps")) {
            getServer().getPluginManager().registerEvents(new WarpGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new WarpShortcutListener(this), this);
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

        if (featureManager.isEnabled("bounties") && bountyService != null) {
            getServer().getPluginManager().registerEvents(new BountyListener(this), this);
            if (bountyGuiService != null) {
                getServer().getPluginManager().registerEvents(new BountyGuiListener(this), this);
            }
        }

        if (featureManager.isEnabled("team") && teamService != null) {
            getServer().getPluginManager().registerEvents(new TeamListener(this), this);
            getServer().getPluginManager().registerEvents(new TeamSignListener(this), this);
        }

        if (featureManager.isEnabled("duel") && duelService != null) {
            getServer().getPluginManager().registerEvents(new DuelListener(this), this);
            if (duelGuiService != null) {
                getServer().getPluginManager().registerEvents(new DuelGuiListener(this), this);
            }
            if (duelReplayPlaybackService != null) {
                getServer().getPluginManager().registerEvents(new DuelReplayListener(this), this);
            }
            if (duelSpectatorService != null) {
                getServer().getPluginManager().registerEvents(new DuelSpectatorListener(this), this);
            }
            if (duelSpectateGuiService != null) {
                getServer().getPluginManager().registerEvents(new DuelSpectateGuiListener(this), this);
            }
            if (duelSpectateSignService != null) {
                getServer().getPluginManager().registerEvents(new DuelSpectateSignListener(this), this);
            }
        }

        if (featureManager.isEnabled("stats") && playerStatsService != null) {
            getServer().getPluginManager().registerEvents(new PlayerStatsListener(this), this);
            getServer().getPluginManager().registerEvents(new StatsGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new LeaderboardGuiListener(this), this);
            for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                playerStatsService.loadPlayer(online);
            }
            if (leaderboardRankAnnouncementService != null) {
                getServer().getScheduler().runTaskLater(this, () -> {
                    if (playerStatsService != null) {
                        leaderboardRankAnnouncementService.seed(playerStatsService.leaderboardCache());
                    }
                }, 100L);
            }
        }

        if (featureManager.isEnabled("nametags") && nameTagService != null) {
            // listeners registered inside NameTagService.enable()
        }

        if (featureManager.isEnabled("punish") && punishmentListener != null) {
            getServer().getPluginManager().registerEvents(punishmentListener, this);
            if (muteEnforcementService != null) {
                getServer().getPluginManager().registerEvents(
                        new MuteCommunicationListener(this, muteEnforcementService), this);
            }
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

        getServer().getPluginManager().registerEvents(new CrossServerBorderListener(this), this);
        getServer().getPluginManager().registerEvents(new CrossServerJoinListener(this), this);
        getServer().getPluginManager().registerEvents(new CrossServerLoginListener(this), this);
        getServer().getPluginManager().registerEvents(new CrossServerSessionListener(this), this);
        getServer().getPluginManager().registerEvents(new CrossServerInventoryListener(this), this);
        getServer().getPluginManager().registerEvents(new ServerStatusMonitorListener(this), this);
        getServer().getPluginManager().registerEvents(new ServerRestartListener(this), this);
        getServer().getPluginManager().registerEvents(new CrossRegionChatListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatPauseListener(this), this);

        if (featureManager.isEnabled("security") && spawnStashService != null) {
            getServer().getPluginManager().registerEvents(new SecurityProtectionListener(this, obfuscationService), this);
            if (antiFreecamService != null) {
                getServer().getPluginManager().registerEvents(new AntiFreecamListener(this, antiFreecamService), this);
            }
            getServer().getPluginManager().registerEvents(new AntiSeedCrackListener(this, antiSeedCrackService), this);
            getServer().getPluginManager().registerEvents(new SecurityMoveListener(this), this);
            getServer().getPluginManager().registerEvents(new SecurityOpStateListener(this), this);
            if (antiPlayerEspService != null) {
                getServer().getPluginManager().registerEvents(new AntiPlayerEspListener(antiPlayerEspService), this);
            }
            getServer().getPluginManager().registerEvents(new RedstoneLimiterListener(this), this);
            getServer().getPluginManager().registerEvents(entityLimiterListener, this);
            getServer().getPluginManager().registerEvents(new ExploitFixerListener(this, exploitFixerService), this);
            if (hackClientBlockerService != null) {
                getServer().getPluginManager().registerEvents(
                        new HackClientBlockerListener(this, hackClientBlockerService), this);
            }
            if (toastService != null) {
                getServer().getPluginManager().registerEvents(
                        new net.rarsmp.rarutils.toast.ToastCommandListener(toastService), this);
            }
            if (totemGuardService != null) {
                getServer().getPluginManager().registerEvents(
                        new net.rarsmp.rarutils.totemguard.TotemGuardListener(totemGuardService), this);
                getLogger().info("TotemGuard AutoTotem detection enabled.");
            }
            if (bagGuiService != null) {
                getServer().getPluginManager().registerEvents(
                        new net.rarsmp.rarutils.bag.BagListener(this, bagGuiService), this);
            }
            if (spawnPlayerDecoyService != null) {
                getServer().getPluginManager().registerEvents(new SpawnPlayerDecoyListener(this), this);
            }
        }

        if (featureManager.isEnabled("guard") && guardService != null) {
            getServer().getPluginManager().registerEvents(new GuardListener(this), this);
            getServer().getPluginManager().registerEvents(new GuardMobSpawnListener(this), this);
            getServer().getPluginManager().registerEvents(new GuardHungerListener(this), this);
            getServer().getPluginManager().registerEvents(new GuardSpawnEffectListener(this), this);
            getServer().getPluginManager().registerEvents(new GuardSpawnCenterListener(this), this);
            guardDoubleJumpListener = new GuardDoubleJumpListener(this);
            getServer().getPluginManager().registerEvents(guardDoubleJumpListener, this);
            getServer().getPluginManager().registerEvents(new GuardZoneNotifyListener(this), this);
            getServer().getPluginManager().registerEvents(new GuardZonePresenceListener(this), this);
            if (featureManager.isEnabled("combat") && combatService != null) {
                combatSafeZoneBarrierService = new CombatSafeZoneBarrierService(this);
                combatSafeZoneBarrierService.start();
                getServer().getPluginManager().registerEvents(
                        new CombatSafeZoneListener(this, combatSafeZoneBarrierService), this);
            }
            if (guardRegionSettingsGuiService != null) {
                getServer().getPluginManager().registerEvents(new GuardRegionSettingsListener(this), this);
            }
        }
        if (featureManager.isEnabled("portal-zones") && portalZoneService != null) {
            getServer().getPluginManager().registerEvents(new PortalZoneListener(this), this);
            if (portalZoneSettingsGuiService != null) {
                getServer().getPluginManager().registerEvents(new PortalZoneSettingsListener(this), this);
            }
        }
        if ((featureManager.isEnabled("guard") && guardService != null)
                || featureManager.isEnabled("spawn")) {
            getServer().getPluginManager().registerEvents(new GuardDeathListener(this), this);
        }

        if (featureManager.isEnabled("sus") && susGuiService != null) {
            getServer().getPluginManager().registerEvents(new SusGuiListener(this), this);
            getServer().getPluginManager().registerEvents(new TotemDetectionListener(this), this);
            getServer().getPluginManager().registerEvents(new RelogDetectionListener(this), this);
            if (rtpSusTracker != null) {
                getServer().getPluginManager().registerEvents(new RtpSusListener(this, rtpSusTracker), this);
            }
            activityPatternSusListener = new ActivityPatternSusListener(this);
            getServer().getPluginManager().registerEvents(activityPatternSusListener, this);
            AnticheatSusListener anticheatSusListener = new AnticheatSusListener(this);
            getServer().getPluginManager().registerEvents(anticheatSusListener, this);
            anticheatSusListener.registerHooks();
        }

        if (featureManager.isEnabled("vulcan-integration") && vulcanIntegrationService != null) {
            vulcanIntegrationService.registerHooks();
            VulcanViolationResetListener vulcanResetListener = new VulcanViolationResetListener(this);
            vulcanResetListener.applyVulcanConfig();
            getServer().getPluginManager().registerEvents(vulcanResetListener, this);
            getServer().getPluginManager().registerEvents(new VulcanEnforcementListener(this), this);
            getServer().getPluginManager().registerEvents(new SilentAimDetectorListener(this), this);
        }

        if (featureManager.isEnabled("rtp") || featureManager.isEnabled("spawn")
                || featureManager.isEnabled("warps") || featureManager.isEnabled("homes")
                || featureManager.isEnabled("tpa") || featureManager.isEnabled("portal-zones")) {
            getServer().getPluginManager().registerEvents(new TeleportMoveListener(this), this);
        }

        if (getServer().getPluginManager().getPlugin("FeatherServerAPI") != null) {
            try {
                featherService = new net.rarsmp.rarutils.feather.FeatherService(this);
                if (featherService.enable()) {
                    if (featherService.isBackgroundApplied()) {
                        getLogger().info("Feather integration enabled (server list background).");
                    } else {
                        getLogger().info("Feather integration loaded (server list background pending or disabled).");
                    }
                }
            } catch (Throwable ex) {
                getLogger().log(java.util.logging.Level.WARNING, "Could not enable Feather integration", ex);
                featherService = null;
            }
        }

        try {
            spoofPlayerService = new net.rarsmp.rarutils.spoof.SpoofPlayerService(this);
        } catch (Throwable ex) {
            getLogger().log(java.util.logging.Level.WARNING, "Could not enable spoof player service", ex);
            spoofPlayerService = null;
        }

        try {
            tabService = new net.rarsmp.rarutils.tab.TabService(this);
            tabService.enable();
            try {
                ScoreboardCommand scoreboardCommand = new ScoreboardCommand(this);
                org.bukkit.command.PluginCommand sbCommand = getCommand("sb");
                if (sbCommand != null) {
                    sbCommand.setExecutor(scoreboardCommand);
                }
                org.bukkit.command.PluginCommand scoreboardCommandYaml = getCommand("scoreboard");
                if (scoreboardCommandYaml != null) {
                    scoreboardCommandYaml.setExecutor(scoreboardCommand);
                }
            } catch (UnsupportedOperationException ignored) {
                // Paper plugins without YAML command registration — /scoreboard and /sb use Brigadier.
            }
        } catch (Throwable ex) {
            getLogger().log(java.util.logging.Level.WARNING, "Could not enable built-in tab", ex);
            tabService = null;
        }

        try {
            luckPermsAppearanceBridge = new net.rarsmp.rarutils.service.LuckPermsAppearanceBridge(this);
            luckPermsAppearanceBridge.enable();
        } catch (Throwable ex) {
            getLogger().log(java.util.logging.Level.WARNING, "Could not enable LuckPerms appearance refresh", ex);
            luckPermsAppearanceBridge = null;
        }

        getLogger().info("RarUtils enabled.");

    }



    @Override

    public void onDisable() {

        ServerShutdownAnnounceService.broadcastStop(this);

        if (asyncExecutor != null) {
            asyncExecutor.beginShutdown();
        }

        if (tabService != null) {
            try {
                tabService.shutdown();
            } catch (Throwable ignored) {
            }
        }

        if (spoofPlayerService != null) {
            try {
                spoofPlayerService.shutdown();
            } catch (Throwable ignored) {
            }
        }

        if (luckPermsAppearanceBridge != null) {
            try {
                luckPermsAppearanceBridge.disable();
            } catch (Throwable ignored) {
            }
            luckPermsAppearanceBridge = null;
        }

        if (kitService != null) {
            kitService.save();
        }

        if (flyEnforcerListener != null) {
            flyEnforcerListener.shutdown();
        }

        if (muteEnforcementService != null) {
            muteEnforcementService.stop();
        }

        if (asyncExecutor != null) {
            asyncExecutor.flushDebouncedSaves();
        }

        if (yamlBlobStore != null) {
            yamlBlobStore.close();
        }

        if (combatService != null) {

            combatService.shutdown();

        }

        if (combatSafeZoneBarrierService != null) {

            combatSafeZoneBarrierService.shutdown();

        }

        if (duelService != null) {
            duelService.shutdown();
        }
        if (duelSpectatorService != null) {
            duelSpectatorService.shutdown();
        }

        if (rtpQueueService != null) {
            rtpQueueService.shutdown();
        }

        if (goliathService != null) {
            goliathService.shutdown();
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
        if (afkIdleService != null) {
            afkIdleService.stop();
        }
        if (timedAnnouncementService != null) {
            timedAnnouncementService.stop();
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
        if (questService != null) {
            questService.stop();
        }
        if (questRepository != null) {
            questRepository.shutdown();
        }
        if (rewardRepository != null) {
            rewardRepository.shutdown();
        }

        if (rtpCooldownService != null) {
            rtpCooldownService.clearAll();
        }

        if (spawnCooldownService != null) {
            spawnCooldownService.clearAll();
        }

        if (voiceChatIntegration != null) {
            voiceChatIntegration.disable();
            voiceChatIntegration = null;
        }

        if (warpTeleportService != null) {
            warpTeleportService.shutdown();
        }
        if (portalZoneTeleportService != null) {
            portalZoneTeleportService.shutdown();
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
        if (databaseService != null) {
            databaseService.disconnect();
        }
        if (entityLimiterListener != null) {
            entityLimiterListener.stop();
        }
        if (obfuscationService != null) {
            obfuscationService.stop();
        }
        if (antiPlayerEspService != null) {
            antiPlayerEspService.stop();
        }
        antiPlayerEspService = null;
        if (antiFreecamBootstrap != null) {
            antiFreecamBootstrap.stop();
            antiFreecamBootstrap = null;
        }
        if (antiFreecamService != null) {
            antiFreecamService.resetAllOnline();
        }
        antiFreecamService = null;
        antiSeedCrackService = null;
        exploitFixerService = null;
        if (pluginHiderBootstrap != null) {
            pluginHiderBootstrap.stop();
            pluginHiderBootstrap = null;
        }
        pluginHiderService = null;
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
            databaseService.connect();
            restartCrossServerServices();
        }

        if (featherService != null) {
            try {
                featherService.reload();
            } catch (Throwable ex) {
                getLogger().log(java.util.logging.Level.WARNING, "Could not reload Feather integration", ex);
            }
        }

        if (tabService != null) {
            try {
                tabService.reload();
            } catch (Throwable ex) {
                getLogger().log(java.util.logging.Level.WARNING, "Could not reload built-in tab", ex);
            }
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

        if (languageService != null) {

            languageService.reload();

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

        if (combatSafeZoneBarrierService != null) {

            combatSafeZoneBarrierService.reload();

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
        if (warnEscalationService != null) {
            warnEscalationService.reload();
        }
        if (punishmentEscalationService != null) {
            punishmentEscalationService.reload();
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

        if (asyncExecutor != null) {
            asyncExecutor.reloadSettings();
        }

        if (themeService != null) {
            themeService.reload();
        }

        commandsConfig = ConfigLoader.load(this, "utils/commands/commands.yml");

        linksConfig = ConfigLoader.load(this, "utils/guis/links.yml");

        rulesConfig = ConfigLoader.load(this, "utils/guis/rules.yml");

        staffHistoryConfig = ConfigLoader.load(this, "utils/staff/staffhistory.yml");

        monitorConfig = ConfigLoader.load(this, "utils/staff/monitor.yml");

        invSeeConfig = ConfigLoader.load(this, "utils/staff/invsee.yml");

        altsConfig = ConfigLoader.load(this, "utils/staff/alts.yml");

        settingsConfig = ConfigLoader.load(this, "utils/player/settings.yml");

        languageConfig = ConfigLoader.load(this, "utils/player/language.yml");
        if (languageService != null) {
            languageService.reload();
        }

        messagesConfig = ConfigLoader.load(this, "messages.yml");

        clientJoinConfig = ConfigLoader.load(this, "utils/player/clientjoin.yml");

        deathMessagesConfig = ConfigLoader.load(this, "utils/player/deathmessages.yml");

        vanishConfig = ConfigLoader.load(this, "utils/gameplay/vanish.yml");

        sfmodeConfig = ConfigLoader.load(this, "utils/staff/sfmode.yml");
        if (sfmodeService != null) {
            sfmodeService.reload();
        }

        chatFilterConfig = ConfigLoader.load(this, "utils/gameplay/chatfilter.yml");

        chatConfig = ConfigLoader.load(this, "utils/gameplay/chat.yml");
        if (chatPauseService == null) {
            chatPauseService = new ChatPauseService(this);
        } else {
            chatPauseService.reload();
        }

        tagsConfig = ConfigLoader.load(this, "utils/gameplay/tags.yml");
        if (playerTagService != null) {
            playerTagService.reload();
        }
        killEffectsConfig = ConfigLoader.load(this, "utils/gameplay/killeffects.yml");
        if (playerKillEffectService != null) {
            playerKillEffectService.reload();
        }
        chatColorsConfig = ConfigLoader.load(this, "utils/gameplay/chatcolors.yml");
        if (playerChatColorService != null) {
            playerChatColorService.reload();
        }

        questsConfig = ConfigLoader.load(this, "utils/gameplay/quests.yml");
        if (questRegistry != null) {
            questRegistry.reload();
        }

        rewardsConfig = ConfigLoader.load(this, "utils/gameplay/rewards.yml");
        if (rewardRegistry != null) {
            rewardRegistry.reload();
        }

        freeMoneyConfig = ConfigLoader.load(this, "utils/gameplay/freemoney.yml");
        if (freeMoneyService != null) {
            freeMoneyService.load();
        }

        marketConfig = ConfigLoader.load(this, "utils/gameplay/market.yml");
        if (marketService != null) {
            marketService.reload();
        }

        adminSettingsConfig = ConfigLoader.load(this, "utils/admin/adminsettings.yml");

        staffChatConfig = ConfigLoader.load(this, "utils/staff/staffchat.yml");

        staffSettingsConfig = ConfigLoader.load(this, "utils/staff/staffsettings.yml");

        devSettingsConfig = ConfigLoader.load(this, "utils/dev/devsettings.yml");

        devModeConfig = ConfigLoader.load(this, "utils/dev/devmode.yml");

        combatConfig = ConfigLoader.load(this, "utils/gameplay/combat.yml");

        clearLagConfig = ConfigLoader.load(this, "utils/gameplay/clearlag.yml");

        rtpConfig = ConfigLoader.load(this, "utils/gameplay/rtp.yml");
        rtpQueueConfig = ConfigLoader.load(this, "utils/gameplay/rtpqueue.yml");

        spawnConfig = ConfigLoader.load(this, "utils/gameplay/spawn.yml");
        if (spawnRepository != null) {
            spawnRepository.bind(spawnConfig);
        }
        if (spawnTeleportService != null) {
            spawnTeleportService.rebuildCache();
        }

        borderConfig = ConfigLoader.load(this, "utils/gameplay/border.yml");
        crossServerStatusConfig = ConfigLoader.load(this, "utils/gameplay/crossserver-status.yml");

        commonGuiConfig = ConfigLoader.load(this, "utils/guis/common.yml");
        rarsmpMenuConfig = ConfigLoader.load(this, "utils/guis/rarsmp-menu.yml");
        if (rarsmpMenuService == null) {
            rarsmpMenuService = new RarsmpMenuService(this);
        }
        rarsmpMenuService.reload(rarsmpMenuConfig);

        warpsConfig = ConfigLoader.load(this, "utils/gameplay/warps.yml");

        spoofConfig = ConfigLoader.load(this, "utils/gameplay/spoof.yml");

        homesConfig = ConfigLoader.load(this, "utils/gameplay/homes.yml");

        tpaConfig = ConfigLoader.load(this, "utils/gameplay/tpa.yml");

        economyConfig = ConfigLoader.load(this, "utils/gameplay/economy.yml");

        economyHistoryConfig = ConfigLoader.load(this, "utils/gameplay/economy-history.yml");

        spawnersConfig = ConfigLoader.load(this, "utils/gameplay/spawners.yml");

        shardshopConfig = ConfigLoader.load(this, "utils/gameplay/shardshop.yml");
        if (shardshopRepository != null) {
            shardshopRepository.bind(shardshopConfig);
        }
        if (worldGuardAfkHook != null) {
            worldGuardAfkHook.reloadCache();
        }
        if (afkZoneService != null) {
            afkZoneService.reloadCache();
        }
        if (afkTeleportService != null) {
            afkTeleportService.rebuildCache();
        }
        if (afkRewardService != null) {
            afkRewardService.reloadCache();
        }
        if (shardshopGuiService != null) {
            shardshopGuiService.reload();
        }
        if (afkIdleService != null) {
            afkIdleService.start();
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

        bountiesConfig = ConfigLoader.load(this, "utils/gameplay/bounties.yml");
        if (bountyService != null) {
            bountyService.reload();
        }

        teamConfig = ConfigLoader.load(this, "utils/gameplay/team.yml");
        if (teamService != null) {
            teamService.reload();
        }

        duelConfig = ConfigLoader.load(this, "utils/gameplay/duel.yml");

        goliathConfig = ConfigLoader.load(this, "utils/goliath/goliath.yml");

        statsConfig = ConfigLoader.load(this, "utils/gameplay/stats.yml");
        leaderboardsConfig = ConfigLoader.load(this, "utils/gameplay/leaderboards.yml");
        if (killstreakService != null) {
            killstreakService.reload();
        }

        if (rtpGuiService != null) {
            rtpGuiService.invalidateRegionCache();
        }

        securityConfig = ConfigLoader.load(this, "utils/gameplay/security.yml");
        if (toastService != null) {
            toastService.reload();
        }
        if (pluginHiderService != null) {
            pluginHiderService.reload();
        }
        if (antiSeedCrackService != null) {
            antiSeedCrackService.reload();
        }
        if (exploitFixerService != null) {
            exploitFixerService.reload();
        }
        if (hackClientBlockerService != null) {
            hackClientBlockerService.reload();
        }
        if (antiFreecamService != null) {
            antiFreecamService.refreshAllOnline();
        }
        if (antiPlayerEspService != null) {
            antiPlayerEspService.start();
        }
        if (antiFreecamBootstrap != null) {
            antiFreecamBootstrap.stop();
            antiFreecamBootstrap.start();
        }

        guardConfig = ConfigLoader.load(this, "utils/gameplay/guard.yml");
        portalZonesConfig = ConfigLoader.load(this, "utils/gameplay/portal-zones.yml");
        if (portalZoneService != null) {
            portalZoneService.load();
        }

        susConfig = ConfigLoader.load(this, "utils/gameplay/sus.yml");
        voiceModerationConfig = ConfigLoader.load(this, "utils/gameplay/voice-moderation.yml");

        announcementsConfig = ConfigLoader.load(this, "utils/gameplay/announcements.yml");
        if (timedAnnouncementService != null) {
            timedAnnouncementService.start();
        }
        if (storePurchaseAnnouncementService != null) {
            storePurchaseAnnouncementService.reload();
        }

        if (serverDisplayNameService != null) {
            serverDisplayNameService.reload();
        }

    }



    private void registerFeatures() {

        RarUtilsReloadCommand reloadCommand = new RarUtilsReloadCommand(this);

        registerFeatureCommand("rarutils", "Reload RarUtils configs.", "rarutils.reload", reloadCommand, reloadCommand);



        if (featureManager.isEnabled("settings")) {
            SettingsCommand settingsCommand = new SettingsCommand(this);
            registerFeatureCommand("settings", "Open your personal settings.", null,
                    settingsCommand, settingsCommand);
            registerFeatureCommand("hidechat", "Toggle hiding public chat.", null,
                    new HideChatCommand(this), null);
            registerFeatureCommand("togglemsg", "Toggle private messages.", null,
                    new ToggleMsgCommand(this), null);
            registerFeatureCommand("scramble", "Toggle name scrambling on your nametag.", null,
                    new NameScrambleCommand(this), null);
            registerFeatureCommand("hide", "Toggle name scrambling on your nametag.", null,
                    new NameScrambleCommand(this), null);
            ScoreboardCommand scoreboardCommand = new ScoreboardCommand(this);
            registerFeatureCommand("scoreboard", "Toggle the sidebar scoreboard.", null,
                    scoreboardCommand, null);
            registerFeatureCommand("sb", "Toggle the sidebar scoreboard.", null,
                    scoreboardCommand, null);
            if (!featureManager.isEnabled("tpa")) {
                registerFeatureCommand("tpauto", "Toggle teleport request auto-accept.", null,
                        new TpAutoCommand(this), null);
            }
        }

        if (featureManager.isEnabled("language")) {
            LanguageCommand languageCommand = new LanguageCommand(this);
            registerFeatureCommand("language", "Choose your language.", null,
                    languageCommand, languageCommand);
            registerFeatureCommand("lang", "Choose your language.", null,
                    languageCommand, languageCommand);
        }

        if (featureManager.isEnabled("nightvision")) {
            registerFeatureCommand("nightvision", "Toggle night vision.", null,
                    new NightVisionCommand(this), null);
            registerFeatureCommand("nv", "Toggle night vision.", null,
                    new NightVisionCommand(this), null);
        }

        if (featureManager.isEnabled("colortest")) {

            registerFeatureCommand("colortest", "Preview colors in the action bar.", "rarutils.colortest",

                    new ColorTestCommand(), null);

        }

        if (featureManager.isEnabled("discord")) {

            RarCommand discord = new RarCommand(this, RarCommand.CommandType.DISCORD);
            registerFeatureCommand("discord", "Send the Discord server link.", null, discord, null);
            registerFeatureCommand("dc", "Send the Discord server link.", null, discord, null);

        }

        if (featureManager.isEnabled("store")) {

            registerFeatureCommand("store", "Open the store ranks page.", null,
                    new RarCommand(this, RarCommand.CommandType.STORE), null);
            registerFeatureCommand("ranks", "Open the store ranks page.", null,
                    new RarCommand(this, RarCommand.CommandType.RANKS), null);
            registerFeatureCommand("buy", "Open the store ranks page.", null,
                    new RarCommand(this, RarCommand.CommandType.BUY), null);
            registerFeatureCommand("storepurchase", "Announce a store purchase.", "rarutils.store.announce",
                    new StorePurchaseCommand(this), null);

        }

        if (featureManager.isEnabled("media")) {

            registerFeatureCommand("media", "Open the media rank GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.MEDIA), null);

        }

        if (featureManager.isEnabled("links")) {

            registerFeatureCommand("links", "Open social links GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.LINKS), null);
            RarCommand website = new RarCommand(this, RarCommand.CommandType.WEBSITE);
            registerFeatureCommand("website", "Send the server website link.", null, website, null);

        }

        if (featureManager.isEnabled("rules")) {

            registerFeatureCommand("rules", "Open the server rules GUI.", null,

                    new RarCommand(this, RarCommand.CommandType.RULES), null);

        }

        if (featureManager.isEnabled("gamemode")) {

            GamemodeCommand gmc = new GamemodeCommand(this, GameMode.CREATIVE);
            registerFeatureCommand("gmc", "Toggle creative mode.", "rarutils.gamemode", gmc, gmc);

            GamemodeCommand gms = new GamemodeCommand(this, GameMode.SURVIVAL);
            registerFeatureCommand("gms", "Switch to survival mode.", "rarutils.gamemode", gms, gms);

            GamemodeCommand gmsp = new GamemodeCommand(this, GameMode.SPECTATOR);
            registerFeatureCommand("gmsp", "Toggle spectator mode.", "rarutils.gamemode", gmsp, gmsp);

        }

        if (featureManager.isEnabled("fly") && flyService != null) {
            FlyCommand fly = new FlyCommand(this);
            registerFeatureCommand("fly", "Toggle survival fly or manage fly access.", null, fly, fly);
        }

        if (featureManager.isEnabled("teleport")) {

            TeleportCommand teleport = new TeleportCommand(this);

            registerFeatureCommand("tp", "Teleport to a player, teleport a player to another, or use coordinates.", "rarutils.teleport", teleport, teleport);

        }

        if (featureManager.isEnabled("ping")) {

            PingCommand ping = new PingCommand(this);

            registerFeatureCommand("ping", "Check your ping or another player's ping.", "rarutils.ping", ping, ping);

        }

        ServerSwitchCommand lobbySwitch = new ServerSwitchCommand(this, "lobby", "the Lobby");
        registerFeatureCommand("lobby", "Go to the network lobby.", null, lobbySwitch, lobbySwitch);
        ServerSwitchCommand smpSwitch = new ServerSwitchCommand(this, "rarsmp", "RarSMP");
        registerFeatureCommand("smp", "Go to the RarSMP server.", null, smpSwitch, smpSwitch);
        ServerSwitchCommand eventsSwitch = new ServerSwitchCommand(this, "event", "the Event server");
        registerFeatureCommand("events", "Go to the event server.", null, eventsSwitch, eventsSwitch);

        net.rarsmp.rarutils.spoof.SpoofCommand spoofCommand = new net.rarsmp.rarutils.spoof.SpoofCommand(this);
        registerFeatureCommand("spoof", "Manage spoofed fake players.", "rarutils.spoof", spoofCommand, spoofCommand);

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

        if (featureManager.isEnabled("guard")) {
            GuardCommand guard = new GuardCommand(this);
            registerFeatureCommand("guard", "Manage region guards and wands.", "rarutils.guard.admin", guard, guard);
            BypassGuardCommand bypassGuard = new BypassGuardCommand(this);
            registerFeatureCommand("bypassguard", "Grant guard bypass for a region or world.", "rarutils.guard.admin",
                    bypassGuard, bypassGuard);
            net.rarsmp.rarutils.guard.RgCommand rg = new net.rarsmp.rarutils.guard.RgCommand(this);
            registerFeatureCommand("rg", "View and manage guard regions.", "rarutils.guard.admin", rg, rg);
        }

        if (featureManager.isEnabled("portal-zones")) {
            PortalZoneCommand zone = new PortalZoneCommand(this);
            registerFeatureCommand("zone", "Manage portal zones and wands.", "rarutils.portal.admin", zone, zone);
        }

        if (featureManager.isEnabled("sus")) {
            registerFeatureCommand("sus", "Open suspicious player monitor.", "rarutils.sus",
                    new SusCommand(this), null);
        }

        if (featureManager.isEnabled("voice-moderation")) {
            VoiceModCommand voiceMod = new VoiceModCommand(this);
            registerFeatureCommand("vcmod", "Voice moderation staff tools.", "rarutils.voicemod",
                    voiceMod, voiceMod);
            registerFeatureCommand("voicechat", "Open the Voice Chat Terms GUI.", null,
                    new VoiceTermsCommand(this), null);
            registerFeatureCommand("vcterms", "Open the Voice Chat Terms GUI.", null,
                    new VoiceTermsCommand(this), null);
        }

        if (hackClientBlockerService != null) {
            net.rarsmp.rarutils.security.command.ModificationCommand modification =
                    new net.rarsmp.rarutils.security.command.ModificationCommand(this);
            registerFeatureCommand("modification", "Manage the client modification bypass list.",
                    "rarutils.hackclient.admin", modification, modification);
        }

        {
            net.rarsmp.rarutils.admin.command.WipeDataCommand wipeData =
                    new net.rarsmp.rarutils.admin.command.WipeDataCommand(this);
            registerFeatureCommand("wipedata", "Erase all of a player's data (inventory, OP, LuckPerms, save files).",
                    "rarutils.wipedata", wipeData, wipeData);
        }

        if (bagGuiService != null) {
            registerFeatureCommand("staffbag", "Open the staff tool suite.", "rarutils.staffbag",
                    new net.rarsmp.rarutils.bag.command.BagCommand(this, "staffbag", "rarutils.staffbag"), null);
            registerFeatureCommand("adminbag", "Open the admin tool suite.", "rarutils.adminbag",
                    new net.rarsmp.rarutils.bag.command.BagCommand(this, "adminbag", "rarutils.adminbag"), null);
        }

        if (punishmentBypassService != null) {
            net.rarsmp.rarutils.punish.command.PunishmentBypassCommand bypassCmd =
                    new net.rarsmp.rarutils.punish.command.PunishmentBypassCommand(this);
            registerFeatureCommand("punishmentbypass", "Manage ops-only punishment immunity.",
                    null, bypassCmd, bypassCmd);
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

        if (featureManager.isEnabled("monitor")) {
            MonitorCommand monitor = new MonitorCommand(this);
            registerFeatureCommand("monitor", "Open the security monitor hub for a player.", "rarutils.monitor",
                    monitor, monitor);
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

        if (featureManager.isEnabled("sfmode")) {

            registerFeatureCommand("sfmode", "Hide staff commands from tab while streaming.", "rarutils.sfmode",

                    new SfmodeCommand(this), null);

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
            AdminSettingsCommand adminSettings = new AdminSettingsCommand(this);

            registerFeatureCommand("admin", "Admin tools.", "rarutils.admin",

                    admin, admin);

            registerFeatureCommand("adminsettings", "Open admin settings.", "rarutils.admin.settings",

                    adminSettings, adminSettings);

        }

        if (featureManager.isEnabled("staffchat")) {

            registerFeatureCommand("staffchat", "Toggle staff chat mode.", "rarutils.staffchat",

                    new StaffChatCommand(this), null);

            registerFeatureCommand("adminchat", "Toggle admin chat mode.", "rarutils.adminchat",

                    new AdminChatCommand(this), null);

        }

        if (featureManager.isEnabled("staffsettings")) {

            StaffSettingsCommand staffSettings = new StaffSettingsCommand(this);
            registerFeatureCommand("staffsettings", "Open staff settings.", "rarutils.staffsettings",

                    staffSettings, staffSettings);

        }

        if (featureManager.isEnabled("devsettings")) {

            DevSettingsCommand devSettings = new DevSettingsCommand(this);
            registerFeatureCommand("devsettings", "Open developer settings.", "rarutils.devsettings",

                    devSettings, devSettings);
            registerFeatureCommand("devtools", "Open developer settings.", "rarutils.devsettings", devSettings, devSettings);

        }

        if (featureManager.isEnabled("devmode")) {

            registerFeatureCommand("devmode", "Toggle developer stats overlay.", "rarutils.devmode",

                    new DevModeCommand(this), null);

        }

        if (featureManager.isEnabled("rtp")) {
            RtpCommand rtp = new RtpCommand(this);
            registerFeatureCommand("rtp", "Open the random teleport GUI.", "rarutils.rtp", rtp, rtp);
        }

        if (featureManager.isEnabled("rtpqueue") && rtpQueueService != null) {
            registerFeatureCommand("rtpqueue", "Open the RTP PvP queue.", "rarutils.rtpqueue",
                    new RtpQueueCommand(this), null);
        }

        if (featureManager.isEnabled("spawn")) {
            SpawnCommand spawn = new SpawnCommand(this);
            SetSpawnCommand setSpawn = new SetSpawnCommand(this);
            registerFeatureCommand("spawn", "Teleport to spawn.", "rarutils.spawn", spawn, spawn);
            registerFeatureCommand("setspawn", "Set a spawn point.", "rarutils.spawn.set", setSpawn, setSpawn);
        }

        if (featureManager.isEnabled("shardshop")) {
            AfkCommand afk = new AfkCommand(this);
            SetAfkCommand setAfk = new SetAfkCommand(this);
            UnsetAfkCommand unsetAfk = new UnsetAfkCommand(this);
            ShardsCommand shards = new ShardsCommand(this);
            registerFeatureCommand("afk", "Teleport to the AFK area.", "rarutils.afk", afk, afk);
            registerFeatureCommand("setafk", "Set AFK world or spawn.", "rarutils.afk.set", setAfk, setAfk);
            registerFeatureCommand("unsetafk", "Remove AFK world or spawn.", "rarutils.afk.set", unsetAfk, unsetAfk);
            registerFeatureCommand("shards", "Check your gem balance.", "rarutils.shards", shards, null);
            registerFeatureCommand("gems", "Check your gem balance.", "rarutils.shards", shards, null);
            registerFeatureCommand("shardshop", "Open the gem shop.", "rarutils.shardshop",
                    new ShardshopCommand(this), null);
            registerFeatureCommand("gemshop", "Open the gem shop.", "rarutils.shardshop",
                    new ShardshopCommand(this), null);
            registerFeatureCommand("tagshop", "Open the tag shop.", "rarutils.shardshop",
                    new TagshopCommand(this), null);
            registerFeatureCommand("cosmeticshop", "Open the cosmetic shop.", "rarutils.shardshop",
                    new CosmeticShopCommand(this), null);
            ShardAdminCommand shardAdmin = new ShardAdminCommand(this);
            registerFeatureCommand("shard", "Admin gem management.", "rarutils.shards.admin", shardAdmin, shardAdmin);
        }
        if (featureManager.isEnabled("tags") && tagsGuiService != null) {
            registerFeatureCommand("tags", "Open the tag selector.", "rarutils.tags",
                    new TagsCommand(this), null);
        }
        if (featureManager.isEnabled("killeffects") && killEffectsGuiService != null) {
            registerFeatureCommand("killeffects", "Open the kill effect selector.", "rarutils.killeffects",
                    new KillEffectsCommand(this), null);
        }
        if (featureManager.isEnabled("chatcolors") && chatColorsGuiService != null) {
            registerFeatureCommand("chatcolors", "Open chat colors shop.", "rarutils.chatcolors",
                    new ChatColorsCommand(this, true), null);
            registerFeatureCommand("chatcolor", "Check your equipped chat color.", "rarutils.chatcolors",
                    new ChatColorsCommand(this, false), null);
        }
        if (featureManager.isEnabled("quests") && questsGuiService != null) {
            registerFeatureCommand("quests", "Open daily quests.", "rarutils.quests",
                    new QuestsCommand(this), null);
        }
        if (featureManager.isEnabled("quests") && rewardsGuiService != null) {
            registerFeatureCommand("rewards", "Open playtime and milestone rewards.", "rarutils.rewards",
                    new RewardsCommand(this), null);
        }
        if (featureManager.isEnabled("freemoney") && freeMoneyGuiService != null) {
            FreeMoneyCommand freeRewards = new FreeMoneyCommand(this);
            registerFeatureCommand("freeshards", "Claim free gems.", "rarutils.freemoney", freeRewards, null);
            registerFeatureCommand("freegems", "Claim free gems.", "rarutils.freemoney", freeRewards, null);
            registerFeatureCommand("freerewards", "Claim free gems.", "rarutils.freemoney", freeRewards, null);
            registerFeatureCommand("freemoney", "Claim free gems.", "rarutils.freemoney", freeRewards, null);
        }
        if (featureManager.isEnabled("market") && marketGuiService != null) {
            registerFeatureCommand("market", "Open the daily market.", "rarutils.market",
                    new MarketCommand(this), null);
        }

        if (featureManager.isEnabled("warps")) {
            SetWarpCommand setWarp = new SetWarpCommand(this);
            DelWarpCommand delWarp = new DelWarpCommand(this);
            WarpCommand warp = new WarpCommand(this);
            registerFeatureCommand("setwarp", "Set a server warp.", "rarutils.warp.set", setWarp, setWarp);
            registerFeatureCommand("delwarp", "Delete a server warp.", "rarutils.warp.delete", delWarp, delWarp);
            registerFeatureCommand("warp", "Teleport to a warp.", null, warp, warp);
            registerFeatureCommand("warps", "List or open warps.", null, new WarpsCommand(this), new WarpsCommand(this));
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

        if (featureManager.isEnabled("bounties") && bountyService != null) {
            BountiesCommand bounties = new BountiesCommand(this);
            registerFeatureCommand("bounties", "View active bounties.", "rarutils.bounties", bounties, bounties);
            BountyCommand bounty = new BountyCommand(this);
            registerFeatureCommand("bounty", "Manage player bounties.", "rarutils.bounties", bounty, bounty);
        }

        if (featureManager.isEnabled("team") && teamService != null) {
            TeamCommand team = new TeamCommand(this);
            registerFeatureCommand("team", "Manage teams and team settings.", "rarutils.team", team, team);
        }

        if (featureManager.isEnabled("duel") && duelService != null) {
            DuelCommand duel = new DuelCommand(this);
            registerFeatureCommand("duel", "Challenge players or manage duels.", "rarutils.duel", duel, duel);
            DrawCommand draw = new DrawCommand(this);
            registerFeatureCommand("draw", "Request a draw during an active duel.", "rarutils.duel", draw, null);
            SpectateCommand spectate = new SpectateCommand(this);
            registerFeatureCommand("spectate", "Open the duel spectate menu.", "rarutils.duel", spectate, null);
            LeaveCommand leave = new LeaveCommand(this);
            registerFeatureCommand("leave", "Leave duel spectate and return to spawn.", "rarutils.duel", leave, null);
            if (duelGuiService != null) {
                QueueCommand queue = new QueueCommand(this);
                registerFeatureCommand("queue", "Open or manage the duel queue.", "rarutils.duel", queue, queue);
            }
            if (duelReplayPlaybackService != null) {
                MatchReplayCommand matchReplay = new MatchReplayCommand(this);
                registerFeatureCommand("matchreplay", "Watch a duel replay.", "rarutils.matchreplay",
                        matchReplay, matchReplay);
            }
        }

        if (featureManager.isEnabled("stats") && statsGuiService != null) {
            StatsCommand profile = new StatsCommand(this);
            registerFeatureCommand("profile", "View a player's profile.", "rarutils.profile", profile, profile);
            registerFeatureCommand("stats", "View a player's profile.", "rarutils.stats", profile, profile);
            registerFeatureCommand("statistics", "View a player's profile.", "rarutils.stats", profile, profile);
            PlaytimeCommand playtime = new PlaytimeCommand(this);
            registerFeatureCommand("playtime", "View playtime on the server.", "rarutils.playtime", playtime, playtime);
            LeaderboardsCommand leaderboards = new LeaderboardsCommand(this);
            registerFeatureCommand("leaderboards", "View server leaderboards.", "rarutils.leaderboards",
                    leaderboards, leaderboards);
            registerFeatureCommand("lb", "View server leaderboards.", "rarutils.leaderboards",
                    leaderboards, leaderboards);
        }

        if (featureManager.isEnabled("goliath") && goliathService != null) {
            ApiCommand api = new ApiCommand(this);
            registerFeatureCommand("api", "Generate an API token for stats.", "rarutils.api", api, api);
            if (!featureManager.isEnabled("duel")) {
                MatchReplayCommand matchReplay = new MatchReplayCommand(this);
                registerFeatureCommand("matchreplay", "View a duel replay summary.", "rarutils.matchreplay",
                        matchReplay, matchReplay);
            }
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
            CheckIdentifierCommand checkIdentifier = new CheckIdentifierCommand(this);
            PunishmentsCommand punishments = new PunishmentsCommand(this);
            BanHistoryCommand banHistory = new BanHistoryCommand(this, PunishType.BAN);
            BanHistoryCommand muteHistory = new BanHistoryCommand(this, PunishType.MUTE);
            BanHistoryCommand warnHistory = new BanHistoryCommand(this, PunishType.WARN);
            BanListCommand banList = new BanListCommand(this);
            registerFeatureCommand("unban", "Revoke an active ban.", "rarutils.punish.ban", unban, unban);
            registerFeatureCommand("unmute", "Revoke an active mute.", "rarutils.punish.mute", unmute, unmute);
            registerFeatureCommand("checkban", "Check if a player is banned.", "rarutils.punish.use", checkBan, checkBan);
            registerFeatureCommand("checkmute", "Check if a player is muted.", "rarutils.punish.use", checkMute, checkMute);
            registerFeatureCommand("checkidentifier", "Look up a punishment by identifier.", "rarutils.punish.use", checkIdentifier, checkIdentifier);
            registerFeatureCommand("punishments", "Manage punishments.", "rarutils.punish.use", punishments, punishments);
            registerFeatureCommand("banhistory", "View ban history.", "rarutils.punish.history", banHistory, banHistory);
            registerFeatureCommand("mutehistory", "View mute history.", "rarutils.punish.history", muteHistory, muteHistory);
            registerFeatureCommand("warnhistory", "View warn history.", "rarutils.punish.history", warnHistory, warnHistory);
            registerFeatureCommand("banlist", "View active bans.", "rarutils.punish.history", banList, null);
            registerFeatureCommand("kickall", "Kick all online players.", "rarutils.punish.kickall", new KickAllCommand(this), null);
        }

        if (featureManager.isEnabled("crates") && crateSystem != null) {
            registerFeatureCommand("crates", "Manage and use crates.", "rarutils.crates.use", crateSystem, crateSystem);
            registerFeatureCommand("keyhistory", "View crate key history.", "rarutils.crates.admin", crateSystem, crateSystem);
            registerFeatureCommand("keybalance", "View crate key balances.", "rarutils.crates.admin", crateSystem, crateSystem);
            registerFeatureCommand("takekeys", "Remove crate keys from a player.", "rarutils.crates.admin", crateSystem, crateSystem);
            KeyAllCommand keyAll = new KeyAllCommand(this);
            registerFeatureCommand("keyall", "Run or configure server keyalls.", "rarutils.crates.admin", keyAll, keyAll);
        }

        if (featureManager.isEnabled("spawners")) {
            SpawnersCommand spawners = new SpawnersCommand(this);
            registerFeatureCommand("spawners", "Spawner admin commands.", null, spawners, spawners);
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
            if (getConfig().getBoolean("features.whereami", false)) {
                registerFeatureCommand("whereami", "Show the current server name.", "rarutils.whereami", new WhereAmICommand(this), null);
            }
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

        KitCommand kit = new KitCommand(this);
        SetKitCommand setKit = new SetKitCommand(this);
        EditKitCommand editKit = new EditKitCommand(this);
        KitAdminCommand kitAdmin = new KitAdminCommand(this);
        registerFeatureCommand("kit", "Open the kits menu.", "rarutils.kit", kit, null);
        registerFeatureCommand("kits", "Open the kits menu.", "rarutils.kit", kit, null);
        registerFeatureCommand("setkit", "Copy your inventory to a kit.", "rarutils.kit.admin", setKit, setKit);
        registerFeatureCommand("savekit", "Copy your inventory to a kit.", "rarutils.kit.admin", setKit, setKit);
        registerFeatureCommand("editkit", "Edit a kit through a GUI.", "rarutils.kit.admin", editKit, editKit);
        registerFeatureCommand("kitadmin", "Admin kit management.", "rarutils.kit.admin", kitAdmin, kitAdmin);

        TpBorderCommand tpBorder = new TpBorderCommand(this);
        registerFeatureCommand("tpborder", "Teleport to the server border.", "rarutils.tpborder", tpBorder, tpBorder);
        registerFeatureCommand("rarutilsdismissstatus", "Dismiss a server status alert.", null,
                new ServerStatusDismissCommand(this), null);

        ServerCommand serverCommand = new ServerCommand(this);
        ServerMoveCommand serverMoveCommand = new ServerMoveCommand(this);
        registerFeatureCommand("server", "Connect to another network server.", ServerAccess.SERVER_PERMISSION, serverCommand, serverCommand);
        registerFeatureCommand("servermove", "Move a player to another network server.", ServerAccess.SERVER_MOVE_PERMISSION, serverMoveCommand, serverMoveCommand);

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
        if (permission != null && commandBlockerService != null
                && commandBlockerService.isPublicPlayerCommand(label)) {
            permission = null;
        }

        TabCompleter effectiveCompleter = tabCompleter;
        if (effectiveCompleter == null && executor instanceof TabCompleter autoCompleter) {
            effectiveCompleter = autoCompleter;
        }
        if (effectiveCompleter == null) {
            effectiveCompleter = EmptyTabCompleter.INSTANCE;
        }

        registerCommand(label, description, Collections.emptyList(),

                BasicCommandUtil.adapt(this, label, permission, executor, effectiveCompleter));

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

    public FileConfiguration getMonitorConfig() {
        return monitorConfig;
    }

    public MonitorGuiService getMonitorGuiService() {
        return monitorGuiService;
    }

    public MonitorReturnService getMonitorReturnService() {
        return monitorReturnService;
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

    public FileConfiguration getLanguageConfig() {

        return languageConfig;

    }

    public LanguageService getLanguageService() {

        return languageService;

    }

    public LanguageGuiService getLanguageGuiService() {

        return languageGuiService;

    }

    public net.rarsmp.rarutils.toast.ToastService getToastService() {

        return toastService;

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



    public FileConfiguration getSfmodeConfig() {

        return sfmodeConfig;

    }



    public SfmodeService getSfmodeService() {

        return sfmodeService;

    }



    public FileConfiguration getChatFilterConfig() {

        return chatFilterConfig;

    }

    public FileConfiguration getChatConfig() {
        return chatConfig;
    }

    public ChatPauseService getChatPauseService() {
        return chatPauseService;
    }

    public FileConfiguration getTagsConfig() {
        return tagsConfig;
    }

    public FileConfiguration getChatColorsConfig() {
        return chatColorsConfig;
    }

    public FileConfiguration getQuestsConfig() {
        return questsConfig;
    }

    public FileConfiguration getRewardsConfig() {
        return rewardsConfig;
    }

    public FileConfiguration getFreeMoneyConfig() {
        return freeMoneyConfig;
    }

    public FreeMoneyService getFreeMoneyService() {
        return freeMoneyService;
    }

    public FreeMoneyGuiService getFreeMoneyGuiService() {
        return freeMoneyGuiService;
    }

    public FileConfiguration getMarketConfig() {
        return marketConfig;
    }

    public MarketService getMarketService() {
        return marketService;
    }

    public MarketGuiService getMarketGuiService() {
        return marketGuiService;
    }

    public QuestService getQuestService() {
        return questService;
    }

    public QuestsGuiService getQuestsGuiService() {
        return questsGuiService;
    }

    public RewardService getRewardService() {
        return rewardService;
    }

    public RewardsGuiService getRewardsGuiService() {
        return rewardsGuiService;
    }

    public PlayerTagService getPlayerTagService() {
        return playerTagService;
    }

    public PlayerChatColorService getPlayerChatColorService() {
        return playerChatColorService;
    }

    public ChatColorsGuiService getChatColorsGuiService() {
        return chatColorsGuiService;
    }

    public TagsGuiService getTagsGuiService() {
        return tagsGuiService;
    }

    public FileConfiguration getKillEffectsConfig() {
        return killEffectsConfig;
    }

    public PlayerKillEffectService getPlayerKillEffectService() {
        return playerKillEffectService;
    }

    public KillEffectsGuiService getKillEffectsGuiService() {
        return killEffectsGuiService;
    }

    public KillEffectAnimator getKillEffectAnimator() {
        return killEffectAnimator;
    }

    public ShardshopGuiService getShardshopGuiService() {
        return shardshopGuiService;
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

    public GamemodeSpeedService getGamemodeSpeedService() {

        return gamemodeSpeedService;

    }

    public GamemodeAccessService getGamemodeAccessService() {
        return gamemodeAccessService;
    }

    public FlyService getFlyService() {
        return flyService;
    }

    public GuardDoubleJumpListener getGuardDoubleJumpListener() {
        return guardDoubleJumpListener;
    }

    public SpectatorHideService getSpectatorHideService() {
        return spectatorHideService;
    }

    public GuardService getGuardService() {
        return guardService;
    }

    public CombatSafeZoneBarrierService getCombatSafeZoneBarrierService() {
        return combatSafeZoneBarrierService;
    }

    public GuardRegionSettingsGuiService getGuardRegionSettingsGuiService() {
        return guardRegionSettingsGuiService;
    }

    public RtpZoneService getRtpZoneService() {
        return rtpZoneService;
    }

    public SuspicionService getSuspicionService() {
        return suspicionService;
    }

    public RtpSusTracker getRtpSusTracker() {
        return rtpSusTracker;
    }

    public SusGuiService getSusGuiService() {
        return susGuiService;
    }

    public FileConfiguration getGuardConfig() {
        return guardConfig;
    }

    public FileConfiguration getPortalZonesConfig() {
        return portalZonesConfig;
    }

    public PortalZoneService getPortalZoneService() {
        return portalZoneService;
    }

    public PortalZoneTeleportService getPortalZoneTeleportService() {
        return portalZoneTeleportService;
    }

    public PortalZoneSettingsGuiService getPortalZoneSettingsGuiService() {
        return portalZoneSettingsGuiService;
    }

    public FileConfiguration getSusConfig() {
        return susConfig;
    }

    public FileConfiguration getVoiceModerationConfig() {
        return voiceModerationConfig;
    }

    public VoiceChatIntegration getVoiceChatIntegration() {
        return voiceChatIntegration;
    }

    public VulcanIntegrationService getVulcanIntegrationService() {
        return vulcanIntegrationService;
    }

    public net.rarsmp.rarutils.voicechat.VoiceTosService getVoiceTosService() {
        return voiceChatIntegration != null ? voiceChatIntegration.tosService() : null;
    }

    public FileConfiguration getAnnouncementsConfig() {
        return announcementsConfig;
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

    public net.rarsmp.rarutils.spoof.SpoofPlayerService getSpoofPlayerService() {
        return spoofPlayerService;
    }

    public net.rarsmp.rarutils.player.RandomCoordsService getRandomCoordsService() {

        return randomCoordsService;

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

    public StorePurchaseAnnouncementService getStorePurchaseAnnouncementService() {
        return storePurchaseAnnouncementService;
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

    public FileConfiguration getRtpQueueConfig() {
        return rtpQueueConfig;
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

    public RtpQueueService getRtpQueueService() {
        return rtpQueueService;
    }

    public RtpQueueGuiService getRtpQueueGuiService() {
        return rtpQueueGuiService;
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

    public SpawnRepository getSpawnRepository() {
        return spawnRepository;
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

    public AfkIdleService getAfkIdleService() {
        return afkIdleService;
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

    public FileConfiguration getSpoofConfig() {
        return spoofConfig;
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

    public net.rarsmp.rarutils.service.ThemeService getThemeService() {
        return themeService;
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

    /**
     * True punishment immunity (ban/mute/voice). Ops-only via {@link PunishmentBypassService};
     * rank/permission never grants it, so admins are always bannable by someone above them.
     */
    public boolean isPunishmentImmune(Player player) {
        return punishmentBypassService != null && punishmentBypassService.isImmune(player);
    }

    /** Anticheat leniency for trusted staff — separate from punishment immunity, toggleable in /adminsettings. */
    public boolean bypassesAnticheat(Player player) {
        return player != null && adminSettingsService != null && adminSettingsService.bypassesAnticheat(player);
    }

    /** @deprecated split into {@link #isPunishmentImmune(Player)} (immunity) and
     * {@link #bypassesAnticheat(Player)} (anticheat leniency). Kept for callers that mean immunity. */
    @Deprecated
    public boolean isPunishBypass(Player player) {
        return isPunishmentImmune(player);
    }

    public boolean bypassesMutes(Player player) {
        return isPunishmentImmune(player);
    }

    public net.rarsmp.rarutils.punish.PunishmentBypassService getPunishmentBypassService() {
        return punishmentBypassService;
    }

    public PunishmentManager getPunishmentManager() {
        return punishmentManager;
    }

    public MuteEnforcementService getMuteEnforcementService() {
        return muteEnforcementService;
    }

    public WarnEscalationService getWarnEscalationService() {
        return warnEscalationService;
    }

    public PunishmentEscalationService getPunishmentEscalationService() {
        return punishmentEscalationService;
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

    public FileConfiguration getBountiesConfig() {
        return bountiesConfig;
    }

    public BountyService getBountyService() {
        return bountyService;
    }

    public BountyGuiService getBountyGuiService() {
        return bountyGuiService;
    }

    public FileConfiguration getTeamConfig() {
        return teamConfig;
    }

    public TeamService getTeamService() {
        return teamService;
    }

    public TeamGuiService getTeamGuiService() {
        return teamGuiService;
    }

    public TeamSignService getTeamSignService() {
        return teamSignService;
    }

    public TeamTeleportService getTeamTeleportService() {
        return teamTeleportService;
    }

    public FileConfiguration getDuelConfig() {
        return duelConfig;
    }

    public DuelService getDuelService() {
        return duelService;
    }

    public DuelGuiService getDuelGuiService() {
        return duelGuiService;
    }

    public DuelArenaService getDuelArenaService() {
        return duelArenaService;
    }

    public DuelStatsService getDuelStatsService() {
        return duelStatsService;
    }

    public DuelReplayRecorder getDuelReplayRecorder() {
        return duelReplayRecorder;
    }

    public DuelReplayPlaybackService getDuelReplayPlaybackService() {
        return duelReplayPlaybackService;
    }

    public DuelSpectatorService getDuelSpectatorService() {
        return duelSpectatorService;
    }

    public DuelSpectateGuiService getDuelSpectateGuiService() {
        return duelSpectateGuiService;
    }

    public DuelSpectateSignService getDuelSpectateSignService() {
        return duelSpectateSignService;
    }

    public FileConfiguration getGoliathConfig() {
        return goliathConfig;
    }

    public GoliathService getGoliathService() {
        return goliathService;
    }

    public DiscordLogService getDiscordLogService() {
        return discordLogService;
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

    public KillstreakService getKillstreakService() {
        return killstreakService;
    }

    public PeakPlayerService getPeakPlayerService() {
        return peakPlayerService;
    }

    public StatsGuiService getStatsGuiService() {
        return statsGuiService;
    }

    public net.rarsmp.rarutils.tab.TabService getTabService() {
        return tabService;
    }

    public LeaderboardGuiService getLeaderboardGuiService() {
        return leaderboardGuiService;
    }

    public LeaderboardRankAnnouncementService getLeaderboardRankAnnouncementService() {
        return leaderboardRankAnnouncementService;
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

    public CrossServerLimboService getCrossServerLimboService() {
        return crossServerLimboService;
    }

    public CrossServerInventoryService getCrossServerInventoryService() {
        return crossServerInventoryService;
    }

    public FileConfiguration getCrossServerStatusConfig() {
        return crossServerStatusConfig;
    }

    public ServerPingService getServerPingService() {
        return serverPingService;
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
        stopCrossServerServices();
        if (!databaseService.isCrossServerEnabled()) {
            return;
        }
        crossServerSessionService = new CrossServerSessionService(this);
        try {
            redisService = new RedisService(this);
            redisService.connect();

            crossServerService = new CrossServerService(this, asyncExecutor);
            crossServerService.start();

            crossServerLimboService = new CrossServerLimboService(this);

            crossServerInventoryService = new CrossServerInventoryService(this, asyncExecutor);
            crossServerInventoryService.connect();

            serverStatusMonitorService = new ServerStatusMonitorService(this);
            serverStatusMonitorService.start();

            crossRegionChatService = new CrossRegionChatService(this, asyncExecutor);
            crossRegionChatService.start();

            crossServerRtpService = new CrossServerRtpService(this);
            crossServerRtpService.start();

            serverPingService = new ServerPingService(this);
            serverPingService.start();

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
        crossServerLimboService = null;
        if (crossServerInventoryService != null) {
            crossServerInventoryService.close();
            crossServerInventoryService = null;
        }
        if (serverPingService != null) {
            serverPingService.shutdown();
            serverPingService = null;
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

    public RarsmpMenuService getRarsmpMenuService() {
        return rarsmpMenuService;
    }

    public FileConfiguration getRarsmpMenuConfig() {
        return rarsmpMenuConfig;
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

    public AntiPlayerEspService getAntiPlayerEspService() {
        return antiPlayerEspService;
    }

    public AntiFreecamService getAntiFreecamService() {
        return antiFreecamService;
    }

    public AntiSeedCrackService getAntiSeedCrackService() {
        return antiSeedCrackService;
    }

    public ExploitFixerService getExploitFixerService() {
        return exploitFixerService;
    }

    public HackClientBlockerService getHackClientBlockerService() {
        return hackClientBlockerService;
    }

    public net.rarsmp.rarutils.totemguard.TotemGuardService getTotemGuardService() {
        return totemGuardService;
    }

    public net.rarsmp.rarutils.bag.BagGuiService getBagGuiService() {
        return bagGuiService;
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

    public KitService getKitService() { return kitService; }

    public KitGuiService getKitGuiService() { return kitGuiService; }

    public List<String> getProxyServerNames() {
        if (serverDisplayNameService == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(serverDisplayNameService.knownServerIds());
    }

}


