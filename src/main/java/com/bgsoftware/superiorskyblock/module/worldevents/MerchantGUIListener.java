package com.bgsoftware.superiorskyblock.module.worldevents;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

public class MerchantGUIListener implements Listener {

    private final SuperiorSkyblockPlugin plugin;
    private final Inventory inventory;
    private final List<MysteriousMerchant.Trade> trades;
    private final Player player;
    private final Island island;

    // Slot index của từng Reward item trong GUI (player click vào đây để đổi)
    // Layout: trade bắt đầu từ slot 10, 13, 19, 22 → reward là +2
    private static final int[] REWARD_SLOTS = {12, 15, 21, 24};

    public MerchantGUIListener(SuperiorSkyblockPlugin plugin, Inventory inventory,
                                List<MysteriousMerchant.Trade> trades, Player player, Island island) {
        this.plugin = plugin;
        this.inventory = inventory;
        this.trades = trades;
        this.player = player;
        this.island = island;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!e.getInventory().equals(inventory)) return;
        e.setCancelled(true);
        if (e.getCurrentItem() == null || e.getCurrentItem().getType() == Material.AIR) return;

        Player p = (Player) e.getWhoClicked();

        // Nút đóng
        if (e.getCurrentItem().getType() == Material.BARRIER) {
            p.closeInventory();
            return;
        }

        // Kiểm tra xem click vào reward slot nào
        int clickedSlot = e.getSlot();
        int tradeIndex = -1;
        for (int i = 0; i < REWARD_SLOTS.length; i++) {
            if (REWARD_SLOTS[i] == clickedSlot) { tradeIndex = i; break; }
        }
        if (tradeIndex < 0 || tradeIndex >= trades.size()) return;

        MysteriousMerchant.Trade trade = trades.get(tradeIndex);
        executeTrade(p, trade);
    }

    private void executeTrade(Player p, MysteriousMerchant.Trade trade) {
        // Kiểm tra người chơi có đủ nguyên liệu không (dựa trên display name)
        String requiredName = trade.cost.getItemMeta() != null ? trade.cost.getItemMeta().getDisplayName() : "";
        int requiredAmount = trade.costAmount;
        int found = 0;

        // Tìm đủ số lượng trong inventory
        for (ItemStack it : p.getInventory().getContents()) {
            if (it == null || it.getType() == Material.AIR) continue;
            ItemMeta m = it.getItemMeta();
            if (m != null && requiredName.equals(m.getDisplayName())) {
                found += it.getAmount();
            }
        }

        if (found < requiredAmount) {
            p.sendMessage(ChatColor.RED + "✗ Bạn cần " + ChatColor.YELLOW + requiredAmount + "x "
                + requiredName + ChatColor.RED + " để thực hiện giao dịch này!");
            return;
        }

        // Trừ nguyên liệu
        int toRemove = requiredAmount;
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length && toRemove > 0; i++) {
            ItemStack it = contents[i];
            if (it == null || it.getType() == Material.AIR) continue;
            ItemMeta m = it.getItemMeta();
            if (m == null || !requiredName.equals(m.getDisplayName())) continue;
            if (it.getAmount() <= toRemove) {
                toRemove -= it.getAmount();
                p.getInventory().setItem(i, null);
            } else {
                it.setAmount(it.getAmount() - toRemove);
                toRemove = 0;
            }
        }

        // Trao phần thưởng
        ItemStack reward = trade.reward.clone();
        reward.setAmount(trade.rewardAmount);
        p.getInventory().addItem(reward);
        p.updateInventory();

        // Thông báo
        String rewardName = trade.reward.getItemMeta() != null ? trade.reward.getItemMeta().getDisplayName() : "";
        p.sendMessage(ChatColor.GREEN + "✔ Giao dịch thành công! Bạn nhận được "
            + ChatColor.YELLOW + trade.rewardAmount + "x " + rewardName + ChatColor.GREEN + "!");

        // Hiệu ứng âm thanh
        try { p.playSound(p.getLocation(), org.bukkit.Sound.valueOf("ENTITY_EXPERIENCE_ORB_PICKUP"), 1f, 1.5f); }
        catch (Exception ex) { try { p.playSound(p.getLocation(), org.bukkit.Sound.valueOf("ORB_PICKUP"), 1f, 1f); } catch (Exception ignored) {} }

        // Đóng và mở lại GUI để cập nhật
        p.closeInventory();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().equals(inventory)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> HandlerList.unregisterAll(this), 2L);
        }
    }
}
