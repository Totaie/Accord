<p align="center"><img src="art/images/banner.jpg" alt="Accord"></p>

# Accord

The source behind **[Accord](https://modrinth.com/modpack/brass-accord)**, a Create modpack for playing with friends:
machines, physics airships and rockets to the Moon, guides that pop up where you are instead of a quest list, travel you
have to build, and politics that are peaceful by default. Minecraft 1.21.1, NeoForge.

**To play, get the pack from [Modrinth](https://modrinth.com/modpack/brass-accord)**, or download the `.mrpack` file under
[Releases](../../releases) and open it with the Modrinth app. This repository holds the parts
we made ourselves. Every other mod in the pack comes from its own author's page; [pack/MODS.md](pack/MODS.md) lists them.

![The main menu](art/images/menu.jpg)

## What is here

| Folder | What it is | License |
|---|---|---|
| [`mods/accords`](mods/accords) | The pack's own mod: divisions, treaties and sieges, place guides, paths, the menu, voice that sculk can hear, waypoints kept on the server, flight beacon and launch console, the drone program | MIT |
| [`mods/accord-storage`](mods/accord-storage) | A server add-on that makes Tom's Simple Storage networks cost far less | MIT |
| [`mods/accord-server`](mods/accord-server) | A server add-on: no lag from half-loaded ships, old graves open for everybody | MIT |
| [`patches/etched`](patches/etched) | A patch for Etched 5.1.0 so SoundCloud links and internet radio streams play again, and album covers show better pictures | GPL-3.0 |
| [`datapack/BrassAccordQuiet`](datapack/BrassAccordQuiet) | Recipe fixes, quieter pop-ups, vein mining tags, and the dragon fight only ticking when somebody is in the End | MIT |
| [`docs/drone`](docs/drone) | How to build the reconnaissance drone, with a schematic | MIT |
| [`art`](art) | The logo, and the small voxel renderer that draws it | MIT |

## The reconnaissance drone

<img src="docs/drone/drone.jpg" width="420" alt="The drone hovering"> <img src="docs/drone/base.jpg" width="420" alt="The base station's screen">

A ship built from Create Aeronautics parts and flown by a CC: Tweaked computer. It patrols an area by itself, spots
players with a radar and reports them to a base station. [How to build and fly it](docs/drone/README.md).

## Building the mods

You need Java 21 and Python 3.

```sh
python3 tools/fetch_libs.py        # downloads the mods we compile against from Modrinth
cd mods/accords && ./gradlew build # the jar ends up in build/libs
```

`mods/accord-storage` and `mods/accord-server` build the same way.

## Problems and ideas

Open an [issue](../../issues). For a crash, attach the file from the `crash-reports` folder and say which version of the
pack you have (it is in the bottom left corner of the main menu).

If the bug is in somebody else's mod and also happens without this pack, please tell that mod's author instead.
