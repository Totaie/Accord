"""Place guides: a small card the first time a player spends a moment somewhere interesting, saying what they can
do there. They are Field Notes (see notes_content.py) with a "place" flag, plus a page each in the book's Places
chapter, unlocked by going there. gen_notes.py and genbook.py read this file.

(id, trigger, title, one line about the place, [two or three things to do], icon)
Triggers: "biome:" or "structure:", ids or #tags separated by "|". The first match in this list wins, so put
specific places before general ones. Ordinary places (plains, forest, river, beach) have no card on purpose.
Everything here was checked against the pack: do not promise loot or bosses that are not there.
"""


def _ids(prefix, names):
    return "|".join(prefix + n for n in names.split())


_OUTPOSTS = "|".join(
    ["minecraft:pillager_outpost"]
    + ["towns_and_towers:pillager_outpost_" + n for n in
       ("badlands beach birch_forest desert flower_forest forest grove jungle meadow mushroom_fields ocean "
        "old_growth_taiga savanna savanna_plateau snowy_beach snowy_plains snowy_slopes snowy_taiga sparse_jungle "
        "sunflower_plains swamp taiga wooded_badlands").split()]
    + ["towns_and_towers:exclusives/pillager_outpost_" + n for n in
       "classic iberian mediterranean nilotic oriental rustic swedish tudor".split()])

_MINESHAFTS = "minecraft:mineshaft|minecraft:mineshaft_mesa|" + _ids(
    "bettermineshafts:mineshaft_", "acacia desert dripstone ice jungle lush mesa mushroom oak overgrown red_desert "
                                   "spruce spruce_snowy")

_TAVERNS = "explorify:tavern|" + _ids(
    "nova_structures:tavern_", "acacia birch cherry dark_oak desert jungle mangrove oak snowy spruce swamp")

_MACHINES = _ids("create_structures_arise:", "createlosttrainstation minetrain windmill createfluidtank "
                 "createcushercrane createcontainer createairdrop createmonsterroom create_dungeon_base "
                 "create_ruined_castle createhouse createminiskyvillage createoldruine crimsite_tower "
                 "towerofochrum") + "|create_ltab:oil_rig|create_ltab:big_windmill|create_ltab:railroad"

STRUCTURES = [
    # ------------------------------------------------ people
    ("village", "structure:#minecraft:village", "A village", "Lights on, someone's home.",
     ["Chests are per player: everyone gets their own loot", "Trade for emeralds, food and tools",
      "Settle next door if you like the company"], "lootr:lootr_chest"),
    ("tavern", "structure:" + _TAVERNS, "A tavern", "A roof, a fire and somebody behind the bar.",
     ["Trade with the innkeeper", "There's food in the chests", "Make it a meeting point for your friends"],
     "minecraft:barrel"),
    ("outpost", "structure:" + _OUTPOSTS, "Pillager outpost", "Crossbows, and more of them if you wait.",
     ["Free the golem or allays from their cages", "Look for the Corrupted Eye in the tower chest",
      "No hurry: mark it and come back in armour"], "minecraft:crossbow"),
    ("mansion", "structure:minecraft:mansion|nova_structures:illager_manor", "A mansion",
     "Far too many rooms, and none of them friendly.",
     ["Evokers drop Totems of Undying", "Knock on walls: some rooms have no door", "Bring a friend and torches"],
     "minecraft:totem_of_undying"),
    ("witch_hut", "structure:minecraft:swamp_hut|betterwitchhuts:witch_hut|betterwitchhuts:witch_circle|"
                  "terralith:witch_hut|terralith:underground/witch_hut|nova_structures:mangrove_witch_hut",
     "A witch's hut", "Something is bubbling, and it isn't soup.",
     ["Witches drop redstone, glowstone and bottles", "Milk clears any potion they throw"],
     "minecraft:cauldron"),
    # ------------------------------------------------ Create
    ("machines", "structure:" + _MACHINES, "Abandoned machines", "Somebody engineered here before you.",
     ["Sneak + right-click with a Wrench picks up Create parts whole", "See how it was built, then do it better",
      "Check the chests; watch for squatters"], "create:cogwheel"),
    # ------------------------------------------------ underground
    ("ancient_city", "structure:#minecraft:ancient_city", "Ancient City", "Quiet. The Warden hears everything.",
     ["Sneak, and lay wool where you walk", "Great loot, if you leave quietly",
      "The Warden's heart opens the Otherside"], "minecraft:sculk_shrieker"),
    ("trial", "structure:minecraft:trial_chambers", "Trial Chambers", "Spawners here pay you for beating them.",
     ["Vaults open once per player: everyone gets loot", "More friends, more monsters, more rewards",
      "Breezes bat arrows away: use a sword"], "minecraft:trial_key"),
    ("stronghold", "structure:minecraft:stronghold|betterstrongholds:stronghold", "The stronghold",
     "Old halls around the only way to the End.",
     ["The portal takes 12 different eyes, each from its own place", "Raid the library",
      "Mark it: you'll be back"], "endrem:old_eye"),
    ("mineshaft", "structure:" + _MINESHAFTS, "Old mineshaft", "Miles of tunnels somebody else dug for you.",
     ["Take the rails, planks and chest carts", "Break cave spider spawners first; milk cures the poison",
      "The Lost Eye turns up in these chests"], "minecraft:rail"),
    ("dungeon", "structure:betterdungeons:small_dungeon|betterdungeons:zombie_dungeon|"
                "betterdungeons:skeleton_dungeon|betterdungeons:spider_dungeon", "A dungeon",
     "Monsters keep coming until you deal with the spawner.",
     ["Torches around the spawner calm it down", "Or keep it: spawners make good XP farms",
      "Your loot is yours alone"], "minecraft:spawner"),
    ("shrine", "structure:nova_structures:shrine_tower|" + _ids("nova_structures:shrine_combat_tier_", "1 2 3 4 5"),
     "Combat shrine", "Step in, fight the waves, open the vault.",
     ["Some shrines are much harder than others", "Bring food and a shield", "Better with friends"],
     "minecraft:shield"),
    # ------------------------------------------------ ruins and temples
    ("desert_temple", "structure:minecraft:desert_pyramid|betterdeserttemples:desert_temple", "Desert temple",
     "Much bigger below than above.",
     ["Mining is slow in here until the Pharaoh falls", "Mind the floor: there are traps",
      "The Old Eye may be in its chests"], "minecraft:chiseled_sandstone"),
    ("jungle_temple", "structure:minecraft:jungle_pyramid|betterjungletemples:jungle_temple", "Jungle temple",
     "Moss, levers and bad intentions.",
     ["Go slowly: arrows and tripwires", "The Rogue Eye may be in its chests"],
     "minecraft:mossy_cobblestone"),
    ("ruined_portal", "structure:#minecraft:ruined_portal", "A broken portal",
     "Someone never came back through it.",
     ["Finish the frame with obsidian and light it: your way into the Nether",
      "Crying obsidian doesn't count for the frame", "The gold is yours to take"], "minecraft:crying_obsidian"),
    ("trail_ruins", "structure:minecraft:trail_ruins", "Buried ruins", "Most of it is still under your feet.",
     ["Brush the suspicious gravel gently", "Collect pottery sherds and armour trims"], "minecraft:brush"),
    ("ruin_town", "structure:nova_structures:ruin_town|nova_structures:undead_crypt|nova_structures:creeping_crypt|"
                  "nova_structures:lone_citadel|nova_structures:toxic_lair", "Old ruins",
     "Whoever lived here didn't lock up.", ["Search it room by room", "Save this one for daylight"],
     "minecraft:cracked_stone_bricks"),
    ("igloo", "structure:minecraft:igloo|terralith:igloo", "An igloo", "Warm, for a house made of snow.",
     ["Look under the carpet", "The Cold Eye may be here"], "minecraft:snow_block"),
    ("sky_island", "structure:mvs:large_floating_island|mvs:floating_islands", "A floating island",
     "Look up. Yes, really.",
     ["Pillar, ladder or balloon: getting up there is the fun part", "A very hard base to sneak up on"],
     "aeronautics:white_envelope"),
    # ------------------------------------------------ sea
    ("monument", "structure:minecraft:monument|betteroceanmonuments:ocean_monument", "Ocean monument",
     "The guardians saw you first.",
     ["Bring a way to breathe, and milk for the mining curse", "Sponges and prismarine to take home",
      "Elder guardians carry the Guardian Eye"], "minecraft:prismarine_bricks"),
    ("shipwreck", "structure:minecraft:shipwreck|minecraft:shipwreck_beached|towns_and_towers:wreckage_ocean",
     "A shipwreck", "Lost with all hands, and most of its cargo.",
     ["Look for a map: it leads to buried treasure", "Buried chests can hold the Black Eye"],
     "minecraft:filled_map"),
    ("ocean_ruin", "structure:minecraft:ocean_ruin_cold|minecraft:ocean_ruin_warm", "Sunken ruins",
     "A town the sea kept.",
     ["Brush the suspicious sand and gravel", "Drowned sometimes carry a trident", "Sniffer eggs hide in warm water"],
     "minecraft:trident"),
    # ------------------------------------------------ lairs: who lives here, and one thing worth knowing
    ("wroughtnaut_lair", "structure:mowziesmobs:wrought_chamber", "Wrought Chamber",
     "The suit of armour is not empty.",
     ["Walk on by, or fight the Ferrous Wroughtnaut", "Hit its back while the axe is stuck",
      "Its axe never breaks"], "mowziesmobs:wrought_axe"),
    ("umvuthana", "structure:mowziesmobs:umvuthana_grove", "Umvuthana Grove", "Masks, drums and a small sun god.",
     ["Offer Umvuthi 7 gold blocks for the Sun's Blessing", "Or fight him for the mask"],
     "minecraft:gold_block"),
    ("frostmaw", "structure:mowziesmobs:frostmaw_spawn", "Something is sleeping", "That white hill is breathing.",
     ["Sneak up and take the Ice Crystal without a fight", "Or wake the Frostmaw, with friends"],
     "minecraft:blue_ice"),
    ("monastery", "structure:mowziesmobs:monastery", "The monastery", "Tongbi has been waiting for a student.",
     ["Bring a Bluff Rod to take the climbing test", "Pass for the Earthrend Gauntlet"],
     "minecraft:pointed_dripstone"),
    ("factory_lair", "structure:cataclysm:ancient_factory", "Ancient Factory", "The machine at the end still works.",
     ["Loot the halls", "Wake the Harbinger only when you're well armed", "It drops witherite, for laser weapons"],
     "minecraft:wither_skeleton_skull"),
    ("sunken_city", "structure:cataclysm:sunken_city", "Sunken City", "Deeper than the light goes.",
     ["Bring a way to breathe for a long time", "The Leviathan guards the Tidal Claws"],
     "minecraft:dark_prismarine"),
    ("cursed_pyramid", "structure:cataclysm:cursed_pyramid", "Cursed Pyramid", "What's buried here isn't dead.",
     ["Brush the suspicious sand", "Doing so wakes the Ancient Remnant: gear up first"],
     "minecraft:suspicious_sand"),
    ("frosted_prison", "structure:cataclysm:frosted_prison", "Frosted Prison", "The cold keeps something in.",
     ["Its Draugr drop Black Steel", "Maledictus waits below, for late-game gear"], "minecraft:packed_ice"),
    ("acropolis", "structure:cataclysm:acropolis", "The Acropolis", "Marble, thunder and a storm empress.",
     ["Worth a look from the water", "Scylla is a late-game fight: bring friends"], "minecraft:quartz_pillar"),
    ("amethyst_nest", "structure:cataclysm:amethyst_nest", "Amethyst nest", "Pretty. Also occupied.",
     ["Mind the giant crab", "Loot chest and amethyst for the taking"], "minecraft:amethyst_cluster"),
    # ------------------------------------------------ Nether and End
    ("fortress", "structure:minecraft:fortress|betterfortresses:fortress|mns:mega_fortress", "Nether fortress",
     "Blazes above, wither skeletons below.",
     ["Catch a blaze with an empty Blaze Burner", "Take nether wart home: brewing starts here",
      "The Nether Eye may be in its chests"], "minecraft:nether_wart"),
    ("bastion", "structure:minecraft:bastion_remnant", "A bastion", "Piglins, and all their gold.",
     ["Wear gold, or they attack on sight", "Opening chests makes them angry anyway",
      "The Cursed Eye is in the treasure room"], "minecraft:gilded_blackstone"),
    ("burning_arena", "structure:cataclysm:burning_arena", "Burning Arena", "Ignis doesn't do warm-ups.",
     ["Fire resistance, always", "A late-game fight, for Ignitium armour"], "minecraft:blaze_powder"),
    ("soul_forge", "structure:cataclysm:soul_black_smith", "The Soul Forge", "The smith is still at work.",
     ["The Netherite Monstrosity guards the Infernal Forge", "Bring friends"], "minecraft:soul_lantern"),
    ("citadel", "structure:cataclysm:ruined_citadel", "Ruined Citadel", "The End's own fortress.",
     ["Explore the outer halls first", "The Ender Guardian holds the centre"], "minecraft:end_stone_bricks"),
    ("end_city", "structure:minecraft:end_city", "End city", "Purple towers and floating locksmiths.",
     ["Shulker shells make chests you can carry", "Shulker hits lift you: keep a water bucket ready"],
     "minecraft:shulker_shell"),
]

BIOMES = [
    ("skylands", "biome:" + _ids("terralith:skylands_", "autumn spring summer winter") + "|terralith:alpha_islands|"
                 "terralith:alpha_islands_winter", "Skylands", "There's land up there.",
     ["Build your way up: stairs, an elevator or a balloon", "Sky ground is a fine place to be left alone"],
     "aeronautics:white_envelope"),
    ("volcano", "biome:terralith:volcanic_peaks|terralith:volcanic_crater|terralith:caldera|biomesoplenty:volcano|"
                "biomesoplenty:volcanic_plains|biomeswevegone:basalt_barrera", "Volcano",
     "Black rock with the fire still in it.",
     ["Fill buckets with lava: a very strong furnace fuel", "Dark stone for dramatic builds",
      "Sneak across magma blocks"], "minecraft:magma_block"),
    ("mushroom", "biome:minecraft:mushroom_fields", "Mushroom fields", "Monsters don't spawn on this ground.",
     ["One of the safest places to live", "Milk a mooshroom with a bowl for stew"], "minecraft:red_mushroom_block"),
    ("ice_spikes", "biome:minecraft:ice_spikes|biomeswevegone:shattered_glacier", "Ice country",
     "Towers of old ice.",
     ["Packed ice makes the fastest boat road there is", "Mine it with Silk Touch"], "minecraft:packed_ice"),
    ("blossom", "biome:minecraft:cherry_grove|terralith:sakura_grove|terralith:sakura_valley|"
                "terralith:snowy_cherry_grove|biomeswevegone:sakura_grove|biomesoplenty:snowblossom_grove",
     "Blossom country", "It's always raining petals.",
     ["Pink planks for soft-coloured builds", "Plant a sapling back home", "A quiet spot for a garden"],
     "minecraft:cherry_sapling"),
    ("pumpkins", "biome:biomeswevegone:pumpkin_valley|biomesoplenty:pumpkin_patch", "Pumpkin country",
     "Orange as far as you can see.",
     ["Pumpkin pie and pumpkin soup", "Carve one with shears: safe eyes for Endermen",
      "Carved pumpkin + 4 iron blocks = a golem"], "minecraft:carved_pumpkin"),
    ("flowers", "biome:minecraft:flower_forest|minecraft:sunflower_plains|biomesoplenty:lavender_field|"
                "biomeswevegone:allium_shrubland|biomeswevegone:rose_fields|biomeswevegone:amaranth_grassland|"
                "terralith:lavender_forest|terralith:lavender_valley|terralith:blooming_valley|"
                "terralith:blooming_plateau", "Flower fields", "Every colour at once.",
     ["Flowers make dye for wool, glass and concrete", "Listen for bees: honey and wax",
      "Take a few home for the garden"], "minecraft:allium"),
    ("giant_trees", "biome:minecraft:old_growth_pine_taiga|minecraft:old_growth_spruce_taiga|"
                    "biomesoplenty:redwood_forest|biomeswevegone:redwood_thicket", "Giant trees",
     "You could live inside one.",
     ["One tree is a whole house of wood", "Sturdy beams for a big hall", "Wolves live around here"],
     "minecraft:spruce_log"),
    ("dark_forest", "biome:minecraft:dark_forest|biomeswevegone:black_forest|biomeswevegone:ebony_woods|"
                    "biomesoplenty:ominous_woods|biomeswevegone:weeping_witch_forest", "Dark woods",
     "Shady enough for monsters at noon.",
     ["Carry torches, even by day", "Dark wood for moody builds", "Mansions like to hide out here"],
     "minecraft:dark_oak_sapling"),
    ("jungle", "biome:#minecraft:is_jungle|biomesoplenty:rainforest|biomesoplenty:rocky_rainforest|"
               "biomesoplenty:fungal_jungle|biomeswevegone:jacaranda_jungle|biomeswevegone:tropical_rainforest|"
               "terralith:rocky_jungle|terralith:tropical_jungle|terralith:amethyst_rainforest", "Jungle",
     "Loud, green and easy to get lost in.",
     ["Drop a waypoint before you go in", "Bamboo, cocoa and melons grow wild", "Temples hide under the vines"],
     "minecraft:jungle_sapling"),
    ("swamp", "biome:minecraft:swamp|minecraft:mangrove_swamp|biomesoplenty:bayou|biomesoplenty:bog|"
              "biomesoplenty:marsh|biomesoplenty:wetland|biomesoplenty:muskeg|biomeswevegone:bayou|"
              "biomeswevegone:cypress_swamplands|biomeswevegone:cypress_wetlands|terralith:orchid_swamp|"
              "terralith:ice_marsh", "Swamp", "Slow water, strange lights.",
     ["Slimes come out at night, most at full moon", "Good clay and lily pads", "A hut on stilts means a witch"],
     "minecraft:slime_ball"),
    ("badlands", "biome:#minecraft:is_badlands|biomeswevegone:red_rock_valley|biomeswevegone:red_rock_peaks|"
                 "biomeswevegone:sierra_badlands|biomeswevegone:rugged_badlands|terralith:bryce_canyon|"
                 "terralith:painted_mountains", "Badlands", "Striped cliffs with gold in them.",
     ["Gold ore is common here, even up high", "Terracotta in every warm colour", "Old mines open onto the cliffs"],
     "minecraft:orange_terracotta"),
    ("desert", "biome:minecraft:desert|biomeswevegone:windswept_desert|biomeswevegone:atacama_outback|"
               "biomeswevegone:mojave_desert|biomesoplenty:lush_desert|terralith:gravel_desert|terralith:lush_desert|"
               "terralith:ancient_sands|terralith:desert_canyon|terralith:desert_spires|terralith:desert_oasis|"
               "terralith:red_oasis", "Desert", "Hot by day, husks by night.",
     ["All the sand you need for glass", "Temples and pyramids hide under the dunes",
      "Crops want water within 4 blocks"], "minecraft:cactus"),
    ("savanna", "biome:#minecraft:is_savanna|biomeswevegone:baobab_savanna|biomeswevegone:araucaria_savanna|"
                "biomesoplenty:lush_savanna|terralith:ashen_savanna|terralith:fractured_savanna", "Savanna",
     "Warm grass and wide horizons.",
     ["Horses roam here: tame one for the road", "Flat ground for farms, roads and rails",
      "The masked tribe trades for gold"], "minecraft:saddle"),
    ("peaks", "biome:minecraft:frozen_peaks|minecraft:jagged_peaks|minecraft:stony_peaks|minecraft:snowy_slopes|"
              "biomeswevegone:howling_peaks|biomeswevegone:canadian_shield|biomesoplenty:jade_cliffs|"
              "terralith:rocky_mountains|terralith:emerald_peaks|terralith:scarlet_mountains|"
              "terralith:stony_spires|terralith:windswept_spires", "High peaks", "You can see your house from here.",
     ["Look for emeralds in the stone", "A natural spot for an airship dock",
      "Powder snow swallows you: leather boots help"], "minecraft:emerald_ore"),
    ("snow", "biome:minecraft:snowy_plains|minecraft:snowy_taiga|minecraft:grove|biomesoplenty:tundra|"
             "biomeswevegone:frosted_coniferous_forest|biomeswevegone:frosted_taiga|"
             "biomeswevegone:crimson_tundra|terralith:snowy_shield|terralith:snowy_maple_forest|"
             "terralith:wintry_forest|terralith:wintry_lowlands|terralith:siberian_taiga|terralith:siberian_grove",
     "Snow country", "Cold, bright and very quiet.",
     ["Open water freezes: put a light next to your farm's water", "Look for igloos", "If a white hill breathes, step back"],
     "minecraft:snowball"),
    ("reef", "biome:minecraft:warm_ocean|terralith:deep_warm_ocean", "Coral reef", "The brightest water in the world.",
     ["Take coral with Silk Touch, and keep it wet", "A great view for a house with a glass floor"],
     "minecraft:brain_coral_block"),
    ("deep_sea", "biome:#minecraft:is_deep_ocean", "Open sea", "It's a long way down.",
     ["Wrecks and monuments wait below", "Room to test a ship: nothing to crash into"],
     "minecraft:oak_boat"),
    # ------------------------------------------------ caves
    ("deep_dark", "biome:minecraft:deep_dark", "Deep Dark", "Quiet. Something is listening.",
     ["Sneak near sculk sensors", "Wool underfoot muffles your steps", "Dig sculk with a hoe for XP"],
     "minecraft:sculk_sensor"),
    ("lush_cave", "biome:minecraft:lush_caves|terralith:cave/underground_jungle", "Lush cave",
     "A garden nobody planted.",
     ["Glow berries are food and light", "Clay and moss by the shovelful", "Axolotls live in the pools"],
     "minecraft:glow_berries"),
    ("dripstone", "biome:minecraft:dripstone_caves", "Dripstone cave", "Look up before you look around.",
     ["Stalactites fall", "Copper veins are bigger here",
      "Hang dripstone under lava, cauldron below: slow, endless lava"], "minecraft:pointed_dripstone"),
    ("spider_nest", "biome:biomesoplenty:spider_nest", "Spider nest", "Webs, and what made them.",
     ["Shears or a sword clear cobwebs", "String for beds, wool and bows", "Light it as you go"],
     "minecraft:cobweb"),
    ("grotto", "biome:biomesoplenty:glowing_grotto", "Glowing grotto", "It glows by itself.",
     ["Glowing blocks to take home", "Already lit: a good start for a cave base"], "minecraft:glow_lichen"),
    ("hot_depths", "biome:terralith:cave/mantle_caves|terralith:cave/thermal_caves", "The hot depths",
     "Close to the bottom, closer to the lava.",
     ["Diamonds are most common this deep", "Keep a water bucket in your hand"], "minecraft:diamond_ore"),
    # ------------------------------------------------ the Nether
    ("crimson", "biome:minecraft:crimson_forest", "Crimson forest", "Red, warm and full of teeth.",
     ["Wear one piece of gold and piglins let you be", "Hoglins are food; warped fungus scares them",
      "This wood never burns"], "minecraft:crimson_fungus"),
    ("warped", "biome:minecraft:warped_forest", "Warped forest", "The calmest corner of the Nether.",
     ["Mostly Endermen: ender pearls, if you're polite", "A good place for an outpost"],
     "minecraft:warped_fungus"),
    ("soul_valley", "biome:minecraft:soul_sand_valley", "Soul Sand Valley", "The wind here has voices.",
     ["Stay near cover: ghasts and skeletons shoot far", "Old bones lie around: bone meal"],
     "minecraft:soul_sand"),
    ("deltas", "biome:minecraft:basalt_deltas|incendium:volcanic_deltas", "Basalt deltas",
     "Bad footing over worse lava.",
     ["Magma cubes drop magma cream", "Bridge it: don't jump it", "Basalt and blackstone for building"],
     "minecraft:basalt"),
]

PLACES = [p + ("structure",) for p in STRUCTURES] + [p + ("biome",) for p in BIOMES]


def card_text(p):
    """One line about the place, then "- thing to do" lines."""
    return p[3] + "\n" + "\n".join("- " + s for s in p[4])


def notes():
    """In the notes_content.NOTES shape, plus the place flag as an eighth field."""
    return [(p[0], p[1], p[2], card_text(p), p[5], "l_places_" + p[0], p[0] == "ancient_city", True) for p in PLACES]


def book_category():
    entries = []
    for p in PLACES:
        entries.append({"id": p[0], "name": p[2], "icon": p[5], "pages": [[p[3], [s + "." for s in p[4]]]]})
    return {"id": "l_places", "name": "Places You've Been", "icon": "minecraft:filled_map",
            "description": "A page for every kind of place you've found. New ones appear when you go somewhere new.",
            "entries": entries}
