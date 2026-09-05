package com.bgsoftware.superiorskyblock.module.reactor;

import com.bgsoftware.common.config.CommentedConfiguration;
import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.commands.SuperiorCommand;
import com.bgsoftware.superiorskyblock.module.BuiltinModule;
import com.bgsoftware.superiorskyblock.module.IModuleConfiguration;
import com.bgsoftware.superiorskyblock.module.reactor.commands.CmdAdminGiveReactor;
import com.bgsoftware.superiorskyblock.module.reactor.listener.ReactorListener;
import org.bukkit.event.Listener;

public class ReactorModule extends BuiltinModule<ReactorModule.Configuration> {

    private static ReactorModule instance;
    private ReactorManager reactorManager;

    public ReactorModule() {
        super("reactor");
        instance = this;
    }

    public static ReactorModule get() { return instance; }

    @Override
    protected void onEnable(SuperiorSkyblockPlugin plugin) {
        this.reactorManager = new ReactorManager(plugin, this);
    }

    @Override
    protected void onDisable(SuperiorSkyblockPlugin plugin) {
        if (reactorManager != null) reactorManager.shutdownAll();
    }

    @Override
    protected void loadData(SuperiorSkyblockPlugin plugin) {
        if (reactorManager != null) reactorManager.loadAll();
    }

    @Override
    protected Listener[] getModuleListeners(SuperiorSkyblockPlugin plugin) {
        return new Listener[]{ new ReactorListener(plugin, this) };
    }

    @Override
    protected SuperiorCommand[] getSuperiorAdminCommands(SuperiorSkyblockPlugin plugin) {
        return new SuperiorCommand[]{ new CmdAdminGiveReactor(this) };
    }

    @Override
    protected SuperiorCommand[] getSuperiorCommands(SuperiorSkyblockPlugin plugin) {
        return new SuperiorCommand[0];
    }

    @Override
    protected Configuration createConfigFile(CommentedConfiguration config) {
        return new Configuration(config);
    }

    public ReactorManager getReactorManager() { return reactorManager; }
    public Configuration getConfig() { return getConfiguration(); }

    // ── Config ────────────────────────────────────────────────
    public static class Configuration implements IModuleConfiguration {
        private final CommentedConfiguration config;

        public Configuration(CommentedConfiguration config) {
            this.config = config;
        }

        @Override
        public boolean isEnabled() { return config.getBoolean("enabled", true); }

        public int getVacuumRadius() { return config.getInt("vacuum-radius", 4); }
        public double getForgerMultiplier() { return config.getDouble("forger-multiplier", 2.0); }
        public int getComboWindowTicks() { return config.getInt("combo-window-ticks", 600); } // 30s
        public double getComboMultiplierStep() { return config.getDouble("combo-step", 0.5); }
        public double getComboMax() { return config.getDouble("combo-max", 3.0); }

        public double getItemValue(String materialName) {
            return config.getDouble("item-values." + materialName, 0.0);
        }

        public CommentedConfiguration getRaw() { return config; }
    }
}
