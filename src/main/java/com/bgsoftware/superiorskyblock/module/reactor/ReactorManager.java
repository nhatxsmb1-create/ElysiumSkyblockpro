package com.bgsoftware.superiorskyblock.module.reactor;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ReactorManager {

    private final SuperiorSkyblockPlugin plugin;
    private final ReactorModule module;

    // islandId → IslandReactor
    private final Map<UUID, IslandReactor> reactors = new ConcurrentHashMap<>();

    private File dataFile;
    private YamlConfiguration dataConfig;

    public ReactorManager(SuperiorSkyblockPlugin plugin, ReactorModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    public void loadAll() {
        File folder = new File(plugin.getDataFolder(), "modules/reactor");
        folder.mkdirs();
        dataFile = new File(folder, "data.yml");
        if (!dataFile.exists()) {
            try { dataFile.createNewFile(); } catch (IOException ignored) {}
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        // Load mọi reactor đã lưu
        if (dataConfig.contains("reactors")) {
            for (String key : dataConfig.getConfigurationSection("reactors").getKeys(false)) {
                try {
                    UUID islandId = UUID.fromString(key);
                    String worldName = dataConfig.getString("reactors." + key + ".world");
                    double x = dataConfig.getDouble("reactors." + key + ".x");
                    double y = dataConfig.getDouble("reactors." + key + ".y");
                    double z = dataConfig.getDouble("reactors." + key + ".z");
                    org.bukkit.World world = Bukkit.getWorld(worldName);
                    if (world != null) {
                        Location loc = new Location(world, x, y, z);
                        IslandReactor reactor = new IslandReactor(plugin, module, islandId, loc);
                        reactor.activate();
                        reactors.put(islandId, reactor);
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    public void saveAll() {
        if (dataConfig == null) return;
        dataConfig.set("reactors", null); // clear
        for (Map.Entry<UUID, IslandReactor> entry : reactors.entrySet()) {
            String key = "reactors." + entry.getKey().toString();
            Location loc = entry.getValue().getLocation();
            dataConfig.set(key + ".world", loc.getWorld().getName());
            dataConfig.set(key + ".x", loc.getX());
            dataConfig.set(key + ".y", loc.getY());
            dataConfig.set(key + ".z", loc.getZ());
        }
        try { dataConfig.save(dataFile); } catch (IOException ignored) {}
    }

    public void shutdownAll() {
        reactors.values().forEach(IslandReactor::deactivate);
        saveAll();
    }

    // ── Public API ────────────────────────────────────────────

    public boolean placeReactor(UUID islandId, Location loc) {
        if (reactors.containsKey(islandId)) return false; // Đã có rồi
        IslandReactor reactor = new IslandReactor(plugin, module, islandId, loc);
        reactor.activate();
        reactors.put(islandId, reactor);
        saveAll();
        return true;
    }

    public boolean removeReactor(UUID islandId) {
        IslandReactor reactor = reactors.remove(islandId);
        if (reactor == null) return false;
        reactor.deactivate();
        saveAll();
        return true;
    }

    public IslandReactor getReactor(UUID islandId) {
        return reactors.get(islandId);
    }

    /** Tìm reactor gần nhất tại location (trong cùng đảo) */
    public IslandReactor getReactorAt(Location loc, double radius) {
        for (IslandReactor r : reactors.values()) {
            Location rLoc = r.getLocation();
            if (rLoc.getWorld() != null && rLoc.getWorld().equals(loc.getWorld())
                && rLoc.distance(loc) <= radius) {
                return r;
            }
        }
        return null;
    }

    /** Lấy reactor theo block location chính xác */
    public IslandReactor getReactorByBlock(Location loc) {
        for (IslandReactor r : reactors.values()) {
            Location rLoc = r.getLocation();
            if (rLoc.getBlockX() == loc.getBlockX()
                && rLoc.getBlockY() == loc.getBlockY()
                && rLoc.getBlockZ() == loc.getBlockZ()
                && rLoc.getWorld() != null && rLoc.getWorld().equals(loc.getWorld())) {
                return r;
            }
        }
        return null;
    }

    public boolean hasReactor(UUID islandId) { return reactors.containsKey(islandId); }
    public Collection<IslandReactor> getAllReactors() { return reactors.values(); }
    public SuperiorSkyblockPlugin getPlugin() { return plugin; }
}
