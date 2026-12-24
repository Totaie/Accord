# The reconnaissance drone

A drone that flies over the world, looks for players and tells your base where they are. Both programs are part of the
Accords mod: they are on every CC: Tweaked computer. In the game, `help recon` shows a short version of this page.

![The drone](drone.jpg)

## The base

1. Place an **advanced computer** with an **ender modem** against it. Optional: a monitor (shows the same list) and a
   speaker (rings when somebody new is seen).
2. Run `recon base` and pick a password.

When a new player is seen the computer also gives a redstone signal for 5 seconds, so it can ring a bell or close a door.

## The drone

With a schematic: put [`recon-drone.nbt`](recon-drone.nbt) into your `schematics` folder and build it with Create's
schematic table (by hand or with a Schematicannon). Put Super Glue around the whole drone if the schematic didn't bring it.

By hand: these parts touch an **advanced computer**, seen from behind the drone:

| Side | Part |
|---|---|
| left, right, behind | Rotation Speed Controller, each with a Portable Engine on its shaft |
| on top | Gearbox |
| below | Plane Radar, facing ahead |
| in front | Ender Modem (click the computer beside it) |

- A **Large Cogwheel** sits on each controller. The left and right one each turn a **wooden propeller** that faces ahead.
  The rear one drives the gearbox, and the gearbox turns a propeller that faces up.
- **4 Levitite** go above the outer engines, two on each side. Together they carry 40; the drone weighs about 21.
- Two blocks of wool as feet, a **Flight Beacon** (keeps the drone loaded far from any player) and a **Physics
  Assembler** at the back.
- Put **Super Glue** around everything.

## The first flight

1. Put fuel in all three engines. A stack of coal in each lasts about 85 minutes.
2. On the drone's computer run `recon drone`. Give it a name and the same password as the base.
3. Hold right click on the Physics Assembler and push the mouse up. The drone tests its motors first, then hovers.

## Orders

Type them at the base:

| Order | What happens |
|---|---|
| `patrol X Z RADIUS [HEIGHT] [LAPS]` | flies around that point and comes home |
| `goto X Z [HEIGHT]` | flies there and waits |
| `home`, `hover`, `sethome` | come back, stop here, make this the landing place |

## Good to know

- It flies about 14 blocks per second.
- **Hills:** with two Optical Sensors on a wired modem under the computer (one facing ahead, one facing down) it slows
  down and climbs over what is in the way. It finds out by itself which one looks down. Without them, give it a height
  above everything on the way. The server setting `optical_sensor_max_range` (15) limits its speed; 64 is better.
- **Without Levitite:** the same parts under a hot air balloon work too: answer 0 when it asks how many Levitite it has.
  Our balloon version lifts off about 20 seconds after the burner is lit and gets to about Y 180.
- The radar looks ahead, up to 250 blocks. More than 8 solid blocks between the drone and a player hide that player.
- Tested on a dedicated server: a patrol with a radius of 500 blocks, far from every player, and the landing at home.
