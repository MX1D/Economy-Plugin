package work.mxwilbur.economy.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.checkerframework.checker.nullness.qual.NonNull;
import work.mxwilbur.economy.data.TradeSession;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.List;
import java.util.UUID;

public class TradeGui implements InventoryHolder {
    public static final int[] LEFT_OFFER_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30, 37, 38, 39};
    public static final int[] RIGHT_OFFER_SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};

    public static final int OWN_COIN_SLOT = 46;
    public static final int OWN_ACCEPT_SLOT = 47;
    public static final int CANCEL_SLOT = 49;
    public static final int OTHER_ACCEPT_SLOT = 51;
    public static final int OTHER_COIN_SLOT = 52;

    private final TradeSession session;
    private final UUID viewerUuid;
    private final GuiUtils guiUtils = new GuiUtils();
    private final Inventory inventory;

    public TradeGui(TradeSession session, UUID viewerUuid) {
        this.session = session;
        this.viewerUuid = viewerUuid;
        this.inventory = Bukkit.createInventory(this, 54, Component.text("Player Trade").color(NamedTextColor.GOLD));
    }

    public UUID getViewerUuid() {
        return viewerUuid;
    }

    public UUID getSessionId() {
        return session.sessionId();
    }

    public boolean isOwnOfferSlot(int rawSlot) {
        for (int slot : LEFT_OFFER_SLOTS) {
            if (slot == rawSlot) {
                return true;
            }
        }
        return false;
    }

    public void render(String selfName, String otherName) {
        inventory.clear();
        guiUtils.fillEdges(inventory, true);

        List<ItemStack> ownOffer = session.getOwnOffer(viewerUuid);
        List<ItemStack> otherOffer = session.getOtherOffer(viewerUuid);

        for (int i = 0; i < LEFT_OFFER_SLOTS.length; i++) {
            ItemStack own = ownOffer.get(i);
            ItemStack other = otherOffer.get(i);
            inventory.setItem(LEFT_OFFER_SLOTS[i], own == null ? null : own.clone());
            inventory.setItem(RIGHT_OFFER_SLOTS[i], other == null ? null : other.clone());
        }

        inventory.setItem(OWN_COIN_SLOT, createButton(
                Material.GOLD_NUGGET,
                "Your Coins: " + MoneyFormatter.format(session.getOwnCoins(viewerUuid)),
                NamedTextColor.YELLOW,
                List.of(Component.text("Click to set your coin offer").color(NamedTextColor.GRAY))
        ));

        inventory.setItem(OTHER_COIN_SLOT, createButton(
                Material.SUNFLOWER,
                otherName + " Coins: " + MoneyFormatter.format(session.getOtherCoins(viewerUuid)),
                NamedTextColor.GOLD,
                List.of(Component.text("Read-only").color(NamedTextColor.DARK_GRAY))
        ));

        inventory.setItem(OWN_ACCEPT_SLOT, createButton(
                session.isOwnAccepted(viewerUuid) ? Material.LIME_WOOL : Material.RED_WOOL,
                session.isOwnAccepted(viewerUuid) ? "Accepted" : "Click to Accept",
                session.isOwnAccepted(viewerUuid) ? NamedTextColor.GREEN : NamedTextColor.RED,
                List.of(Component.text("Any offer change resets acceptance").color(NamedTextColor.GRAY))
        ));

        inventory.setItem(OTHER_ACCEPT_SLOT, createButton(
                session.isOtherAccepted(viewerUuid) ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                otherName + (session.isOtherAccepted(viewerUuid) ? " accepted" : " not accepted"),
                session.isOtherAccepted(viewerUuid) ? NamedTextColor.GREEN : NamedTextColor.RED,
                List.of(Component.text("Read-only").color(NamedTextColor.DARK_GRAY))
        ));

        inventory.setItem(CANCEL_SLOT, createButton(
                Material.BARRIER,
                "Cancel Trade",
                NamedTextColor.RED,
                List.of(Component.text("Close or click to cancel").color(NamedTextColor.GRAY))
        ));

        inventory.setItem(13, createButton(Material.PAPER, "Your Offer", NamedTextColor.AQUA, List.of(Component.text(selfName).color(NamedTextColor.GRAY))));
        inventory.setItem(17, createButton(Material.PAPER, otherName + "'s Offer", NamedTextColor.AQUA, List.of(Component.text("Read-only side").color(NamedTextColor.GRAY))));
    }


    private ItemStack createButton(Material material, String name, NamedTextColor color, List<Component> lore) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        meta.displayName(Component.text(name).color(color));
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore);
        }
        itemStack.setItemMeta(meta);
        return itemStack;
    }

    @Override
    public org.bukkit.inventory.@NonNull Inventory getInventory() {
        return inventory;
    }
}
