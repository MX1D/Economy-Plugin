package work.mxwilbur.economy.listeners;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.TradeSession;
import work.mxwilbur.economy.database.EconomyRepository;
import work.mxwilbur.economy.gui.TradeGui;
import work.mxwilbur.economy.managers.TradeSessionManager;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TradeEvents implements Listener {
    private static final double MAX_TRADE_DISTANCE = 50.0;

    private final Economy plugin;
    private final EconomyRepository economyRepository;
    private final TradeSessionManager tradeSessionManager;

    public TradeEvents(Economy plugin, EconomyRepository economyRepository, TradeSessionManager tradeSessionManager) {
        this.plugin = plugin;
        this.economyRepository = economyRepository;
        this.tradeSessionManager = tradeSessionManager;
    }

    public void runPeriodicDistanceCheck() {
        for (TradeSession session : tradeSessionManager.getActiveSessionsSnapshot()) {
            if (session.isFinalizing()) {
                continue;
            }
            if (notWithinTradeDistance(session.playerA(), session.playerB())) {
                cancelSession(session, Component.text("Trade cancelled because players moved too far apart.").color(NamedTextColor.RED));
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        Inventory topInventory = e.getView().getTopInventory();
        if (!(topInventory.getHolder(false) instanceof TradeGui tradeGui)) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        TradeSession session = tradeSessionManager.getSession(tradeGui.getSessionId());
        if (session == null || !session.isParticipant(player.getUniqueId()) || session.isFinalizing()) {
            e.setCancelled(true);
            return;
        }

        int rawSlot = e.getRawSlot();
        int topSize = topInventory.getSize();

        if (rawSlot < topSize) {
            if (tradeGui.isOwnOfferSlot(rawSlot)) {
                e.setCancelled(false);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    TradeSession active = tradeSessionManager.getSession(tradeGui.getSessionId());
                    if (active == null || active.isFinalizing()) {
                        return;
                    }
                    tradeSessionManager.syncOfferFromInventory(active, player.getUniqueId(), topInventory);
                    onOfferChanged(active);
                });
                return;
            }

            e.setCancelled(true);

            if (rawSlot == TradeGui.OWN_COIN_SLOT) {
                openVirtualCoinInput(player, session);
                return;
            }

            if (rawSlot == TradeGui.OWN_ACCEPT_SLOT) {
                boolean nextValue = !session.isOwnAccepted(player.getUniqueId());
                session.setOwnAccepted(player.getUniqueId(), nextValue);
                tradeSessionManager.renderSession(session);
                if (session.bothAccepted()) {
                    finalizeTrade(session);
                }
                return;
            }

            if (rawSlot == TradeGui.CANCEL_SLOT) {
                cancelSession(session, Component.text("Trade cancelled.").color(NamedTextColor.YELLOW));
            }
            return;
        }

        if (e.isShiftClick() && e.getCurrentItem() != null && e.getCurrentItem().getType() != Material.AIR) {
            boolean moved = moveShiftClickedItemToOwnOffer(topInventory, e.getCurrentItem());
            if (moved && e.getClickedInventory() != null) {
                e.getClickedInventory().setItem(e.getSlot(), null);
                e.setCancelled(true);
                tradeSessionManager.syncOfferFromInventory(session, player.getUniqueId(), topInventory);
                onOfferChanged(session);
                return;
            }
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        Inventory topInventory = e.getView().getTopInventory();
        if (!(topInventory.getHolder(false) instanceof TradeGui tradeGui)) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        TradeSession session = tradeSessionManager.getSession(tradeGui.getSessionId());
        if (session == null || session.isFinalizing()) {
            e.setCancelled(true);
            return;
        }

        boolean touchesTop = false;
        for (int rawSlot : e.getRawSlots()) {
            if (rawSlot < topInventory.getSize()) {
                touchesTop = true;
                if (!tradeGui.isOwnOfferSlot(rawSlot)) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        if (touchesTop) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                TradeSession active = tradeSessionManager.getSession(tradeGui.getSessionId());
                if (active == null || active.isFinalizing()) {
                    return;
                }
                tradeSessionManager.syncOfferFromInventory(active, player.getUniqueId(), topInventory);
                onOfferChanged(active);
            });
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        Inventory topInventory = e.getInventory();
        if (!(topInventory.getHolder(false) instanceof TradeGui tradeGui)) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }

        if (tradeSessionManager.consumeSuppressedClose(player.getUniqueId())) {
            return;
        }

        TradeSession session = tradeSessionManager.getSession(tradeGui.getSessionId());
        if (session == null || session.isFinalizing()) {
            return;
        }

        tradeSessionManager.syncOfferFromInventory(session, player.getUniqueId(), topInventory);
        cancelSession(session, Component.text("Trade cancelled because a player closed the menu.").color(NamedTextColor.YELLOW));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        UUID playerUuid = e.getPlayer().getUniqueId();

        TradeSession session = tradeSessionManager.getActiveSession(playerUuid);
        if (session == null || session.isFinalizing()) {
            return;
        }

        cancelSession(session, Component.text("Trade cancelled because a player disconnected.").color(NamedTextColor.RED));
    }

    private void onOfferChanged(TradeSession session) {
        session.resetAcceptances();
        tradeSessionManager.renderSession(session);

        if (notWithinTradeDistance(session.playerA(), session.playerB())) {
            cancelSession(session, Component.text("Trade cancelled because players moved too far apart.").color(NamedTextColor.RED));
        }
    }

    private boolean moveShiftClickedItemToOwnOffer(Inventory topInventory, ItemStack stack) {
        for (int slot : TradeGui.LEFT_OFFER_SLOTS) {
            ItemStack existing = topInventory.getItem(slot);
            if (existing == null || existing.getType() == Material.AIR) {
                topInventory.setItem(slot, stack.clone());
                return true;
            }
        }
        return false;
    }

    private void finalizeTrade(TradeSession session) {
        if (session.isFinalizing()) {
            return;
        }

        if (notWithinTradeDistance(session.playerA(), session.playerB())) {
            cancelSession(session, Component.text("Trade cancelled because players moved too far apart.").color(NamedTextColor.RED));
            return;
        }

        session.setFinalizing(true);
        tradeSessionManager.renderSession(session);

        UUID a = session.playerA();
        UUID b = session.playerB();
        double coinsA = session.getOwnCoins(a);
        double coinsB = session.getOwnCoins(b);
        List<ItemStack> offerA = filterNonNull(session.copyOfferFor(a));
        List<ItemStack> offerB = filterNonNull(session.copyOfferFor(b));

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean coinTransferOk = economyRepository.settleTradeCoins(a, b, coinsA, coinsB);

            Double balanceAAfter = null;
            Double balanceBAfter = null;
            if (coinTransferOk) {
                try {
                    balanceAAfter = economyRepository.getBalance(a);
                    balanceBAfter = economyRepository.getBalance(b);
                } catch (Exception ignored) {
                }
            }

            Double finalBalanceAAfter = balanceAAfter;
            Double finalBalanceBAfter = balanceBAfter;

            Bukkit.getScheduler().runTask(plugin, () -> {
                TradeSession active = tradeSessionManager.getSession(session.sessionId());
                if (active == null) {
                    return;
                }

                if (!coinTransferOk) {
                    active.setFinalizing(false);
                    cancelSession(active, Component.text("Trade failed because one side no longer has enough coins.").color(NamedTextColor.RED));
                    return;
                }

                tradeSessionManager.removeSession(active);
                closeParticipants(active);

                Player playerA = Bukkit.getPlayer(a);
                Player playerB = Bukkit.getPlayer(b);

                for (ItemStack item : offerA) {
                    giveOrQueueItem(playerB, b, item, "TRADE_OVERFLOW_RECEIVE");
                }
                for (ItemStack item : offerB) {
                    giveOrQueueItem(playerA, a, item, "TRADE_OVERFLOW_RECEIVE");
                }

                if (playerA != null && playerA.isOnline()) {
                    playerA.sendMessage(Component.text("Trade completed successfully.").color(NamedTextColor.GREEN));
                }
                if (playerB != null && playerB.isOnline()) {
                    playerB.sendMessage(Component.text("Trade completed successfully.").color(NamedTextColor.GREEN));
                }

                if (finalBalanceAAfter != null) {
                    plugin.updateCache(a, finalBalanceAAfter);
                    plugin.publishBalanceUpdate(a, finalBalanceAAfter);
                }

                if (finalBalanceBAfter != null) {
                    plugin.updateCache(b, finalBalanceBAfter);
                    plugin.publishBalanceUpdate(b, finalBalanceBAfter);
                }
            });
        });
    }

    private void cancelSession(TradeSession session, Component reason) {
        TradeSession active = tradeSessionManager.getSession(session.sessionId());
        if (active == null) {
            return;
        }

        List<ItemStack> offerA = filterNonNull(active.copyOfferFor(active.playerA()));
        List<ItemStack> offerB = filterNonNull(active.copyOfferFor(active.playerB()));

        tradeSessionManager.removeSession(active);
        closeParticipants(active);

        Player playerA = Bukkit.getPlayer(active.playerA());
        Player playerB = Bukkit.getPlayer(active.playerB());

        for (ItemStack item : offerA) {
            giveOrQueueItem(playerA, active.playerA(), item, "TRADE_CANCEL_RETURN");
        }
        for (ItemStack item : offerB) {
            giveOrQueueItem(playerB, active.playerB(), item, "TRADE_CANCEL_RETURN");
        }

        if (playerA != null && playerA.isOnline()) {
            playerA.sendMessage(reason);
        }
        if (playerB != null && playerB.isOnline()) {
            playerB.sendMessage(reason);
        }
    }

    private void closeParticipants(TradeSession session) {
        for (UUID participant : tradeSessionManager.getParticipants(session)) {
            Player online = Bukkit.getPlayer(participant);
            if (online != null && online.isOnline()) {
                tradeSessionManager.suppressNextClose(participant);
                online.closeInventory();
            }
        }
    }

    private List<ItemStack> filterNonNull(List<ItemStack> source) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : source) {
            if (item != null && item.getType() != Material.AIR) {
                items.add(item.clone());
            }
        }
        return items;
    }

    private boolean notWithinTradeDistance(UUID playerA, UUID playerB) {
        Player a = Bukkit.getPlayer(playerA);
        Player b = Bukkit.getPlayer(playerB);
        if (a == null || b == null || !a.isOnline() || !b.isOnline()) {
            return true;
        }
        if (!a.getWorld().equals(b.getWorld())) {
            return true;
        }
        return !(a.getLocation().distanceSquared(b.getLocation()) <= MAX_TRADE_DISTANCE * MAX_TRADE_DISTANCE);
    }

    private void openVirtualCoinInput(Player player, TradeSession session) {
        tradeSessionManager.suppressNextClose(player.getUniqueId());
        player.closeInventory();

        plugin.getPacketManager().openVirtualSignInput(
                player,
                MoneyFormatter.formatPlain(session.getOwnCoins(player.getUniqueId())),
                "Set coin offer",
                raw -> handleCoinInput(player, session.sessionId(), raw)
        );
    }

    private void reopenTradeInventory(Player player) {
        TradeGui tradeGui = tradeSessionManager.getGui(player.getUniqueId());
        if (tradeGui != null) {
            player.openInventory(tradeGui.getInventory());
        }
    }

    private void handleCoinInput(Player player, UUID sessionId, String raw) {
        UUID playerUuid = player.getUniqueId();

        TradeSession session = tradeSessionManager.getSession(sessionId);
        if (session == null || session.isFinalizing()) {
            player.sendMessage(Component.text("That trade is no longer active.").color(NamedTextColor.RED));
            return;
        }

        if (raw == null || raw.isBlank()) {
            player.sendMessage(Component.text("Invalid coin input.").color(NamedTextColor.RED));
            reopenTradeInventory(player);
            return;
        }

        String normalized = raw.replace("$", "").replace(",", "").trim();
        try {
            double amount = Double.parseDouble(normalized);
            if (amount < 0) {
                throw new NumberFormatException("negative");
            }

            double balance = plugin.getBalance(playerUuid);
            if (amount > balance) {
                player.sendMessage(Component.text("You cannot offer more than your balance (" + MoneyFormatter.format(balance) + ").").color(NamedTextColor.RED));
                reopenTradeInventory(player);
                return;
            }

            session.setOwnCoins(playerUuid, amount);
            onOfferChanged(session);
            player.sendMessage(Component.text("Coin offer set to " + MoneyFormatter.format(amount) + ".").color(NamedTextColor.GREEN));
            reopenTradeInventory(player);
        } catch (NumberFormatException ex) {
            player.sendMessage(Component.text("Coin offer must be a valid number.").color(NamedTextColor.RED));
            reopenTradeInventory(player);
        }
    }

    private void giveOrQueueItem(Player player, UUID playerUuid, ItemStack item, String reason) {
        if (player != null && player.isOnline()) {
            var overflow = player.getInventory().addItem(item.clone());
            if (overflow.isEmpty()) {
                return;
            }

            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    for (ItemStack overflowItem : overflow.values()) {
                        economyRepository.queueUnclaimedItem(playerUuid, overflowItem, reason);
                    }
                    Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(Component.text("Inventory full. Extra trade items were queued for claim.").color(NamedTextColor.YELLOW)));
                } catch (Exception e) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        for (ItemStack overflowItem : overflow.values()) {
                            player.getWorld().dropItemNaturally(player.getLocation(), overflowItem);
                        }
                        player.sendMessage(Component.text("Inventory full. Extra trade items were dropped at your feet.").color(NamedTextColor.YELLOW));
                    });
                }
            });
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                economyRepository.queueUnclaimedItem(playerUuid, item.clone(), reason);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to queue trade item for offline player: " + e.getMessage());
            }
        });
    }
}