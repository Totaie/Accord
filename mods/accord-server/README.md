# Accord Server

Small server fixes and additions for NeoForge 1.21.1. It is only needed on the server.

- **Ships that are half inside loaded terrain.** "Sable: Far and Wide" keeps a ship active when only a part of it is in
  loaded terrain. Sable then threw the terrain under the rest away and rebuilt it on every tick (77 ms per tick with one
  big test ship, 3 ms with this mod).
- **Old graves.** With GraveStone's `only_owners_can_break`, everybody may break a grave 30 minutes after the death.
  `config/accord-server.toml` changes the time.
- **Tightly planted spruce.** Four spruce saplings in a square only try to become a giant tree and never grow when it does
  not fit. They now grow into small trees instead. Giant trees still grow where there is room.
- **Fires with nothing to burn.** Thousands of fires on netherrack looked for something to burn all the time (24 % of the
  main thread on our server). They now look once at the blocks in reach and stop if none can burn.
- **Liquid fuel for Portable Engines.** A Portable Engine (Create Simulated) draws fuel out of any tank that touches it, or
  gets it through a pipe. Every liquid whose bucket burns in a furnace works, except lava. How long it burns comes from the
  data map `neoforge:furnace_fuels` (the pack's data pack has diesel, biodiesel, gasoline, kerosene, ethanol and plant oil).
- **`aeroship` for ComputerCraft.** On a computer that is part of a ship: `aeroship.id()`, `aeroship.restEngines(true)` (its Portable
  Engines take no new fuel until `false`), `aeroship.stayAwake()` (its Flight Beacon doesn't fall asleep while it hangs still).
  On every computer: `aeroship.playerName(id)`, the name for a player id that a radar gives.

Build: `python3 ../../tools/fetch_libs.py accord-server`, then `./gradlew build`.
