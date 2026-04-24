package work.mxwilbur.economy.listeners;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.AuctionItem;
import work.mxwilbur.economy.database.EconomyRepository;
import work.mxwilbur.economy.gui.AhGui;
import work.mxwilbur.economy.gui.BrowseAuctionsGui;
import work.mxwilbur.economy.gui.ListItemGui;
import work.mxwilbur.economy.gui.MyAuctionsGui;
import work.mxwilbur.economy.gui.ShopGui;
import work.mxwilbur.economy.data.ShopItem;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

public class GuiEvents implements Listener {
    private final Economy plugin;
    private final EconomyRepository economyRepository;

    public GuiEvents(Economy plugin, EconomyRepository economyRepository) {
        this.plugin = plugin;
        this.economyRepository = economyRepository;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        Inventory topInventory = e.getView().getTopInventory();

        if (!(e.getWhoClicked() instanceof Player player)) return;

        if (topInventory.getHolder(false) instanceof AhGui) {
            e.setCancelled(true);
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null) return;

            if (clicked.getType() == Material.GOLDEN_HORSE_ARMOR) {
                player.openInventory(new BrowseAuctionsGui(this.plugin, this.economyRepository).getInventory());
                return;
            }

            if (clicked.getType() == Material.PAPER) {
                player.openInventory(new ListItemGui(this.plugin, this.economyRepository, player).getInventory());
                return;
            }

            if (clicked.getType() == Material.DIAMOND) {
                player.openInventory(new MyAuctionsGui(this.plugin, this.economyRepository, player).getInventory());
            }
            return;
        }

        if (topInventory.getHolder(false) instanceof BrowseAuctionsGui auctionsGui) {
            e.setCancelled(true);
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null) return;

            int slot = e.getRawSlot();
            if (slot == 45 && clicked.getType() == Material.ARROW) {
                auctionsGui.previousPage();
                return;
            }
            if (slot == 53 && clicked.getType() == Material.ARROW) {
                auctionsGui.nextPage();
                return;
            }
            if (slot == 47 && clicked.getType() == Material.BARRIER) {
                player.openInventory(new AhGui().getInventory());
                return;
            }
            if (slot == 51 && clicked.getType() == Material.HOPPER) {
                auctionsGui.cycleSortMode();
                return;
            }

            if (slot >= 10 && slot < 44 && slot % 9 != 0 && slot % 9 != 8) {
                handleAuctionPurchase(player, auctionsGui, slot);
            }
            return;
        }

        if (topInventory.getHolder(false) instanceof ShopGui shopGui) {
            e.setCancelled(true);

            int slot = e.getRawSlot();
            if (slot >= topInventory.getSize()) {
                return;
            }

            ItemStack clicked = e.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) {
                return;
            }

            if (slot == 45 && clicked.getType() == Material.ARROW) {
                shopGui.previousPage();
                return;
            }

            if (slot == 53 && clicked.getType() == Material.ARROW) {
                shopGui.nextPage();
                return;
            }

            if (slot == 47 && clicked.getType() == Material.BARRIER) {
                player.closeInventory();
                return;
            }

            handleShopPurchase(player, shopGui, slot, e.isRightClick());
            return;
        }

        if (topInventory.getHolder(false) instanceof ListItemGui listItemGui) {
            e.setCancelled(true);
            int slot = e.getRawSlot();
            int topSize = topInventory.getSize();

            if (slot >= topSize) {
                ItemStack clicked = e.getCurrentItem();
                if (clicked == null || clicked.getType() == Material.AIR) {
                    return;
                }
                if (e.getClickedInventory() == null) {
                    return;
                }

                ItemStack previousPending = listItemGui.takeBackPendingItem();
                if (previousPending != null) {
                    giveOrQueueItem(player, previousPending, "PENDING_REPLACED_RETURN");
                }

                ItemStack staged = clicked.clone();
                e.getClickedInventory().setItem(e.getSlot(), null);
                listItemGui.setPendingItem(staged);
                player.sendMessage(Component.text("Item staged for auction.").color(NamedTextColor.GREEN));
                return;
            }

            ItemStack clicked = e.getCurrentItem();
            if (clicked == null) return;

            if (slot == 13) {
                ItemStack takenBack = listItemGui.takeBackPendingItem();
                if (takenBack != null) {
                    giveOrQueueItem(player, takenBack, "PENDING_TAKEBACK");
                    player.sendMessage(Component.text("Staged item returned.").color(NamedTextColor.YELLOW));
                }
                return;
            }

            if (slot == 31 && clicked.getType() == Material.EMERALD) {
                openVirtualPriceInput(player, listItemGui);
                return;
            }

            if (slot == 33 && clicked.getType() == Material.CLOCK) {
                if (e.isLeftClick()) {
                    listItemGui.increaseDuration();
                } else if (e.isRightClick()) {
                    listItemGui.decreaseDuration();
                }
                return;
            }

            if (slot == 29 && clicked.getType() == Material.PAPER) {
                submitAuction(player, listItemGui);
            }
            return;
        }

        if (topInventory.getHolder(false) instanceof MyAuctionsGui myAuctionsGui) {
            e.setCancelled(true);

            ItemStack clicked = e.getCurrentItem();
            if (clicked == null) return;

            int slot = e.getRawSlot();
            if (slot == 45 && clicked.getType() == Material.ARROW) {
                myAuctionsGui.previousPage();
                return;
            }

            if (slot == 53 && clicked.getType() == Material.ARROW) {
                myAuctionsGui.nextPage();
                return;
            }

            if (slot == 47 && clicked.getType() == Material.EMERALD) {
                player.openInventory(new ListItemGui(plugin, economyRepository, player).getInventory());
                return;
            }

            if (slot == 51 && clicked.getType() == Material.BARRIER) {
                player.openInventory(new AhGui().getInventory());
                return;
            }

            if (slot >= 10 && slot < 44 && slot % 9 != 0 && slot % 9 != 8) {
                cancelAuction(player, myAuctionsGui, slot);
            }
        }
    }

    private void openVirtualPriceInput(Player player, ListItemGui listItemGui) {
        player.closeInventory();
        plugin.getPacketManager().openVirtualSignInput(
                player,
                MoneyFormatter.formatPlain(listItemGui.getCurrentPrice()),
                "Enter price",
                raw -> {
                    if (raw == null || raw.isBlank()) {
                        player.sendMessage(Component.text("Invalid price input.").color(NamedTextColor.RED));
                        player.openInventory(listItemGui.getInventory());
                        return;
                    }

                    String normalized = raw.replace("$", "").replace(",", "").trim();
                    try {
                        double price = Double.parseDouble(normalized);
                        if (price <= 0) {
                            throw new NumberFormatException("non-positive");
                        }

                        listItemGui.setPrice(price);
                        player.sendMessage(Component.text("Price set to " + MoneyFormatter.format(price)).color(NamedTextColor.GREEN));
                        player.openInventory(listItemGui.getInventory());
                    } catch (NumberFormatException ex) {
                        player.sendMessage(Component.text("Price must be a positive number.").color(NamedTextColor.RED));
                        player.openInventory(listItemGui.getInventory());
                    }
                }
        );
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        Inventory topInventory = e.getView().getTopInventory();

        if (topInventory.getHolder(false) instanceof AhGui
                || topInventory.getHolder(false) instanceof BrowseAuctionsGui
                || topInventory.getHolder(false) instanceof ListItemGui
                || topInventory.getHolder(false) instanceof MyAuctionsGui
                || topInventory.getHolder(false) instanceof ShopGui) {
            e.setCancelled(true);
        }
    }

    private void handleShopPurchase(Player player, ShopGui shopGui, int slot, boolean buyStack) {
        ShopItem selected = shopGui.getShopItemAtSlot(slot);
        if (selected == null || selected.material() == null) {
            return;
        }

        int quantity = buyStack ? 64 : 1;
        double totalPrice = selected.price() * quantity;

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            EconomyRepository.ShopPurchaseResult result = economyRepository.purchaseShopItem(player.getUniqueId(), totalPrice);

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (result.status() == EconomyRepository.ShopPurchaseStatus.SUCCESS) {
                    plugin.updateCache(player.getUniqueId(), result.balanceAfter());
                    plugin.publishBalanceUpdate(player.getUniqueId(), result.balanceAfter());
                    giveOrQueueItems(player, selected.material(), quantity, "SHOP_PURCHASE");
                    player.sendMessage(Component.text("Purchased " + quantity + "x " + selected.materialName() + " for " + MoneyFormatter.format(totalPrice) + ".")
                            .color(NamedTextColor.GREEN));
                    return;
                }

                if (result.status() == EconomyRepository.ShopPurchaseStatus.INSUFFICIENT_FUNDS) {
                    plugin.updateCache(player.getUniqueId(), result.balanceAfter());
                    player.sendMessage(Component.text("You do not have enough balance.").color(NamedTextColor.RED));
                    return;
                }

                if (result.status() == EconomyRepository.ShopPurchaseStatus.INVALID_PRICE) {
                    player.sendMessage(Component.text("This item cannot be purchased right now.").color(NamedTextColor.RED));
                    return;
                }

                player.sendMessage(Component.text("Purchase failed due to a server error.").color(NamedTextColor.RED));
            });
        });
    }

    private void giveOrQueueItems(Player player, Material material, int amount, String reason) {
        int remaining = amount;
        int maxStack = Math.max(1, material.getMaxStackSize());

        while (remaining > 0) {
            int stackAmount = Math.min(remaining, maxStack);
            ItemStack stack = new ItemStack(material, stackAmount);
            giveOrQueueItem(player, stack, reason);
            remaining -= stackAmount;
        }
    }

    private void cancelAuction(Player player, MyAuctionsGui myAuctionsGui, int slot) {
        AuctionItem selected = myAuctionsGui.getAuctionItemAtSlot(slot);
        if (selected == null) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                AuctionItem canceled = economyRepository.cancelAuction(player.getUniqueId(), selected.id());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (canceled == null) {
                        player.sendMessage(Component.text("Could not cancel that auction.").color(NamedTextColor.RED));
                        myAuctionsGui.refresh();
                        return;
                    }

                    giveOrQueueItem(player, canceled.item(), "CANCELLED_AUCTION");
                    player.sendMessage(Component.text("Auction canceled and item returned.").color(NamedTextColor.GREEN));
                    myAuctionsGui.refresh();
                });
            } catch (Exception ex) {
                Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(Component.text("Failed to cancel auction.").color(NamedTextColor.RED)));
            }
        });
    }

    private void handleAuctionPurchase(Player player, BrowseAuctionsGui auctionsGui, int slot) {
        AuctionItem clickedAuction = auctionsGui.getAuctionItemAtSlot(slot);
        if (clickedAuction == null) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            EconomyRepository.PurchaseResult result = economyRepository.purchaseAuction(player.getUniqueId(), clickedAuction.id());

            UUID sellerUuid = null;
            Double buyerBalanceAfter = null;
            Double sellerBalanceAfter = null;
            if (result.status() == EconomyRepository.PurchaseStatus.SUCCESS && result.auctionItem() != null) {
                sellerUuid = result.auctionItem().playerUuid();
                try {
                    buyerBalanceAfter = economyRepository.getBalance(player.getUniqueId());
                    sellerBalanceAfter = economyRepository.getBalance(sellerUuid);
                } catch (Exception ignored) {
                }
            }

            UUID finalSellerUuid = sellerUuid;
            Double finalBuyerBalanceAfter = buyerBalanceAfter;
            Double finalSellerBalanceAfter = sellerBalanceAfter;

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (result.status() == EconomyRepository.PurchaseStatus.SUCCESS && result.auctionItem() != null) {
                    giveOrQueueItem(player, result.auctionItem().item(), "PURCHASE_OVERFLOW");
                    player.sendMessage(Component.text("Purchased for " + MoneyFormatter.format(result.auctionItem().price())).color(NamedTextColor.GREEN));

                    if (finalBuyerBalanceAfter != null) {
                        plugin.updateCache(player.getUniqueId(), finalBuyerBalanceAfter);
                        plugin.publishBalanceUpdate(player.getUniqueId(), finalBuyerBalanceAfter);
                    }

                    if (finalSellerUuid != null && finalSellerBalanceAfter != null) {
                        plugin.updateCache(finalSellerUuid, finalSellerBalanceAfter);
                        plugin.publishBalanceUpdate(finalSellerUuid, finalSellerBalanceAfter);
                    }

                    Player seller = Bukkit.getPlayer(result.auctionItem().playerUuid());
                    if (seller != null && seller.isOnline()) {
                        seller.sendMessage(Component.text(player.getName() + " bought your item for " + MoneyFormatter.format(result.auctionItem().price())).color(NamedTextColor.GOLD));
                    }

                    auctionsGui.refresh();
                    return;
                }

                if (result.status() == EconomyRepository.PurchaseStatus.INSUFFICIENT_FUNDS) {
                    player.sendMessage(Component.text("You do not have enough balance.").color(NamedTextColor.RED));
                } else if (result.status() == EconomyRepository.PurchaseStatus.OWN_AUCTION) {
                    player.sendMessage(Component.text("You cannot buy your own auction.").color(NamedTextColor.RED));
                } else if (result.status() == EconomyRepository.PurchaseStatus.EXPIRED) {
                    player.sendMessage(Component.text("That auction already expired.").color(NamedTextColor.RED));
                } else if (result.status() == EconomyRepository.PurchaseStatus.ALREADY_ENDED || result.status() == EconomyRepository.PurchaseStatus.NOT_FOUND) {
                    player.sendMessage(Component.text("That auction is no longer available.").color(NamedTextColor.RED));
                } else {
                    player.sendMessage(Component.text("Purchase failed due to a server error.").color(NamedTextColor.RED));
                }
                auctionsGui.refresh();
            });
        });
    }

    private void submitAuction(Player player, ListItemGui listItemGui) {
        ItemStack itemToList = listItemGui.getItemToList();
        double price = listItemGui.getCurrentPrice();
        int durationHours = listItemGui.getCurrentDuration();

        if (!listItemGui.canSubmit() || itemToList == null) {
            player.sendMessage(Component.text("No item to list!").color(NamedTextColor.RED));
            return;
        }

        if (price <= 0) {
            player.sendMessage(Component.text("Price must be greater than 0!").color(NamedTextColor.RED));
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                LocalDateTime endsAt = LocalDateTime.now().plusHours(durationHours);
                Timestamp timestamp = Timestamp.valueOf(endsAt);

                economyRepository.insertItem(player.getUniqueId(), itemToList, timestamp, price);
                economyRepository.deletePendingAuctionItem(player.getUniqueId());

                Bukkit.getScheduler().runTask(plugin, () -> {
                    listItemGui.clearPendingAfterListing();
                    player.sendMessage(Component.text("Item listed successfully!").color(NamedTextColor.GREEN));
                    player.openInventory(new AhGui().getInventory());
                });
            } catch (Exception ex) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    player.sendMessage(Component.text("Failed to list item: " + ex.getMessage()).color(NamedTextColor.RED));
                    plugin.getLogger().warning("Failed to insert item: " + ex.getMessage());
                });
            }
        });
    }

    private void giveOrQueueItem(Player player, ItemStack item, String reason) {
        var overflow = player.getInventory().addItem(item.clone());
        if (overflow.isEmpty()) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                for (ItemStack overflowItem : overflow.values()) {
                    economyRepository.queueUnclaimedItem(player.getUniqueId(), overflowItem, reason);
                }
                Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(Component.text("Inventory full. Extra items were queued for claim.").color(NamedTextColor.YELLOW)));
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    for (ItemStack overflowItem : overflow.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), overflowItem);
                    }
                    player.sendMessage(Component.text("Inventory full. Extra items were dropped at your feet.").color(NamedTextColor.YELLOW));
                });
            }
        });
    }
}
