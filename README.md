# WW2 Tactical Command (Sudden Strike 1-2 Style Isometric RTT for Android)

Complete 4-Phase LibGDX (Kotlin) Android Project built for **Termux + GitHub Actions**.

## Included Phases (1 - 4)
- **Phase 1 (Isometric Map & Native Pixel Renderer):** 48x48 Isometric battlefield (roads, railway, river bridge, village mansions), 100% Native resolution (`ScreenViewport` 1:1) with immediate `TextureFilter.Nearest` pixel sharpness, pinch-to-zoom, and drag panning.
- **Phase 2 (Units, Touch Controls & A* Pathfinding):** Infantry (Rifle, AT, Medic, Engineer), Vehicles (Scout Car, Sherman, Tiger, Howitzer, Supply/Repair Truck), Squad Box Selection, and 8-directional A* Pathfinding.
- **Phase 3 (Combat Ballistics, Directional Armor & Fog of War):** Front/Side/Rear tank armor calculations, track immobilization, object-pooled projectiles & smoke effects, and 3-state Fog of War.
- **Phase 4 (Sudden Strike 2 HUD, Active Pause, Enemy AI & Mission 1):** Bottom-left diamond isometric minimap, 3x3 command grid, Active Pause, Radio Mission Log, and playable scenario (*Operation Crossroads*).

## Using Custom Mythryl Studio / Tiny Warfare Sprites
Drop PNG files into `assets/sprites/` (e.g. `allies_medium_tank.png`, `axis_heavy_tank.png`, `mansion.png`, `tile_grass.png`) and push to GitHub. If not provided, built-in crisp pixel art is generated automatically.
