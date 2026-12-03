# Asterra 0.2 · Tectonic Planet

## Play on Windows

1. Create a fresh Minecraft Java 1.21.1 profile with NeoForge 21.1.268. In the vanilla launcher use the [NeoForge installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-installer.jar), select Install client, then select that installation in the launcher. Java 21 is required. A dedicated game directory keeps your old prototype available separately.
2. Open that profile's game directory. Put the supplied mods/asterra-0.2.0.jar and these three downloads in its mods folder:
   * [Realistic Tectonics 0.1.4 for NeoForge 1.21.1](https://www.curseforge.com/minecraft/mc-mods/realistic-tectonics/files/9676490)
   * [Immersive Portals 6.0.7 for NeoForge](https://modrinth.com/mod/immersive-portals-neoforge/version/HbBv6YVB)
   * [Cloth Config 15.0.140 for NeoForge](https://modrinth.com/mod/cloth-config/version/izKINKFg)
3. Copy saves/Asterra-Seed42 from this kit into that profile's saves folder. Launch Minecraft and open Asterra Seed 42 in Singleplayer. For another planet choose Create New World, enable commands, select **Tectonic Planet** under World Type and enter a seed. First launch runs the geological simulation. Existing 0.1 saves use a different generator. Start a fresh world for this version.
4. Press M for Realistic Tectonics' in-game map. Scroll to zoom, G cycles layers, C centers on you, R replays continental drift. Run /asterra atlas in the Overworld to export your own interactive globe into the current save as asterra-globe.html. On a dedicated server the command requires operator permission and the file is on the server. Download and open it locally.
5. Drag the globe, change layers, or switch to Flat atlas for the entire surface at once. Click for latitude, longitude, Overworld X/Z and the model's geological province. Coordinates refer to the macro-scale survey; one simulation cell covers 32×32 blocks at default zoom, and local relief can vary within it. The standalone seed-42 HTML also works before installing Minecraft.

## What drives the terrain

Realistic Tectonics owns the Overworld generator, biome source, simulation and geology. Asterra reads that same model to export terrain relief, final plates and geological provinces. The export embeds its textures inside the HTML and needs no explored chunks or internet. Immersive Portals supplies the portals requested by Realistic Tectonics. All three dependencies are installed from the publishers. The Asterra 0.1 terrain functions and world preset have been superseded.

## Projection and movement

The simulation's rectangular grid is uniform in longitude and sine of latitude. The exporter takes the seed-specific map origin from Terrain.mapPosition(0,0). For normalized north-to-south row v, latitude is asin(1−2v). On the globe we invert the orthographic view into a surface location, then use that location to sample the same array as the flat atlas. Sampling wraps at the longitude seam. Latitude ends at the poles. This preserves the location of coasts and plate boundaries across both views. It cannot recover geological detail finer than the original grid.

In the playable world, blocks and chunks remain square. East–west movement wraps using the upstream portal integration. Upstream limits travel at the poles. The example's circumference is 32,768 blocks. A practical manual test in Creative is /tp @s 16370 300 0 followed by flying east, watching X change to around −16384 while Z stays near zero. Fly west to return.

Minecraft's Terra++ has precedent for projecting planetary terrain into blocks using a modified Airocean/Dymaxion layout. An unfolded icosahedron reduces some geographic distortion but introduces cuts which require explicit face transitions. A cubed sphere is another candidate for a future playable globe: six square patches map to six cube faces, each with four edge neighbors. Crossing a face edge can require a coordinate swap, reversal and heading rotation. It would also require agreement across the terrain sampler, chunk streaming, entities, structures and player camera. Simply connecting the northernmost row to the southernmost makes adjacent regions of opposite latitude and creates a torus. Crossing a physical pole instead returns down the same hemisphere on a meridian 180 degrees away. Even that point-travel rule cannot make a whole row of square chunks converge to one point.

* [Realistic Tectonics release](https://www.curseforge.com/minecraft/mc-mods/realistic-tectonics/files/9676490)
* [Terra++ Minecraft projection implementation](https://github.com/BuildTheEarth/terraplusplus)
* [PROJ cylindrical equal area](https://proj.org/en/stable/operations/projections/cea.html)
* [PROJ Airocean](https://proj.org/en/stable/operations/projections/airocean.html)

## Edit and rebuild

The source folder holds the complete Asterra add-on. With a Java 21 JDK and Python 3 installed, install a NeoForge 21.1.268 dedicated server into a development folder using the installer above (Install server). Run the following from source, substituting your actual paths. The script compiles against the server's libraries and your separately downloaded geological mod.

    python build.py "C:\Minecraft\NeoForgeServer" "C:\Minecraft\mods\realtectonics.jar"

Replace the Asterra JAR in your test profile with the result while Minecraft is closed. The Java adapter is src/asterra/Atlas.java and the browser viewer is res/asterra/globe.html.
