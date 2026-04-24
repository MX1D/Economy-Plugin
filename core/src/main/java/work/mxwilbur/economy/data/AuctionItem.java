package work.mxwilbur.economy.data;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

public class AuctionItem {
    private final int id;
    private final UUID playerUuid;
    private final ItemStack item;
    private final LocalDateTime endsAt;
    private final double price;

    public AuctionItem (int id, UUID playerUuid, ItemStack item, LocalDateTime endsAt, double price) {
        this.id = id;
        this.playerUuid = playerUuid;
        this.item = item;
        this.endsAt = endsAt;
        this.price = price;
    }

    public AuctionItem (AuctionItem auctionItem) {
        this.id = auctionItem.id;
        this.playerUuid = auctionItem.playerUuid;
        this.item = auctionItem.item;
        this.endsAt = auctionItem.endsAt;
        this.price = auctionItem.price;
    }

    public AuctionItem (int id, UUID playerUuid, ItemStack item, Timestamp endsAt, double price) {
        this.id = id;
        this.playerUuid = playerUuid;
        this.item = item;
        this.endsAt = endsAt.toLocalDateTime();
        this.price = price;
    }

    public int id() { return this.id; }
    public UUID playerUuid() { return this.playerUuid; }
    public ItemStack item() { return this.item; }
    public LocalDateTime endsAt() { return this.endsAt; }
    public double price() { return this.price; }
    public String sellerName() {
        Player player = org.bukkit.Bukkit.getPlayer(this.playerUuid);
        return (player != null) ? player.getName() : "Unknown";
    }
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(this.endsAt);
    }
    public String timeRemaining() {
        LocalDateTime now = LocalDateTime.now();
        if (this.endsAt.isBefore(now)) {
            return "Expired";
        }
        long seconds = java.time.Duration.between(now, this.endsAt).getSeconds();
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return String.format("%02dh %02dm %02ds", hours, minutes, secs);
    }
}
