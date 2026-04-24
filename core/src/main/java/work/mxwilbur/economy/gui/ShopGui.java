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
import work.mxwilbur.economy.data.ShopItem;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ShopGui implements InventoryHolder {
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final int PREV_PAGE_SLOT = 45;
    private static final int BACK_SLOT = 47;
    private static final int PAGE_INFO_SLOT = 49;
    private static final int NEXT_PAGE_SLOT = 53;

    private final String npcName;
    private final Economy plugin;
    private final GuiUtils guiUtils = new GuiUtils();
    private final Inventory inventory;
    private final Map<Integer, ShopItem> slotItems = new HashMap<>();

    private ShopItem[] allItems = new ShopItem[0];
    private int currentPage = 1;
    private int totalPages = 1;

    public ShopGui(Economy plugin, String npcName) {
        this.plugin = plugin;
        this.npcName = npcName;
        this.inventory = Bukkit.createInventory(this, 54, Component.text(resolveShopTitle()).color(NamedTextColor.GOLD));
        refresh();
    }

    private ShopItem[] getNpcItems() {
        List<Map<?, ?>> itemsList = plugin.getConfig().getMapList("stores." + npcName + ".items");

        if (itemsList.isEmpty()) {
            plugin.getLogger().warning("No items found for NPC '" + npcName + "' in config!");
            return new ShopItem[0];
        }

        return itemsList.stream()
                .map(itemMap -> {
                    String material = (String) itemMap.get("material");
                    Number rawPrice = (Number) itemMap.get("price");
                    double price = rawPrice != null ? Math.max(0.0, rawPrice.doubleValue()) : 0.0;

                    String configuredDisplayName = itemMap.get("display_name") instanceof String value ? value : null;
                    List<String> configuredLore = List.of();
                    Object rawLore = itemMap.get("lore");
                    if (rawLore instanceof List<?> loreList) {
                        configuredLore = loreList.stream()
                                .filter(String.class::isInstance)
                                .map(String.class::cast)
                                .toList();
                    }

                    return new ShopItem(material, material, price, configuredDisplayName, configuredLore);
                })
                .toArray(ShopItem[]::new);
    }

    private String resolveShopTitle() {
        String configuredName = plugin.getConfig().getString("stores." + npcName + ".name");
        String base = (configuredName != null && !configuredName.isBlank()) ? configuredName : prettifyName(npcName);
        return base + "'s Shop";
    }

    private String prettifyName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Shop";
        }

        String replaced = raw.replace('_', ' ').replace('-', ' ').trim();
        if (replaced.isEmpty()) {
            return "Shop";
        }

        return Character.toUpperCase(replaced.charAt(0)) + replaced.substring(1).toLowerCase(Locale.US);
    }

    private void createNavigationButtons() {
        ItemStack prevButton = new ItemStack(Material.ARROW);
        ItemMeta prevMeta = prevButton.getItemMeta();
        prevMeta.displayName(Component.text("<- Previous").color(currentPage > 1 ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY));
        prevButton.setItemMeta(prevMeta);
        inventory.setItem(PREV_PAGE_SLOT, prevButton);

        ItemStack backButton = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backButton.getItemMeta();
        backMeta.displayName(Component.text("Close").color(NamedTextColor.RED));
        backButton.setItemMeta(backMeta);
        inventory.setItem(BACK_SLOT, backButton);

        ItemStack pageInfo = new ItemStack(Material.PAPER);
        ItemMeta pageMeta = pageInfo.getItemMeta();
        pageMeta.displayName(Component.text("Page " + currentPage + "/" + totalPages).color(NamedTextColor.AQUA));
        pageInfo.setItemMeta(pageMeta);
        inventory.setItem(PAGE_INFO_SLOT, pageInfo);

        ItemStack nextButton = new ItemStack(Material.ARROW);
        ItemMeta nextMeta = nextButton.getItemMeta();
        nextMeta.displayName(Component.text("Next ->").color(currentPage < totalPages ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY));
        nextButton.setItemMeta(nextMeta);
        inventory.setItem(NEXT_PAGE_SLOT, nextButton);
    }

    private void updateInventoryPage() {
        slotItems.clear();
        guiUtils.fillEdges(inventory, false);

        for (int contentSlot : CONTENT_SLOTS) {
            inventory.setItem(contentSlot, null);
        }

        if (allItems.length == 0) {
            ItemStack placeholder = new ItemStack(Material.BARRIER);
            ItemMeta placeholderMeta = placeholder.getItemMeta();
            placeholderMeta.displayName(Component.text("No items available").color(NamedTextColor.RED));
            placeholder.setItemMeta(placeholderMeta);
            inventory.setItem(22, placeholder);
            createNavigationButtons();
            return;
        }

        int startIndex = (currentPage - 1) * CONTENT_SLOTS.length;

        for (int i = 0; i < CONTENT_SLOTS.length; i++) {
            int itemIndex = startIndex + i;
            if (itemIndex >= allItems.length) {
                break;
            }

            ShopItem shopItem = allItems[itemIndex];
            Material material = shopItem.material();
            if (material == null) {
                plugin.getLogger().warning("Invalid material '" + shopItem.materialName() + "' in NPC '" + npcName + "' config!");
                continue;
            }

            int slot = CONTENT_SLOTS[i];
            guiUtils.createShopItem(inventory, slot, material, shopItem.price(), shopItem.displayName(), shopItem.lore());
            slotItems.put(slot, shopItem);
        }

        createNavigationButtons();
    }

    public void refresh() {
        allItems = getNpcItems();
        totalPages = Math.max(1, (int) Math.ceil((double) allItems.length / CONTENT_SLOTS.length));
        if (currentPage > totalPages) {
            currentPage = totalPages;
        }
        updateInventoryPage();
    }

    public void nextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            updateInventoryPage();
        }
    }

    public void previousPage() {
        if (currentPage > 1) {
            currentPage--;
            updateInventoryPage();
        }
    }

    public ShopItem getShopItemAtSlot(int slot) {
        return slotItems.get(slot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
