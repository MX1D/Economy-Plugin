package work.mxwilbur.economy.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import work.mxwilbur.economy.data.TradeRequest;
import work.mxwilbur.economy.data.TradeSession;
import work.mxwilbur.economy.managers.TradeRequestManager;
import work.mxwilbur.economy.managers.TradeSessionManager;

import java.util.List;

public class Trade implements CommandExecutor {
    private static final double MAX_TRADE_DISTANCE = 50.0;

    private final TradeRequestManager tradeRequestManager;
    private final TradeSessionManager tradeSessionManager;

    public Trade(TradeRequestManager tradeRequestManager, TradeSessionManager tradeSessionManager) {
        this.tradeRequestManager = tradeRequestManager;
        this.tradeSessionManager = tradeSessionManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be run by a player.");
            return true;
        }

        if (args.length < 1) {
            return false;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "accept" -> {
                if (args.length < 2) {
                    return false;
                }
                handleAccept(player, args[1]);
                return true;
            }
            case "deny" -> {
                if (args.length < 2) {
                    return false;
                }
                handleDeny(player, args[1]);
                return true;
            }
            case "cancel" -> {
                TradeSession active = tradeSessionManager.getActiveSession(player.getUniqueId());
                if (active == null) {
                    player.sendMessage(Component.text("You are not in an active trade.").color(NamedTextColor.RED));
                    return true;
                }
                player.closeInventory();
                return true;
            }
            case "requests" -> {
                handleRequests(player);
                return true;
            }
        }

        handleRequest(player, args[0]);
        return true;
    }

    private void handleRequest(Player requester, String targetName) {
        Player target = requester.getServer().getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            requester.sendMessage(Component.text("Player " + targetName + " not found.").color(NamedTextColor.RED));
            return;
        }

        if (requester.getUniqueId().equals(target.getUniqueId())) {
            requester.sendMessage(Component.text("You cannot trade with yourself.").color(NamedTextColor.RED));
            return;
        }

        if (notWithinDistance(requester, target)) {
            requester.sendMessage(Component.text("You must be within 50 blocks to trade.").color(NamedTextColor.RED));
            return;
        }

        if (tradeSessionManager.hasActiveSession(requester.getUniqueId()) || tradeSessionManager.hasActiveSession(target.getUniqueId())) {
            requester.sendMessage(Component.text("One of you is already in a trade.").color(NamedTextColor.RED));
            return;
        }

        tradeRequestManager.createRequest(requester.getUniqueId(), target.getUniqueId());

        requester.sendMessage(Component.text("Trade request sent to " + target.getName() + ".").color(NamedTextColor.GREEN));
        target.sendMessage(Component.text(requester.getName() + " wants to trade with you.").color(NamedTextColor.YELLOW));

        Component acceptButton = Component.text("[ACCEPT]")
                .color(NamedTextColor.GREEN)
                .clickEvent(ClickEvent.runCommand("/trade accept " + requester.getName()));

        Component denyButton = Component.text("[DENY]")
                .color(NamedTextColor.RED)
                .clickEvent(ClickEvent.runCommand("/trade deny " + requester.getName()));

        target.sendMessage(Component.text("Click to respond: ").color(NamedTextColor.GRAY)
                .append(acceptButton)
                .append(Component.space())
                .append(denyButton));
    }

    private void handleRequests(Player player) {
        List<TradeRequest> inbound = tradeRequestManager.getInboundRequests(player.getUniqueId());
        if (inbound.isEmpty()) {
            player.sendMessage(Component.text("You have no pending trade requests.").color(NamedTextColor.GRAY));
            return;
        }

        player.sendMessage(Component.text("Pending trade requests:").color(NamedTextColor.YELLOW));
        long now = System.currentTimeMillis();
        for (TradeRequest request : inbound) {
            Player requester = player.getServer().getPlayer(request.requester());
            String requesterName = requester != null ? requester.getName() : request.requester().toString();
            long secondsLeft = Math.max(0L, (request.expiresAtMillis() - now) / 1000L);

            Component acceptButton = Component.text("[ACCEPT]")
                    .color(NamedTextColor.GREEN)
                    .clickEvent(ClickEvent.runCommand("/trade accept " + requesterName));
            Component denyButton = Component.text("[DENY]")
                    .color(NamedTextColor.RED)
                    .clickEvent(ClickEvent.runCommand("/trade deny " + requesterName));

            player.sendMessage(Component.text("- " + requesterName + " (" + secondsLeft + "s)").color(NamedTextColor.AQUA)
                    .append(Component.space())
                    .append(acceptButton)
                    .append(Component.space())
                    .append(denyButton));
        }
    }

    private void handleAccept(Player target, String requesterName) {
        Player requester = target.getServer().getPlayerExact(requesterName);
        if (requester == null || !requester.isOnline()) {
            target.sendMessage(Component.text("That player is offline.").color(NamedTextColor.RED));
            return;
        }

        if (!tradeRequestManager.accept(target.getUniqueId(), requester.getUniqueId())) {
            target.sendMessage(Component.text("No active trade request from " + requesterName + ".").color(NamedTextColor.RED));
            return;
        }

        if (notWithinDistance(requester, target)) {
            target.sendMessage(Component.text("Trade cancelled: you are too far apart.").color(NamedTextColor.RED));
            requester.sendMessage(Component.text("Trade cancelled: you are too far apart.").color(NamedTextColor.RED));
            return;
        }

        TradeSession session = tradeSessionManager.createSession(requester.getUniqueId(), target.getUniqueId());
        if (session == null) {
            target.sendMessage(Component.text("Trade could not be started.").color(NamedTextColor.RED));
            requester.sendMessage(Component.text("Trade could not be started.").color(NamedTextColor.RED));
            return;
        }

        tradeSessionManager.openSession(session, requester, target);
        requester.sendMessage(Component.text(target.getName() + " accepted your trade request.").color(NamedTextColor.GREEN));
        target.sendMessage(Component.text("Trade started with " + requester.getName() + ".").color(NamedTextColor.GREEN));
    }

    private void handleDeny(Player target, String requesterName) {
        Player requester = target.getServer().getPlayerExact(requesterName);
        if (requester == null) {
            target.sendMessage(Component.text("That player is offline.").color(NamedTextColor.RED));
            return;
        }

        if (!tradeRequestManager.deny(target.getUniqueId(), requester.getUniqueId())) {
            target.sendMessage(Component.text("No active trade request from " + requesterName + ".").color(NamedTextColor.RED));
            return;
        }

        target.sendMessage(Component.text("Trade request denied.").color(NamedTextColor.YELLOW));
        requester.sendMessage(Component.text(target.getName() + " denied your trade request.").color(NamedTextColor.RED));
    }

    private boolean notWithinDistance(Player a, Player b) {
        if (!a.getWorld().equals(b.getWorld())) {
            return true;
        }
        return !(a.getLocation().distanceSquared(b.getLocation()) <= MAX_TRADE_DISTANCE * MAX_TRADE_DISTANCE);
    }
}
