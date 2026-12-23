# ShoreSMP Staff Manager

A Paper plugin that provides a ShoreSMP command interface over LuckPerms. LuckPerms remains the permission engine, so other plugins continue to use the same permission data.

## Requirements
- Paper 26.4.1 (built against Paper API build 83)
- LuckPerms 5.5.95 (API dependency 5.4)
- Java 25 to build/run this target
- Maven 3.9+

## Build
Run `mvn clean package`. The jar will be in `target/ShoreSMP-1.0.2.jar`. Alternatively, push this project to a GitHub repository and run the **Build ShoreSMP** workflow; download the `ShoreSMP-1.0.2` artifact from the workflow run.

## Install
1. Keep LuckPerms installed.
2. Put `ShoreSMP-1.0.2.jar` in `plugins/`.
3. Start the server once, then edit `plugins/ShoreSMP/config.yml` if needed.
4. Restart or run `/shorestaff reload`.

## Rank reference

`plugins/ShoreSMP/ranks.yml` is created on first startup and mirrors the supplied ShoreRanks rank list: display names, hex colours/gradient, levels, OP yes/no, prefix and suffix. It is a reference/configuration file for ShoreSMP; this initial build does not modify ShoreRanks' `ranks.properties`, Discord UUID mappings, ELO values, or automatically grant/revoke OP. Hoster is marked as not inheriting staff permissions, and community ranks are separate.

## Commands
- `/shorestaff <rank> <permission> <allow|deny>` — set a direct LuckPerms permission node.
- `/shorestaff <rank> permissions [page]` — list direct and inherited permission nodes.
- `/shorestaff search <rank> <text> [page]` — search permission nodes.
- `/shorestaff info <rank>` or `/shorestaff <rank> info` — show basic rank information.
- `/shorestaff reset <rank>` or `/shorestaff <rank> reset` — remove only direct permission nodes from that group. This is destructive for that group’s direct permission nodes; inherited permissions and metadata are preserved. It does not remove parent groups, prefixes, suffixes, or other metadata.
- `/shorestaff list` — list configured staff and community ranks.
- `/shorestaff reload` — reload this plugin's config.

Permission nodes are not hardcoded. You can enter nodes from any plugin, including wildcard nodes, provided the target plugin actually checks those nodes.

## Access control
By default, only members of the LuckPerms groups `chairman` and `vicechair` can use the management command. Console is allowed. This check uses LuckPerms group membership rather than Bukkit's `op` status, so OP alone does not grant ShoreSMP management access.

## Important behavior
- `allow` and `deny` write true/false permission nodes directly to the chosen LuckPerms group.
- Inherited permissions are displayed as a convenience; the listing is not a complete simulation of LuckPerms' contextual permission resolution.
- LuckPerms contexts, tracks, weights, and other plugins' own authorization rules still apply.
- This initial version does not automatically grant/revoke Bukkit OP. OP is separate from LuckPerms permissions and should be managed deliberately.
- Test permission changes on a staging server first, especially wildcard nodes and explicit denies.
