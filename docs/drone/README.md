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
3. Hold right click on the Physics Assembler and push the mouse up. With Levitite it tests its motors and hovers. With a balloon
   it stays on the ground until its first order.

## The airship: over mountains, without Levitite

![The airship](airship.jpg)

[`recon-airship.nbt`](recon-airship.nbt) is a bigger drone (287 blocks) that regulates its own burner and flies up to about
Y 350. That is where the air ends: in the Brass Accord world the last air is at Y 384, which is also the top of the world.

- The core is the same as above. A **Redstone Relay** hangs on the wired modem under the computer with the **Adjustable
  Burner** beside it. The program sets the flame through the relay. Set the burner itself to about **240**.
- The balloon is open at the bottom and hangs straight above the burner. Its walls and its roof have to be closed.
- Two **drive propellers on each side**, on one shaft. The rear one of each pair has to push the same way as the front one:
  click it once with a wrench if it blows against it (the schematic already has it right).
- Each engine has a barrel and a hopper. A barrel full of charcoal lasts about 38 hours.
- Leave about 10 blocks free all around it. The balloon needs about 30 seconds before it lifts off.

## The map wall

With **Tom's Peripherals** the base shows the world from above: a dot for the drone, a **red line** where it flew and a
**yellow line** where it is going to fly.

- Schematics: [`recon-map-wall.nbt`](recon-map-wall.nbt) (10 x 6 monitors) and
  [`recon-map-wall-small.nbt`](recon-map-wall-small.nbt) (7 x 4).
- By hand: monitors in a rectangle, the **GPU** against the lower left one (seen from the front), the base computer against
  the GPU, the ender modem against the computer.
- It needs four files on the base computer: `map.far`, `map.near`, `map.info` and `map.heights`. They are made from a map
  exported by Xaero's World Map and from the world's height data, with [`mkmap.py`](mkmap.py). Stop the program first (hold
  Ctrl+T), drag them onto the open
  computer in two goes (not more than 512 KB at once), then restart it (hold Ctrl+R). A game in a Flatpak only gets files from
  folders it may read, for example Downloads. `map.heights` is passed on to the drone by itself.

| Button | What it does |
|---|---|
| click on the map (FLY) | it flies there and waits |
| ROUTE | click any number of points, then START |
| AREA | click two corners, choose ROWS, COLUMNS or DIAGONAL, then START: it searches the area and comes home |
| NW to SE, STEP | one step in that direction, 100 to 1000 blocks |
| STOP, HOME | stay here, come back and land |
| - and +, FOLLOW | zoom, keep the drone in the picture |

## The silo drone

![The silo drone](silo-drone.jpg)

[`recon-silo-drone.nbt`](recon-silo-drone.nbt): a round airship (383 blocks, 20 high) that turns inside a circle of 12 blocks,
so it fits a shaft that is 16 blocks wide. The older airship needs 17 blocks just to turn. It is also the fastest one: 12
propellers with an engine for every two of them and a balloon without needless corners make 13.5 blocks per second (the older
airship: 7.8).

[`recon-silo-drone-white.nbt`](recon-silo-drone-white.nbt) is the same drone in plain white, without the face and the lights (366 blocks, 18 high).

It has seven engines. Put charcoal or coal in the barrel above each one, and TNT in the dispenser. Set the burner to 340
(its number box, or leave it at 500).

1. Near the door: a computer with an ender modem. Run `recon door`, same password. It asks how long the door stays open after a
   redstone pulse (0 = as long as the signal is on). The computer gives redstone on every free side; a Redstone Link works.
   Don't let the computer touch a Sequenced Gearshift: Create ignores redstone there as soon as a computer is attached.
2. At the base: `silo TOP X Z`. TOP is the height of the door, X and Z are the middle of the shaft (the line between the two
   middle blocks for an even width).
3. Give it an order. It goes to the middle, climbs, waits 28 blocks below the door, asks for the door and leaves when it is open.
   It stays above the silo until the door is shut again (its Flight Beacon keeps the door running), then it flies off.
   On the way home it waits 28 blocks above, asks again and comes down. A lid of up to 16 blocks can swing up or down
   without touching it. The door has to stay open for about 25 seconds.

Only envelopes and wool keep the hot air in: put lights and other decoration outside on the balloon.

**Bombs:** a dispenser facing down under the redstone relay (part of the silo drone). `bomb X Z 4`, or BOMB on the map wall, then
a click, then START. It hangs still about 30 blocks above the highest thing there, drops them one by one and comes home.

## Orders

Type them at the base:

| Order | What happens |
|---|---|
| `patrol X Z RADIUS [HEIGHT] [LAPS]` | flies around that point and comes home |
| `goto X Z [HEIGHT]` | flies there and waits |
| `sweep X1 Z1 X2 Z2 [ew, ns or diag]` | flies back and forth over that area and comes home |
| `bomb X Z [COUNT]` | flies there, drops TNT or bombs, comes home |
| `silo TOP [X Z]`, `silo off` | it lives in a silo with its door at that height |
| `above N` | how high above the ground it flies (60) |
| `home`, `hover`, `sethome` | come back, stop here, make this the landing place |

## Good to know

- **Speed:** every envelope and every wool block of a balloon holds it back, wherever it is. More propellers (each two need
  their own engine) and fewer envelopes make it faster; a Levitite drone has the least drag of all.
- **Mountains:** with `map.heights` it stays 60 blocks above the highest ground around it, starts climbing early enough and
  flies around summits that are too high. Two Optical Sensors on the wired modem under the computer (one ahead, one down)
  are a second pair of eyes. Without that file, give it a height above everything on the way. The server setting
  `optical_sensor_max_range` (15) limits what the sensors see; 64 is better.
- **Small balloon:** the same parts under a small hot air balloon work too: answer 0 when it asks how many Levitite it has.
  It lifts off about 20 seconds after the burner is lit and gets to about Y 180.
- The radar looks ahead, up to 250 blocks. More than 8 solid blocks between the drone and a player hide that player.
- Tested on a dedicated server: a patrol with a radius of 500 blocks, far from every player, and the landing at home.
