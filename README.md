# Valkyria-ServerSelector

A standalone Paper Hub plugin for a Velocity network. Citizens and DecentHolograms are independently optional and enabled by default; neither is necessary for the clock or GUI.

## Build and install

Build with Java 21+ and Maven: `mvn clean package`. The jar is `target/Valkyria-ServerSelector-1.1.0.jar`. The API compile target is Paper 1.21.11; verify on your 26.3 server before deployment. Install on Hub and optionally on backend Paper servers; never on Velocity. Velocity must have `bungee-plugin-message-channel = true` (under `[advanced]`), which provides the standard server transfer channel independently of modern forwarding. Keep modern forwarding enabled.

## Network modes

Set `mode: hub` on Hub (default) for the clock, GUI, optional NPCs and optional holograms. Set `mode: server` on Factions, Skyblock or another gameplay server to disable all selector items, GUI and decorations while keeping direct commands.

- `/toggleselector` removes all marked selector clocks until the player leaves and rejoins Hub; `/selector` remains available.
- Every configured server name becomes a direct command, for example `/factions`, `/skyblock` or (in server mode) `/hub`. Disabled destinations report unavailable. Commands work through the same Velocity transfer channel as the menu.
- `direct-commands.enabled` toggles these aliases. By default `direct-commands.override-existing: true` intercepts exactly the bare command even if another plugin owns that alias; invocations with arguments are not intercepted. Set false to preserve other plugins' commands; conflicts can be reached via the namespaced command `/valkyriaserverselector:<server>`. For Factions management, use its usual `/f`.
- Existing config files receive missing defaults on startup/reload without overwriting existing configured values. Restart after changing dependencies or mode for the cleanest command registration.

## Setup

- Right-click the marked clock or use `/selector` to open the menu. The clock is given on join if there is space; an existing hotbar item is never overwritten. The default preferred slot is 4 (the fifth hotbar slot).
- Factions is enabled by default. Enable Skyblock in config only after registering it in Velocity. The destination keys must match Velocity's names; Hub and lobby are excluded from Hub mode.
- All names, descriptions, materials, GUI slots, title, rows, close button and messages can be configured using legacy `&` color codes.
- Optional Citizens: create an NPC with Citizens, retrieve its numeric ID and run `/vss bindnpc factions <id>`. Right-clicking this NPC sends the player to Factions. Use `-1` to unbind it. Do not add a second transfer command through Citizens.
- Optional DecentHolograms: stand where the text should be centered horizontally and run `/vss sethologram factions`. The hologram is placed 2.3 blocks above your feet; adjust coordinates and text in the config. Managed holograms are nonpersistent within DecentHolograms so disabling the integration or restarting cleanly removes them; their placements persist in this plugin's config.
- Run `/vss reload` after editing configuration. If either dependency is missing, disabled or API incompatible, its integration is skipped and the core selector remains available.

## Permissions

- `valkyria.serverselector.use` — default true.
- `valkyria.serverselector.admin` — default OP.

## Testing checklist

- Verify clock opens GUI and close button works.
- Verify /toggleselector removes the marked clock, respawning/reloading does not return it, and rejoining does.
- Verify direct commands in Hub and server modes, including disabled destinations and conflict settings.
- Verify server mode does not give clocks or activate NPC/hologram integrations.
- Verify no inventory items can be taken or inserted while the selector is open.
- Verify clicking Factions transfers through Velocity and that an offline Factions server returns Velocity's normal connection error.
- Test with both optional plugins missing, both installed, and each toggle disabled.
- Verify right-clicking the bound NPC transfers and clicking an unrelated NPC does not.
- Verify hologram appears at the configured location and disappears on disabling the integration/reloading.
- Verify no changes to the proxy's authentication or backend forwarding; only enable the existing messaging channel if necessary.
