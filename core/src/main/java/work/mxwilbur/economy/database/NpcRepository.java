package work.mxwilbur.economy.database;

import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import org.apache.commons.codec.binary.Base64InputStream;
import org.apache.commons.codec.binary.Base64OutputStream;
import org.bukkit.Location;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.jetbrains.annotations.NotNull;
import work.mxwilbur.economy.data.NpcData;
import work.mxwilbur.economy.data.NpcDataBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.ArrayList;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class NpcRepository {
    private final DataSource dataSource;

    public NpcRepository(DataSource dataSource) {
        this.dataSource = dataSource;
        try {
            this.initializeTables();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void initializeTables() throws SQLException {
        String npcTable = "CREATE TABLE IF NOT EXISTS npc_data (" +
                "spawned_id INT AUTO_INCREMENT PRIMARY KEY," +
                "id VARCHAR(256) NOT NULL," +
                "display_name VARCHAR(256) NOT NULL," +
                "location_data TEXT NOT NULL," +
                "texture TEXT," +
                "signature TEXT)";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(npcTable);
        }
    }

    public int registerNpc(NpcData data) throws SQLException {
        // encoding the location
        ByteArrayOutputStream byteaOut = getEncodedByteArrayOutputStream(data.location());

        String location = byteaOut.toString();
        String sql = "INSERT INTO npc_data (id, display_name, location_data, texture, signature) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, data.id());
            stmt.setString(2, data.displayName());
            stmt.setString(3, location);
            stmt.setString(4, data.texture());
            stmt.setString(5, data.signature());

            int affectedRows = stmt.executeUpdate();

            if (affectedRows == 0) {
                throw new SQLException("Creating NPC failed, no rows affected.");
            }

            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                } else {
                    throw new SQLException("Creating NPC failed, no ID obtained.");
                }
            }
        }
    }

    public ArrayList<NpcData> listNpcs() throws SQLException {
        String sql = "SELECT * FROM npc_data";
        ArrayList<NpcData> npcs = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);

            while (rs.next()) {
                String base64Location = rs.getString("location_data");

                // decoding the location data
                ByteArrayOutputStream byteaOut = getDecodedByteArrayOutputStream(base64Location);

                Location location = Location.deserialize(new Gson().fromJson(byteaOut.toString(), new TypeToken<Map<String, Object>>() {}.getType()));

                npcs.add(new NpcDataBuilder().setSpawnedId(rs.getInt("spawned_id")).setId(rs.getString("id")).setDisplayName(rs.getString("display_name")).setLocation(location).setTexture(rs.getString("texture")).setSignature(rs.getString("signature")).createNpcData());
            }
        }

        return npcs;
    }

    public void deleteNpc(Integer spawnId) throws SQLException {
        String sql = "DELETE FROM npc_data WHERE spawned_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, spawnId);
            stmt.executeUpdate();
        }
    }

    private static @NotNull ByteArrayOutputStream getEncodedByteArrayOutputStream(Location location) {
        ByteArrayOutputStream byteaOut = new ByteArrayOutputStream();
        GZIPOutputStream gzipOut = null;
        try {
            gzipOut = new GZIPOutputStream(new Base64OutputStream(byteaOut));
            gzipOut.write(new Gson().toJson(location.serialize()).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            if (gzipOut != null) try { gzipOut.close(); } catch (IOException ignored) {}
        }
        return byteaOut;
    }

    private static @NonNull ByteArrayOutputStream getDecodedByteArrayOutputStream(String base64Location) {
        ByteArrayOutputStream byteaOut = new ByteArrayOutputStream();
        GZIPInputStream gzipIn = null;
        try {
            gzipIn = new GZIPInputStream(new Base64InputStream(new ByteArrayInputStream(base64Location.getBytes(StandardCharsets.UTF_8))));
            for (int data; (data = gzipIn.read()) > -1;) {
                byteaOut.write(data);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            if (gzipIn != null) try { gzipIn.close(); } catch (IOException ignored) {}
        }
        return byteaOut;
    }
}
