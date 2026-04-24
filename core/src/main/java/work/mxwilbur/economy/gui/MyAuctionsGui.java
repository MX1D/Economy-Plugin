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
import work.mxwilbur.economy.data.AuctionItem;
import work.mxwilbur.economy.database.EconomyRepository;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MyAuctionsGui implements InventoryHolder {

    private final Economy plugin;
    private final EconomyRepository repository;
    private final Player owner;
    private final Inventory inventory;
    private final int pageSize = 28;
    private int currentPage = 1;
    private int totalPages = 1;
    private final Map<Integer, AuctionItem> slotItems = new HashMap<>();

    public MyAuctionsGui(Economy plugin, EconomyRepository repository, Player owner) {
        this.plugin = plugin;
        this.repository = repository;
        this.owner = owner;
        this.inventory = Bukkit.createInventory(this, 54, Component.text("My Auctions").color(NamedTextColor.GOLD));

        initializeLoadingState();
        loadItems();
    }

    private void fillEdges() {
        ItemStack edge = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = edge.getItemMeta();
        meta.setHideTooltip(true);
        edge.setItemMeta(meta);

        for (int i = 0; i < 54; i++) {
            if (i < 9 || i > 44 || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, edge);
            }
        }
    }

    private void initializeLoadingState() {
        fillEdges();
        ItemStack loading = new ItemStack(Material.BARRIER);
        ItemMeta loadingMeta = loading.getItemMeta();
        loadingMeta.displayName(Component.text("Loading...").color(NamedTextColor.RED));
        loading.setItemMeta(loadingMeta);
        inventory.setItem(22, loading);
    }

    private void createNavigationButtons() {
        ItemStack prevButton = new ItemStack(Material.ARROW);
        ItemMeta prevMeta = prevButton.getItemMeta();
        prevMeta.displayName(Component.text("<- Previous").color(currentPage <= 1 ? NamedTextColor.DARK_GRAY : NamedTextColor.YELLOW));
        prevButton.setItemMeta(prevMeta);
        inventory.setItem(45, prevButton);

        ItemStack pageInfo = new ItemStack(Material.PAPER);
        ItemMeta pageMeta = pageInfo.getItemMeta();
        pageMeta.displayName(Component.text("Page " + currentPage + "/" + totalPages).color(NamedTextColor.AQUA));
        pageInfo.setItemMeta(pageMeta);
        inventory.setItem(49, pageInfo);

        ItemStack createButton = new ItemStack(Material.EMERALD);
        ItemMeta createMeta = createButton.getItemMeta();
        createMeta.displayName(Component.text("Create Listing").color(NamedTextColor.GREEN));
        createButton.setItemMeta(createMeta);
        inventory.setItem(47, createButton);

        ItemStack backButton = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backButton.getItemMeta();
        backMeta.displayName(Component.text("Back").color(NamedTextColor.RED));
        backButton.setItemMeta(backMeta);
        inventory.setItem(51, backButton);

        ItemStack nextButton = new ItemStack(Material.ARROW);
        ItemMeta nextMeta = nextButton.getItemMeta();
        nextMeta.displayName(Component.text("Next ->").color(currentPage >= totalPages ? NamedTextColor.DARK_GRAY : NamedTextColor.YELLOW));
        nextButton.setItemMeta(nextMeta);
        inventory.setItem(53, nextButton);
    }

    private void loadItems() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                int totalItems = repository.getPlayerActiveAuctionCount(owner.getUniqueId());
                totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));
                ArrayList<AuctionItem> items = repository.retrievePlayerActiveItems(owner.getUniqueId(), currentPage, pageSize);

                Bukkit.getScheduler().runTask(plugin, () -> updateInventory(items));
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    ItemStack error = new ItemStack(Material.BEDROCK);
                    ItemMeta meta = error.getItemMeta();
                    meta.displayName(Component.text("Failed to load auctions").color(NamedTextColor.RED));
                    error.setItemMeta(meta);
                    inventory.setItem(22, error);
                });
            }
        });
    }

    private void updateInventory(List<AuctionItem> items) {
        slotItems.clear();

        for (int i = 10; i < 44; i++) {
            if (i % 9 != 0 && i % 9 != 8) {
                inventory.setItem(i, null);
            }
        }

        if (items.isEmpty()) {
            ItemStack empty = new ItemStack(Material.HOPPER);
            ItemMeta emptyMeta = empty.getItemMeta();
            emptyMeta.displayName(Component.text("No active auctions").color(NamedTextColor.GRAY));
            empty.setItemMeta(emptyMeta);
            inventory.setItem(22, empty);
        } else {
            int slot = 10;
            for (AuctionItem item : items) {
                while (slot % 9 == 0 || slot % 9 == 8) {
                    slot++;
                }
                if (slot >= 44) {
                    break;
                }

                ItemStack display = item.item().clone();
                ItemMeta meta = display.getItemMeta();
                meta.lore(List.of(
                        Component.text("Price: " + MoneyFormatter.format(item.price())).color(NamedTextColor.GREEN),
                        Component.text("Ends in: " + item.timeRemaining()).color(NamedTextColor.RED),
                        Component.text("Click to cancel and return item").color(NamedTextColor.YELLOW)
                ));
                display.setItemMeta(meta);

                inventory.setItem(slot, display);
                slotItems.put(slot, item);
                slot++;
            }
        }

        createNavigationButtons();
    }

    public AuctionItem getAuctionItemAtSlot(int slot) {
        return slotItems.get(slot);
    }

    public void nextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            refresh();
        }
    }

    public void previousPage() {
        if (currentPage > 1) {
            currentPage--;
            refresh();
        }
    }

    public void refresh() {
        inventory.clear();
        initializeLoadingState();
        loadItems();
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}


