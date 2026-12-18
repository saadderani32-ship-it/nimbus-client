# Nimbus Client v1.5.0 (test build source)

Fabric for Minecraft Java **1.21.11** / Java 21. The previous Nimbus settings in `config/nimbus.json` remain supported. The enabled module list, glass opacity and kelp threshold controls use updated names/defaults so old restrictive settings do not hide these changes.

## Build and install

This is the source project, **not a compiled mod**. It is ready to try with the existing GitHub Actions workflow. Extract the ZIP, upload its contents to the root of the existing `nimbus-client` repository (including `src` and `build.gradle` / `gradle.properties`), and replace the matching files. Keep the existing `.github/workflows/build.yml`, or upload the one included here if missing.

After committing, open **Actions → build → latest run → Artifacts → nimbus-client**. Extract that artifact and put the compiled `nimbus-client-1.5.0.jar` (not a sources JAR or the ZIP) in Minecraft's mods folder, replacing any older Nimbus jar. Launch with Fabric Loader 0.18.4 and Fabric API 0.141.3+1.21.11.

Right Shift opens/closes the GUI by default. Click a module's name to select it, right-click the name or click the status dot to toggle it. Click the key button beside each module to assign a keyboard hotkey. Right-click the key button to clear it. The Settings tab contains the Menu Hotkey and the existing glass/theme controls. All bindings use Minecraft's Controls and persist in options.txt; settings auto-save on menu close.

## v1.5.0 changes

### Freecam (updated)

The independent camera can travel through solid blocks without moving the physical player. The renderer is asked to use spectator-style terrain visibility when the camera is in blocks; mouse look now controls the camera rather than rotating the physical player. Adjustable 1–40 blocks/sec speed, configured movement keys, jump/sneak up/down, sprint boost, and gravity on the body are retained. Turn Freecam off to mine or interact. This is a detached camera, not a switch to spectator gamemode. Only already-loaded world data can render.

**World authorization:** world-inspection features (including prior finder and player ESP modules, the new ESP/radar and Freecam/No Fog/fast-break options) only activate while this Minecraft instance hosts the world, including local single-player and a LAN world hosted by you. They automatically deactivate on world exit or death and are session-only; settings are still saved. The GUI explicitly identifies the local-world restriction. This version does not add authorization for separately hosted multiplayer servers; that needs a server-specific integration. Normal self HUD, settings, camera FOV, region map and skin options retain their usual scope. This supersedes the narrower single-player rule described under v1.4.

### Menu and modules

- Five categories: Base Finder, Render, Player, Camera & Utilities, Settings; clickable category tabs and live case-insensitive search by module name/description. Nimbus keeps its own glass theme. Individual module hotkeys, descriptions and animated switches remain.
- Storage ESP (formerly Storage Finder) and Spawner ESP retain their original config IDs. Chest ESP, Shulker ESP, Block ESP, Portal ESP have individual target toggles, colors, outlines and tracers; avoid enabling overlapping finder targets simultaneously to limit duplicate draws. Sus Chunk Finder is retained.
- Stash Finder scans loaded chunks at or below the configurable Y level (deepslate layer by default) for buried chests and trapped chests. "Chests To Find" caps the results; each find posts its exact X/Y/Z to chat (optionally the action bar) with an optional outline highlight. Only already-loaded chunks are inspected, and the module is limited to worlds you host.
- Base Waypoints saves manually marked XYZ positions separately in the current locally hosted world's nimbus-waypoints.json, separated by dimension; shows nearest markers, directions and distance. Coordinate HUD shows position/dimension.
- Entity ESP, Item ESP, Tracers, Nametags and Distance Display have range, marker cap, color and opacity. Nametags and distances use ordinary player line of sight, and render modules are gated to the local host. No server data requests.
- Player Radar is a north-up display of nearby loaded players in the local host's world. Armor HUD and Equipment Display show your own equipment and durability. Direction Indicators shows camera heading and pitch.
- Fullbright sets the maximum **vanilla brightness** while active (not a custom lightmap). No Fog uses the visual no-fog mode. Custom Camera changes the vanilla FOV. Fast Break only reduces the Creative mode block-break delay in locally hosted worlds; no survival mining speed bypass.
- Config Manager has three slots for module settings and permitted persistent state. Session-only inspection modules must be manually enabled after loading or joining a new world. Keybinds continue to use Minecraft's options.txt, independently of presets.

## v1.4.0 changes

- **Settings tab:** choose Menu Hotkey and press a keyboard key. Escape cancels capture. Right-click the menu hotkey row to restore Right Shift. The menu cannot be unbound; a binding already used by a Minecraft/Nimbus control is rejected with an explanation. The existing Interface settings are retained.
- **Module keybinds:** click the compact button next to a module, or Module Hotkey in its settings pane. Press a key to assign; Escape cancels, Backspace or right-click clears. Key labels show the assigned key. Hotkeys only toggle while the game is in focus and no GUI is open. Bindings remain available in Minecraft's usual Options > Controls.
- **Freecam:** under Client. Works in any world, single-player or multiplayer. Camera motion uses your configured forward/back/left/right/jump/sneak controls; sprint doubles selected speed (1–40 blocks/sec). The camera position is independent of player movement and can pass through blocks. Mouse look shares the player's orientation; player gravity and physics are not altered. The player keeps falling if airborne. Mining/attack/use are blocked while detached, so switch Freecam off before interacting. It does not fetch additional chunks, and terrain visibility depends on Minecraft rendering loaded chunks. Automatically disables when leaving the world or dying; never starts automatically after restarting. A HUD status indicator shows when it is active.
- **Sidebar:** individual key buttons, independent status dots, and scrollable module list for smaller displays.

## v1.3.0 changes

- **Full-height Block ESP:** Full Height is enabled by default for Storage Finder and Spawner Finder. Range now measures horizontal distance, so every loaded section from the dimension's minimum to maximum build height is eligible even if it is hundreds of blocks above or below you. The incremental block-state scan recognizes all existing storage/spawner types, not just block entities. No unloaded chunks or information not sent to the client can be detected.
- **Sus Chunk Finder:** Storage Detection counts storage blocks across all loaded vertical sections (chests including both halves, barrels, shulker boxes, ender chests, droppers, dispensers and hoppers). The minimum is one by default and can be increased to reduce false positives. Color-coded translucent 16x16 evidence volumes show storage counts per occupied section and the total within that chunk. Toggle Chunk Labels, Volume Fill Opacity, Highlight Opacity and Chunk Style. Labels are shown for through-wall highlights and are projected in front of the camera; overlapping/far-off-screen labels are omitted for readability. Storage counts are counts of blocks, not unique inventories or item quantities.
- **Full-height dugouts:** scan from the dimension ceiling to the bottom, detecting broad covered air pockets with flat floors. Dugout Scan Height can restrict the heuristic to below Y=0 instead; nearby natural caves and structures may still trigger it.
- **Player ESP:** new togglable module under Finders. Highlights the bounding boxes of other loaded players with configurable outlines, optional fill and optional crosshair/feet tracers (on by default), color, opacity, distance and through-wall setting. It cannot reveal players not loaded or sent by the server. Use only in your own or permitted worlds.

## v1.2.0 changes

- **HUD:** live enabled-module list, rendered after the vanilla HUD with separate background and text strata. The updated `Enabled Module List` setting defaults on. The logo stays above the right-aligned list; module color, shadow, size, background and opacity remain customizable.
- **Storage Finder (Block ESP):** chests and other storage highlights retained; droppers, dispensers, levers, pistons and sticky pistons use a new incremental block-state scan, in addition to the existing block-entity path. Each has a toggle and individual color. If Dispensers was previously switched off, enable it in the Targets group.
- **Kelp detection:** checks each column instead of a single biome point. Counts continuous KELP / KELP_PLANT blocks across section boundaries. Defaults to 10 blocks and one tall column, with optional Ocean Biomes Only. Configurable chat and action-bar alerts, coordinates, reasons and more visible chunk frames. Natural kelp can trigger hits.
- **Deep Dugouts:** detects broad flats of at least 6x6 supported deep floor with at least 3 blocks of continuous air above, below Y=0. Width/height are adjustable, and dugout highlights have a separate color. This is a geometric heuristic within loaded chunks, not proof of player activity; natural caves may also match and cross-chunk excavations may be missed.
- **ClickGUI:** single rounded glass surface, translucent navigation, more readable settings and genuine vanilla menu blur. Settings > Blur Background and Glass Opacity control the effect. Actual blur strength follows Minecraft's menu-blur setting.

## Other modules

- **HUD**: large customizable Nimbus logo on the top right, active module list below it; independent color, scale and background settings.
- **Region Map**: top-left 9×9 coordinate-only grid, current shard and marker, and configurable border-distance warnings. This is a static map based on the publicly listed 50,000-block shard layout at https://donutmarket.cc/shards, not a live server feed. The grid runs from -225,000 inclusive to +225,000 exclusive on X and Z. See also https://donut.auction/regions. Shard 5 is labeled NA East in the source map. To label other shards, add verified hosting assignments to `config/nimbus-regions.properties` (see example), then toggle Region Map off/on. No live maintenance or ping estimates are provided. Map shows only in the Overworld.
- **Skin Changer**: click Skin Changer, drag one or multiple standard 64×64 Minecraft PNG skins into the menu, or copy them to the skin folder via Open Skin Folder and Refresh. Browse with arrows and use Included/Excluded to choose your rotation pool. Set Single/Sequential/Random with interval 5 seconds by default. Skin face preview and classic/slim choice. Changes are local visual changes, not account changes; turning off restores the original skin.
- **Sus Chunk Finder**: configurable ocean-kelp height and tall-column count, mature amethyst count, and constructed-block thresholds, chunk border highlights, coordinates and reasons. This is a heuristic, not confirmation of a player base. Natural generation and ordinary structures can trigger alerts.

## Existing modules

Storage Finder and Spawner Finder retain their settings. The rendering patch uses camera-relative coordinates before float conversion, two tracer ribbons, non-culling pipelines and no depth writes. Loaded-chunk checks and safer config handling were also added.

## Testing status

The JDK syntax parser accepted all 53 Java sources; all mod resource JSON parses; 16 standalone chunk-heuristic/region-grid checks and 12 Freecam movement/look math checks passed (see tests/). Full Gradle compilation and Minecraft runtime validation are still required: Gradle and dependencies are unavailable in the packaging environment. In-game camera positioning, movement, rendering, keybind event handling, projection and tracer behavior have not been validated.

New v1.5.0 test in a local single-player or hosted LAN world: rebind the menu, close and reopen with the new key, assign and clear a module key, reject a duplicate key, restart and verify both settings persist. Enable Freecam while airborne, verify the physical player falls while the camera moves, test all movement keys and speed slider, verify interaction stops during Freecam, then disable it and resume normal controls. Check that camera mouse look does not turn the player, aim through solid ground and emerge into another air pocket, verify terrain visibility, check automatic deactivation on death or world exit and verify it cannot enable when connected remotely. Test category tabs, search, new module keybinds, waypoint save/reload, preset save/load and new HUDs; Fast Break only in Creative.

Prior-feature test in your own world: open the GUI, toggle HUD/Region Map, move across a region border, import two skins and test rotation, place test storage blocks/spawners, enable their tracers, place a single tall kelp column spanning a section boundary, test a 6x6x3 dugout below Y=0, check lever and piston highlighting, place containers at high and low Y within the same loaded chunk range, test storage section labels and counts, test the new Player ESP with a consenting player in a private world, verify menu blur, change worlds, disable modules and restart. Only use finder functionality in worlds/servers where it is allowed.

Do not assume the tracer patch has resolved all rendering issues until it is tested in game, especially with Sodium/Iris.
