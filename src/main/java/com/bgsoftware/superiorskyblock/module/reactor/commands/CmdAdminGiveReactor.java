package com.bgsoftware.superiorskyblock.module.reactor.commands;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblock;
import com.bgsoftware.superiorskyblock.api.commands.SuperiorCommand;
import com.bgsoftware.superiorskyblock.module.reactor.ReactorModule;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CmdAdminGiveReactor implements SuperiorCommand {

    private final ReactorModule module;

    public CmdAdminGiveReactor(ReactorModule module) {
        this.module = module;
    }

    @Override public List<String> getAliases() { return Arrays.asList("givereactor", "giveReactor"); }
    @Override public String getPermission() { return "superior.admin.givereactor"; }
    @Override public String getUsage(Locale l) { return "admin givereactor"; }
    @Override public String getDescription(Locale l) { return "C\u1ea5p v\u1eadt ph\u1ea9m L\u00f2 Ph\u1ea3n \u1ee8ng Elysium."; }
    @Override public int getMinArgs() { return 2; }
    @Override public int getMaxArgs() { return 2; }
    @Override public boolean canBeExecutedByConsole() { return false; }
    @Override public boolean displayCommand() { return true; }

    @Override
    public void execute(SuperiorSkyblock plugin, CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) return;
        Player p = (Player) sender;
        p.getInventory().addItem(ReactorModule.createReactorItem());
        p.sendMessage(ChatColor.GREEN + "\u2714 \u0110\u00e3 nh\u1eadn v\u1eadt ph\u1ea9m L\u00f2 Ph\u1ea3n \u1ee8ng! \u0110\u1eb7t xu\u1ed1ng \u0111\u1ea3o \u0111\u1ec3 k\u00edch ho\u1ea1t.");
    }

    @Override
    public List<String> tabComplete(SuperiorSkyblock plugin, CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
