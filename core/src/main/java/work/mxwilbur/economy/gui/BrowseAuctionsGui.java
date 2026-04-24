package work.mxwilbur.economy.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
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

public class BrowseAuctionsGui implements InventoryHolder {

    private final Economy plugin;
    private final EconomyRepository repository;
    private final Inventory inventory;
    private final int pageSize = 28;
    private int currentPage = 1;
    private int totalPages = 1;
    private int totalItems = 0;
    private final Map<Integer, AuctionItem> slotItems = new HashMap<>();
    private EconomyRepository.BrowseSort sortMode = EconomyRepository.BrowseSort.ENDING_SOON;

    public BrowseAuctionsGui(Economy plugin, EconomyRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
        this.inventory = Bukkit.createInventory(this, 54, Component.text("Auction House").color(NamedTextColor.GOLD));

        initializeLoadingState();
        loadItems();
    }

    private void fillEdges() {
        ItemStack itemStack = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setHideTooltip(true);
        itemStack.setItemMeta(itemMeta);
        for (int i = 0; i < 54; i++) {
            if (i < 9 || i > 44 || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, itemStack);
            }
        }
    }

    private void createNavigationButtons() {
        ItemStack prevButton = new ItemStack(Material.ARROW);
        ItemMeta prevMeta = prevButton.getItemMeta();
        prevMeta.displayName(Component.text("⬅ Previous").color(NamedTextColor.YELLOW));
        if (currentPage <= 1) {
            prevMeta.displayName(Component.text("⬅ Previous").color(NamedTextColor.DARK_GRAY));
        }
        prevButton.setItemMeta(prevMeta);
        inventory.setItem(45, prevButton);

        ItemStack pageInfo = new ItemStack(Material.PAPER);
        ItemMeta pageMeta = pageInfo.getItemMeta();
        pageMeta.displayName(Component.text("Page " + currentPage + "/" + totalPages).color(NamedTextColor.AQUA));
        pageInfo.setItemMeta(pageMeta);
        inventory.setItem(49, pageInfo);

        ItemStack backButton = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backButton.getItemMeta();
        backMeta.displayName(Component.text("Back").color(NamedTextColor.RED));
        backButton.setItemMeta(backMeta);
        inventory.setItem(47, backButton);

        ItemStack sortButton = new ItemStack(Material.HOPPER);
        ItemMeta sortMeta = sortButton.getItemMeta();
        sortMeta.displayName(Component.text("Sort: " + getSortLabel()).color(NamedTextColor.YELLOW));
        sortMeta.lore(List.of(Component.text("Click to switch priority").color(NamedTextColor.GRAY)));
        sortButton.setItemMeta(sortMeta);
        inventory.setItem(51, sortButton);

        ItemStack nextButton = new ItemStack(Material.ARROW);
        ItemMeta nextMeta = nextButton.getItemMeta();
        nextMeta.displayName(Component.text("Next ➡").color(NamedTextColor.YELLOW));
        if (currentPage >= totalPages) {
            nextMeta.displayName(Component.text("Next ➡").color(NamedTextColor.DARK_GRAY));
        }
        nextButton.setItemMeta(nextMeta);
        inventory.setItem(53, nextButton);
    }

    private void initializeLoadingState() {
        fillEdges();
        ItemStack loadingBarrier = new ItemStack(Material.BARRIER);
        ItemMeta loadingMeta = loadingBarrier.getItemMeta();
        loadingMeta.displayName(Component.text("Loading...").color(NamedTextColor.RED));
        loadingBarrier.setItemMeta(loadingMeta);
        inventory.setItem(22, loadingBarrier);
    }

    private void loadItems() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                totalItems = repository.getTotalAuctionItemCount();
                totalPages = (int) Math.ceil((double) totalItems / pageSize);
                if (totalPages == 0) totalPages = 1;

                ArrayList<AuctionItem> items = repository.retrieveAllItems(currentPage, pageSize, sortMode);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (items == null || items.isEmpty()) {
                        inventory.remove(Material.BARRIER);
                        ItemStack emptyBedrock = new ItemStack(Material.BEDROCK);
                        ItemMeta errorMeta = emptyBedrock.getItemMeta();
                        errorMeta.displayName(Component.text("Empty...").color(NamedTextColor.GRAY));
                        emptyBedrock.setItemMeta(errorMeta);
                        for (int i = 10; i < 44; i++) {
                            if (i % 9 != 0 && i % 9 != 8) {
                                inventory.setItem(i, emptyBedrock);
                            }
                        }
                        createNavigationButtons();
                        return;
                    } else {
                        inventory.remove(Material.BARRIER);

                        for (AuctionItem item : items) {
                            ItemMeta meta = item.item().getItemMeta();
                            Component priceComponent = Component.text("Price: " + MoneyFormatter.format(item.price())).color(NamedTextColor.GREEN);
                            Component sellerComponent = Component.text("Seller: " + item.sellerName()).color(NamedTextColor.YELLOW);
                            Component timeComponent = Component.text("Ends in: " + item.timeRemaining()).color(NamedTextColor.RED);
                            meta.lore(List.of(priceComponent, sellerComponent, timeComponent));
                            item.item().setItemMeta(meta);
                        }
                    }
                    updateInventory(items);
                });

            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    ItemStack errorBedrock = new ItemStack(Material.BEDROCK);
                    ItemMeta errorMeta = errorBedrock.getItemMeta();
                    errorMeta.displayName(Component.text("ERROR").color(NamedTextColor.RED));
                    errorBedrock.setItemMeta(errorMeta);
                    for (int i = 0; i < 54; i++) {
                        if (inventory.getItem(i) == null) {
                            inventory.setItem(i, errorBedrock);
                        }
                    }
                });
                throw new RuntimeException(e);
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

        int slot = 10;
        for (AuctionItem auctionItem : items) {
            if (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
            }
            if (slot >= 44) break;

            inventory.setItem(slot, auctionItem.item());
            slotItems.put(slot, auctionItem);
            slot++;
        }

        createNavigationButtons();
    }

    public void nextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            inventory.clear();
            initializeLoadingState();
            loadItems();
        }
    }

    public void previousPage() {
        if (currentPage > 1) {
            currentPage--;
            inventory.clear();
            initializeLoadingState();
            loadItems();
        }
    }

    public AuctionItem getAuctionItemAtSlot(int slot) {
        return slotItems.get(slot);
    }

    public void refresh() {
        inventory.clear();
        initializeLoadingState();
        loadItems();
    }

    public void cycleSortMode() {
        this.sortMode = this.sortMode.next();
        this.currentPage = 1;
        refresh();
    }

    private String getSortLabel() {
        return switch (sortMode) {
            case ENDING_SOON -> "Ending Soon";
            case ENDING_LATEST -> "Latest Ending";
            case PRICE_HIGHEST -> "Highest Price";
            case PRICE_LOWEST -> "Lowest Price";
        };
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}