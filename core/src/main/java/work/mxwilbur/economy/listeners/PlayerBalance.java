package work.mxwilbur.economy.listeners;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import work.mxwilbur.economy.Economy;

import java.util.ArrayList;
import java.util.UUID;

public class PlayerBalance implements Listener {
    private final Economy plugin;

    public PlayerBalance(Economy plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID playerUuid = event.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                double balance = plugin.getEconomyRepository().getBalance(playerUuid);
                plugin.updateCache(playerUuid, balance);

                ArrayList<ItemStack> claimed = plugin.getEconomyRepository().claimUnclaimedItems(playerUuid);
                if (!claimed.isEmpty()) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        int delivered = 0;
                        for (ItemStack item : claimed) {
                            var overflow = event.getPlayer().getInventory().addItem(item);
                            if (overflow.isEmpty()) {
                                delivered++;
                            } else {
                                for (ItemStack overflowItem : overflow.values()) {
                                    event.getPlayer().getWorld().dropItemNaturally(event.getPlayer().getLocation(), overflowItem);
                                    delivered++;
                                }
                            }
                        }
                        event.getPlayer().sendMessage(Component.text("You received " + delivered + " returned auction item(s).")
                                .color(NamedTextColor.YELLOW));
                    });
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load player economy state: " + e.getMessage());
            }
        });
    }

    @EventHandler
    public void onPlayerLeave(PlayerQuitEvent event) {
        UUID playerUuid = event.getPlayer().getUniqueId();
        double current = plugin.getBalance(playerUuid);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                plugin.getEconomyRepository().setBalance(playerUuid, current);
                plugin.publishBalanceUpdate(playerUuid, current);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to save player balance: " + e.getMessage());
            }
        });
        plugin.clearCache(playerUuid);
    }
}
