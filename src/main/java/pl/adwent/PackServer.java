package pl.adwent;

import com.sun.net.httpserver.HttpServer;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PackServer {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("adwentcalendars-pack".getBytes());
    private final AdwentPlugin plugin;
    private HttpServer server;
    private ExecutorService pool;
    private byte[] hash = new byte[0];

    public PackServer(AdwentPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        try {
            File f = new File(plugin.getDataFolder(), "AdwentPack.zip");
            byte[] data = Files.readAllBytes(f.toPath());
            hash = MessageDigest.getInstance("SHA-1").digest(data);
            plugin.getLogger().info("Paczka zasobów: " + f.getName() + " SHA-1=" + HexFormat.of().formatHex(hash));
            if (plugin.getConfig().getBoolean("resource-pack.self-host.enabled", false)) {
                int port = plugin.getConfig().getInt("resource-pack.self-host.port", 8123);
                server = HttpServer.create(new InetSocketAddress(port), 0);
                server.createContext("/AdwentPack.zip", ex -> {
                    ex.getResponseHeaders().add("Content-Type", "application/zip");
                    ex.sendResponseHeaders(200, data.length);
                    try (OutputStream os = ex.getResponseBody()) {
                        os.write(data);
                    }
                });
                pool = Executors.newFixedThreadPool(2, r -> {
                    Thread t = new Thread(r, "adwent-pack-http");
                    t.setDaemon(true);
                    return t;
                });
                server.setExecutor(pool);
                server.start();
                plugin.getLogger().info("Serwer paczki działa na porcie " + port + " -> " + url());
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Problem z paczką zasobów: " + e.getMessage());
        }
    }

    public void stop() {
        if (server != null) server.stop(0);
        if (pool != null) pool.shutdownNow();
    }

    public String url() {
        String u = plugin.getConfig().getString("resource-pack.url", "");
        if (u != null && !u.isBlank()) return u.trim();
        if (plugin.getConfig().getBoolean("resource-pack.self-host.enabled", false)) {
            String host = plugin.getConfig().getString("resource-pack.self-host.public-address", "");
            if (host == null || host.isBlank()) return "";
            int port = plugin.getConfig().getInt("resource-pack.self-host.port", 8123);
            return "http://" + host.trim() + ":" + port + "/AdwentPack.zip";
        }
        return "";
    }

    private byte[] hashBytes() {
        String h = plugin.getConfig().getString("resource-pack.sha1", "");
        if (h != null && h.trim().length() == 40) {
            try {
                return HexFormat.of().parseHex(h.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return hash;
    }

    /** @return true gdy wysłano */
    public boolean send(Player p) {
        String url = url();
        if (url.isEmpty()) return false;
        boolean force = plugin.getConfig().getBoolean("resource-pack.force", false);
        p.setResourcePack(PACK_ID, url, hashBytes(),
                Msg.c(plugin.getConfig().getString("resource-pack.prompt", "<gold>Paczka kalendarzy adwentowych")), force);
        return true;
    }
}
