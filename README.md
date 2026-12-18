# Nimbus Client v1.1.0 (test build source)

Fabric for Minecraft Java **1.21.11** / Java 21. The previous Nimbus settings in `config/nimbus.json` are still supported.

## Build and install

This is the source project, **not a compiled mod**. It is ready to try with the existing GitHub Actions workflow. Extract the ZIP, upload its contents to the root of the existing `nimbus-client` repository (including `src` and `build.gradle` / `gradle.properties`), and replace the matching files. Keep the existing `.github/workflows/build.yml`, or upload the one included here if missing.

After committing, open **Actions → build → latest run → Artifacts → nimbus-client**. Extract that artifact and put the compiled `nimbus-client-1.1.0.jar` (not a sources JAR or the ZIP) in Minecraft's mods folder, replacing v1.0.0. Launch with Fabric Loader 0.18.4 and Fabric API 0.141.3+1.21.11.

Right Shift opens/closes the GUI. Click a module's row to select it; right-click or click its status dot to toggle it. The settings header has its own on/off switch, and settings auto-save on closing the menu.

## New modules

- **HUD**: large customizable Nimbus logo on the top right, active module list below it; independent color, scale and background settings.
- **Region Map**: top-left 9×9 coordinate-only grid, current shard and marker, and configurable border-distance warnings. This is a static map based on the publicly listed 50,000-block shard layout at https://donutmarket.cc/shards, not a live server feed. The grid runs from -225,000 inclusive to +225,000 exclusive on X and Z. See also https://donut.auction/regions. Shard 5 is labeled NA East in the source map. To label other shards, add verified hosting assignments to `config/nimbus-regions.properties` (see example), then toggle Region Map off/on. No live maintenance or ping estimates are provided. Map shows only in the Overworld.
- **Skin Changer**: click Skin Changer, drag one or multiple standard 64×64 Minecraft PNG skins into the menu, or copy them to the skin folder via Open Skin Folder and Refresh. Browse with arrows and use Included/Excluded to choose your rotation pool. Set Single/Sequential/Random with interval 5 seconds by default. Skin face preview and classic/slim choice. Changes are local visual changes, not account changes; turning off restores the original skin.
- **Sus Chunk Finder**: configurable ocean-kelp height and tall-column count, mature amethyst count, and constructed-block thresholds, chunk border highlights, coordinates and reasons. This is a heuristic, not confirmation of a player base. Natural generation and ordinary structures can trigger alerts.

## Existing modules

Storage Finder and Spawner Finder retain their settings. The rendering patch uses camera-relative coordinates before float conversion, two tracer ribbons, non-culling pipelines and no depth writes. Loaded-chunk checks and safer config handling were also added.

## Testing status

The JDK syntax parser accepted all Java sources; all mod resource JSON parses; the standalone region grid passed boundary and uniqueness checks. Full Gradle compilation and Minecraft runtime validation are still required: dependencies were inaccessible in the packaging environment.

Suggested test in your own world: open the GUI, toggle HUD/Region Map, move across a region border, import two skins and test rotation, place test storage blocks/spawners, enable their tracers, scan a test kelp/amethyst chunk, change worlds, disable modules and restart. Only use finder functionality in worlds/servers where it is allowed.

Do not assume the tracer patch has resolved all rendering issues until it is tested in game, especially with Sodium/Iris.
