# Accord Radar

A server add-on for Create: Radars 5.1.3 (NeoForge 1.21.1). A Sky Radar whose dishes hang below the mount looks down
instead of up. It is only needed on the server.

- Build it like a normal one, mirrored: mount, one empty block, then the receiver and the plates below. The shaft comes from above.
- It sees players, ships, trains, projectiles and missiles level with the mount or lower, not animals, monsters, items or machines
  (a line of sight to each of them would cost too much).
- Everything else is as before: 64 blocks a dish up to 4096, mount at Y 85 or higher, at most 8 solid blocks in the way.
  Radar warning receivers below notice it. Ordinary Sky Radars do not change. Not on ships.
- `config/accord-radar.toml`: `look_down_max_range`.
- Players' games draw the mount itself the usual way up; the dishes hang where they should.

Build: put the jars of `libs.json` in `libs/`, then `./gradlew build`.
