"""Progression chapters of the Brass Accord Handbook. Facts checked against the 2026-10-25 jars and configs."""


def cat(cid, name, icon, description, entries):
    return {"id": cid, "name": name, "icon": icon, "description": description, "entries": entries}


def entry(eid, name, icon, *pages):
    return {"id": eid, "name": name, "icon": icon, "pages": list(pages)}


SETTLE = cat("b_settle", "1. Settle In", "farmersdelight:cooking_pot",
             "Food, sleep, a backpack and your first loot.", [
    entry("food", "Food That Fights For You", "farmersdelight:cutting_board",
          ["Farmer's Delight is the kitchen: a $(l)Cutting Board$(), knives, a $(l)Cooking Pot$() on a "
           "$(l)Stove$() (or campfire) and a $(l)Skillet$().",
           ["$(l)Comfort$(): you regenerate health even when hungry.",
            "$(l)Nourishment$(): your hunger bar stops dropping."]],
          ["Add-ons: Miner's Delight (cave food, Copper Pot), My Nether's Delight (Nether Stove, Bullet Pepper), "
           "End's Delight (dragon and shulker food) and Create: Factory (jams, waffles, candied apples).",
           "Later, Slice & Dice and Central Kitchen let Create machines do the cooking."]),
    entry("seasons", "Seasons", "minecraft:wheat",
          ["Serene Seasons: each sub-season lasts 5 days, so a year is 60. The world starts in early spring.",
           ["Crops grow all year, in every season.",
            "Snow falls in winter, but water only freezes where it is always cold.",
            "Summer days are longer and winter days shorter."],
           "Craft a Calendar to keep track. Seasons change the weather too: thunderstorms in summer, long "
           "rain fronts in autumn."]),
    entry("sleep", "Sleep and Shelter", "comforts:sleeping_bag_white",
          [["$(l)Sleeping Bag$() (3 wool in a column): sleep through the night anywhere. It never breaks.",
            "$(l)Hammock$(): skip the day. Hang it from a Rope and Nail.",
            "Both keep phantoms away."],
           "Sleeping speeds time up rather than skipping it, then clears the weather."]),
    entry("backpack", "Carry More", "travelersbackpack:standard",
          ["A $(l)Traveler's Backpack$() (open it with $(l)B$()) survives fire, explosions and the void, and lands "
           "where you die.",
           "Upgrade it from leather through iron, gold and diamond to netherite (27 to 99 slots), and add "
           "upgrades: Crafting, Furnace, Magnet, Pickup, Void, Feeding, Tanks."],
          [("h", "Mining and chopping"),
           ["VeinMiner takes a whole ore vein (ores only, pickaxe, up to 48 blocks) for extra hunger.",
            "Trees fall one block at a time (TreeChop): keep swinging at the base.",
            "Nature's Compass (sapling, log, compass) finds any biome."]]),
    entry("loot", "First Loot", "minecraft:chest",
          ["Every structure chest is $(l)per player$() (Lootr): your friends can't empty it before you get there.",
           ["Villages come in many styles (Towns & Towers).",
            "Ruins, graveyards and camps (Structory, Explorify, MVS) are everywhere.",
            "Underground campsites (Artifacts) hide chests. Three in ten are Mimics that drop an $(l)artifact$(): "
            "Cloud in a Bottle, Running Shoes, Digging Claws..."]],
          ["Taverns (Dungeons and Taverns) sell quest maps that lead to themed dungeons with minibosses.",
           "If you die, your $(l)gravestone$() holds everything, curios included, and only you can open it."]),
])

ANDESITE = cat("c_andesite", "2. Andesite Age", "create:andesite_alloy",
               "Your first Create machines - and your first balloon. Hold W over anything for a Ponder.", [
    entry("alloy", "Andesite Alloy", "create:andesite_alloy",
          ["Everything starts with $(l)Andesite Alloy$(): andesite + an iron (or zinc) nugget, in a 2x2 grid.",
           "Apply it to a stripped log to make $(l)Andesite Casing$().",
           "Zinc ore is new to this pack's world: you will want lots of it soon."]),
    entry("first_machines", "First Machines", "create:mechanical_press",
          [["Power: a Water Wheel or Windmill, carried by shafts and cogwheels.",
            "Mechanical Press: plates and sheets.",
            "Millstone: grinding; Encased Fan: washing, smelting and haunting in bulk.",
            "Mechanical Mixer + Basin: mixing (heat comes in stage 3)."],
           "Tom's Simple Storage gives you a Storage Terminal for all your chests from plain materials."]),
    entry("balloon", "Your First Airship", "aeronautics:white_envelope",
          ["A balloon needs no brass. Build a frame with a $(l)Physics Assembler$() (andesite casing, alloy, lever) "
           "and lift it with $(l)Hot Air Envelopes$() (wool and sticks) over a $(l)Hot Air Burner$().",
           "Push with a $(l)Wooden$() or $(l)Andesite Propeller$(); steer with a $(l)Steering Wheel$()."],
          ["A ship can only be taken apart when it is on the ground, not in mid-air.",
           "Sable runs the physics: weight and collisions are real. Start small."]),
])

BRASS = cat("d_brass", "3. Brass and the Nether", "create:brass_ingot",
            "Heat, brass and the parts every later machine needs. Brass needs a trip to the Nether.", [
    entry("blaze", "Heat", "create:blaze_burner",
          ["Make an $(l)Empty Blaze Burner$() (iron sheets, netherrack) and use it on a blaze to capture one. "
           "Put it under a basin: now the basin is $(l)heated$().",
           "Feed it a $(l)Blaze Cake$() to $(l)superheat$() it for a while (cinder flour comes from crushed netherrack)."]),
    entry("brass", "Brass and Its Parts", "create:precision_mechanism",
          [["$(l)Brass Ingot$(): copper + zinc in a mixer over a heated basin.",
            "$(l)Electron Tube$(): polished rose quartz on an iron sheet.",
            "$(l)Precision Mechanism$(): sequenced assembly on a golden sheet.",
            "$(l)Brass Casing$(), $(l)Mechanical Crafter$(), $(l)Deployer$()."]],
          ["Steel without a blast furnace: Alloyed mixes 3 iron + coal + charcoal hot into 3 $(l)Steel Ingots$(). "
           "Bronze is copper, zinc and cinder flour. Both count for most later recipes.",
           "Trains: Train Casing, then Steam 'n' Rails adds switches, semaphores, couplers and fuel tanks."]),
    entry("nether", "The Nether", "minecraft:netherrack",
          ["Incendium rebuilds the Nether: Forbidden Castle (piglin army), Sanctum (illager cult), Nether Reactor, "
           "Piglin Villages. Its loot includes the Chilling Blade, Ragnarok and the Hazmat Suit.",
           "Fortresses are YUNG's versions; Moog's adds mega-fortresses and arenas."],
          ["The Soul Forge holds the $(l)Netherite Monstrosity$() - a mid-to-late boss. Bring your best.",
           "Fortress chests hold the $(l)Nether Eye$() and bastion treasure the $(l)Cursed Eye$(): you need eyes like "
           "these to open the End (see Adventure)."]),
])

POWER = cat("e_power", "4. Power and Prospecting", "createaddition:alternator",
            "Electricity, oil, infinite ore veins and enchanting by machine.", [
    entry("electric", "Electricity", "createaddition:tesla_coil",
          ["Crafts & Additions: a $(l)Rolling Mill$() makes rods and wires; an $(l)Alternator$() turns rotation into "
           "power; an $(l)Electric Motor$() turns it back. $(l)Accumulators$() store it.",
           "$(l)Electrum$() only comes from charging gold under a $(l)Tesla Coil$()."],
          ["Create: New Age is a second power system: energisers that overcharge iron, gold and diamond, motors "
           "in three tiers, solar heating and a thorium reactor.",
           "Watch out: some names exist two or three times (Copper Wire, Capacitor, Electric Motor). Check the mod in EMI.",
           "New Age solar plates give less under rain and cloud."],
          ["Create: Power Grid is the engineer's option: real voltage and current. Build generators from a "
           "$(l)Generator Housing$(), rotors and a $(l)Commutator$(); step voltage with $(l)Transformers$(); protect "
           "lines with fuses and breakers.",
           "Overloaded wires overheat and a generator pushed too hard can blow. An $(l)FE Inverter$() links it to "
           "the other power mods."]),
    entry("oil_early", "Early Oil", "createdieselgenerators:diesel_engine",
          ["Diesel Generators: an $(l)Oil Scanner$() finds oil chunks, a $(l)Pumpjack$() lifts crude, and a "
           "$(l)Distillation Controller$() over a heated basin splits it into diesel and gasoline.",
           "$(l)Diesel Engines$() are compact power. Fill them with pipes, not buckets."]),
    entry("ore", "Infinite Ore Veins", "createoreexcavation:vein_finder",
          ["Create Ore Excavation: an $(l)Ore Vein Finder$() locates veins of vanilla ores and zinc. A "
           "$(l)Drilling Machine$() (full brass tier plus Sturdy Sheets) mines them forever.",
           "Drill heads go iron, diamond, netherite; the netherite drill reaches ancient debris."]),
    entry("automation", "Automate Everything", "create_enchantment_industry:printer",
          [["Enchantment Industry: grind experience into liquid, then enchant and copy books by machine.",
            "Trading Floor: a $(l)Trading Depot$() trades with villagers automatically.",
            "Chunk Loaders keep up to 25 chunks running per player while you are away."]]),
])

STEEL = cat("f_steel", "5. Steel and Oil", "tfmg:steel_ingot",
            "The Factory Must Grow: blast furnaces, refineries, plastic and circuits. Also cannons.", [
    entry("blast", "Blast Furnace Steel", "tfmg:fireproof_bricks",
          [["$(l)Cast Iron$(): iron + coal, compacted over a heated basin.",
            "$(l)Coke Oven$(): coal into coke and creosote.",
            "$(l)Fireproof Bricks$(): smelted fireclay (found in TFMG's underground rock layers)."],
           "Ring the bricks around a $(l)Blast Furnace Output$() with a $(l)Hatch$(), and feed hot air from an "
           "$(l)Air Intake$() and $(l)Blast Stove$()."],
          ["The $(l)Blast Stove$() burns creosote from the coke oven to start, then the furnace's own "
           "$(l)furnace gas$(): pipe it back and the furnace feeds itself.",
           "Iron + limesand (the flux) becomes molten steel; pour it into a $(l)Casting Basin$(). Raw iron straight "
           "from the mine gives twice the steel of crushed raw iron."],
          ["Late game: a fireproof Chemical Vat (3x3 or larger) with three graphite electrodes is an "
           "$(l)arc furnace$(): crushed iron, flux and coke dust into steel, no hot air needed.",
           "TFMG's own steel is needed for steel cogwheels and the flywheel; for most other recipes Alloyed's mixer "
           "steel works too.",
           "Press steel three times for a $(l)Heavy Plate$(); build a $(l)Steel Mechanism$()."]),
    entry("refinery", "Oil and Plastic", "tfmg:plastic_sheet",
          ["A $(l)Surface Scanner$() finds oil deposits deep down (Y -64). They hold 10,000 and run out.",
           "A $(l)Pumpjack$() and $(l)steel distillation tower$() split crude into heavy oil, diesel, gasoline, LPG, "
           "kerosene and naphtha."],
          [["Chemical Vat + Industrial Mixer: plastic, rubber, sulfuric acid.",
            "Electrodes and bauxite powder: $(l)Aluminum$().",
            "Plastic, gold, acid and parts from the Winding Machine: $(l)Circuit Boards$()."],
           "Lead, nickel and lithium ores are TFMG's own."]),
    entry("cannons", "Cannons", "createbigcannons:cannon_mount",
          ["Create Big Cannons: barrels go log, wrought iron, cast iron, bronze, steel and nethersteel.",
           "Melt metal under a $(l)Basin Foundry Lid$(), pour it into a cast mould, bore it with a $(l)Cannon Drill$(), "
           "then put it together with a $(l)Cannon Builder$() and $(l)Cannon Mount$()."],
          ["Ammunition: solid shot, AP shot, grapeshot, then HE, AP and shrapnel shells with timed, impact or "
           "proximity fuzes. TFMG molten steel fills the moulds."],
          {"claims": ["Barrels can burst. And claims are immune to cannon fire - except during a siege."],
           "open": ["Barrels can burst. And land can't be claimed on this server: what a cannon hits, breaks."]}),
])

WINGS = cat("g_wings", "6. Wings", "aeronautics:smart_propeller",
            "Better aircraft, jetpacks, elytra flight, radar and air weapons.", [
    entry("aircraft", "Serious Aircraft", "aeronautics:propeller_bearing",
          [["$(l)Propeller Bearing$() and $(l)Throttle Lever$() (brass).",
            "$(l)Smart Propeller$() and $(l)Gyroscopic Propeller Bearing$() (need a Gyroscopic Mechanism).",
            "$(l)Altitude Sensor$(), $(l)Gimbal Sensor$(), $(l)Navigation Table$().",
            "Tires and wheel mounts make ground vehicles.",
            "$(l)Tweaked Linked Controller$(): more buttons and analog axes. Fly with a gamepad or the mouse; Tab "
            "leaves controller mode."]],
          ["$(l)Levitite$() lifts without balloons: end stone powder, zinc nuggets and water mixed hot into "
           "Levitite Blend, which crystallises where you pour it. You need the End first."]),
    entry("personal", "Personal Flight", "create_jetpack:jetpack",
          ["$(l)Create Jetpack$(): an elytra, a copper backtank, precision mechanisms and brass. A tank lasts 4 "
           "minutes (8 hovering). $(l)G$() toggles it, $(l)H$() hovers.",
           "Elytras fly differently here (Aileron): fireworks give no boost. Launch from campfire smoke, and look "
           "for the $(l)Smokestack$() and $(l)Cloudskipper$() enchantments."]),
    entry("weapons", "Radar and Air Weapons", "create_radar:radar_bearing",
          ["Create: Radars: a $(l)Radar Bearing$() and receiver, $(l)Monitors$(), a $(l)Fire Controller$() and "
           "auto-aim controllers. Range up to 1,000 blocks.",
           "Create: The Air War: machine guns, miniguns, missiles, bombs and drones."],
          {"claims": ["Cannons, bombs and missiles only break blocks in claimed land during a declared siege. In the "
                      "wild, everything is fair game, so park your airship inside your claim."],
           "open": ["Cannons, bombs and missiles break what they hit, and there are no land claims here. Park your "
                    "airship out of sight, or under a roof."]},
          ["The Air War uses its $(l)own titanium$(): it is not the same item as Cosmonautics' titanium, even though "
           "both ores are called Titanium Ore. Check EMI.",
           "PvP note: any hit above 5 hearts is halved for players, so even a missile won't one-shot an armoured "
           "player - but it will hurt."]),
])

ORBIT = cat("h_orbit", "7. Orbit", "rocketnautics:rocket_thruster",
            "Rockets, deep space and the Moon.", [
    entry("titanium", "Titanium", "rocketnautics:titanium_ingot",
          ["Cosmonautics titanium ore is found from Y -64 to 160.",
           "$(l)Titanium Alloy$(): 3 titanium + netherite scrap, superheated, gives 4. It makes the "
           "$(l)Titanium Nozzle$() and $(l)Resilient Casing$()."]),
    entry("rocket", "Building a Rocket", "rocketnautics:booster_thruster",
          [["$(l)Rocket Thruster$() (mechanical crafter): throttle it with pump speed.",
            "$(l)Booster Thruster$(): burns coal blocks, cannot be throttled.",
            "$(l)Vector$() and $(l)RCS Thrusters$() steer; a $(l)Stage Separator$() drops spent stages.",
            "$(l)Magnetic Stabilizer$() holds attitude."]],
          ["Fuel: TFMG kerosene, gasoline, diesel, LPG or naphtha (or lava), with water or air as oxidiser.",
           "Air drag fades between Y 4,000 and 7,000; much higher, you reach deep space and the Moon, where "
           "gravity is low. No air supply is needed in space in this version."],
          ["A few Cosmonautics parts are unfinished in this version and have no recipe (Engine Nozzle, Thruster "
           "Mount, hoses, Space Helmet). You don't need them."]),
    entry("moon", "Space and the Moon", "rocketnautics:lunar_regolith",
          ["Climb past the space line (Y 2,000) and gravity fades. Keep climbing, out of the air, and you reach "
           "deep space and the Moon, where gravity is low.",
           "$(l)Copper Anchor Boots$() let you walk on a ship in zero-g instead of floating off it."],
          ["Land, step out and bring some of it home: lunar regolith and its bricks are the proudest building "
           "block on the server. Plan the trip back before you go: fuel for the return, and somewhere to land."]),
])

ADVENTURE = cat("i_adventure", "Adventure and Bosses", "minecraft:wither_skeleton_skull",
                "Bosses by tier, how to open the End, and the gear worth fighting for.", [
    entry("early", "Early Bosses", "mowziesmobs:wrought_helmet",
          [["$(l)Ferrous Wroughtnaut$(): sleeps in a Wrought Chamber underground (Y 20-50). Drops the Axe of a "
            "Thousand Metals and the Wrought Helm, which never break.",
            "$(l)Naga$(): beaches and mountains. Its fang makes a dagger and blowgun darts."]],
          ["Taverns' dungeons have minibosses: Spider Queen, Ancient Guardian, Freezing Breeze. The Evoker King "
           "rules the Kings Castle (Let The Adventure Begin) and drops Engineer's Goggles."]),
    entry("mid", "Mid Bosses", "mowziesmobs:sol_visage",
          [["$(l)Umvuthi$() (savanna grove): fight him for the Sol Visage, or trade 7 gold blocks for the Sun's "
            "Blessing.",
            "$(l)Frostmaw$() (snowy plains): you can steal its Ice Crystal while it sleeps.",
            "$(l)Tongbi, the Sculptor$() (mountain monastery): hand it a Bluff Rod and pass its climbing test for "
            "the Earthrend Gauntlet."]],
          [["$(l)Ancient Remnant$() (Cursed Pyramid, desert): brush suspicious sand for the Necklace of the Desert. "
            "Drops Sandstorm in a Bottle and a skull that summons a tameable Remnant.",
            "$(l)Netherite Monstrosity$() (Soul Forge, Nether): Infernal Forge and the Monstrous Helm."]]),
    entry("late", "Late Bosses", "cataclysm:ignitium_ingot",
          [["$(l)Ignis$(): Burning Arena, Nether. Ignitium armour, the Incinerator, Bulwark of the Flame.",
            "$(l)The Harbinger$(): Ancient Factory, deep underground. Witherite: Laser Gatling, Meat Shredder and "
            "the Mechanical Fusion Anvil.",
            "$(l)The Leviathan$(): Sunken City, deep ocean. Tidal Claws. Fight it in water."]],
          [["$(l)Maledictus$(): Frosted Prison. Its Draugr drop Black Steel and the Strange Key. Cursium armour, "
            "the Soul Render.",
            "$(l)Scylla$(): the Acropolis over warm oceans. Astrape and Ceraunus.",
            "$(l)Hovering Inferno$() (Incendium): throw a Nether Star at the Infernal Altar."],
           "Fuse boss weapons into stronger ones (Brontes, Void Forge, Gauntlet of Maelstrom) - look them up in EMI."]),
    entry("end_eyes", "Opening the End", "minecraft:end_portal_frame",
          ["Ordinary Eyes of Ender do nothing here (End Remastered). The portal needs $(l)12 different special "
           "eyes$(), one per frame, and each eye can be thrown to find the stronghold (it may break).",
           ["Old: desert pyramids", "Lost: mineshafts", "Rogue: jungle temples", "Cold: igloos"]],
          [["Nether: fortresses", "Cursed: bastion treasure", "Corrupted: pillager outposts",
            "Black: buried treasure", "Guardian: elder guardians", "Magical: evokers", "Wither: the Wither"],
           "Crafted: Witch (witch pupil), Undead, Exotic (coral and a conduit). Traded: Evil (cleric). Found by "
           "enchanting: Cryptic."]),
    entry("end", "The End", "minecraft:dragon_head",
          ["The dragon is tougher (Ender Dragon Fight Remastered): 500 health, and below half it goes mad - "
           "lightning, teleports, evoker fangs and a skeleton warrior. Bring fire resistance, a bow and blast "
           "protection.",
           "Nullscape reshapes the End; the Ruined Citadel holds the $(l)Ender Guardian$()."],
          ["Cataclysm's themed eyes (Abyss, Flame, Storm, Void and more) point you to its boss structures.",
           "Fair warning: in PvP, boss weapons are softened (hits above 5 hearts are halved). Bosses make you "
           "strong, not unbeatable."]),
    entry("finding", "Finding Things", "explorerscompass:explorerscompass",
          ["$(l)Nature's Compass$() points to any biome, $(l)Explorer's Compass$() to any structure: pick a boss "
           "arena, a castle or a sunken ship and follow the needle.",
           "Neither one teleports. Build the rail line or the airship to get there."]),
    entry("otherside", "The Warden and the Otherside", "deeperdarker:heart_of_the_deep",
          ["$(l)Ancient Cities$() lie deep under the mountains. The $(l)Warden$() hunts by sound: sneak, use wool, "
           "and bring friends. It drops the $(l)Heart of the Deep$().",
           "The heart lights the portal frame in an Ancient City and opens the $(l)Otherside$() (Deeper and Darker)."],
          ["The Otherside is a dimension of sculk with its own bosses, resonarium and warden gear, and the "
           "$(l)Soul Elytra$(), an elytra with a boost."]),
])

SOCIAL = cat("j_social", "Radio and Trade", "simpleradio:walkie_talkie",
             "Talking across the map, and money between divisions.", [
    entry("radio", "Radio", "simpleradio:radio",
          ["$(l)Simple Radio$() runs on voice chat. Two $(l)Walkie-Talkies$() on the same frequency talk across the "
           "map; the voice gets noisier with distance.",
           "A $(l)Radiosmither$() makes the modules for the bigger sets."],
          ["A $(l)Microphone$() into a $(l)Transmitter$() with an $(l)Antenna$() broadcasts to every $(l)Radio$() on "
           "its frequency. A $(l)Transceiver$() does both: build relay towers on the peaks.",
           "Frequencies are not secret: anyone tuned in can listen. Use a voice chat group ($(l)J$()) for private talk."]),
    entry("money", "Money", "numismatics:spur",
          ["$(l)Create: Numismatics$(): press gold nuggets in a $(l)Mechanical Press$() to mint $(l)Spurs$(). A "
           "$(l)Bank Terminal$() changes coins up (Bevel, Sprocket, Cog, Crown, Sun) and down, and holds an "
           "account you pay from with a card.",
           "A $(l)Vendor$() sells or buys an item at your price while you're away."],
          ["A $(l)Depositor$() takes coins and sends a redstone pulse: toll gates, train fares, paid doors.",
           "Known bug in this version: a Vendor on an airship loses its price. Keep shops on the ground."]),
])

STAGES = [SETTLE, ANDESITE, BRASS, POWER, STEEL, WINGS, ORBIT, ADVENTURE, SOCIAL]
