# 0.3.1 verification

- Rebuilt the distributed source with Java 21. Both builds produced identical class and resource contents.
- The survey fixture recovered the exact source face and block from 1,014 geographic round trips. It also checked both poles, the date line, 24 directed edges and eight river-edge sample pairs.
- Opened the seed-42 river on a graphical NeoForge client. At 16× the red marker falls on the narrow blue channel. See Seed42-river-map.jpg.
- Used right-click map travel on an existing 0.3 dedicated save, from the prime face to east. The server recorded X 3347.5, Y 63, Z 537.5 for the selected location at latitude −5.800°, longitude 129.255°. Separately, walked from prime X 4093.5 into east X −4080.33 at Y 210, Z 50.5.
- In singleplayer, opened a copy of the distributed 0.3 demo save, centered the map, and right-clicked to travel within north and from north to east. The client confirmed the second arrival at latitude 19.256°, longitude 105.798°.
- A 30-second singleplayer profile recorded 133 new full chunks, 283 terrain fills, 213 carving calls, 170 decoration calls and 98 frame intervals. These counts include concurrent and in-flight work. The example TXT is from software-rendered Linux under shared load. Use a capture from your own machine for performance decisions.
- A long-distance map jump may still show Minecraft's loading screen. Ordinary walking uses the 0.3 portals. Portal chunk-loading warnings occurred around distant teleports in the test logs. Distant Horizons rendering across portals and arbitrary block interactions at exact cube corners remain outside these checks.
