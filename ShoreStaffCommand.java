package com.shoresmp.staff;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.NodeType;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public final class ShoreStaffCommand implements CommandExecutor, TabCompleter {
    private final ShoreSMP plugin;
    private final LuckPerms lp;
    private static final String PREFIX = ChatColor.DARK_AQUA + "[ShoreSMP] " + ChatColor.RESET;

    public ShoreStaffCommand(ShoreSMP plugin, LuckPerms lp) { this.plugin = plugin; this.lp = lp; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!isManager(sender)) { sender.sendMessage(PREFIX + ChatColor.RED + "You are not allowed to manage staff permissions."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) { help(sender); return true; }
        String first = args[0].toLowerCase(Locale.ROOT);
        if (first.equals("list")) { listRanks(sender); return true; }
        if (first.equals("reload")) { plugin.reloadConfig(); sender.sendMessage(PREFIX + ChatColor.GREEN + "Configuration reloaded."); return true; }

        // Rank-first syntax keeps the WorldGuard-style workflow intuitive.
        Group rankFirst = lp.getGroupManager().getGroup(first);
        if (rankFirst != null) {
            if (args.length == 2 && (args[1].equalsIgnoreCase("permissions") || args[1].equalsIgnoreCase("perms"))) { showPermissions(sender, rankFirst, 1, null); return true; }
            if (args.length == 3 && (args[1].equalsIgnoreCase("permissions") || args[1].equalsIgnoreCase("perms"))) { showPermissions(sender, rankFirst, parsePage(args[2]), null); return true; }
            if (args.length == 2 && args[1].equalsIgnoreCase("info")) { showInfo(sender, rankFirst); return true; }
            if (args.length == 2 && args[1].equalsIgnoreCase("reset")) { resetDirectPermissions(sender, rankFirst); return true; }
            if (args.length == 3 && (args[2].equalsIgnoreCase("allow") || args[2].equalsIgnoreCase("deny"))) return setPermission(sender, first, args[1].toLowerCase(Locale.ROOT), args[2].equalsIgnoreCase("allow"));
            sender.sendMessage(PREFIX + ChatColor.YELLOW + "Use /shorestaff " + first + " <permission> <allow|deny> or /shorestaff " + first + " permissions [page]."); return true;
        }

        String sub = first;
        if (args.length < 2) { help(sender); return true; }
        String rank = args[1].toLowerCase(Locale.ROOT);
        Group group = lp.getGroupManager().getGroup(rank);
        if (group == null) { sender.sendMessage(PREFIX + ChatColor.RED + "LuckPerms group '" + rank + "' does not exist."); return true; }
        if (sub.equals("info")) { showInfo(sender, group); return true; }
        if (sub.equals("permissions") || sub.equals("perms")) { showPermissions(sender, group, args.length > 2 ? parsePage(args[2]) : 1, null); return true; }
        if (sub.equals("search")) {
            if (args.length < 3) { sender.sendMessage(PREFIX + ChatColor.YELLOW + "Usage: /shorestaff search <rank> <text> [page]"); return true; }
            int page = args.length > 3 ? parsePage(args[3]) : 1;
            showPermissions(sender, group, page, args[2].toLowerCase(Locale.ROOT)); return true;
        }
        if (sub.equals("reset")) { resetDirectPermissions(sender, group); return true; }
        help(sender); return true;
    }

    private boolean setPermission(CommandSender sender, String rank, String permission, boolean allow) {
        if (!permission.matches("[a-z0-9_.:*\\-]+")) { sender.sendMessage(PREFIX + ChatColor.RED + "Invalid permission node."); return true; }
        Group group = lp.getGroupManager().getGroup(rank);
        if (group == null) { sender.sendMessage(PREFIX + ChatColor.RED + "LuckPerms group '" + rank + "' does not exist."); return true; }
        // Replace an opposite direct value without touching parent, prefix, meta, or unrelated permissions.
        group.data().remove(Node.builder(permission).value(true).build());
        group.data().remove(Node.builder(permission).value(false).build());
        group.data().add(Node.builder(permission).value(allow).build());
        lp.getGroupManager().saveGroup(group).thenCompose(ignored -> lp.runUpdateTask()).whenComplete((ignored, error) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (error != null) sender.sendMessage(PREFIX + ChatColor.RED + "Could not save permission: " + error.getMessage());
            else sender.sendMessage(PREFIX + (allow ? ChatColor.GREEN + "ALLOW " : ChatColor.RED + "DENY ") + ChatColor.WHITE + permission + ChatColor.GRAY + " for " + rank + ".");
        }));
        return true;
    }

    private void showPermissions(CommandSender sender, Group group, int requestedPage, String search) {
        Map<String, Boolean> direct = new TreeMap<>();
        for (Node node : group.getNodes()) if (node.getType().equals(NodeType.PERMISSION)) direct.put(node.getKey(), node.getValue());
        Map<String, Boolean> inherited = new TreeMap<>();
        for (Group parent : group.getInheritedGroups(group.getQueryOptions())) {
            for (Node node : parent.getNodes()) if (node.getType().equals(NodeType.PERMISSION)) inherited.putIfAbsent(node.getKey(), node.getValue());
        }
        List<String> lines = new ArrayList<>();
        direct.forEach((key, value) -> { if (search == null || key.contains(search)) lines.add((value ? ChatColor.GREEN + "ALLOW " : ChatColor.RED + "DENY  ") + ChatColor.WHITE + key + ChatColor.GRAY + "  [direct]"); });
        inherited.forEach((key, value) -> { if (!direct.containsKey(key) && (search == null || key.contains(search))) lines.add((value ? ChatColor.GREEN + "ALLOW " : ChatColor.RED + "DENY  ") + ChatColor.WHITE + key + ChatColor.GRAY + "  [inherited]"); });
        int perPage = Math.max(1, plugin.getConfig().getInt("permissions-per-page", 10));
        int pages = Math.max(1, (int)Math.ceil(lines.size() / (double)perPage));
        int page = Math.max(1, Math.min(requestedPage, pages));
        sender.sendMessage(PREFIX + ChatColor.AQUA + "Permissions for " + group.getName() + ChatColor.GRAY + " — page " + page + "/" + pages);
        if (lines.isEmpty()) sender.sendMessage(ChatColor.GRAY + "No matching direct or inherited permission nodes.");
        else for (String line : lines.subList((page - 1) * perPage, Math.min(page * perPage, lines.size()))) sender.sendMessage(line);
        sender.sendMessage(ChatColor.DARK_GRAY + "Use /shorestaff permissions " + group.getName() + " " + (page + 1) + " for the next page.");
    }

    private void showInfo(CommandSender sender, Group group) {
        long direct = group.getNodes().stream().filter(n -> n.getType().equals(NodeType.PERMISSION)).count();
        long inherited = group.getInheritedGroups(group.getQueryOptions()).stream().flatMap(g -> g.getNodes().stream()).filter(n -> n.getType().equals(NodeType.PERMISSION)).count();
        sender.sendMessage(PREFIX + ChatColor.AQUA + "Rank: " + ChatColor.WHITE + group.getName());
        sender.sendMessage(ChatColor.GRAY + "Direct permission nodes: " + direct);
        sender.sendMessage(ChatColor.GRAY + "Permission nodes on inherited groups (before de-duplication): " + inherited);
        sender.sendMessage(ChatColor.GRAY + "Parent groups: " + group.getNodes().stream().filter(n -> n.getType().equals(NodeType.INHERITANCE)).map(Node::getKey).collect(Collectors.joining(", ")));
    }

    private void resetDirectPermissions(CommandSender sender, Group group) {
        List<Node> remove = group.getNodes().stream().filter(n -> n.getType().equals(NodeType.PERMISSION)).toList();
        remove.forEach(group.data()::remove);
        lp.getGroupManager().saveGroup(group).thenCompose(ignored -> lp.runUpdateTask()).whenComplete((ignored, error) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (error != null) sender.sendMessage(PREFIX + ChatColor.RED + "Reset failed: " + error.getMessage());
            else sender.sendMessage(PREFIX + ChatColor.GREEN + "Cleared " + remove.size() + " direct permission nodes from " + group.getName() + ". Parent groups and metadata were preserved.");
        }));
    }

    private void listRanks(CommandSender sender) {
        var ranksFile = new org.bukkit.configuration.file.YamlConfiguration();
        try { ranksFile.load(plugin.getDataFolder().toPath().resolve("ranks.yml").toFile()); }
        catch (Exception ex) { sender.sendMessage(PREFIX + ChatColor.RED + "Could not read ranks.yml: " + ex.getMessage()); return; }
        sender.sendMessage(PREFIX + ChatColor.AQUA + "Staff ranks:");
        for (String name : plugin.getConfig().getStringList("staff-ranks")) sendRankLine(sender, ranksFile, name);
        sender.sendMessage(ChatColor.AQUA + "Community ranks:");
        for (String name : plugin.getConfig().getStringList("community-ranks")) sendRankLine(sender, ranksFile, name);
    }

    private void sendRankLine(CommandSender sender, org.bukkit.configuration.file.YamlConfiguration ranksFile, String name) {
        String base = "ranks." + name + ".";
        String display = ranksFile.getString(base + "display-name", name);
        String colour = ranksFile.getString(base + "colour", "#AAAAAA");
        int level = ranksFile.getInt(base + "level", 0);
        boolean op = ranksFile.getBoolean(base + "op", false);
        String missing = lp.getGroupManager().getGroup(name) == null ? ChatColor.RED + " (missing in LuckPerms)" : "";
        sender.sendMessage(ChatColor.GRAY + " • " + ChatColor.WHITE + display + ChatColor.DARK_GRAY + " (" + name + ") " + ChatColor.GRAY + "level=" + level + " op=" + op + missing + ChatColor.DARK_GRAY + " colour=" + colour);
    }

    private boolean isManager(CommandSender sender) {
        if (!(sender instanceof Player player)) return true; // Console is allowed.
        User user = lp.getUserManager().getUser(player.getUniqueId());
        if (user == null) return false;
        Set<String> groups = new HashSet<>();
        groups.add(user.getPrimaryGroup().toLowerCase(Locale.ROOT));
        user.getInheritedGroups(user.getQueryOptions()).forEach(g -> groups.add(g.getName().toLowerCase(Locale.ROOT)));
        return plugin.getConfig().getStringList("manager-groups").stream().map(s -> s.toLowerCase(Locale.ROOT)).anyMatch(groups::contains);
    }

    private int parsePage(String raw) { try { return Math.max(1, Integer.parseInt(raw)); } catch (NumberFormatException ex) { return 1; } }
    private void help(CommandSender sender) {
        sender.sendMessage(PREFIX + ChatColor.AQUA + "ShoreSMP Staff Manager");
        sender.sendMessage(ChatColor.YELLOW + "/shorestaff <rank> <permission> <allow|deny>");
        sender.sendMessage(ChatColor.YELLOW + "/shorestaff permissions <rank> [page]");
        sender.sendMessage(ChatColor.YELLOW + "/shorestaff search <rank> <text> [page]");
        sender.sendMessage(ChatColor.YELLOW + "/shorestaff info <rank> | reset <rank>");
        sender.sendMessage(ChatColor.YELLOW + "/shorestaff list | reload | help");
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!isManager(sender)) return List.of();
        List<String> ranks = new ArrayList<>(); ranks.addAll(plugin.getConfig().getStringList("staff-ranks")); ranks.addAll(plugin.getConfig().getStringList("community-ranks"));
        if (args.length == 1) { List<String> roots = new ArrayList<>(List.of("permissions", "perms", "search", "info", "reset", "list", "reload", "help")); roots.addAll(ranks); return starts(roots, args[0]); }
        if (args.length == 2 && List.of("permissions", "perms", "search", "info", "reset").contains(args[0].toLowerCase(Locale.ROOT))) return starts(ranks, args[1]);
        if (args.length == 3 && ranks.stream().anyMatch(r -> r.equalsIgnoreCase(args[0]))) return starts(List.of("allow", "deny"), args[2]);
        if (args.length == 3 && args[0].equalsIgnoreCase("permissions")) return List.of("1", "2", "3");
        return List.of();
    }
    private List<String> starts(List<String> values, String prefix) { return values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))).sorted().toList(); }
}
