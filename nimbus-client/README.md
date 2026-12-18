# Nimbus Client (Fabric, Minecraft 1.21.11)

Client-side Fabric mod with a ClickGUI and two modules.

- **Right Shift** opens the ClickGUI (rebindable in Options > Controls > Nimbus Client).
- Every module also has an unbound toggle key in the same Controls category.
- Settings are saved to `config/nimbus.json` when the GUI closes and when the game exits.

## Modules

**Storage Finder** - chests, trapped chests, ender chests, barrels, shulker boxes, droppers, dispensers, hoppers (each toggleable).
**Spawner Finder** - spawners and trial spawners, plus optional chat alerts with coordinates.

Both share the same settings:

| Group | Settings |
|---|---|
| Appearance | Render Mode (Outline / Fill / Both), Box Shape (Exact / Full Block), Outline Style (Solid / Corners), Corner Length, Merge Double Chests |
| Opacity | Outline Opacity, Fill Opacity |
| Outline | Outline Width, Scale With Distance |
| Color | Color Mode (Per Type / Single / Rainbow / Distance), color pickers, Rainbow Speed |
| Visibility | Through Walls, Range, Distance Fade |
| Animation | Pulse, Pulse Speed |
| Tracers | Tracers, Origin (Crosshair / Feet), Opacity, Width |
| Scanning | Scan Interval |

The **Interface** module (Client tab) controls the GUI accent color, rainbow accent, corner radius, window opacity and animation speed.

## Build

The Gradle wrapper jar is not included. With Gradle 9.x installed:

```
gradle wrapper --gradle-version 9.2.1
./gradlew build
```

The mod is `build/libs/nimbus-client-1.0.0.jar` (not the `-sources` jar). Drop it into `mods/` together with Fabric API. To test in a dev client: `./gradlew runClient`.

Or open the folder in IntelliJ IDEA and let it import the Gradle project.

## Notes

- Mojang official mappings are used because Fabric's 1.21.11 rendering docs are written against them. Requires Java 21.
- Outlines are drawn as thin cuboids rather than GL lines, because line width became a per-vertex attribute in 1.21.11. That also makes "Outline Width" a plain world-space value.
- Through-walls drawing uses a custom `RenderPipeline` with `DepthTestFunction.NO_DEPTH_TEST`.
- Many servers prohibit client-side ESP. Check the rules of any server before using this.

## If the build fails

This was written against the 1.21.11 APIs without being compiled. The most likely places for a name to be off by one are:

- `render/Batch.java` and `render/Pipelines.java` - blaze3d buffer / pipeline calls
- `render/EspRenderer.java` - `WorldRenderEvents.BEFORE_TRANSLUCENT`, `context.worldState().cameraRenderState.pos`
- `gui/ClickGuiScreen.java` - `MouseButtonEvent` / `KeyEvent` method signatures (`net.minecraft.client.input`)
- `module/TargetType.java` - block entity class names
