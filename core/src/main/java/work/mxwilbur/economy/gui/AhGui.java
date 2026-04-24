package work.mxwilbur.economy.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

public class AhGui implements InventoryHolder {

    @Override
    public @NotNull Inventory getInventory() {
        Inventory inventory = Bukkit.createInventory(this, 45, Component.text("Auction House").color(NamedTextColor.GOLD));

        ItemStack itemStack = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setHideTooltip(true);
        itemStack.setItemMeta(itemMeta);
        for (int i = 0; i < 45; i++) {
            inventory.setItem(i, itemStack);
        }

        ItemStack browseAuctions = new ItemStack(Material.GOLDEN_HORSE_ARMOR);
        ItemMeta browseMeta = browseAuctions.getItemMeta();
        browseMeta.displayName(Component.text("Browse Auctions").color(NamedTextColor.YELLOW));
        browseMeta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        browseAuctions.setItemMeta(browseMeta);
        inventory.setItem(20, browseAuctions);

        ItemStack listItem = new ItemStack(Material.PAPER);
        ItemMeta listMeta = listItem.getItemMeta();
        listMeta.displayName(Component.text("List Item").color(NamedTextColor.YELLOW));
        listItem.setItemMeta(listMeta);
        inventory.setItem(22, listItem);

        ItemStack myAuctions = new ItemStack(Material.DIAMOND);
        ItemMeta auctionsMeta = myAuctions.getItemMeta();
        auctionsMeta.displayName(Component.text("My Auctions").color(NamedTextColor.YELLOW));
        myAuctions.setItemMeta(auctionsMeta);
        inventory.setItem(24, myAuctions);

        return inventory;
    }
}
