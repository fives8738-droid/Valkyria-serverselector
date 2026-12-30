# Valkyria-ServerSelector

A lightweight, standalone server selector for Paper servers behind Velocity. Use the same JAR on your Hub and gameplay servers, with independently configurable Citizens and DecentHolograms integrations.

**Current version: 1.2.0**

[**Download Valkyria-ServerSelector-1.2.0.jar**](https://github.com/fives8738-droid/Valkyria-serverselector/releases/download/v1.2.0/Valkyria-ServerSelector-1.2.0.jar) | [All releases](https://github.com/fives8738-droid/Valkyria-serverselector/releases) | [Build status](https://github.com/fives8738-droid/Valkyria-serverselector/actions)

> Compiled against Paper 1.21.11 API with Java 21. In-game compatibility with Paper 26.3 and the optional plugins still requires testing. This is a Paper plugin, not a Velocity plugin.

## Features

- Configurable server-selection clock, automatically given on login when space is available.
- Right-click inventory GUI with configurable title, rows, item materials, slots, names and lore.
- Configurable close button reserved for the bottom row.
- Legacy Minecraft color codes, such as `&e`, `&l` and `&7`.
- Direct server transfer using Velocity's built-in BungeeCord-compatible messaging channel.
- `/toggleselector` hides the marked selector clock until the player rejoins Hub; in gameplay-server mode it toggles a per-player preference persisted on that backend across reconnects, death and restarts.
- Automatic direct commands for configured destinations, e.g. `/factions`, `/skyblock`, and `/hub` in gameplay-server mode.
- Optional Citizens NPC click bindings and DecentHolograms displays, each enabled by default but independently toggleable.
- No mandatory third-party plugins. No extra custom proxy plugin.
- Permission checks and inventory-GUI protection.

## Installation

1. Download the JAR linked above.
2. Upload it to each intended **Paper** server's `plugins/` directory.
3. Restart those servers to generate `plugins/ValkyriaServerSelector/config.yml`.
4. Configure the appropriate mode and destination entries for each server.
5. On Velocity, verify the following setting in the existing `[advanced]` section of `velocity.toml`:

   ```toml
   bungee-plugin-message-channel = true
   ```

6. Restart Velocity only if its settings were changed. Keep authentication, modern forwarding and backend protections enabled. Then test transfers through the proxy.

## Network modes

Use the same JAR everywhere; set the mode separately on each backend.

| Feature | `mode: hub` (default) | `mode: server` |
| --- | --- | --- |
| Selector clock and GUI | Yes | Yes (configurable) |
| Clock toggle | Until reconnect | Persistent until toggled again |
| Direct gamemode commands | Yes | Yes |
| `/hub` | Excluded | Yes |
| Citizens NPC click integration | Optional | No |
| DecentHolograms integration | Optional | No |

**Hub:**

```yaml
mode: hub
```

**Factions, Skyblock and other gameplay servers:**

```yaml
mode: server
current-server: skyblock # set to this backend's Velocity name
selector:
  enabled-in-server-mode: true
```

Hub and lobby are excluded from Hub mode because players are already there. In server mode they may be configured as destinations, including in the GUI. Set current-server to the backend's Velocity name to hide that server's own GUI entry. Backend clock preferences are stored per player in that backend's player data; they are not shared across separate servers and do not affect Hub. Set selector.enabled-in-server-mode to false for direct commands only.

## Configuration

See the [complete default config.yml](src/main/resources/config.yml). Existing configuration values are preserved when new defaults are added. Use `/vss reload` to reload changes; a restart is recommended when changing mode or optional plugins.

### Integrations and clock

```yaml
integrations:
  citizens: true
  decent-holograms: true

selector:
  enabled-in-server-mode: true
  give-on-join: true
  hotbar-slot: 4
  material: CLOCK
  name: '&e&lServer Selector'
  lore:
    - '&7Right-click to select a server.'
```

The hotbar slot is zero-based (4 is the fifth slot). Existing items are not overwritten. If the inventory is full, players can still use `/selector`. Only the plugin's marked selector item activates the selector; ordinary clocks do not.

### GUI

```yaml
gui:
  title: '&8Select a Server'
  rows: 3
  close:
    slot: 22
    material: BARRIER
    name: '&c&lClose'
    lore:
      - '&7Click to close.'
```

There are 9 slots per row; slots start at 0. Keep the close button in the bottom row and choose unique slots for each gamemode.

### Server destinations

The YAML keys must match the server names registered in Velocity's `[servers]` table. Add new destinations without modifying the plugin.

```yaml
servers:
  hub:
    enabled: true
  factions:
    enabled: true
    slot: 11
    material: DIAMOND_SWORD
    name: '&c&lFactions'
    lore:
      - '&7Build your faction, raid and conquer.'
      - ''
      - '&eClick to connect!'
    npc-id: -1
    hologram:
      enabled: true
      world: ''
      x: 0.0
      y: 0.0
      z: 0.0
      lines:
        - '&c&lFACTIONS'
        - '&eRight-click to play'
  skyblock:
    enabled: false
    slot: 15
    material: GRASS_BLOCK
    name: '&a&lSkyblock'
    lore:
      - '&7Build your island and rise to the top.'
      - ''
      - '&eClick to connect!'
    npc-id: -1
    hologram:
      enabled: true
      world: ''
      x: 0.0
      y: 0.0
      z: 0.0
      lines:
        - '&a&lSKYBLOCK'
        - '&eRight-click to play'
```

Factions is enabled by default. Skyblock is disabled until it has been provisioned and registered in Velocity; set `enabled: true` once ready. Disabled destinations report unavailable and cannot be selected.

### Direct command conflicts

```yaml
direct-commands:
  enabled: true
  override-existing: true
```

With the default override enabled, a bare command such as `/factions` switches servers even if another plugin uses that alias. Commands with arguments are not intercepted; use `/f` for regular faction management. Set `override-existing: false` to preserve conflicting plugin commands. Conflicting routes can also be accessed using `/valkyriaserverselector:<server>`.

### Messages

All player-facing selector messages are customizable under `messages:`. The connecting message supports the `{server}` placeholder and all messages support legacy color codes.

## Optional integrations

Neither integration is required for normal GUI or direct-command functionality. On Hub mode each is enabled by default; if missing or incompatible, the associated feature is skipped.

### Citizens

1. Install [Citizens](https://wiki.citizensnpcs.co/Downloads) on Hub.
2. Create or select a Citizens NPC and obtain its numeric ID.
3. Bind it to the destination:

   ```text
   /vss bindnpc factions 5
   ```

   Here, `5` is an example NPC ID; replace it with the actual ID.
4. Right-click the NPC to transfer to the configured server.
5. Unbind it using `/vss bindnpc factions -1`.

Avoid adding a separate transfer command directly to the same Citizens NPC.

### DecentHolograms

1. Install a compatible [DecentHolograms](https://wiki.decentholograms.eu/) build on Hub.
2. Stand at the desired horizontal position and run:

   ```text
   /vss sethologram factions
   ```

3. The display is placed 2.3 blocks above your feet. Adjust the exact world, coordinates and lines in the destination's `hologram` section.
4. Reload with `/vss reload`. Set the individual hologram's `enabled: false` or disable the entire integration to remove the managed display.

Holograms are nonpersistent in DecentHolograms itself and reconstructed from the selector's saved configuration. A blank world means no display is placed.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/serverselector`, `/selector`, `/vss` | Open the selection GUI when enabled | `valkyria.serverselector.use` |
| `/toggleselector` | Hide the Hub clock until rejoining; toggle it permanently on the current gameplay server | `valkyria.serverselector.use` |
| `/<server>` | Transfer to a configured destination | `valkyria.serverselector.use` |
| `/vss reload` | Reload configuration | `valkyria.serverselector.admin` |
| `/vss bindnpc <server> <id>` | Bind a Citizens NPC; use -1 to unbind | `valkyria.serverselector.admin` |
| `/vss sethologram <server>` | Save a hologram location from the player's position | `valkyria.serverselector.admin` |

## Permissions

| Permission | Default |
| --- | --- |
| `valkyria.serverselector.use` | Everyone |
| `valkyria.serverselector.admin` | Operators |

## Troubleshooting

- **Transfers do not work:** confirm Velocity's messaging channel is enabled, the target is online, the server key matches Velocity, and the destination is enabled. Check both console logs.
- **No clock:** confirm the clock is enabled for the mode, login clock setting, permission, inventory space and whether the player toggled it off. On gameplay servers run /toggleselector again to restore it.
- **NPC does nothing:** verify Citizens is enabled, the integration toggle is true, and the NPC's ID is bound to an enabled destination.
- **No hologram:** verify DecentHolograms is enabled, the destination and hologram are enabled, and its configured world is loaded.
- **Command conflicts:** inspect the direct-command override setting and use the namespaced command if needed.

## Building from source

Requires Java 21+ and Maven.

```bash
mvn clean package
```

Output: `target/Valkyria-ServerSelector-1.2.0.jar`.

GitHub Actions compiles every push and pull request. Successful main-branch builds publish a versioned release asset when one does not already exist, and each build also provides an Actions artifact archive.

## Verification checklist

- [ ] Open the GUI, close it, and verify items cannot be removed or inserted.
- [ ] Test server selection and direct server commands in both modes.
- [ ] Test clock removal, respawn, reload and reconnect behavior on Hub.
- [ ] On a gameplay server, hide the clock, reconnect, die, reload and restart; confirm the same player stays hidden, other players are unaffected, and /toggleselector restores it. Confirm Hub still uses the session toggle.
- [ ] Test with the optional integrations installed, missing and disabled individually.
- [ ] Verify NPC click bindings and hologram placement/removal.
- [ ] Confirm a disabled or offline target cannot be joined and that Velocity reports transfer failure appropriately.
- [ ] Confirm all backend connection restrictions and modern forwarding remain intact.
