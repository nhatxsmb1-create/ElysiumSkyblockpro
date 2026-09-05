package com.bgsoftware.superiorskyblock.module.reactor;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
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

    private final List<ArmorStand> stands = new ArrayList<>();
    private BukkitTask particleTask;
    private BukkitTask vacuumTask;
    private BukkitTask hologramTask;

    // combo: playerUUID → [multiplier, lastThrowTick]
    private final Map<UUID, double[]> comboMap = new HashMap<>();
    // queue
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

    // ── Hologram (ArmorStand) ─────────────────────────────────
    private void spawnHologram() {
        removeHologram();
        if (location.getWorld() == null) return;
        stands.add(spawnStand(location.clone().add(0.5, 3.2, 0.5),
            ChatColor.GOLD + "" + ChatColor.BOLD + "\u26db L\u00f2 Ph\u1ea3n \u1ee8ng Elysium"));
        stands.add(spawnStand(location.clone().add(0.5, 2.7, 0.5),
            ChatColor.GREEN + "\u2714 " + ChatColor.GRAY + "\u0110ang ch\u1edd..."));
        stands.add(spawnStand(location.clone().add(0.5, 2.25, 0.5),
            ChatColor.GRAY + "" + ChatColor.ITALIC + "N\u00e9m v\u1eadt ph\u1ea9m v\u00e0o g\u1ea7n \u2022 Click \u0111\u1ec3 xem"));
    }

    private ArmorStand spawnStand(Location loc, String name) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setCustomName(name);
        stand.setCustomNameVisible(true);
        stand.setVisible(false);
        stand.setGravity(false);
        // setMarker và setInvulnerable qua reflection (không có trong 1.8 API)
        try { stand.getClass().getMethod("setMarker", boolean.class).invoke(stand, true); } catch (Exception ignored) {}
        try { stand.getClass().getMethod("setInvulnerable", boolean.class).invoke(stand, true); } catch (Exception ignored) {}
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
                ArmorStand statusStand = stands.get(1);
                if (!queue.isEmpty()) {
                    PendingProcess next = queue.get(0);
                    statusStand.setCustomName(
                        ChatColor.YELLOW + "\u23f3 " + ChatColor.WHITE + "\u0110ang nung: "
                        + ChatColor.GREEN + next.playerName
                        + ChatColor.WHITE + " (+" + String.format("%.0f", next.moneyReward)
                        + ChatColor.YELLOW + " \u2600" + ChatColor.WHITE + ")");
                } else {
                    statusStand.setCustomName(
                        ChatColor.GREEN + "\u2714 " + ChatColor.GRAY + "\u0110ang ch\u1edd...");
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    // ── Particles ─────────────────────────────────────────────
    private void startParticleTask() {
        particleTask = new BukkitRunnable() {
            double angle = 0;

            @Override public void run() {
                if (location.getWorld() == null) return;
                angle += 0.15;
                boolean active = !queue.isEmpty();

                // 3 hạt xoay quanh block
                for (int i = 0; i < 3; i++) {
                    double a = angle + (i * Math.PI * 2.0 / 3.0);
                    double r = 1.2;
                    Location p = location.clone().add(0.5 + Math.cos(a) * r, 1.0, 0.5 + Math.sin(a) * r);
                    if (active) {
                        spawnParticle(p, "FLAME");
                    } else {
                        spawnParticle(p, "ENCHANTMENT_TABLE", "ENCHANT");
                    }
                }

                // Tia lên trời khi đang xử lý
                if (active && (int)(angle * 10) % 8 == 0) {
                    for (int y = 1; y <= 12; y++) {
                        spawnParticle(location.clone().add(0.5, y, 0.5), "END_ROD", "CRIT_MAGIC");
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** Spawn particle dùng reflection (tương thích mọi version) */
    private void spawnParticle(Location loc, String... names) {
        if (loc.getWorld() == null) return;
        for (String particleName : names) {
            // Thử Particle API (1.9+)
            try {
                Class<?> particleClass = Class.forName("org.bukkit.Particle");
                Object particle = Enum.valueOf((Class<Enum>) particleClass, particleName);
                loc.getWorld().getClass()
                    .getMethod("spawnParticle", particleClass, Location.class, int.class)
                    .invoke(loc.getWorld(), particle, loc, 1);
                return;
            } catch (Exception ignored) {}
            // Thử Effect API (1.8 fallback)
            try {
                org.bukkit.Effect eff = org.bukkit.Effect.valueOf(particleName);
                loc.getWorld().playEffect(loc, eff, 0);
                return;
            } catch (Exception ignored) {}
        }
    }

    // ── Vacuum ────────────────────────────────────────────────
    private void startVacuumTask() {
        int radius = module.getConfig().getVacuumRadius();
        vacuumTask = new BukkitRunnable() {
            @Override public void run() {
                if (location.getWorld() == null) return;

                // Hút item có metadata "reactor_thrower" vào gần reactor
                Collection<Entity> nearby = location.getWorld().getNearbyEntities(
                    location.clone().add(0.5, 0.5, 0.5), radius, radius, radius);

                for (Entity e : nearby) {
                    if (!(e instanceof Item)) continue;
                    Item item = (Item) e;

                    // Chỉ nhận item do player thủ công ném (có metadata reactor_thrower)
                    if (!item.hasMetadata("reactor_thrower")) continue;
                    // Tránh xử lý lại
                    if (item.hasMetadata(REACTOR_META)) continue;

                    String throwerIdStr = item.getMetadata("reactor_thrower").get(0).asString();
                    UUID throwerId;
                    try { throwerId = UUID.fromString(throwerIdStr); }
                    catch (Exception ex) { continue; }

                    Player thrower = Bukkit.getPlayer(throwerId);
                    if (thrower == null) continue;

                    ItemStack stack = item.getItemStack();
                    double baseValue = module.getConfig().getItemValue(stack.getType().name());
                    if (baseValue <= 0) continue;

                    // Combo
                    double combo = getCombo(throwerId);
                    updateCombo(throwerId);

                    // Class bonus
                    double classMulti = getClassMultiplier(thrower);
                    double total = baseValue * stack.getAmount() * combo * classMulti;

                    // Đánh dấu đã xử lý
                    item.setMetadata(REACTOR_META, new FixedMetadataValue(plugin, true));
                    playAbsorbEffect(item.getLocation());
                    item.remove();

                    // Delay = tối thiểu 1s, tối đa 10s tùy số lượng
                    int delay = Math.max(20, Math.min(200, stack.getAmount() * 2));
                    queue.add(new PendingProcess(throwerId, thrower.getName(), total, delay,
                        combo, classMulti > 1.0, stack.getType()));
                }

                // Xử lý queue: tick down, trả tiền khi xong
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

        // Cộng tiền qua ElysiumCore API (reflection)
        boolean paid = false;
        try {
            Class<?> coreApi = Class.forName("dev.elysium.core.api.CoreAPI");
            coreApi.getMethod("addBalance", Player.class, double.class)
                .invoke(null, player, p.moneyReward);
            paid = true;
        } catch (Exception ignored) {}

        // Fallback: Vault API
        if (!paid) {
            try {
                Class<?> econClass = Class.forName("net.milkbowl.vault.economy.Economy");
                Object econ = plugin.getServer().getServicesManager()
                    .getRegistration(econClass).getProvider();
                if (player != null) {
                    econClass.getMethod("depositPlayer", org.bukkit.OfflinePlayer.class, double.class)
                        .invoke(econ, player, p.moneyReward);
                }
            } catch (Exception ignored) {}
        }

        if (player == null) return;

        // Xây chuỗi thông báo
        StringBuilder msg = new StringBuilder();
        msg.append(ChatColor.GOLD).append("\u26db ").append(ChatColor.GREEN).append("+")
           .append(String.format("%.0f", p.moneyReward)).append(ChatColor.YELLOW).append(" \u2600 Tinh L\u1ef1c");
        if (p.combo > 1.0) {
            msg.append(ChatColor.GOLD).append("  \u00d7").append(String.format("%.1f", p.combo)).append(" COMBO!");
        }
        if (p.forgerBonus) {
            msg.append(ChatColor.AQUA).append("  [Khai Ph\u00e1 Gi\u1ea3 \u00d72]");
        }
        player.sendMessage(msg.toString());

        // Title flash
        try {
            plugin.getNMSPlayers().sendTitle(player,
                ChatColor.GREEN + "+" + String.format("%.0f", p.moneyReward) + " \u2600",
                ChatColor.GRAY + p.materialName + (p.combo > 1.0 ? ChatColor.GOLD + " \u00d7" + String.format("%.1f", p.combo) : ""),
                5, 25, 10);
        } catch (Exception ignored) {}

        // Âm thanh
        try { player.playSound(player.getLocation(),
            org.bukkit.Sound.valueOf("ENTITY_PLAYER_LEVELUP"), 0.6f, 1.2f); }
        catch (Exception e) { try { player.playSound(player.getLocation(),
            org.bukkit.Sound.valueOf("LEVEL_UP"), 0.6f, 1.0f); } catch (Exception ignored) {} }
    }

    // ── Combo ─────────────────────────────────────────────────
    private double getCombo(UUID playerId) {
        double[] data = comboMap.get(playerId);
        if (data == null) return 1.0;
        long now = Bukkit.getWorlds().get(0).getFullTime();
        if (now - (long) data[1] > module.getConfig().getComboWindowTicks()) {
            comboMap.remove(playerId);
            return 1.0;
        }
        return data[0];
    }

    private void updateCombo(UUID playerId) {
        long now = Bukkit.getWorlds().get(0).getFullTime();
        double[] data = comboMap.getOrDefault(playerId, new double[]{1.0, now});
        if (now - (long) data[1] <= module.getConfig().getComboWindowTicks()) {
            data[0] = Math.min(module.getConfig().getComboMax(),
                data[0] + module.getConfig().getComboMultiplierStep());
        } else {
            data[0] = 1.0;
        }
        data[1] = now;
        comboMap.put(playerId, data);
    }

    // ── Class Synergy (reflection) ────────────────────────────
    private double getClassMultiplier(Player player) {
        try {
            Class<?> cls = Class.forName("dev.elysium.combat.ElysiumCombat");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object mgr = inst.getClass().getMethod("getLifeClassManager").invoke(inst);
            Object lifeClass = mgr.getClass().getMethod("getLifeClass", Player.class).invoke(mgr, player);
            Class<?> enumCls = Class.forName("dev.elysium.combat.clazz.LifeClass");
            if (lifeClass != null && lifeClass.equals(Enum.valueOf((Class<Enum>) enumCls, "FORGER"))) {
                return module.getConfig().getForgerMultiplier();
            }
        } catch (Exception ignored) {}
        return 1.0;
    }

    // ── Effects ───────────────────────────────────────────────
    private void playAbsorbEffect(Location from) {
        spawnParticle(from, "HEART", "VILLAGER_HAPPY");
        try { from.getWorld().playSound(from, org.bukkit.Sound.valueOf("ENTITY_EXPERIENCE_ORB_PICKUP"), 0.5f, 1.5f); }
        catch (Exception e) { try { from.getWorld().playSound(from, org.bukkit.Sound.valueOf("ORB_PICKUP"), 0.5f, 1f); } catch (Exception ignored) {} }
    }

    // ── GUI Info ──────────────────────────────────────────────
    public void openInfoMenu(Player player) {
        org.bukkit.inventory.Inventory inv = Bukkit.createInventory(null, 27,
            ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "\u26db L\u00f2 Ph\u1ea3n \u1ee8ng");

        // Glass border
        Material glass = Material.matchMaterial("GRAY_STAINED_GLASS_PANE");
        if (glass == null) glass = Material.matchMaterial("STAINED_GLASS_PANE");
        if (glass == null) glass = Material.GLASS;
        ItemStack border = new ItemStack(glass);
        ItemMeta bm = border.getItemMeta();
        if (bm != null) { bm.setDisplayName(" "); border.setItemMeta(bm); }
        for (int i = 0; i < 27; i++) inv.setItem(i, border);

        // Info item
        ItemStack info = new ItemStack(Material.FURNACE);
        ItemMeta im = info.getItemMeta();
        if (im != null) {
            im.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "\u26db Th\u00f4ng Tin L\u00f2 Ph\u1ea3n \u1ee8ng");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "H\u00e0ng \u0111\u1ee3i: " + ChatColor.WHITE + queue.size() + " v\u1eadt ph\u1ea9m");
            lore.add(ChatColor.GRAY + "B\u00e1n k\u00ednh h\u00fat: " + ChatColor.WHITE + module.getConfig().getVacuumRadius() + " block");
            lore.add("");
            lore.add(ChatColor.YELLOW + "\u2022 " + ChatColor.GRAY + "N\u00e9m v\u1eadt ph\u1ea9m v\u00e0o g\u1ea7n \u0111\u1ec3 n\u1ea1p");
            lore.add(ChatColor.YELLOW + "\u2022 " + ChatColor.GRAY + "N\u00e9m li\u00ean t\u1ee5c \u0111\u1ec3 t\u0103ng " + ChatColor.GOLD + "COMBO x" + module.getConfig().getComboMax());
            lore.add(ChatColor.AQUA + "\u2022 " + ChatColor.GRAY + "Khai Ph\u00e1 Gi\u1ea3: " + ChatColor.AQUA + "\u00d7" + module.getConfig().getForgerMultiplier() + " Ti\u1ebfng L\u1ef1c");
            im.setLore(lore);
            info.setItemMeta(im);
        }
        inv.setItem(13, info);

        player.openInventory(inv);
    }

    // ── Getters ───────────────────────────────────────────────
    public Location getLocation() { return location.clone(); }
    public UUID getIslandId() { return islandId; }
    public List<PendingProcess> getQueue() { return queue; }

    // ── PendingProcess ────────────────────────────────────────
    public static class PendingProcess {
        public final UUID playerId;
        public final String playerName;
        public final double moneyReward;
        public int remainingTicks;
        public final double combo;
        public final boolean forgerBonus;
        public final String materialName;

        public PendingProcess(UUID playerId, String playerName, double moneyReward,
                              int delayTicks, double combo, boolean forgerBonus, Material material) {
            this.playerId = playerId;
            this.playerName = playerName;
            this.moneyReward = moneyReward;
            this.remainingTicks = delayTicks;
            this.combo = combo;
            this.forgerBonus = forgerBonus;
            this.materialName = material.name().replace("_", " ").toLowerCase();
        }
    }
}
