# Accord Server

Two small server fixes for NeoForge 1.21.1. It is only needed on the server.

- **Ships that are half inside loaded terrain.** "Sable: Far and Wide" keeps a ship active when only a part of it is in
  loaded terrain. Sable then threw the terrain under the rest away and rebuilt it on every tick (77 ms per tick with one
  big test ship, 3 ms with this mod).
- **Old graves.** With GraveStone's `only_owners_can_break`, everybody may break a grave 30 minutes after the death.
  `config/accord-server.toml` changes the time.

Build: `python3 ../../tools/fetch_libs.py accord-server`, then `./gradlew build`.
