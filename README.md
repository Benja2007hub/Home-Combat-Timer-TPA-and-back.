# Home-Combat-Timer-TPA-and-back.

A Fabric mod for Minecraft 26.4 and 26.4.1. It adds homes, teleport requests, `/back` and `/spawn`, blocks teleport commands while you're in combat, lets operators lock portals, and shows who is AFK in the tab list.

Only the server needs the mod. It also works in single player and LAN worlds.

## Commands

| Command | What it does |
| --- | --- |
| `/home [name]` | Go to one of your homes |
| `/sethome [name]` | Set a home where you're standing, or move it (called `home` if you don't give a name) |
| `/delhome <name>` | Delete a home |
| `/homes` | List your homes |
| `/tpa <player>` | Ask to teleport to a player |
| `/tpahere <player>` | Ask a player to teleport to you |
| `/tpaccept [player]` | Accept a request (the newest one if you don't give a name) |
| `/tpdeny [player]` | Deny a request |
| `/back` | Go back to where you last died or teleported from |
| `/spawn` | Go to the server's spawn |
| `/setspawn` | Set the spawn to where you're standing (operators only) |
| `/lockportal <nether\|end>` | Lock all Nether or End portals (operators only) |
| `/unlockportal <nether\|end>` | Unlock them again (operators only) |

Each player can have 3 homes. They are saved with the world.

`/back` remembers deaths and teleports by commands, including ones from other mods. It ignores ender pearls, chorus fruit and portals. Locations are forgotten when the server restarts.

`/spawn` works once an operator has used `/setspawn`. The place is saved with the world, and using `/setspawn` again moves it. It doesn't change where players respawn after dying.

## Locked portals

Nothing can go through a locked portal in either direction, including operators, mobs and items. Players who are already in the Nether or the End can leave with `/spawn`, `/back`, `/tpa` or by dying. Those commands can also still bring players in. The lock is saved with the world. End gateways aren't affected.

Locked End portals look normal, but players fall through them, and in strongholds there is lava underneath.

## Combat

When a player hits another player, both are in combat for 15 seconds after the last hit. A countdown shows above the hotbar. During that time they can't use `/tpa`, `/tpahere`, `/tpaccept`, `/back`, `/spawn` or `/home`. Dying ends combat.

The chestplate you're wearing is locked in combat, so you can't take it off or swap it for an elytra. An elytra you're already wearing is locked too. If the slot is empty, for example because your chestplate broke, you can still put one on.

Players who leave the server in combat die and drop their items. This includes crashes, lost connections and kicks, because the server can't reliably tell them apart from quitting. Nobody dies when the server itself stops, and players in creative or spectator mode are safe.

Don't use this mod together with another mod that adds `/home`, because only one of them can answer the command.

## Settings

`config/combat-tpa.json` is created on the first start. Restart the server after changing it.

| Setting | Default | Meaning |
| --- | --- | --- |
| `combatSeconds` | `15` | How long combat lasts after the last hit |
| `mobsCauseCombat` | `false` | Whether fighting mobs counts as combat too |
| `dieOnCombatLogout` | `true` | Whether players die when they leave in combat |
| `lockChestplate` | `true` | Whether the worn chestplate or elytra is locked in combat |
| `blockedCommands` | `["home"]` | Commands to block in combat, for example ones from other mods |
| `maxHomes` | `3` | How many homes each player can have |
| `requestTimeoutSeconds` | `60` | How long a teleport request stays open |
| `afkMinutes` | `5` | Minutes without activity until the AFK tag shows, `0` turns it off |

## Installing

Put [the mod jar](download/combat-tpa-1.4.0.jar) and [Fabric API](https://modrinth.com/mod/fabric-api) into the server's `mods` folder. You need Fabric Loader 0.20.0 or newer and Java 25.

## Building

`./gradlew build` puts the jar in `build/libs`. `./gradlew runGameTest` runs the tests on a real server.
