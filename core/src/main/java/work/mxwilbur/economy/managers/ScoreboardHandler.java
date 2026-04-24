package work.mxwilbur.economy.managers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ScoreboardHandler implements Listener {
    private final Economy plugin;
    private final Map<UUID, SidebarContext> sidebars = new ConcurrentHashMap<>();
    private final String serverName;
    private final String serverIp;
    private BukkitTask refreshTask;

    private record SidebarContext(Scoreboard scoreboard, Objective objective, Score balanceLine, Score dayLine, Score timeLine, Score ipLine) {
    }

    public ScoreboardHandler(Economy plugin) {
        this.plugin = plugin;
        this.serverName = plugin.getConfig().getString("scoreboard.server_name", "Economy Server");
        this.serverIp = plugin.getConfig().getString("scoreboard.server_ip", "play.example.net");
    }

    public void start() {
        runSync(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                createSidebar(player);
                refreshSidebar(player);
            }
        });

        this.refreshTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refreshSidebar(player);
            }
        }, 20L, 20L);
    }

    public void shutdown() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }

        runSync(() -> {
            ScoreboardManager manager = Bukkit.getScoreboardManager();
            if (manager == null) {
                sidebars.clear();
                return;
            }

            for (UUID uuid : sidebars.keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    player.setScoreboard(manager.getMainScoreboard());
                }
            }
            sidebars.clear();
        });
    }

    public void refreshPlayer(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        runSync(() -> refreshSidebar(player));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        createSidebar(event.getPlayer());
        refreshSidebar(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sidebars.remove(event.getPlayer().getUniqueId());
    }

    private void createSidebar(Player player) {
        ScoreboardManager manager = Bukkit.getScoreboardManager();

        Scoreboard board = manager.getNewScoreboard();
        Objective objective = board.registerNewObjective("economy", Criteria.DUMMY, Component.text(serverName, NamedTextColor.GOLD));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

//        Score serverLine = objective.getScore("server_name_id");
//        serverLine.setScore(7);

        Score topSpacer = objective.getScore("top_spacer_id");
        topSpacer.setScore(6);
        topSpacer.customName(Component.text(" "));

        Score balanceLine = objective.getScore("balance_id");
        balanceLine.setScore(5);

        Score dayLine = objective.getScore("day_id");
        dayLine.setScore(4);

        Score timeLine = objective.getScore("time_id");
        timeLine.setScore(3);

        Score bottomSpacer = objective.getScore("bottom_spacer_id");
        bottomSpacer.setScore(2);
        bottomSpacer.customName(Component.text("  "));

        Score ipLine = objective.getScore("server_ip_id");
        ipLine.setScore(1);

        player.setScoreboard(board);
        sidebars.put(player.getUniqueId(), new SidebarContext(board, objective, balanceLine, dayLine, timeLine, ipLine));
    }

    private void refreshSidebar(Player player) {
        SidebarContext sidebar = sidebars.get(player.getUniqueId());
        if (sidebar == null) {
            createSidebar(player);
            sidebar = sidebars.get(player.getUniqueId());
            if (sidebar == null) {
                return;
            }
        }

        double balance = plugin.getBalance(player.getUniqueId());
        long dayNumber = (player.getWorld().getFullTime() / 24000L) + 1L;
        String timeText = formatMinecraftTime(player.getWorld().getTime());

//        sidebar.serverLine().customName(Component.text(serverName, NamedTextColor.AQUA));
        sidebar.balanceLine().customName(Component.text("Balance: " + MoneyFormatter.format(balance), NamedTextColor.GREEN));
        sidebar.dayLine().customName(Component.text("Day: " + dayNumber, NamedTextColor.YELLOW));
        sidebar.timeLine().customName(Component.text("Time: " + timeText, NamedTextColor.GOLD));
        sidebar.ipLine().customName(Component.text(serverIp, NamedTextColor.GRAY));
    }

    private String formatMinecraftTime(long dayTime) {
        int hour24 = (int) ((dayTime / 1000L + 6) % 24);
        int minute = (int) ((dayTime % 1000L) * 60L / 1000L);
        int hour12 = hour24 % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        String meridiem = hour24 >= 12 ? "PM" : "AM";
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, meridiem);
    }

    private void runSync(Runnable action) {
        if (Bukkit.isPrimaryThread()) {
            action.run();
            return;
        }
        Bukkit.getScheduler().runTask(plugin, action);
    }
}

