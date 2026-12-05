# Crosshair Maker

A Fabric mod to **design your own crosshair in game**: shapes, colors, outline, a pixel art editor,
16 presets, aim color, hit marker and share codes. Client-side, works on every server.

![Presets](docs/screenshots/presets.png)

## Features
- **Shape editor**: up/down/left/right arms, length, gap, thickness, straight or diagonal (X) arms, center dot, circle and outline
- **Pixel art editor**: draw any crosshair on a 15 × 15 grid, with mirror painting
- **16 presets**: Vanilla, Classic, Dot, Competitive, Thin Cross, Bold Plus, T Shape, X Cross, Circle Dot, Scope, Ring, Chevron, Brackets, Heart, Diamond, Sparkle
- **Colors**: RGB and opacity sliders, swatches and hex codes for the crosshair, outline, aim color and hit marker
- **Aim color**: the crosshair changes color while you aim at a mob or player
- **Hit marker** when you hit something
- **Dynamic gap**: the arms spread while you move or jump
- **Size**: follows your GUI scale, or a fixed size in screen pixels
- **Share codes**: copy your crosshair as text and paste a friend's
- Keeps vanilla behavior: hidden in third person and spectator mode, the F3 crosshair and the attack indicator still work

## Screenshots
| Presets | Shape | Colors |
|---|---|---|
| ![](docs/screenshots/editor-presets.png) | ![](docs/screenshots/editor-shape.png) | ![](docs/screenshots/editor-colors.png) |

| Pixel art | Extras | In game |
|---|---|---|
| ![](docs/screenshots/editor-pixels.png) | ![](docs/screenshots/editor-extras.png) | ![](docs/screenshots/in-game.png) |

## How to use
Type **`/crosshair`** (or `/cm`) to open the editor, or use the Configure button in Mod Menu.

| Command | What it does |
|---|---|
| `/crosshair` | open the editor |
| `/crosshair preset <name>` | use a preset (`/crosshair presets` lists them) |
| `/crosshair toggle` | switch between your crosshair and vanilla |
| `/crosshair export` | copy a share code to the clipboard |
| `/crosshair import [code]` | load a share code (or the one in the clipboard) |
| `/crosshair reset` / `reload` | back to default / reload the config file |

Settings are saved in `config/crosshairmaker.json`.

## Versions
Minecraft 1.20.1, 1.20.4, 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2 and 26.3
(one jar per version, see [Releases](https://github.com/nickixd10/crosshair-maker/releases)).

## Requirements
Fabric Loader and Fabric API. Mod Menu is optional.

## Building
Install JDK 25 and run `./gradlew build`. The jars end up in `build/libs/`.
Code shared by every version is in `src/main`, code shared by a group of versions in `variants/`,
and code for one version in `versions/<minecraft version>/`.

## License
MIT, see [LICENSE](LICENSE).
