package work.mxwilbur.economy.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.PendingAuctionItem;
import work.mxwilbur.economy.database.EconomyRepository;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.List;

public class ListItemGui implements InventoryHolder {
    private final Economy plugin;
    private final EconomyRepository repository;
    private final Inventory inventory;
    private final Player player;
    private PendingAuctionItem pendingItem;
    private double currentPrice = 0;
    private int currentDuration = 1;

    public ListItemGui(Economy plugin, EconomyRepository repository, Player player) {
        this.plugin = plugin;
        this.repository = repository;
        this.inventory = Bukkit.createInventory(this, 54, Component.text("List Item").color(NamedTextColor.GOLD));
        this.player = player;

        initializeLoadingState();
        loadData();
    }

    private void initializeLoadingState() {
        ItemStack itemStack = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setHideTooltip(true);
        itemStack.setItemMeta(itemMeta);

        for (int i = 0; i < 54; i++) {
            inventory.setItem(i, itemStack);
        }

        ItemStack loadingBarrier = new ItemStack(Material.BARRIER);
        ItemMeta loadingMeta = loadingBarrier.getItemMeta();
        loadingMeta.displayName(Component.text("Loading...").color(NamedTextColor.RED));
        loadingBarrier.setItemMeta(loadingMeta);
        inventory.setItem(22, loadingBarrier);

        ItemStack listButton = new ItemStack(Material.PAPER);
        ItemMeta listMeta = listButton.getItemMeta();
        listMeta.displayName(Component.text("List Item").color(NamedTextColor.YELLOW));
        listButton.setItemMeta(listMeta);
        inventory.setItem(29, listButton);

        ItemStack priceButton = new ItemStack(Material.EMERALD);
        ItemMeta priceMeta = priceButton.getItemMeta();
        priceMeta.displayName(Component.text("Set Price").color(NamedTextColor.YELLOW));
        priceMeta.lore(List.of(Component.text("Price: " + MoneyFormatter.format(0)).color(NamedTextColor.GREEN)));
        priceButton.setItemMeta(priceMeta);
        inventory.setItem(31, priceButton);

        ItemStack timeButton = new ItemStack(Material.CLOCK);
        ItemMeta timeMeta = timeButton.getItemMeta();
        timeMeta.displayName(Component.text("Set Duration").color(NamedTextColor.YELLOW));
        timeMeta.lore(List.of(Component.text("Duration: 1 hour").color(NamedTextColor.AQUA)));
        timeButton.setItemMeta(timeMeta);
        inventory.setItem(33, timeButton);
    }

    private void loadData() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                PendingAuctionItem item = repository.retrievePendingAuctionItem(player.getUniqueId());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (item != null) {
                        this.pendingItem = item;
                        this.currentDuration = item.durationHours();
                        this.currentPrice = item.price();
                        updateDisplay();
                    } else {
                        this.pendingItem = null;
                        this.currentDuration = 1;
                        this.currentPrice = 0;
                        updateDisplay();
                    }
                });
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load pending auction item: " + e.getMessage());
            }
        });
    }

    private void updateDisplay() {
        inventory.remove(Material.BARRIER);

        if (pendingItem != null) {
            inventory.setItem(13, pendingItem.item().clone());
        } else {
            ItemStack placeholder = new ItemStack(Material.CHEST);
            ItemMeta placeholderMeta = placeholder.getItemMeta();
            placeholderMeta.displayName(Component.text("Click an inventory item to stage listing").color(NamedTextColor.YELLOW));
            placeholderMeta.lore(List.of(Component.text("Click staged item to take it back").color(NamedTextColor.GRAY)));
            placeholder.setItemMeta(placeholderMeta);
            inventory.setItem(13, placeholder);
        }

        ItemStack priceButton = new ItemStack(Material.EMERALD);
        ItemMeta priceMeta = priceButton.getItemMeta();
        priceMeta.displayName(Component.text("Set Price (Sign Input)").color(NamedTextColor.YELLOW));
        priceMeta.lore(List.of(
                Component.text("Price: " + MoneyFormatter.format(currentPrice)).color(NamedTextColor.GREEN),
                Component.text("Click, then write price on a sign").color(NamedTextColor.GRAY)
        ));
        priceButton.setItemMeta(priceMeta);
        inventory.setItem(31, priceButton);

        ItemStack timeButton = new ItemStack(Material.CLOCK);
        ItemMeta timeMeta = timeButton.getItemMeta();
        timeMeta.displayName(Component.text("Set Duration").color(NamedTextColor.YELLOW));
        timeMeta.lore(List.of(
                Component.text("Duration: " + currentDuration + " hour(s)").color(NamedTextColor.AQUA),
                Component.text("Left +1h, Right -1h").color(NamedTextColor.GRAY)
        ));
        timeButton.setItemMeta(timeMeta);
        inventory.setItem(33, timeButton);
    }

    public void setPrice(double price) {
        currentPrice = Math.max(0, price);
        persistPendingState();
        updateDisplay();
    }

    public void increaseDuration() {
        if (currentDuration < 7 * 24) { // Max 7 days
            currentDuration++;
            persistPendingState();
            updateDisplay();
        }
    }

    public void decreaseDuration() {
        if (currentDuration > 1) {
            currentDuration--;
            persistPendingState();
            updateDisplay();
        }
    }

    private void persistPendingState() {
        if (pendingItem == null) {
            return;
        }

        ItemStack item = pendingItem.item().clone();
        int duration = currentDuration;
        double price = currentPrice;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                repository.upsertPendingAuctionItem(player.getUniqueId(), item, duration, price);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to save pending listing state: " + e.getMessage());
            }
        });
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public int getCurrentDuration() {
        return currentDuration;
    }

    public ItemStack getItemToList() {
        return pendingItem != null ? pendingItem.item().clone() : null;
    }

    public boolean canSubmit() {
        return pendingItem != null && pendingItem.item().getType() != Material.AIR;
    }

    public void setPendingItem(ItemStack itemStack) {
        this.pendingItem = new PendingAuctionItem(0, player.getUniqueId(), itemStack.clone(), currentDuration, currentPrice);
        persistPendingState();
        updateDisplay();
    }

    public ItemStack takeBackPendingItem() {
        if (pendingItem == null) {
            return null;
        }

        ItemStack item = pendingItem.item().clone();
        pendingItem = null;
        currentPrice = 0;
        currentDuration = 1;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                repository.deletePendingAuctionItem(player.getUniqueId());
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to clear pending listing: " + e.getMessage());
            }
        });
        updateDisplay();
        return item;
    }

    public void clearPendingAfterListing() {
        pendingItem = null;
        currentPrice = 0;
        currentDuration = 1;
        updateDisplay();
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
