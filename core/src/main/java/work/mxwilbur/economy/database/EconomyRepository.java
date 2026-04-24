package work.mxwilbur.economy.database;

import org.bukkit.inventory.ItemStack;
import work.mxwilbur.economy.data.AuctionItem;
import work.mxwilbur.economy.data.PendingAuctionItem;

import java.sql.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

public class EconomyRepository {

    public enum BrowseSort {
        ENDING_SOON,
        ENDING_LATEST,
        PRICE_HIGHEST,
        PRICE_LOWEST;

        public BrowseSort next() {
            return switch (this) {
                case ENDING_SOON -> ENDING_LATEST;
                case ENDING_LATEST -> PRICE_HIGHEST;
                case PRICE_HIGHEST -> PRICE_LOWEST;
                case PRICE_LOWEST -> ENDING_SOON;
            };
        }
    }

    public enum PurchaseStatus {
        SUCCESS,
        NOT_FOUND,
        ALREADY_ENDED,
        EXPIRED,
        OWN_AUCTION,
        INSUFFICIENT_FUNDS,
        ERROR
    }

    public record PurchaseResult(PurchaseStatus status, AuctionItem auctionItem) {
    }

    public enum ShopPurchaseStatus {
        SUCCESS,
        INSUFFICIENT_FUNDS,
        INVALID_PRICE,
        ERROR
    }

    public record ShopPurchaseResult(ShopPurchaseStatus status, double balanceAfter) {
    }

    private final DataSource dataSource;

    public EconomyRepository(DataSource dataSource) {
        this.dataSource = dataSource;
        try {
            this.initializeTables();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void initializeTables() throws SQLException {
        String balancesTable = "CREATE TABLE IF NOT EXISTS player_balances (" +
                "uuid VARCHAR(36) PRIMARY KEY, " +
                "balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00)";

        String auctionTable = "CREATE TABLE IF NOT EXISTS auctioned_items (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "player_uuid VARCHAR(36) NOT NULL, " +
                "item_bytes LONGTEXT NOT NULL, " +
                "ends_at TIMESTAMP NOT NULL, " +
                "price DECIMAL(15, 2) NOT NULL DEFAULT 0.00, " +
                "ended BOOLEAN NOT NULL DEFAULT FALSE, " +
                "sold_to VARCHAR(36))";

        String pendingAuctionItemTable = "CREATE TABLE IF NOT EXISTS pending_auction_items (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "player_uuid VARCHAR(36) UNIQUE NOT NULL, " +
                "item_bytes LONGTEXT NOT NULL, " +
                "duration INT NOT NULL, " +
                "price DECIMAL(15, 2) NOT NULL)";

        String unclaimedItemsTable = "CREATE TABLE IF NOT EXISTS unclaimed_items (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "player_uuid VARCHAR(36) NOT NULL, " +
                "item_bytes LONGTEXT NOT NULL, " +
                "reason VARCHAR(32) NOT NULL, " +
                "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(balancesTable);
            stmt.execute(auctionTable);
            stmt.execute(pendingAuctionItemTable);
            stmt.execute(unclaimedItemsTable);
        }
    }

    private String encodeItem(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    private ItemStack decodeItem(String base64Item) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(base64Item));
    }

    private AuctionItem readAuctionItem(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        UUID playerUuid = UUID.fromString(rs.getString("player_uuid"));
        String base64Item = rs.getString("item_bytes");
        Timestamp endsAt = rs.getTimestamp("ends_at");
        double price = rs.getDouble("price");
        return new AuctionItem(id, playerUuid, decodeItem(base64Item), endsAt, price);
    }

    public double getBalance(UUID playerUUID) throws SQLException {
        String sql = "SELECT balance FROM player_balances WHERE uuid = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getDouble("balance");
            }
            return 0.00;
        }
    }

    public void setBalance(UUID playerUUID, double balance) throws SQLException {
        String sql = "INSERT INTO player_balances (uuid, balance) VALUES (?, ?) ON DUPLICATE KEY UPDATE balance = ?";

        try (Connection conn = dataSource.getConnection();
        PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.setDouble(2, balance);
            stmt.setDouble(3, balance);

            stmt.executeUpdate();
        }
    }

    public void insertItem(UUID playerUUID, ItemStack item, Timestamp endsAt) throws SQLException {
        String base64Item = encodeItem(item);
        String sql = "INSERT INTO auctioned_items (player_uuid, item_bytes, ends_at, price, ended, sold_to) VALUES (?, ?, ?, 0, FALSE, NULL)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerUUID.toString());
            stmt.setString(2, base64Item);
            stmt.setTimestamp(3, endsAt);

            stmt.executeUpdate();
        }
    }

    public void insertItem(UUID playerUUID, ItemStack item, Timestamp endsAt, double price) throws SQLException {
        String base64Item = encodeItem(item);
        String sql = "INSERT INTO auctioned_items (player_uuid, item_bytes, ends_at, price, ended, sold_to) VALUES (?, ?, ?, ?, FALSE, NULL)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerUUID.toString());
            stmt.setString(2, base64Item);
            stmt.setTimestamp(3, endsAt);
            stmt.setDouble(4, price);

            stmt.executeUpdate();
        }
    }

    public ArrayList<AuctionItem> retrievePlayerItems(UUID playerUUID) throws SQLException {
        String sql = "SELECT * FROM auctioned_items WHERE player_uuid=? ORDER BY id DESC";
        ArrayList<AuctionItem> items = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                items.add(readAuctionItem(rs));
            }
        }

        return items;
    }

    public ArrayList<AuctionItem> retrieveAllItems() throws SQLException {
        String sql = "SELECT * FROM auctioned_items WHERE ended = FALSE AND ends_at > CURRENT_TIMESTAMP ORDER BY ends_at ASC";
        ArrayList<AuctionItem> items = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);

            while (rs.next()) {
                items.add(readAuctionItem(rs));
            }
        }

        return items;
    }

    public ArrayList<AuctionItem> retrieveAllItems(int pageNumber, int pageSize) throws SQLException {
        return retrieveAllItems(pageNumber, pageSize, BrowseSort.ENDING_SOON);
    }

    public ArrayList<AuctionItem> retrieveAllItems(int pageNumber, int pageSize, BrowseSort sort) throws SQLException {
        String sql = "SELECT * FROM auctioned_items WHERE ended = FALSE AND ends_at > CURRENT_TIMESTAMP ORDER BY " + getOrderByClause(sort) + " LIMIT ? OFFSET ?";
        ArrayList<AuctionItem> items = new ArrayList<>();

        int offset = (pageNumber - 1) * pageSize;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, pageSize);
            stmt.setInt(2, offset);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                items.add(readAuctionItem(rs));
            }
        }

        return items;
    }

    private String getOrderByClause(BrowseSort sort) {
        return switch (sort) {
            case ENDING_SOON -> "ends_at ASC";
            case ENDING_LATEST -> "ends_at DESC";
            case PRICE_HIGHEST -> "price DESC";
            case PRICE_LOWEST -> "price ASC";
        };
    }

    public int getTotalAuctionItemCount() throws SQLException {
        String sql = "SELECT COUNT(*) as count FROM auctioned_items WHERE ended = FALSE AND ends_at > CURRENT_TIMESTAMP";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);

            if (rs.next()) {
                return rs.getInt("count");
            }
        }

        return 0;
    }

    public PendingAuctionItem retrievePendingAuctionItem(UUID playerUUID) throws SQLException {
        String sql = "SELECT * FROM pending_auction_items WHERE player_uuid=?";
        PendingAuctionItem item = null;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                int id = rs.getInt("id");
                UUID playerUuid = UUID.fromString(rs.getString("player_uuid"));
                String base64Item = rs.getString("item_bytes");
                Integer durationHours = rs.getInt("duration");
                double price = rs.getDouble("price");

                ItemStack itemStack = decodeItem(base64Item);

                item = new PendingAuctionItem(id, playerUuid, itemStack, durationHours, price);
            }
        }

        return item;
    }

    public void upsertPendingAuctionItem(UUID playerUUID, ItemStack item, int durationHours, double price) throws SQLException {
        String sql = "INSERT INTO pending_auction_items (player_uuid, item_bytes, duration, price) VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE item_bytes = VALUES(item_bytes), duration = VALUES(duration), price = VALUES(price)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.setString(2, encodeItem(item));
            stmt.setInt(3, durationHours);
            stmt.setDouble(4, price);
            stmt.executeUpdate();
        }
    }

    public void deletePendingAuctionItem(UUID playerUUID) throws SQLException {
        String sql = "DELETE FROM pending_auction_items WHERE player_uuid=?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.executeUpdate();
        }
    }

    private double getLockedBalance(Connection conn, UUID playerUUID) throws SQLException {
        String selectSql = "SELECT balance FROM player_balances WHERE uuid = ? FOR UPDATE";
        try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getDouble("balance");
            }
        }

        String insertSql = "INSERT INTO player_balances (uuid, balance) VALUES (?, 0.00)";
        try (PreparedStatement stmt = conn.prepareStatement(insertSql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.executeUpdate();
        }

        return 0.00;
    }

    private void updateBalance(Connection conn, UUID playerUUID, double newBalance) throws SQLException {
        String sql = "UPDATE player_balances SET balance = ? WHERE uuid = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDouble(1, newBalance);
            stmt.setString(2, playerUUID.toString());
            stmt.executeUpdate();
        }
    }

    public boolean settleTradeCoins(UUID playerA, UUID playerB, double offerFromA, double offerFromB) {
        if (playerA.equals(playerB) || offerFromA < 0 || offerFromB < 0) {
            return false;
        }

        UUID first = playerA.toString().compareTo(playerB.toString()) <= 0 ? playerA : playerB;
        UUID second = first.equals(playerA) ? playerB : playerA;

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                double firstBalance = getLockedBalance(conn, first);
                double secondBalance = getLockedBalance(conn, second);

                double balanceA = first.equals(playerA) ? firstBalance : secondBalance;
                double balanceB = first.equals(playerA) ? secondBalance : firstBalance;

                if (balanceA < offerFromA || balanceB < offerFromB) {
                    conn.rollback();
                    return false;
                }

                double newBalanceA = balanceA - offerFromA + offerFromB;
                double newBalanceB = balanceB - offerFromB + offerFromA;

                updateBalance(conn, playerA, newBalanceA);
                updateBalance(conn, playerB, newBalanceB);

                conn.commit();
                return true;
            } catch (Exception e) {
                conn.rollback();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            return false;
        }
    }

    public PurchaseResult purchaseAuction(UUID buyerUuid, int auctionId) {
        String sql = "SELECT * FROM auctioned_items WHERE id=? FOR UPDATE";

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, auctionId);
                ResultSet rs = stmt.executeQuery();

                if (!rs.next()) {
                    conn.rollback();
                    return new PurchaseResult(PurchaseStatus.NOT_FOUND, null);
                }

                boolean ended = rs.getBoolean("ended");
                if (ended) {
                    conn.rollback();
                    return new PurchaseResult(PurchaseStatus.ALREADY_ENDED, null);
                }

                AuctionItem auctionItem = readAuctionItem(rs);
                if (auctionItem.endsAt().isBefore(java.time.LocalDateTime.now())) {
                    try (PreparedStatement markEnded = conn.prepareStatement("UPDATE auctioned_items SET ended = TRUE WHERE id = ?")) {
                        markEnded.setInt(1, auctionId);
                        markEnded.executeUpdate();
                    }
                    conn.commit();
                    return new PurchaseResult(PurchaseStatus.EXPIRED, null);
                }

                if (auctionItem.playerUuid().equals(buyerUuid)) {
                    conn.rollback();
                    return new PurchaseResult(PurchaseStatus.OWN_AUCTION, null);
                }

                double buyerBalance = getLockedBalance(conn, buyerUuid);
                if (buyerBalance < auctionItem.price()) {
                    conn.rollback();
                    return new PurchaseResult(PurchaseStatus.INSUFFICIENT_FUNDS, null);
                }

                double sellerBalance = getLockedBalance(conn, auctionItem.playerUuid());
                updateBalance(conn, buyerUuid, buyerBalance - auctionItem.price());
                updateBalance(conn, auctionItem.playerUuid(), sellerBalance + auctionItem.price());

                try (PreparedStatement complete = conn.prepareStatement("UPDATE auctioned_items SET ended = TRUE, sold_to = ? WHERE id = ?")) {
                    complete.setString(1, buyerUuid.toString());
                    complete.setInt(2, auctionId);
                    complete.executeUpdate();
                }

                conn.commit();
                return new PurchaseResult(PurchaseStatus.SUCCESS, auctionItem);
            } catch (Exception e) {
                conn.rollback();
                return new PurchaseResult(PurchaseStatus.ERROR, null);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            return new PurchaseResult(PurchaseStatus.ERROR, null);
        }
    }

    public ShopPurchaseResult purchaseShopItem(UUID buyerUuid, double price) {
        if (price < 0) {
            return new ShopPurchaseResult(ShopPurchaseStatus.INVALID_PRICE, 0.0);
        }

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                double buyerBalance = getLockedBalance(conn, buyerUuid);
                if (buyerBalance < price) {
                    conn.rollback();
                    return new ShopPurchaseResult(ShopPurchaseStatus.INSUFFICIENT_FUNDS, buyerBalance);
                }

                double updated = buyerBalance - price;
                updateBalance(conn, buyerUuid, updated);
                conn.commit();
                return new ShopPurchaseResult(ShopPurchaseStatus.SUCCESS, updated);
            } catch (Exception e) {
                conn.rollback();
                return new ShopPurchaseResult(ShopPurchaseStatus.ERROR, 0.0);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            return new ShopPurchaseResult(ShopPurchaseStatus.ERROR, 0.0);
        }
    }

    public AuctionItem cancelAuction(UUID ownerUuid, int auctionId) throws SQLException {
        String selectSql = "SELECT * FROM auctioned_items WHERE id = ? FOR UPDATE";

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                stmt.setInt(1, auctionId);
                ResultSet rs = stmt.executeQuery();

                if (!rs.next()) {
                    conn.rollback();
                    return null;
                }

                AuctionItem item = readAuctionItem(rs);
                if (!item.playerUuid().equals(ownerUuid) || rs.getBoolean("ended")) {
                    conn.rollback();
                    return null;
                }

                try (PreparedStatement update = conn.prepareStatement("UPDATE auctioned_items SET ended = TRUE WHERE id = ?")) {
                    update.setInt(1, auctionId);
                    update.executeUpdate();
                }

                conn.commit();
                return item;
            } catch (Exception e) {
                conn.rollback();
                return null;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public ArrayList<AuctionItem> retrievePlayerActiveItems(UUID playerUUID, int pageNumber, int pageSize) throws SQLException {
        String sql = "SELECT * FROM auctioned_items WHERE player_uuid = ? AND ended = FALSE AND ends_at > CURRENT_TIMESTAMP ORDER BY ends_at ASC LIMIT ? OFFSET ?";
        ArrayList<AuctionItem> items = new ArrayList<>();
        int offset = (pageNumber - 1) * pageSize;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.setInt(2, pageSize);
            stmt.setInt(3, offset);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                items.add(readAuctionItem(rs));
            }
        }

        return items;
    }

    public int getPlayerActiveAuctionCount(UUID playerUUID) throws SQLException {
        String sql = "SELECT COUNT(*) as count FROM auctioned_items WHERE player_uuid = ? AND ended = FALSE AND ends_at > CURRENT_TIMESTAMP";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("count");
            }
        }
        return 0;
    }

    public int expireAuctionsAndQueueReturns() throws SQLException {
        String selectSql = "SELECT id, player_uuid, item_bytes FROM auctioned_items WHERE ended = FALSE AND ends_at <= CURRENT_TIMESTAMP FOR UPDATE";
        int expired = 0;

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                ResultSet rs = stmt.executeQuery();
                List<Integer> ids = new ArrayList<>();

                while (rs.next()) {
                    int id = rs.getInt("id");
                    UUID owner = UUID.fromString(rs.getString("player_uuid"));
                    ItemStack item = decodeItem(rs.getString("item_bytes"));
                    queueUnclaimedItem(conn, owner, item, "EXPIRED_AUCTION");
                    ids.add(id);
                }

                for (Integer id : ids) {
                    try (PreparedStatement update = conn.prepareStatement("UPDATE auctioned_items SET ended = TRUE WHERE id = ?")) {
                        update.setInt(1, id);
                        update.executeUpdate();
                    }
                    expired++;
                }

                conn.commit();
                return expired;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private void queueUnclaimedItem(Connection conn, UUID playerUUID, ItemStack item, String reason) throws SQLException {
        String sql = "INSERT INTO unclaimed_items (player_uuid, item_bytes, reason) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            stmt.setString(2, encodeItem(item));
            stmt.setString(3, reason);
            stmt.executeUpdate();
        }
    }

    public void queueUnclaimedItem(UUID playerUUID, ItemStack item, String reason) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            queueUnclaimedItem(conn, playerUUID, item, reason);
        }
    }

    public ArrayList<ItemStack> claimUnclaimedItems(UUID playerUUID) throws SQLException {
        String selectSql = "SELECT id, item_bytes FROM unclaimed_items WHERE player_uuid = ? ORDER BY id ASC";
        ArrayList<ItemStack> items = new ArrayList<>();

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                stmt.setString(1, playerUUID.toString());
                ResultSet rs = stmt.executeQuery();
                List<Integer> ids = new ArrayList<>();

                while (rs.next()) {
                    ids.add(rs.getInt("id"));
                    items.add(decodeItem(rs.getString("item_bytes")));
                }

                for (Integer id : ids) {
                    try (PreparedStatement delete = conn.prepareStatement("DELETE FROM unclaimed_items WHERE id = ?")) {
                        delete.setInt(1, id);
                        delete.executeUpdate();
                    }
                }

                conn.commit();
                return items;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }
}

