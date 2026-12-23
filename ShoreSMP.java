package com.shoresmp.staff;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShoreSMP extends JavaPlugin {
    private LuckPerms luckPerms;

    @Override public void onEnable() {
        saveDefaultConfig();
        if (!getDataFolder().toPath().resolve("ranks.yml").toFile().exists()) {
            saveResource("ranks.yml", false);
        }
        try {
            luckPerms = LuckPermsProvider.get();
        } catch (IllegalStateException ex) {
            getLogger().severe("LuckPerms was not found. ShoreSMP requires LuckPerms and will disable.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        var command = getCommand("shorestaff");
        if (command == null) throw new IllegalStateException("shorestaff command missing from plugin.yml");
        ShoreStaffCommand executor = new ShoreStaffCommand(this, luckPerms);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
        getLogger().info("ShoreSMP staff manager enabled.");
    }
}
