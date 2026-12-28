# Accords

The mod behind the [Accord](https://modrinth.com/modpack/brass-accord) pack, for NeoForge 1.21.1. It needs Open
Parties and Claims (0.33+); everything else it works with is optional and simply stays off when it isn't there.

## Politics

Divisions are Open Parties and Claims parties (or solo players). Claims stay fully protected, except during a siege.

- **Census** (`/accords census`): power = claimed chunks + 40 per member. A division with 1.5x the
  runner-up's power (and at least 150) is the **Hegemon**.
- **Sieges**: craft a Siege Standard (gold blocks, diamond, TNT, any banner, polished blackstone) and plant
  it in wilderness within 2 chunks of a rival's claims. Everyone is told. After 12 h notice (24 h if the
  Hegemon attacks, 6 h if the Hegemon is the target), and only while a defender is online, the attackers
  may enter, break and blast the defender's claims within 4 chunks of the standard for 1 h. Breaking the
  standard ends it. Afterwards the defender is immune for 3 days and the attacker rests 2 days.
- **Shield for the small**: you cannot besiege a division with under a third of your power unless it
  besieged you in the last 7 days. Never applies to the Hegemon.
- **Coalitions**: right-click a standard to join the attack; each joining division widens the zone.
- **Treaties**: `/accords treaty offer <player>` (both sides offer = signed, 14 days). Breaking one early
  takes 24 h of public notice.
- **Bounties**: `/accords bounty <player>` pays the stack in your hand to whoever kills them (not allies,
  treaty partners or their own division).
- **No claims, no sieges**: a server that switches land claims off (Open Parties and Claims, `[serverConfig.claims]
  enabled = false`) has no sieges, census or stances either. The commands, Field Notes and handbook pages follow by
  themselves. Divisions, treaties and bounties stay.
- **PvP soft cap**: player-on-player damage above 10 per hit is halved.

## Guides

- **Place guides and Field Notes**: a small card the first time you reach a new kind of place or do something new. All of
  them stay in the journal.
- **Paths** (`/paths`): pick a direction and see its next small step on your screen. Nothing is pinned unless you ask.

## With other mods

- **Simple Voice Chat**: talking makes a vibration, so sculk sensors and wardens hear it, also when whispering or
  sneaking (`[voice]`).
- **Xaero's Minimap**: waypoints are kept on the server and are the same on every PC a player uses (`[waypoints]`).
- **Sable / Create Aeronautics**: a **flight beacon** keeps the ship it is on loaded while it moves. A few run at the same
  time, and one that stands still goes to sleep (`[flight]`).
- **Create Cosmonautics**: the **launch console** sends an unmanned ship with a Sputnik guidance computer to the
  coordinates you type in (`[flight]`, can be switched off).
- **CC: Tweaked**: both blocks can be used by a computer, and every computer has the `recon` program: a drone that patrols
  and a base station for it. See [docs/drone](../../docs/drone/README.md).

## Small fixes that come along

- A game that is still building its shaders right after joining, or after changing dimension, is no longer thrown out
  after 30 seconds: the server waits up to two minutes for it.
- Fixes for problems between mods in the pack; each one is a mixin with a comment that says what it is for.

## Settings and commands

Everything is in the server config `accords-server.toml`. Operator tools: `/accords admin
recount|plant <player>|access <player>|startnow|endall|clearcooldowns`.

## Building

`python3 ../../tools/fetch_libs.py accords`, then `./gradlew build`.
