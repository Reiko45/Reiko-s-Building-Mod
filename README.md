# Reiko's Building Mod

NeoForge mod for Minecraft 1.21.1. Houses go up in the order real ones do, and every layer of a wall lives inside one block space, so bare studs, insulation and finished rooms can all be seen as you build.

## Building order

| Step | What to do |
| --- | --- |
| Foundation | Place Concrete Forms, add Rebar (optional), pour Ready-Mix, wait one minute, strip the form with a Pry Bar. Coat below-grade concrete with Damp-Proofing. |
| Framing | Place stud walls, partitions, corners, floor joists and rafters. Walls face you when placed, so frame them from outside. |
| Shell | OSB, then house wrap, then siding, brick, stone or stucco. |
| Insulation | Fiberglass, mineral wool or spray foam, while one side of the wall is still open. |
| Interior | Drywall, then joint compound, then paint, wallpaper, tile or wood. |
| Floors and ceilings | On joists: subfloor then flooring on top, drywall then a ceiling finish underneath. |
| Roof | Place rafters like stairs, one step up per row. They form a true 45° slope. On them: OSB, then underlayment, then shingles, metal, tile, slate or shakes. |
| Soffit | On the underside of rafters, for the eaves and under the gable ends: White Vented Soffit, Wood Soffit or Beadboard. |

## Tools

- **Pry Bar** takes the outermost layer off and returns the material.
- **Framing Hammer** turns a frame a quarter turn, keeping its layers.
- **Inspection Meter** lists the layers and total R-value of a wall, floor or roof.

## Roof shapes

Roofs work out their shape from the blocks around them:

- **Ridge:** two slopes that meet at the same height get ridge caps. If the house is an odd number of blocks deep, add one more row of rafters along the middle. It turns into a peak by itself.
- **Hips and valleys:** form at corners, as they do with stairs. A side wing that runs into a larger roof gets valleys on both sides.
- **Eaves and gable ends:** free edges get fascia and trim boards. A wall below a roof runs up to the slope.

Worlds from before 0.4.0 need no changes. Their stepped roofs load as slopes.

## Development

- `./gradlew runClient` starts the game with the mod; `./gradlew build` puts the jar in `build/libs`. Needs Java 21.
- Textures, models, recipes, loot tables, tags and names are generated. Edit `tools/generate_assets.py` and run `python3 tools/generate_assets.py` instead of editing the JSON or PNG files. It needs numpy and Pillow. `tools/textures.py` paints the block textures and `tools/relief.py` shapes the parts that stand out, such as laps, stones and shingles.
- Models with `"loader": "reikosbuilding:relief"` light the edges of raised parts from the open side of the wall. Walls covered on both sides leave out their framing, which keeps finished houses cheap to draw.
- Roof blocks save nothing but their state as stairs, their covering and their soffit. `RoofShape` works out the slopes from the neighbours for both the game and the renderer. `RoofLook` decides which edges, boards and caps show, and `RoofMesher` builds the quads. The coverings are drawn flat in `tools/relief.py` and laid on the slopes from `models/block/roof.json`.
