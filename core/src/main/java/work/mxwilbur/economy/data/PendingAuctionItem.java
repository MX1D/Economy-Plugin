package work.mxwilbur.economy.data;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class PendingAuctionItem {
    private final int id;
    private final UUID playerUuid;
    private final ItemStack item;
    private final Integer durationHours;
    private final double price;

    public PendingAuctionItem (int id, UUID playerUuid, ItemStack item, Integer durationHours, double price) {
        this.id = id;
        this.playerUuid = playerUuid;
        this.item = item;
        this.durationHours = durationHours;
        this.price = price;
    }

    public PendingAuctionItem (PendingAuctionItem auctionItem) {
        this.id = auctionItem.id;
        this.playerUuid = auctionItem.playerUuid;
        this.item = auctionItem.item;
        this.durationHours = auctionItem.durationHours;
        this.price = auctionItem.price;
    }

    public int id() { return this.id; }
    public UUID playerUuid() { return this.playerUuid; }
    public ItemStack item() { return this.item; }
    public Integer durationHours() { return this.durationHours; }
    public double price() { return this.price; }
}
