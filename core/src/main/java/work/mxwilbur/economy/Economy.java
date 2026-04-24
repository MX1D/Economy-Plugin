package work.mxwilbur.economy;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import work.mxwilbur.economy.commands.Balance;
import work.mxwilbur.economy.commands.NPC;
import work.mxwilbur.economy.commands.Trade;
import work.mxwilbur.economy.database.DataSource;
import work.mxwilbur.economy.database.EconomyRepository;
import work.mxwilbur.economy.database.NpcRepository;
import work.mxwilbur.economy.database.RedisManager;
import work.mxwilbur.economy.listeners.GuiEvents;
import work.mxwilbur.economy.listeners.PlayerBalance;
import work.mxwilbur.economy.listeners.TradeEvents;
import work.mxwilbur.economy.managers.PacketManager;
import work.mxwilbur.economy.managers.ScoreboardHandler;
import work.mxwilbur.economy.managers.TradeRequestManager;
import work.mxwilbur.economy.managers.TradeSessionManager;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class Economy extends JavaPlugin {

    private DataSource database;
    private EconomyRepository economyRepository;
    private NpcRepository npcRepository;
    private RedisManager redisManager;
    private PacketManager packetManager;
    private ScoreboardHandler scoreboardHandler;
    private TradeRequestManager tradeRequestManager;
    private TradeSessionManager tradeSessionManager;
    private BukkitTask auctionExpiryTask;
    private BukkitTask tradeDistanceTask;

    private final Map<UUID, Double> playersBalances = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();

        try {
            this.database = new DataSource(this);
            this.economyRepository = new EconomyRepository(this.database);
            this.npcRepository = new NpcRepository(this.database);

            this.packetManager = new PacketManager(this);
            this.scoreboardHandler = new ScoreboardHandler(this);
            this.tradeRequestManager = new TradeRequestManager();
            this.tradeSessionManager = new TradeSessionManager();

            this.redisManager = new RedisManager(this);
            this.redisManager.startListening();

            getLogger().info("Economy system loaded.");
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Failed to initialize!", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        TradeEvents tradeEvents = new TradeEvents(this, this.economyRepository, this.tradeSessionManager);

        getServer().getPluginManager().registerEvents(new PlayerBalance(this), this);
        getServer().getPluginManager().registerEvents(new GuiEvents(this, this.economyRepository), this);
        getServer().getPluginManager().registerEvents(tradeEvents, this);
        getServer().getPluginManager().registerEvents(packetManager, this);
        getServer().getPluginManager().registerEvents(scoreboardHandler, this);

        Objects.requireNonNull(getCommand("NPC")).setExecutor(new NPC(this));
        Objects.requireNonNull(getCommand("Trade")).setExecutor(new Trade(this.tradeRequestManager, this.tradeSessionManager));
        Balance balanceCommand = new Balance(this);
        Objects.requireNonNull(getCommand("balance")).setExecutor(balanceCommand);
        Objects.requireNonNull(getCommand("balance")).setTabCompleter(balanceCommand);

        this.auctionExpiryTask = getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            try {
                int expired = this.economyRepository.expireAuctionsAndQueueReturns();
                if (expired > 0) {
                    getLogger().info("Expired " + expired + " auction(s) and queued returned items.");
                }
            } catch (Exception e) {
                getLogger().log(Level.WARNING, "Failed to process auction expiry.", e);
            }
        }, 20L * 30, 20L * 60);

        this.tradeDistanceTask = getServer().getScheduler().runTaskTimer(this, tradeEvents::runPeriodicDistanceCheck, 20L, 20L);
        this.scoreboardHandler.start();
    }

    @Override
    public void onDisable() {
        if (this.auctionExpiryTask != null) this.auctionExpiryTask.cancel();
        if (this.tradeDistanceTask != null) this.tradeDistanceTask.cancel();
        if (this.scoreboardHandler != null) this.scoreboardHandler.shutdown();
        if (this.redisManager != null) this.redisManager.close();
        if (this.database != null) this.database.close();
    }

    public Double getBalance(UUID uuid) {
        return playersBalances.getOrDefault(uuid, 0.0);
    }

    public void updateCache(UUID uuid, double amount) {
        playersBalances.put(uuid, amount);
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.refreshPlayer(uuid);
        }
    }

    public void clearCache(UUID uuid) {
        playersBalances.remove(uuid);
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.refreshPlayer(uuid);
        }
    }

    public void publishBalanceUpdate(UUID uuid, double balance) {
        if (this.redisManager != null && this.redisManager.isConnected()) {
            this.redisManager.sendBalanceUpdate(uuid, balance);
        }
    }

    public RedisManager getRedisManager() { return redisManager; }
    public DataSource getDatabase() { return database; }
    public EconomyRepository getEconomyRepository() { return this.economyRepository; }
    public NpcRepository getNpcRepository() { return this.npcRepository; }
    public PacketManager getPacketManager() { return this.packetManager; }
    public TradeRequestManager getTradeRequestManager() { return this.tradeRequestManager; }
    public TradeSessionManager getTradeSessionManager() { return this.tradeSessionManager; }
}