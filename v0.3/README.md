# Asterra 0.3.1

## Install over 0.3

Close Minecraft. Open the mods folder in the game directory of your working Asterra 0.3 installation. Move asterra-0.3.0.jar out of that folder, then copy mods/asterra-0.3.1.jar from this ZIP into it. For multiplayer, replace the add-on on the server and each client. Open your existing Asterra Globe save. This patch uses the existing terrain and six-face layout. Minecraft Java 1.21.1, Java 21, NeoForge 21.1.268 and the 0.3 dependencies are required.

## Use the planet map

Press M on a globe face. The marker shows your position and its white tail extends in the direction you are looking. The map wraps horizontally. It covers both polar caps and all six faces. Walk across the poles as before. Longitude changes by half a turn when following a meridian straight over a pole.

Press C to center on yourself and zoom to local terrain. Scroll around the pointer to zoom, drag to pan, G to cycle survey layers, R to see continental drift, and Shift-click to start a distance measurement. For map travel, enable commands or use an operator account and right-click the desired point. You can keep moving while the destination loads. A message confirms arrival. Over water the destination is at the water surface.

The continental overview uses the formation grid. At 8× and closer the Terrain layer samples the same projected columns used to generate local terrain. Individual pixels cover multiple blocks at most zooms. The map depicts natural terrain. Structures, player builds and subsequent block changes are outside its scope.

On the supplied seed-42 world, try the river near the prime/south boundary with this command, then open M and press C. Follow the narrow channel over the edge. The marker stays on the same continental map on both sides.

    /execute in asterra:prime run tp @s -2952 96 4084 0 25

## Capture slow loading in singleplayer

1. Open your normal save with your usual graphics and Distant Horizons settings. Let spawn finish loading. Enable commands for the session if needed.
2. Run the following command and travel normally into unexplored terrain for one minute. Keep the map closed during this test.

       /asterra profile start 60

3. Wait for the saved-profile message. For a shorter capture use /asterra profile stop. Look in saves/<your world>/asterra-profiles under the instance game directory. Each run produces a small TXT and matching JFR. The TXT includes new and existing chunk loads, timed generator stages, server ticks, local frame intervals, mod versions, DH configuration values and sampled Java methods. The JFR contains stacks, allocations and other JVM events for deeper analysis. A dedicated server records its own JVM and chunk timings. Client frame intervals are available in singleplayer.
4. For a first diagnosis send the TXT along with your CPU, GPU, vanilla render and simulation distances, and what looked slow (nearby chunks, distant terrain, or frame stutter). Keep the JFR if we need stack-level attribution.
5. For a controlled comparison, duplicate the same save **before** exploring the test route. Use one copy per run with the same route, travel speed and settings. In the second copy's session turn off DH distant generation (generatorPlan = "DISABLED" in config/DistantHorizons.toml with the game closed). Keep render and simulation distance fixed. Restore the original config afterward. A second pass over already explored terrain instead answers how much faster warm loading feels.

Read p95 as the upper edge of the timing bucket containing the 95th percentile. Generation tasks can overlap across threads. Compare stages between runs. A high server-tick p95 with slow fresh generation suggests a different investigation than long client frame intervals with consistently short server ticks. The sampled method table identifies candidates. Inspect call stacks in the JFR to determine which mod invoked shared Minecraft or Java code. Java Flight Recorder documentation: https://docs.oracle.com/en/java/javase/21/jfapi/flight-recorder-api-programmers-guide.pdf

## Rebuild

With a Java 21 JDK on PATH and Python 3, run from the source folder:

    python build.py "C:/Games/NeoForgeServer" "C:/Games/Asterra03/mods/rt.jar" "C:/Games/Asterra03/mods/immersive_portals-6.0.7-all.jar" --client "C:/Users/YOU/AppData/Roaming/.minecraft"

Supply the actual Realistic Tectonics JAR filename. Both the installed dedicated server and the launcher client must have their NeoForge 21.1.268 libraries. Add --survey "path/to/realtectonics/planet.bin" using the supplied 0.3 seed-42 save to run the geographic, river and geology fixtures.
