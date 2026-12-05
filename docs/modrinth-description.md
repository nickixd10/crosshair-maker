# Crosshair Maker

**Design your own crosshair in game.** Build it from shapes, draw it pixel by pixel, or pick one of 16 presets. Client-side: works on every server.

## Features
- **Shape editor**: arms (up/down/left/right), length, gap, thickness, straight or diagonal (X) arms, center dot, circle and outline
- **Pixel art editor**: draw any crosshair on a 15 × 15 grid, with mirror painting
- **25 presets**: Vanilla, Classic, Dot, Competitive, Thin Cross, Bold Plus, T Shape, X Cross, Circle Dot, Scope, Ring, Chevron, Brackets, Heart, Diamond, Sparkle, Crossroads, Sniper, Circle X, Micro Dot, Target, Square, Triangle, Dashed, Arrow
- **Your own crosshairs**: drop .png images in `config/crosshairmaker/crosshairs/`, or save your designs as new tiles
- **Colors**: RGB and opacity sliders, swatches and hex codes for the crosshair, outline, aim color and hit marker
- **Aim color**: the crosshair changes color while you aim at a mob or player
- **Hit marker** when you hit something
- **Dynamic gap**: the arms spread while you move or jump
- **Size**: make it smaller or bigger, from 25% to 400%
- **Share codes**: copy your crosshair as text and paste a friend's
- Live preview with different backgrounds
- Keeps vanilla behavior: hidden in third person and spectator mode, the F3 crosshair and the attack indicator still work

## How to use
Type **`/crosshair`** (or `/cm`) to open the editor, or use the Configure button in Mod Menu.

Commands: `/crosshair size <percent>`, `/crosshair save`, `/crosshair folder`, `/crosshair preset <name>`, `/crosshair presets`, `/crosshair toggle`, `/crosshair export`, `/crosshair import [code]`, `/crosshair reset`, `/crosshair help`.

## Requirements
Fabric Loader + Fabric API. Mod Menu is optional.

## Open source
MIT license. Source code and issue tracker on GitHub.
