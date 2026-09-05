package com.bgsoftware.superiorskyblock.module.reactor;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class IslandReactor {

    public static final String REACTOR_META = "elysium_reactor_block";
    public static final String REACTOR_STAND_META = "elysium_reactor_stand";

    private final SuperiorSkyblockPlugin plugin;
    private final ReactorModule module;
    private final UUID islandId;
    private final Location location;

    // Hologram ArmorStands
    private final List<ArmorStand> stands = new ArrayList<>();

    // Tasks
    private BukkitTask particleTask;
    private BukkitTask vacuumTask;
    private BukkitTask hologramTask;

    // Combo system: player UUID → [multiplier, lastThrowTick]
    private final Map<UUID, double[]> comboMap = new HashMap<>();

    // Processing queue: player UUID → money earned (to cộng)
    private long processingEndTick = 0;
    private final List<PendingProcess> queue = new ArrayList<>();

    public IslandReactor(SuperiorSkyblockPlugin plugin, ReactorModule module,
                         UUID islandId, Location location) {
        this.plugin = plugin;
        this.module = module;
        this.islandId = islandId;
        this.location = location.clone();
    }

    // ── Lifecycle ─────────────────────────────────────────────

    public void activate() {
        spawnHologram();
        startParticleTask();
        startVacuumTask();
        startHologramUpdateTask();
    }

    public void deactivate() {
        if (particleTask != null) particleTask.cancel();
        if (vacuumTask != null) vacuumTask.cancel();
        if (hologramTask != null) hologramTask.cancel();
        removeHologram();
    }

    // ── Hologram ──────────────────────────────────────────────

    private void spawnHologram() {
        removeHologram();
        // Dòng 1: tên (cao nhất)
        stands.add(spawnStand(location.clone().add(0.5, 3.2, 0.5),
            "\u00a76\u00a7l\u26db L\u00f2 Ph\u1ea3n \u1ee8ng Elysium \u26db"));
        // Dòng 2: trạng thái
        stands.add(spawnStand(location.clone().add(0.5, 2.7, 0.5),
            "\u00a7a\u2714 \u00a77\u0110ang ch\u1edd..."));
        // Dòng 3: hướng dẫn
        stands.add(spawnStand(location.clone().add(0.5, 2.25, 0.5),
            "\u00a77\u00a7oN\u00e9m v\u1eadt ph\u1ea9m v\u00e0o g\u1ea7n \u0111\u1ec3 n\u1ea1p \u2022 Click \u0111\u1ec3 xem"));
    }

    private ArmorStand spawnStand(Location loc, String name) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setCustomName(name);
        stand.setCustomNameVisible(true);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setMarker(true);
        try { stand.setInvulnerable(true); } catch (Exception ignored) {}
        stand.setMetadata(REACTOR_STAND_META, new FixedMetadataValue(plugin, islandId.toString()));
        return stand;
    }

    private void removeHologram() {
        for (ArmorStand s : stands) {
            if (s != null && !s.isDead()) s.remove();
        }
        stands.clear();
    }

    private void startHologramUpdateTask() {
        hologramTask = new BukkitRunnable() {
            @Override public void run() {
                if (stands.size() < 2) return;
                long now = Bukkit.getServer().getWorlds().get(0).getFullTime();
                boolean processing = !queue.isEmpty();
                ArmorStand statusStand = stands.get(1);
                if (processing) {
                    PendingProcess next = queue.get(0);
                    statusStand.setCustomName(
                        "\u00a7e\u23f3 \u00a7f\u0110ang nung: \u00a7a" + next.playerName
                        + "\u00a7f (" + String.format("%.0f", next.moneyReward) + " \u00a7e\u2600\u00a7f)");
                } else {
                    statusStand.setCustomName("\u00a7a\u2714 \u00a77\u0110ang ch\u1edd...");
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    // ── Particles ─────────────────────────────────────────────

    private void startParticleTask() {
        particleTask = new BukkitRunnable() {
            double angle = 0;
            int tick = 0;

            @Override public void run() {
                if (location.getWorld() == null) return;
                angle += 0.15;
                tick++;

                // Vòng hạt xoay quanh block
                for (int i = 0; i < 3; i++) {
                    double a = angle + (i * Math.PI * 2 / 3);
                    double r = 1.2;
                    Location pLoc = location.clone().add(0.5 + Math.cos(a) * r, 1.0, 0.5 + Math.sin(a) * r);
                    spawnParticle(pLoc, !queue.isEmpty() ? "FLAME" : "ENCHANTMENT_TABLE");
                }

                // Tia lên trời khi đang xử lý
                if (!queue.isEmpty() && tick % 4 == 0) {
                    for (int y = 0; y < 15; y++) {
                        Location beam = location.clone().add(0.5, y + 1.0, 0.5);
                        spawnParticle(beam, "END_ROD");
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void spawnParticle(Location loc, String... names) {
        for (String name : names) {
            try {
                loc.getWorld().getClass()
                    .getMethod("spawnParticle",
                        Class.forName("org.bukkit.Particle"), Location.class, int.class)
                    .invoke(loc.getWorld(),
                        Enum.valueOf((Class<Enum>) Class.forName("org.bukkit.Particle"), name),
                        loc, 1);
                return;
            } catch (Exception ignored) {}
        }
        // Fallback 1.8
        try {
            org.bukkit.Effect eff = org.bukkit.Effect.valueOf(name);
            loc.getWorld().playEffect(loc, eff, 0);
        } catch (Exception ignored) {}
    }

    // ── Vacuum (hút item) ─────────────────────────────────────

    private void startVacuumTask() {
        int radius = module.getConfig().getVacuumRadius();
        vacuumTask = new BukkitRunnable() {
            int processTick = 0;

            @Override public void run() {
                processTick++;
                if (location.getWorld() == null) return;

                // Hút item gần Reactor vào hàng chờ
                Collection<Entity> nearby = location.getWorld().getNearbyEntities(
                    location.clone().add(0.5, 0.5, 0.5), radius, radius, radius);

                for (Entity e : nearby) {
                    if (!(e instanceof Item)) continue;
                    Item item = (Item) e;
                    if (item.hasMetadata(REACTOR_META)) continue; // đã xử lý

                    // Tìm chủ nhân (người ném)
                    UUID throwerId = item.getThrower();
                    if (throwerId == null) continue;
                    Player thrower = Bukkit.getPlayer(throwerId);
                    if (thrower == null) continue;

                    ItemStack stack = item.getItemStack();
                    double value = module.getConfig().getItemValue(stack.getType().name());
                    if (value <= 0) continue;

                    // Tính combo
                    double combo = getCombo(throwerId);
                    updateCombo(throwerId);

                    // Class bonus
                    double multiplier = combo * getClassMultiplier(thrower);
                    double totalMoney = value * stack.getAmount() * multiplier;

                    // Đánh dấu đã xử lý
                    item.setMetadata(REACTOR_META, new FixedMetadataValue(plugin, true));

                    // Hiệu ứng hút vào
                    playAbsorbEffect(item.getLocation(), thrower);
                    item.remove();

                    // Thêm vào queue
                    int delay = Math.max(20, (int)(stack.getAmount() * 2)); // tối thiểu 1s
                    queue.add(new PendingProcess(throwerId, thrower.getName(), totalMoney, delay, combo, stack.getType()));
                }

                // Xử lý queue (1 cái mỗi lần)
                if (!queue.isEmpty()) {
                    PendingProcess p = queue.get(0);
                    p.remainingTicks -= 5;
                    if (p.remainingTicks <= 0) {
                        queue.remove(0);
                        payPlayer(p);
                    }
                }
            }
        }.runTaskTimer(plugin, 10L, 5L);
    }

    private void payPlayer(PendingProcess p) {
        Player player = Bukkit.getPlayer(p.playerId);
        // Cộng tiền qua ElysiumCore API
        try {
            Class<?> coreApi = Class.forName("dev.elysium.core.api.CoreAPI");
            java.lang.reflect.Method addBalance = coreApi.getMethod("addBalance",
                Player.class, double.class);
            addBalance.invoke(null, player != null ? player : Bukkit.getOfflinePlayer(p.playerId), p.moneyReward);
        } catch (Exception ex) {
            // Fallback: Vault
            try {
                Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
                Object economy = plugin.getServer().getServicesManager()
                    .getRegistration(economyClass).getProvider();
                if (player != null) {
                    economyClass.getMethod("depositPlayer",
                        org.bukkit.OfflinePlayer.class, double.class)
                        .invoke(economy, player, p.moneyReward);
                }
            } catch (Exception ignored) {}
        }

        // Thông báo
        if (player != null) {
            String comboStr = p.combo > 1.0 ? " \u00a76\u00d7" + String.format("%.1f", p.combo) + " COMBO!" : "";
            player.sendMessage(
                "\u00a76\u26db \u00a7aL\u00f2 Ph\u1ea3n \u1ee8ng: \u00a7f+" +
                String.format("%.0f", p.moneyReward) + "\u00a7e\u2600 Tinh L\u1ef1c" + comboStr);

            // Title flash
            try {
                plugin.getNMSPlayers().sendTitle(player,
                    "\u00a7a+" + String.format("%.0f", p.moneyReward) + " \u2600",
                    "\u00a77" + p.materialName + (p.combo > 1.0 ? " \u00a76\u00d7" + String.format("%.1f", p.combo) : ""),
                    5, 25, 10);
            } catch (Exception ignored) {}

            // Âm thanh
            playSound(player);
        }
    }

    // ── Combo ─────────────────────────────────────────────────

    private double getCombo(UUID playerId) {
        double[] data = comboMap.get(playerId);
        if (data == null) return 1.0;
        long now = Bukkit.getServer().getWorlds().get(0).getFullTime();
        long windowTicks = module.getConfig().getComboWindowTicks();
        if (now - (long) data[1] > windowTicks) {
            comboMap.remove(playerId);
            return 1.0;
        }
        return data[0];
    }

    private void updateCombo(UUID playerId) {
        long now = Bukkit.getServer().getWorlds().get(0).getFullTime();
        double[] data = comboMap.getOrDefault(playerId, new double[]{1.0, now});
        long windowTicks = module.getConfig().getComboWindowTicks();
        if (now - (long) data[1] <= windowTicks) {
            // Tăng combo
            double max = module.getConfig().getComboMax();
            double step = module.getConfig().getComboMultiplierStep();
            data[0] = Math.min(max, data[0] + step);
        } else {
            data[0] = 1.0;
        }
        data[1] = now;
        comboMap.put(playerId, data);
    }

    // ── Class Synergy ─────────────────────────────────────────

    private double getClassMultiplier(Player player) {
        try {
            Class<?> combatPlugin = Class.forName("dev.elysium.combat.ElysiumCombat");
            Object instance = combatPlugin.getMethod("getInstance").invoke(null);
            Object manager = instance.getClass().getMethod("getLifeClassManager").invoke(instance);
            Object lifeClass = manager.getClass().getMethod("getLifeClass", Player.class).invoke(manager, player);
            Class<?> lifeClassEnum = Class.forName("dev.elysium.combat.clazz.LifeClass");
            Object forger = Enum.valueOf((Class<Enum>) lifeClassEnum, "FORGER");
            if (lifeClass != null && lifeClass.equals(forger)) {
                return module.getConfig().getForgerMultiplier();
            }
        } catch (Exception ignored) {}
        return 1.0;
    }

    // ── Effects ───────────────────────────────────────────────

    private void playAbsorbEffect(Location from, Player player) {
        // Spawn hạt tại vị trí item
        spawnParticle(from, "HEART", "VILLAGER_HAPPY");
        // Âm thanh
        try {
            from.getWorld().playSound(from,
                org.bukkit.Sound.valueOf("ENTITY_EXPERIENCE_ORB_PICKUP"), 0.5f, 1.5f);
        } catch (Exception e) {
            try { from.getWorld().playSound(from, org.bukkit.Sound.valueOf("ORB_PICKUP"), 0.5f, 1f); }
            catch (Exception ignored) {}
        }
    }

    private void playSound(Player player) {
        try {
            player.playSound(player.getLocation(),
                org.bukkit.Sound.valueOf("ENTITY_PLAYER_LEVELUP"), 0.6f, 1.2f);
        } catch (Exception e) {
            try { player.playSound(player.getLocation(), org.bukkit.Sound.valueOf("LEVEL_UP"), 0.6f, 1f); }
            catch (Exception ignored) {}
        }
    }

    // ── Getters ───────────────────────────────────────────────
    public Location getLocation() { return location.clone(); }
    public UUID getIslandId() { return islandId; }
    public List<PendingProcess> getQueue() { return queue; }
    public Map<UUID, double[]> getComboMap() { return comboMap; }

    // ── Inner: PendingProcess ─────────────────────────────────
    public static class PendingProcess {
        public final UUID playerId;
        public final String playerName;
        public final double moneyReward;
        public int remainingTicks;
        public final double combo;
        public final String materialName;

        public PendingProcess(UUID playerId, String playerName, double moneyReward,
                              int delayTicks, double combo, Material material) {
            this.playerId = playerId;
            this.playerName = playerName;
            this.moneyReward = moneyReward;
            this.remainingTicks = delayTicks;
            this.combo = combo;
            this.materialName = material.name().replace("_", " ").toLowerCase();
        }
    }
}
