# Outbound

Outbound is a server-side utility and gameplay adjustment mod for Minecraft Fabric. It adds refined vanilla mechanics, multiplayer quality-of-life improvements, and server management tools without altering core vanilla behavior or requiring any client-side installations.

Because Outbound runs entirely on the server, players can join using standard, unmodded vanilla Minecraft clients.

**Supported Minecraft versions:** 26.3 and 26.4.1. Each release ships one jar per Minecraft version (`outbound-<version>+<minecraft>.jar`).

---

## Why Outbound?

Many server utility mods either require custom client software or alter vanilla gameplay mechanics drastically. Outbound is designed for server owners who want:

* **Zero Client Requirements:** Players connect using a standard, unmodded vanilla Minecraft client. No mod installation or custom resource pack is needed on the user's end.
* **Vanilla-Faithful Gameplay:** Enhancements are integrated naturally into existing mechanics (such as leads, portals, minecarts) rather than introducing custom items or GUIs.
* **Administrative Control:** All the features can be individually toggled, configured, or updated at runtime without needing to reboot the server.

---

## Why This Mod Exists

I wanted to pick up villagers with a minecart while keeping them inside a holding chamber that used a vine to bypass the mob cramming limit. However, whenever a minecart tried to pick up the villagers, they simply did not enter it.

After investigating, I discovered the cause: in vanilla Minecraft, entities standing in climbable blocks are marked as unpushable to avoid cramming damage, but the minecart passenger logic also relies on that exact check. Because of this, climbable entities cannot enter minecarts under normal circumstances.

That led to the creation of Outbound: to decouple minecart boarding from cramming immunity and solve similar rough edges in vanilla gameplay while keeping the vanilla feeling completely intact.

---

## Features in Detail

### Decoupled Minecart Pickup on Climbables
In vanilla Minecraft, `LivingEntity.isPushable()` unconditionally returns `false` when an entity is on a climbable block (ladders, vines, weeping vines, twisting vines, cave vines, scaffolding, and trapdoors above ladders). This prevents mob cramming, but also prevents moving minecarts from picking up entities.
* **Decoupled Logic:** Outbound preserves mob cramming immunity, while allowing moving rideable minecarts to collect mobs from climbable surfaces.
* **Wide Support:** Works seamlessly across ladders, vines, scaffolding, and weeping/twisting vines.
* **Movement Engine Compatible:** Compatible with both traditional minecart physics and the experimental New Minecart Movement.

### Compact and Custom Nether Portals
Vanilla Nether Portals require a frame opening of at least 2 blocks wide and 3 blocks high, up to a maximum of 21x21 blocks. This mod expands portal ignition logic to allow more compact portals:
* **1x1 Portals:** Single-block openings cool for crawl-in entrances, secret pathways, compact item transit, and compact redstone contraptions.
* **1x2 Portals:** Door-sized vertical portals suitable for compact hallways, bases, and aesthetic builds.
* **2x2 Portals:** Compact square portal openings.
* **Vanilla Portals:** Standard 2x3 through 21x21 portals remain completely functional, with optional corner blocks.

### Fair Shulker Teleportation
Combat teleportation for Shulkers often causes them to clip through solid walls, into inaccessible closed rooms, or float out over the void. Outbound refines shulker combat teleportation while maintaining vanilla balance:
* **Line of Sight Required:** Teleport target locations require an unobstructed line of sight from the shulker's position, preventing shulkers from teleporting to outside rooms or through thick walls.
* **Teleport Cooldown:** Adds an internal cooldown between damage-induced panic teleports to reduce endless teleportation loops during combat.
* **Ground Distance Check:** Shulkers prioritize landing on surfaces that have solid ground within 4 blocks underneath, reducing void teleports and unreachable ceiling attachments.

### Player Leashing
Allows players to attach a lead to other players:
* Server-side physics gently guide the leashed player along without rubberbanding or client desynchronization.
* Tethers cleanly snap or detach when exceeding distance limits.
* Good for trolling players, minigames, moving alt-accounts, and more.

### End Dimension Access Control
Server administrators can manage access to the End dimension:
* **End Entry Toggle:** Enable or disable player entry through End Portals. When disabled, portal entry is canceled.
* **Optional Chat Notification:** Configure whether players receive an informative message when attempting to enter a disabled End portal.
* **Teleports:** While End entry is disabled, non-operators also cannot be teleported into the End (e.g. via `/tp` or `/execute in`). Operators are exempt, and leaving the End is always allowed.
* **Eye Tracking:** When disabled, thrown Eyes of Ender fly in randomized 360-degree directions rather than locating Strongholds, allowing progression gating without disabling the End dimension entirely.

### AFK System
* Automatically marks idle players with an `[AFK]` status after 5 minutes (300 seconds) of inactivity.
* Appends `[AFK]` to the player name in the player Tab list and server status multiplayer list hover.
* AFK players are excluded from player sleep percentages so active players can skip the night more easily.

### Name Tag Player Renaming
* Players can rename other players by right-clicking them with a Name Tag.
* Updates the visible name in the Tab list, player overhead nameplate, chat messages, and death messages.
* Renaming is fully persistent across server restarts and player deaths.
* Renaming a player using their original username cleanly reverts their display name back to vanilla.

### Invisible Item Frames
* Sneak + Right-Click any Item Frame containing an item to toggle the frame invisible.
* If the item is removed by any player or projectile, the frame automatically reverts to being visible.
* Good for maparts, item displays, and other decoration.

### Server MOTD Command
* Inspect and modify the multiplayer server list MOTD in real time using `/outbound motd <text>`.
* Supports standard color formatting codes (`&a`, `&6`, `&l`, etc.) and multi-line breaks (`\n`).
* Changes apply instantly without a server reboot. They are not written to `server.properties`, so the MOTD resets after a restart; set `motd` there to make it permanent.

### Farmland and Combat Tweaks
* **Farmland Protection:** Boots enchanted with Feather Falling reduce the chance of trampling farmland by 25% per level, so Feather Falling IV fully prevents trampling. Mounts ridden by a player wearing such boots are protected as well.
* **Snowball Knockback (26.3 only):** Thrown snowballs apply knockback to players, just like how it works in Bedrock Edition. Minecraft 26.4 does this natively, so the feature is not part of the 26.4 build.
* **Enderman Griefing Toggle:** Disable Enderman block picking and placing independently from the global `mobGriefing` gamerule.
* **Survival Light Blocks:** Light blocks can be crafted (glass around a torch, copper ingot below) and broken in Survival mode, displaying the light block particle when holding a light block, just like in Creative mode. Right-clicking a placed light block while holding one cycles its light level. Broken light blocks always drop as level 15, so only one kind of light item exists in survival.

### Ender Dragon Fight
* **Flight Fix (26.3 only):** Backports the Minecraft 26.4 fix (MC-272431, MC-197201, MC-271336, MC-271337) that restores the dragon's intended vertical flight acceleration (0.01 → 0.1). Not part of the 26.4 build, where vanilla already includes it.
* **Multiplayer Scaling:** The dragon takes less damage the more players are fighting it (alive, non-spectator players in the End within `dragonKillAdvancementRadius` of 0,0). With the default factor of `0.25`, the damage multiplier is `1 / (1 + 0.25 × (players − 1))`: 2 players → 80%, 3 → 67%, 5 → 50%.
* **Shared Kill Advancement:** Every player who damaged the dragon and is within the radius when it dies receives the *Free the End* advancement, not just the player who landed the final hit.

### Shulker Box Pick Block
* Using Pick Block (middle-click) in Survival on a block you have no matching item for pulls the stack out of a Shulker Box in your inventory (hotbar, main inventory or offhand) and selects it.
* If the target hotbar slot is occupied, its item moves to a free inventory slot. If the inventory is full, nothing happens, so no item is ever dropped or lost.

### XP Bottling (disabled by default)
* Sneak + Right-Click with an empty Glass Bottle to store experience in a Bottle o' Enchanting, costing `xpBottlingCost` XP points (default 14) per bottle.
* Filling bottles with water or dragon's breath still works as usual: when you look at water or stand in dragon's breath, the bottle fills normally instead.

### Unbreakable Netherite
* Netherite tools, weapons and armor (including horse and nautilus armor) stop at 1 durability instead of breaking.
* While broken, the item loses its attributes, mining ability and enchantments (except Mending). Netherite spears cannot be used, and axes, shovels and hoes lose their right-click actions.
* Repairing the item (anvil or Mending) restores it completely, including any custom attributes or tool properties it had before breaking.

### Smooth Sleep
Instead of vanilla's instant skip to the morning, the sky runs through the rest of the night while players sleep:
* **Same length as vanilla:** One player alone needs about 5.5 seconds from lying down to waking up (vanilla: 5 seconds). The clock gets up to speed within a second and brakes shortly before the morning.
* **Vanilla ending:** At the end vanilla's own wake-up takes over. Everybody wakes up at time 0, the day counter advances by exactly one day, and rain or thunder is cleared, all exactly as without the mod. The dawn does not wake players earlier.
* **Scales with players:** The more of the players required by the vanilla `players_sleeping_percentage` game rule are in bed, the faster it goes. With all required players asleep the top speed is reached. If too few are asleep, the clock still speeds up a little, but nobody is skipped to the morning (as in vanilla) and they wake with the dawn.
* **Players coming and going:** The speed follows the number of sleepers continuously. It rises quickly when more players lie down and falls within half a second when players get up or join (which raises the number of required sleepers). If everybody gets up, the clock is back to normal speed at once.
* **Safe with other settings:** Only the night half of the day is sped up, `advance_time` and a changed `/time rate` are respected, and the clock rate is given back when everybody gets up, when the feature is switched off or when the server stops.
* **Tunable:** `smoothSleep minSpeed|maxSpeed|rampTicks` set the speed with one of many required sleepers, the top speed and the ramp-up time.

---

## Commands

All commands are consolidated under the `/outbound` root command (requires permission level 2 / OP):

| Command | Description |
| :--- | :--- |
| `/outbound` | Displays an overview and status of all features |
| `/outbound reload` | Reloads configuration from disk and reapplies modifiers |
| `/outbound motd [text]` | Views current MOTD or updates it in real time |
| `/outbound allowEnd [bool\|toggle]` | Controls access to the End dimension |
| `/outbound endMessage [bool\|toggle]` | Toggles notification message when End entry is blocked |
| `/outbound allowEyeTracking [bool\|toggle]` | Controls Stronghold tracking for Eyes of Ender |
| `/outbound afk [bool\|toggle]` | Enables or disables the AFK system |
| `/outbound playerNametag [bool\|toggle]` | Enables or disables Name Tag player renaming |
| `/outbound invisibleItemFrames [bool\|toggle]` | Enables or disables invisible Item Frames |
| `/outbound playerLeashing [bool\|toggle]` | Enables or disables player leashing |
| `/outbound snowballKnockback [bool\|toggle]` | Enables or disables snowball player knockback (26.3 only) |
| `/outbound featherFallingFarmland [bool\|toggle]` | Enables or disables farmland protection with Feather Falling |
| `/outbound lightBreak [bool\|toggle]` | Enables or disables survival light block breaking |
| `/outbound endermanGrief [bool\|toggle]` | Enables or disables Enderman grief prevention |
| `/outbound sharedDragonAdvancement [bool\|toggle]` | Enables or disables the shared Ender Dragon kill advancement |
| `/outbound dragonFlightFix [bool\|toggle]` | Enables or disables the Ender Dragon flight fix (26.3 only) |
| `/outbound dragonScaling [bool\|toggle]` | Enables or disables Ender Dragon multiplayer resistance scaling |
| `/outbound shulkerPickBlock [bool\|toggle]` | Enables or disables picking items out of Shulker Boxes |
| `/outbound xpBottling [bool\|toggle]` | Enables or disables XP bottling |
| `/outbound netheriteNoBreak [bool\|toggle]` | Enables or disables unbreakable Netherite gear |
| `/outbound smoothSleep [bool\|toggle]` | Enables or disables Smooth Sleep |
| `/outbound smoothSleep minSpeed\|maxSpeed <1-1000>` | Time speed (1 = vanilla) with one required sleeper / with all required sleepers |
| `/outbound smoothSleep rampTicks <1-600>` | Ticks until the full speed is reached |

---

## Configuration (`config/outbound.json`)

`enableSnowballPlayerKnockback` and `fixEnderDragonFlight` only exist on 26.3; the 26.4 build ignores them.

```json
{
  "enableCustomPortals": true,
  "allowAnyCustomPortalSize": false,
  "enableClimbingMinecartPickup": true,
  "enableShulkerDamageTeleportAdjustments": true,
  "shulkerTeleportCooldownTicks": 80,
  "shulkerMaxGroundDistance": 4,
  "shulkerTeleportRequiresLineOfSight": true,
  "preventEndermanGrief": true,
  "enableLightBlockSurvivalBreak": true,
  "featherFallingProtectsFarmland": true,
  "allowEndEntry": true,
  "showEndClosedMessage": false,
  "allowEnderEyeTracking": true,
  "enableSnowballPlayerKnockback": true,
  "enablePlayerLeashing": true,
  "playerLeashDistanceMin": 4.0,
  "playerLeashDistanceMax": 10.0,
  "allowLeashedRemoveFenceKnot": false,
  "enableAfkSystem": true,
  "afkTimeoutSeconds": 300,
  "enablePlayerNametagRenaming": true,
  "enableInvisibleItemFrames": true,
  "enableSharedDragonKillAdvancement": true,
  "dragonKillAdvancementRadius": 200.0,
  "fixEnderDragonFlight": true,
  "enableDragonMultiplayerScaling": true,
  "dragonResistancePerExtraPlayer": 0.25,
  "enableShulkerBoxPickBlock": true,
  "enableXpBottling": false,
  "xpBottlingCost": 14,
  "enableNetheriteNoBreak": true,
  "enableSmoothSleep": true,
  "smoothSleepMinSpeed": 40,
  "smoothSleepMaxSpeed": 200,
  "smoothSleepRampTicks": 20,
  "debugLogging": false
}
```

---

## Building & Testing

Outbound uses [Stonecutter](https://stonecutter.kikugie.dev/) to build every supported Minecraft version from one source tree. Requires Java 25:
```bash
JAVA_HOME=/path/to/jdk-25 ./gradlew build            # build and test all versions
JAVA_HOME=/path/to/jdk-25 ./gradlew :26.3:build      # a single version
JAVA_HOME=/path/to/jdk-25 ./gradlew buildAndCollect  # all versions, jars copied to build/libs/
```
Jars are named `outbound-<mod version>+<minecraft version>.jar`. The mod version is set in `gradle.properties`, per-version dependencies in `versions/<minecraft version>/gradle.properties`.
