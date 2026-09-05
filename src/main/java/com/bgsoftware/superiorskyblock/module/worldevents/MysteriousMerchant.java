package com.bgsoftware.superiorskyblock.module.worldevents;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;

import java.util.*;

public class MysteriousMerchant implements Listener {

    private static final int DURATION_TICKS = 20 * 60 * 10; // 10 phút
    private static final String META_KEY = "mysterious_merchant";

    private final SuperiorSkyblockPlugin plugin;
    private final Island island;
    private LivingEntity merchantEntity;
    private BukkitTask despawnTask;
    private BukkitTask countdownTask;

    // Danh sách trade được random mỗi lần spawn
    private final List<Trade> trades;

    // ── Static spawn timer ────────────────────────────────────
    private static BukkitTask spawnTask;

    public static void startSpawnTask(SuperiorSkyblockPlugin plugin, WorldEventsModule module) {
        if (spawnTask != null) spawnTask.cancel();
        // Kiểm tra mỗi 5 phút, 20% cơ hội → trung bình ~25 phút 1 lần
        spawnTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (new Random().nextInt(100) >= 20) return;
            List<Island> candidates = new ArrayList<>();
            for (Island isl : com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI.getGrid().getIslands()) {
                if (!isl.getAllPlayersInside().isEmpty()) candidates.add(isl);
            }
            if (candidates.isEmpty()) return;
            Island chosen = candidates.get(new Random().nextInt(candidates.size()));
            new MysteriousMerchant(plugin, chosen).spawn();
        }, 20 * 60 * 5L, 20 * 60 * 5L);
    }

    public static void stopSpawnTask() {
        if (spawnTask != null) { spawnTask.cancel(); spawnTask = null; }
    }

    // ── Constructor ───────────────────────────────────────────
    public MysteriousMerchant(SuperiorSkyblockPlugin plugin, Island island) {
        this.plugin = plugin;
        this.island = island;
        this.trades = buildRandomTrades();
    }

    // ── Spawn ─────────────────────────────────────────────────
    public void spawn() {
        Location center = island.getCenter(
            com.bgsoftware.superiorskyblock.world.Dimensions.fromEnvironment(
                org.bukkit.World.Environment.NORMAL));
        if (center == null || center.getWorld() == null) return;

        // Tìm vị trí an toàn gần trung tâm đảo
        Random rng = new Random();
        Location spawnLoc = center.clone().add(
            (rng.nextBoolean() ? 1 : -1) * (3 + rng.nextInt(4)), 0,
            (rng.nextBoolean() ? 1 : -1) * (3 + rng.nextInt(4)));
        spawnLoc.setY(center.getWorld().getHighestBlockYAt(spawnLoc) + 1);

        // Spawn Wandering Trader (1.14+), fallback Villager
        try {
            merchantEntity = (LivingEntity) spawnLoc.getWorld().spawnEntity(spawnLoc, EntityType.valueOf("WANDERING_TRADER"));
        } catch (Exception e) {
            merchantEntity = (LivingEntity) spawnLoc.getWorld().spawnEntity(spawnLoc, EntityType.VILLAGER);
        }

        merchantEntity.setCustomName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "✦ Thương Nhân Bí Ẩn ✦");
        merchantEntity.setCustomNameVisible(true);
        merchantEntity.setMaxHealth(2048); merchantEntity.setHealth(2048);
        merchantEntity.setRemoveWhenFarAway(false);
        merchantEntity.setMetadata(META_KEY, new FixedMetadataValue(plugin, island.getUniqueId().toString()));
        try { merchantEntity.getClass().getMethod("setAI", boolean.class).invoke(merchantEntity, false); } catch (Exception ignored) {}

        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Thông báo chỉ đảo đó
        msg("&d&l✦ THƯƠNG NHÂN BÍ ẨN đã xuất hiện trên đảo của bạn! ✦");
        msg("&7Họ mang theo &d" + trades.size() + " &7giao dịch đặc biệt chỉ hôm nay!");
        msg("&c&l⚠ Click chuột phải vào họ để mở cửa hàng. Biến mất sau &e10 phút&c!");

        // Đếm ngược
        int[] mins = {10};
        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (merchantEntity == null || !merchantEntity.isValid()) { countdownTask.cancel(); return; }
            mins[0]--;
            if (mins[0] > 0 && mins[0] <= 3) {
                msg("&e⏳ Thương Nhân Bí Ẩn sắp rời đi! Còn &c" + mins[0] + " phút&e!");
            }
        }, 20 * 60L, 20 * 60L);

        // Tự despawn
        despawnTask = Bukkit.getScheduler().runTaskLater(plugin, this::despawn, DURATION_TICKS);
    }

    private void despawn() {
        if (merchantEntity != null && merchantEntity.isValid()) {
            try { merchantEntity.getWorld().strikeLightningEffect(merchantEntity.getLocation()); } catch (Exception ignored) {}
            merchantEntity.remove();
        }
        msg("&8&o[Thương Nhân Bí Ẩn đã rời đảo...]");
        cleanup();
    }

    private void cleanup() {
        if (countdownTask != null) countdownTask.cancel();
        if (despawnTask != null) despawnTask.cancel();
        try { HandlerList.unregisterAll(this); } catch (Exception ignored) {}
    }

    private void msg(String s) {
        String colored = ChatColor.translateAlternateColorCodes('&', s);
        for (SuperiorPlayer sp : island.getIslandMembers(true)) {
            if (sp.isOnline() && sp.asPlayer() != null) sp.asPlayer().sendMessage(colored);
        }
    }

    // ── Events ────────────────────────────────────────────────
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent e) {
        Entity ent = e.getRightClicked();
        if (!ent.hasMetadata(META_KEY)) return;
        if (!ent.getMetadata(META_KEY).get(0).asString().equals(island.getUniqueId().toString())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        SuperiorPlayer sp = com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI.getPlayer(p);
        if (!island.isMember(sp) && !island.getOwner().equals(sp)) {
            p.sendMessage(ChatColor.RED + "✗ Bạn không phải thành viên đảo này!");
            return;
        }
        openShop(p);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent e) {
        if (merchantEntity != null && e.getEntity().equals(merchantEntity)) e.setCancelled(true);
    }

    @EventHandler
    public void onTarget(EntityTargetEvent e) {
        if (merchantEntity != null && e.getEntity().equals(merchantEntity)) e.setCancelled(true);
    }

    // ── Shop GUI ──────────────────────────────────────────────
    private void openShop(Player player) {
        // Tính số hàng cần: header (1) + trade rows + footer (1)
        int rows = 3 + 2; // header + up to 4 trade + footer
        Inventory inv = Bukkit.createInventory(null, 9 * rows,
            ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "✦ Thương Nhân Bí Ẩn ✦");

        // Viền đen
        ItemStack border = glass("BLACK_STAINED_GLASS_PANE", " ");
        ItemStack purpleBorder = glass("PURPLE_STAINED_GLASS_PANE", " ");
        for (int i = 0; i < 9; i++) inv.setItem(i, purpleBorder);           // hàng đầu
        for (int i = 9 * (rows - 1); i < 9 * rows; i++) inv.setItem(i, purpleBorder); // hàng cuối
        for (int r = 1; r < rows - 1; r++) {
            inv.setItem(r * 9, border);
            inv.setItem(r * 9 + 8, border);
        }

        // Header info
        inv.setItem(4, infoItem());

        // Đặt từng trade vào slot
        // Layout: mỗi trade chiếm 3 slot liên tiếp: [Cost] [Arrow] [Reward]
        int[] tradeStartSlots = {10, 13, 19, 22}; // tối đa 4 trade
        for (int i = 0; i < trades.size() && i < 4; i++) {
            Trade t = trades.get(i);
            int base = tradeStartSlots[i];

            // Cost item
            inv.setItem(base, makeCostDisplay(t));
            // Mũi tên
            inv.setItem(base + 1, arrowItem());
            // Reward item
            inv.setItem(base + 2, makeRewardDisplay(t));
        }

        // Nút đóng
        inv.setItem(9 * rows - 5, closeItem());

        // Register listener cho GUI
        MerchantGUIListener guiListener = new MerchantGUIListener(plugin, inv, trades, player, island);
        Bukkit.getPluginManager().registerEvents(guiListener, plugin);
        player.openInventory(inv);
    }

    // ── Item builders ─────────────────────────────────────────
    private ItemStack infoItem() {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta m = item.getItemMeta();
        if (m != null) {
            m.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "✦ Giao Dịch Hôm Nay");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Thương Nhân mang đến " + ChatColor.LIGHT_PURPLE + trades.size() + ChatColor.GRAY + " giao dịch đặc biệt.");
            lore.add(ChatColor.GRAY + "Click vào ô " + ChatColor.YELLOW + "[ĐỔI]" + ChatColor.GRAY + " để trao đổi.");
            lore.add("");
            lore.add(ChatColor.DARK_GRAY + "⚠ Chỉ chấp nhận Vật Phẩm Sự Kiện!");
            m.setLore(lore); item.setItemMeta(m);
        }
        return item;
    }

    private ItemStack makeCostDisplay(Trade t) {
        ItemStack display = t.cost.clone();
        display.setAmount(t.costAmount);
        ItemMeta m = display.getItemMeta();
        if (m != null) {
            List<String> lore = m.getLore() != null ? m.getLore() : new ArrayList<>();
            lore.add("");
            lore.add(ChatColor.RED + "► Cần: " + ChatColor.YELLOW + t.costAmount + " cái");
            m.setLore(lore); display.setItemMeta(m);
        }
        return display;
    }

    private ItemStack makeRewardDisplay(Trade t) {
        ItemStack display = t.reward.clone();
        display.setAmount(t.rewardAmount);
        ItemMeta m = display.getItemMeta();
        if (m != null) {
            List<String> lore = m.getLore() != null ? m.getLore() : new ArrayList<>();
            lore.add("");
            lore.add(ChatColor.GREEN + "► Nhận được: " + ChatColor.YELLOW + t.rewardAmount + " cái");
            lore.add("");
            lore.add(ChatColor.YELLOW + "" + ChatColor.BOLD + "[CLICK ĐỂ ĐỔI]");
            m.setLore(lore); display.setItemMeta(m);
        }
        return display;
    }

    private ItemStack arrowItem() {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta m = item.getItemMeta();
        if (m != null) { m.setDisplayName(ChatColor.YELLOW + "➜"); item.setItemMeta(m); }
        return item;
    }

    private ItemStack closeItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta m = item.getItemMeta();
        if (m != null) { m.setDisplayName(ChatColor.RED + "✗ Đóng Cửa Hàng"); item.setItemMeta(m); }
        return item;
    }

    private ItemStack glass(String matName, String name) {
        Material mat = Material.matchMaterial(matName);
        if (mat == null) mat = Material.matchMaterial("STAINED_GLASS_PANE");
        if (mat == null) mat = Material.GLASS;
        ItemStack i = new ItemStack(mat);
        try {
            ItemMeta m = i.getItemMeta();
            if (m != null) { m.setDisplayName(name); i.setItemMeta(m); }
        } catch (Exception ignored) {}
        return i;
    }

    // ── Trade builder ─────────────────────────────────────────
    private List<Trade> buildRandomTrades() {
        // Tất cả trade có thể
        List<Trade> all = new ArrayList<>();
        all.add(new Trade(evItem(Material.MAGMA_CREAM, "&c&lTinh Thể Dung Nham", "&d&lSử Thi", "Núi Lửa"), 1, rwItem(Material.GOLD_BLOCK, "&6&lKhối Vàng Thuần"), 3));
        all.add(new Trade(evItem(Material.MAGMA_CREAM, "&c&lTinh Thể Dung Nham", "&d&lSử Thi", "Núi Lửa"), 1, rwItem(Material.DIAMOND, "&b&lKim Cương"), 2));
        all.add(new Trade(evItem(Material.BLAZE_ROD, "&6&lLõi Nham Thạch", "&e&lHiếm", "Núi Lửa"), 1, rwItem(Material.IRON_BLOCK, "&7&lKhối Sắt"), 5));
        all.add(new Trade(evItem(Material.BLAZE_ROD, "&6&lLõi Nham Thạch", "&e&lHiếm", "Núi Lửa"), 2, rwItem(Material.EMERALD, "&a&lEmerald"), 8));
        all.add(new Trade(evItem(Material.ENDER_PEARL, "&5&lThánh Vật Hư Vô", "&d&lSử Thi", "Vết Nứt"), 1, rwItem(Material.DIAMOND_BLOCK, "&b&lKhối Kim Cương"), 2));
        all.add(new Trade(evItem(Material.EMERALD, "&d&lMảnh Cổng Không Gian", "&e&lHiếm", "Vết Nứt"), 2, rwItem(Material.OBSIDIAN, "&8&lObsidian"), 16));
        all.add(new Trade(evItem(Material.GHAST_TEAR, "&d&lMảnh Tinh Tú", "&d&lSử Thi", "Thiên Thể"), 1, rwItem(Material.NETHER_STAR, "&b&lSao Thần"), 1));
        all.add(new Trade(evItem(Material.GHAST_TEAR, "&d&lMảnh Tinh Tú", "&d&lSử Thi", "Thiên Thể"), 2, rwItem(Material.GOLD_BLOCK, "&6&lKhối Vàng"), 3));
        all.add(new Trade(evItem(Material.VINE, "&a&lTinh Chất Thiên Nhiên", "&e&lHiếm", "Thụ Thần"), 1, rwItem(Material.EMERALD_BLOCK, "&a&lKhối Emerald"), 5));
        all.add(new Trade(evItem(Material.SAPLING, "&2&lHạt Giống Cổ Rừng", "&d&lSử Thi", "Thụ Thần"), 1, rwItem(Material.DIAMOND, "&b&lKim Cương Dryad"), 4));
        all.add(new Trade(evItem(Material.NETHER_STAR, "&b&lLõi Bão", "&d&lSử Thi", "Vòi Rồng"), 1, rwItem(Material.GOLD_BLOCK, "&6&lKhối Vàng"), 5));
        all.add(new Trade(evItem(Material.GOLD_INGOT, "&e&lMảnh Sét", "&e&lHiếm", "Vòi Rồng"), 3, rwItem(Material.IRON_BLOCK, "&7&lKhối Sắt"), 5));
        all.add(new Trade(evItem(Material.IRON_INGOT, "&c&lCúp Bảo Vệ Đảo", "&e&lHiếm", "Xâm Lược"), 1, rwItem(Material.DIAMOND, "&b&lKim Cương"), 3));
        all.add(new Trade(evItem(Material.DIAMOND, "&b&lKim Cương Chỉ Huy", "&6&lHuyền Thoại", "Xâm Lược"), 1, rwItem(Material.NETHER_STAR, "&b&lSao Thần Huyền Bí"), 2));

        // Shuffle và lấy 3-4 cái
        Collections.shuffle(all, new Random());
        int count = 3 + new Random().nextInt(2); // 3 hoặc 4
        return all.subList(0, Math.min(count, all.size()));
    }

    private ItemStack evItem(Material mat, String name, String rarity, String event) {
        ItemStack item = new ItemStack(mat);
        ItemMeta m = item.getItemMeta();
        if (m != null) {
            m.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
            List<String> l = new ArrayList<>();
            l.add(ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "                ");
            l.add(ChatColor.GRAY + "Sự kiện: " + ChatColor.GOLD + event);
            l.add(ChatColor.GRAY + "Phẩm chất: " + ChatColor.translateAlternateColorCodes('&', rarity));
            l.add(ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "                ");
            m.setLore(l);
            m.addEnchant(Enchantment.DURABILITY, 1, true);
            try { m.addItemFlags(ItemFlag.HIDE_ENCHANTS); } catch (Exception ignored) {}
            item.setItemMeta(m);
        }
        return item;
    }

    private ItemStack rwItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta m = item.getItemMeta();
        if (m != null) {
            m.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
            item.setItemMeta(m);
        }
        return item;
    }

    // ── Inner classes ─────────────────────────────────────────
    public static class Trade {
        public final ItemStack cost;
        public final int costAmount;
        public final ItemStack reward;
        public final int rewardAmount;
        public Trade(ItemStack cost, int costAmount, ItemStack reward, int rewardAmount) {
            this.cost = cost; this.costAmount = costAmount;
            this.reward = reward; this.rewardAmount = rewardAmount;
        }
    }

}
