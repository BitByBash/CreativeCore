# CreativeCore

CreativeCore is a lightweight core plugin for creative anarchy servers. It gives players permission-free access to self-service creative commands, with no moderation tools and no teleport abuse built in.

## Supported server types
- Spigot
- Paper
- Any fork compatible with the Spigot API

## Supported Minecraft versions
- Compatible with Minecraft server versions using Spigot/Paper API from **1.13** through **1.20.x**

## Installation
1. Build the plugin with Maven: `mvn package`
2. Copy `target/CreativeCore-1.0.0.jar` into your server `plugins/` folder.
3. Start or restart the server.
4. Edit `plugins/CreativeCore/config.yml` to customize the plugin.

## Commands
- `/gamemode <mode>` or `/gm <mode>` — change your own gamemode only
- `/give <item> [amount]` — give yourself items only
- `/summon <entity>` — summon an entity at your position
- `/time <day|night|0|6000|12000|18000>` — set time in your current world
- `/nick <name>` — set your nickname with color codes
- `/chatcolor <codes>` — set your chat text color
- `/report <message>` — log a report to `plugins/CreativeCore/logs/reports.log`
- `/tpa <player>` — request teleport to another player
- `/tpaccept` — accept a pending teleport request
- `/setspawn` — set the server spawn location (operators only)
- `/spawn` — teleport to the configured spawn location
- `/clear` — clear your own inventory
- `/help` — shows CreativeCore commands and server contact info

## Configuration
Edit `plugins/CreativeCore/config.yml` to customize settings.

### Config options
- `antiPvp: true` — enable or disable spawn PvP protection
- `spawnRadius: 20` — spawn protection radius in blocks
- `spawn.world`, `spawn.x`, `spawn.y`, `spawn.z`, `spawn.yaw`, `spawn.pitch` — spawn location values
- `defaultChatColor: "&f"` — default chat color for players
- `messagePrefix: "&c[CreativeCore] "` — prefix for plugin messages, supports color codes
- `serverContact: ""` — server contact info shown in `/help`
- `helpHeader: "CreativeCore Help"` — title shown by `/help`

## Reports
Player `/report` messages are appended to `plugins/CreativeCore/logs/reports.log` so operators can review them later.

## Build
Use Maven to compile and package the plugin:

```bash
mvn package
```

The compiled JAR will be available at `target/CreativeCore-1.0.0.jar`.

## Notes
- The plugin is designed to let players use creative commands on themselves only.
- There are no moderation or admin-targeting commands besides `/setspawn`.
- `/help` is provided by this plugin and includes server contact details from config.
