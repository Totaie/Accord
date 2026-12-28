"""Field Notes: the tips that turn up in game (see Notes.java). Generated into the jar by gen_notes.py.

Each note: (id, trigger, title, text, icon, book entry "<category>_<entry>" or "", priority).
Triggers: item:<id|#tag>, place:<block id|ns:*>, adv:<id>, dim:<id>, hurt_by:<entity>, attack:<entity>,
night, played:<minutes>, login:<count>, death, claim, event:<name>.
Places (structures and biomes) are in places_content.py.
Several values: "item:a|b|c". {key} = the Field Notes key, {quests} = the quests key.
Keep each text to about 200 characters: it is read in a few seconds on a card at the edge of the screen.
"""

BOSSES = ("cataclysm:ignis|cataclysm:the_harbinger|cataclysm:the_leviathan|cataclysm:maledictus|cataclysm:scylla|"
          "cataclysm:ender_guardian|cataclysm:netherite_monstrosity|cataclysm:ancient_remnant|cataclysm:coralssus|"
          "mowziesmobs:frostmaw|mowziesmobs:umvuthi|mowziesmobs:naga|mowziesmobs:sculptor|"
          "minecraft:warden|minecraft:wither|minecraft:ender_dragon")


NOTES = [
    # ---------------------------------------------------------------- the first hour, for everyone
    ("welcome", "login:1", "Take your time",
     "There's no rush and no wrong way to play. When you reach somewhere interesting, a small card like this says "
     "what you can do there. {key} opens the journal that keeps them.", "minecraft:writable_book", "a_start_what", False),
    ("treechop", "item:#minecraft:logs", "Chop chop",
     "Trees come down a piece at a time: keep swinging at the base and the whole tree follows.",
     "minecraft:iron_axe", "a_start_first_day", False),
    ("recipes", "played:5", "How do I make that?",
     "Open your inventory, hover any item and press R for its recipe or U for what it's used in. The search box "
     "under the item list finds anything.", "minecraft:crafting_table", "a_start_tools", False),
    ("voice", "played:14", "Say hi",
     "Hold V to talk to players nearby. J opens voice groups: a private channel for you and your friends, "
     "wherever they are.", "simpleradio:walkie_talkie", "a_start_tools", False),
    ("veinminer", "item:minecraft:coal|#c:raw_materials", "Whole veins",
     "Mine one ore with a pickaxe and the rest of the vein comes with it. It costs a little extra hunger.",
     "minecraft:iron_pickaxe", "a_start_first_day", False),
    ("night", "night", "Night falls",
     "Mobs come out. Sleep in a bed, or in a Sleeping Bag (3 wool in a column) anywhere, to skip the night. "
     "Or light the place up and keep working.", "comforts:sleeping_bag_white", "b_settle_sleep", False),
    ("death", "death", "Not the end",
     "A gravestone kept your things where you fell, and only you can open it. Your minimap marks the spot.",
     "gravestone:gravestone", "a_start_first_day", True),
    ("claim", "place:minecraft:white_bed|minecraft:orange_bed|minecraft:magenta_bed|minecraft:light_blue_bed|minecraft:yellow_bed|minecraft:lime_bed|minecraft:pink_bed|minecraft:gray_bed|minecraft:light_gray_bed|minecraft:cyan_bed|minecraft:purple_bed|minecraft:blue_bed|minecraft:brown_bed|minecraft:green_bed|minecraft:red_bed|minecraft:black_bed", "Make it yours",
     "Claim your land from the world map (M, right-click a chunk). Blocks, chests and animals in your claim are "
     "safe from everyone else.", "minecraft:white_banner", "y_rules_land", False),
    ("open_land", "place:minecraft:white_bed|minecraft:orange_bed|minecraft:magenta_bed|minecraft:light_blue_bed|minecraft:yellow_bed|minecraft:lime_bed|minecraft:pink_bed|minecraft:gray_bed|minecraft:light_gray_bed|minecraft:cyan_bed|minecraft:purple_bed|minecraft:blue_bed|minecraft:brown_bed|minecraft:green_bed|minecraft:red_bed|minecraft:black_bed", "Home",
     "There are no land claims on this server: a good hiding place, distance and good neighbours are what keep a base "
     "safe.", "minecraft:white_banner", "y_rules_open_land", False),
    ("claim_other", "claim", "Someone's land",
     "This chunk belongs to another division. You can look around, but not build or open things here.",
     "minecraft:white_banner", "y_rules_land", False),
    ("party", "played:75", "Better together",
     "Start a division with /oparties create and invite friends from the party menu. You see each "
     "other on the map and can ally with other divisions.", "supplementaries:flag_white", "x_politics_divisions", False),
    ("peace", "played:150", "You're safe here",
     "Every division starts peaceful: nobody can besiege you unless your party chooses to open to war. "
     "Build without looking over your shoulder.", "minecraft:white_banner", "x_politics_peace", False),
    ("explore", "played:35", "The world is big",
     "Mountains, lakes and strange biomes in every direction. Your map (M) remembers where you've been; drop a "
     "waypoint on anything you want to find again.", "map_atlases:atlas", "a_start_tools", False),
    ("long_haul", "played:600", "In it for the long haul",
     "The Legacy chapter in your quests ({quests}) holds goals worth weeks: every boss, a Moon base, a grand "
     "build. Pick them up whenever you like.", "minecraft:nether_star", "a_start_paths", False),

    # ---------------------------------------------------------------- homestead
    ("seasons", "item:minecraft:wheat_seeds|farmersdelight:tomato_seeds|farmersdelight:cabbage_seeds|farmersdelight:rice",
     "Seasons",
     "Seasons change the land, the weather and the length of the day. Crops grow all year. A Calendar shows the "
     "date.", "sereneseasons:calendar", "b_settle_seasons", False),
    ("food", "place:minecraft:campfire|minecraft:furnace|minecraft:smoker", "Eat well",
     "Cooked meals give Nourishment (no hunger loss) and Comfort (healing). A Cooking Pot over a campfire or "
     "stove is the place to start.", "farmersdelight:cooking_pot", "b_settle_food", False),
    ("cooking", "item:farmersdelight:cooking_pot|farmersdelight:skillet|farmersdelight:cutting_board", "A real kitchen",
     "The Cutting Board slices, the Skillet fries, the Cooking Pot makes meals. EMI's uses (U) on any crop shows "
     "what it can become.", "farmersdelight:skillet", "b_settle_food", False),
    ("backpack", "item:travelersbackpack:standard", "Carry more",
     "Wear the backpack and press B to open it. It holds two fluid tanks and tools; upgrades add crafting and "
     "more.", "travelersbackpack:standard", "b_settle_backpack", False),
    ("mimic", "hurt_by:artifacts:mimic", "That chest bit you",
     "Mimics hide among loot chests. Beat it for an artifact: they go in your accessory slots and stack nicely.",
     "lootr:lootr_chest", "b_settle_loot", True),

    # ---------------------------------------------------------------- engineer
    ("ponder", "place:create:*", "Watch first",
     "Hold W over any Create item for an animated how-to. It's the fastest way to learn a machine.",
     "create:cogwheel", "c_andesite_first_machines", False),
    ("alloy", "item:create:andesite_alloy", "Andesite Alloy",
     "The base of almost every early Create part: shafts, cogs, casings. Press R on it to see how it's made.",
     "create:andesite_alloy", "c_andesite_alloy", False),
    ("stress", "place:create:water_wheel|create:large_water_wheel|create:windmill_bearing|create:hand_crank",
     "Power and stress",
     "Sources give stress capacity, machines use it. Engineer's Goggles show both; if a network stops, add power "
     "or slow it down.", "create:goggles", "c_andesite_first_machines", False),
    ("balloon", "item:aeronautics:white_envelope|aeronautics:adjustable_burner", "Lighter than air",
     "A burner under an envelope lifts whatever it's part of. Start small and low; the Field Notes page has the "
     "first build.", "aeronautics:white_envelope", "c_andesite_balloon", False),
    ("blaze", "item:create:empty_blaze_burner|create:blaze_burner", "Heat",
     "A Blaze Burner under a Basin heats it, which brass and many mixes need. Catch a blaze in the Nether with the "
     "empty burner.", "create:blaze_burner", "d_brass_blaze", False),
    ("brass", "item:create:brass_ingot", "Brass",
     "Brass opens automation: Mechanical Arms, Deployers, smart logistics and Precision Mechanisms.",
     "create:brass_ingot", "d_brass_brass", False),
    ("electricity", "item:createaddition:alternator|createaddition:electric_motor|createaddition:copper_wire",
     "Electricity",
     "An Alternator turns rotation into power and an Electric Motor turns it back. Wires carry it across your "
     "base.", "createaddition:alternator", "e_power_electric", False),
    ("ore_veins", "item:createoreexcavation:vein_finder", "Infinite ore",
     "Use the Vein Finder on the ground to find a deep vein. A Drilling Machine on top of it mines forever.",
     "createoreexcavation:vein_finder", "e_power_ore", False),
    ("chunks", "item:create:mechanical_arm|chunkloaders:single_chunk_loader|chunkloaders:basic_chunk_loader",
     "Keep it running",
     "Machines stop when nobody's near. A Chunk Loader keeps them going: 25 chunks each, paused after 3 days "
     "offline.", "chunkloaders:basic_chunk_loader", "e_power_automation", False),
    ("oil", "item:createdieselgenerators:oil_scanner|tfmg:crude_oil_bucket", "Oil",
     "Oil runs diesel engines and, refined, makes plastic and fuel. The Oil Scanner shows which chunks have it "
     "underground.", "createdieselgenerators:oil_scanner", "e_power_oil_early", False),
    ("steel", "item:tfmg:steel_ingot|alloyed:steel_ingot", "Steel",
     "Steel is the backbone of heavy industry and the later aircraft. A blast furnace makes it in bulk.",
     "tfmg:steel_ingot", "f_steel_blast", False),
    ("cannons", "item:createbigcannons:cannon_mount|createbigcannons:cast_iron_cannon_barrel", "Cannons",
     "Cannons can defend a base or clear a mountain. They break whatever they hit, so mind your aim."
     " Where land can be claimed, claims are safe from them except during a siege.",
     "createbigcannons:cannon_mount", "f_steel_cannons", False),
    ("aircraft", "item:aeronautics:smart_propeller", "Real aircraft",
     "Propellers push anything you build. Balance the weight around the centre and test over water.",
     "aeronautics:smart_propeller", "g_wings_aircraft", False),
    ("jetpack", "item:create_jetpack:jetpack", "Jetpack",
     "Like a backtank, it fills with air when placed and turned by a shaft. Wear it and hover while you build.",
     "create_jetpack:jetpack", "g_wings_personal", False),
    ("elytra", "item:minecraft:elytra", "Wings",
     "An elytra glides from any height. Fireworks boost it; a jetpack and an elytra together go a long way.",
     "minecraft:elytra", "g_wings_personal", False),
    ("titanium", "item:rocketnautics:titanium_ingot", "Titanium",
     "Titanium is the rocket metal. Your first rocket is a big project: read the Orbit pages before you build.",
     "rocketnautics:titanium_ingot", "h_orbit_titanium", False),
    ("space", "dim:rocketnautics:deep_space", "Space",
     "No air and no way down but your rocket. Bring a way to breathe and enough fuel to get home.",
     "rocketnautics:rocket_thruster", "h_orbit_moon", True),
    ("moon", "dim:rocketnautics:moon", "The Moon",
     "You made it. Low gravity, new materials, and the first base up here is a legacy goal.",
     "rocketnautics:rocket_thruster", "h_orbit_moon", True),

    # ---------------------------------------------------------------- adventurer and explorer
    ("nether", "dim:minecraft:the_nether", "The Nether",
     "Hot and full of castles. Beds explode here; bring fire resistance. Blazes fill your first Blaze Burner.",
     "minecraft:netherrack", "d_brass_nether", True),
    ("bosses", "hurt_by:" + BOSSES, "Boss fight",
     "Bosses hit hard, but no hit takes more than half your health at once. Back off, eat, and come back with "
     "friends; there's no timer.", "minecraft:wither_skeleton_skull", "i_adventure_early", True),
    ("wroughtnaut", "hurt_by:mowziesmobs:ferrous_wroughtnaut", "Ferrous Wroughtnaut",
     "Its armour is weak only at the back. Dodge the big swing, then hit it from behind while its axe is stuck.",
     "mowziesmobs:wrought_axe", "i_adventure_early", True),
    ("compasses", "item:naturescompass:naturescompass|explorerscompass:explorerscompass", "Finding things",
     "Nature's Compass points to biomes, Explorer's Compass to structures. They show the way; you make the trip.",
     "naturescompass:naturescompass", "i_adventure_finding", False),
    ("end_eyes", "item:minecraft:ender_eye|endrem:old_eye|endrem:nether_eye|endrem:cursed_eye", "Opening the End",
     "The End portal needs special eyes here, each from a different dungeon or boss. Field Notes lists where.",
     "endrem:old_eye", "i_adventure_end_eyes", False),
    ("otherside", "dim:deeperdarker:otherside", "The Otherside",
     "A whole dimension of sculk. Its temple guards the best loot in the deep dark.",
     "deeperdarker:heart_of_the_deep", "i_adventure_otherside", True),
    ("end", "dim:minecraft:the_end", "The End",
     "The dragon waits on the main island, and new structures lie far beyond it.",
     "minecraft:end_stone", "i_adventure_end", True),

    # ---------------------------------------------------------------- builder
    ("chisel", "item:rechiseled:chisel", "Chisel",
     "Put blocks in the Chisel to pick from dozens of patterns of the same block. A Mechanical Saw can chisel in "
     "bulk.", "rechiseled:chisel", "k_build_blocks", False),
    ("copycats", "item:copycats:copycat_block|copycats:copycat_slab", "Copycats",
     "Right-click a Copycat with any block and it takes that look: slabs, steps and panels in any material.",
     "copycats:copycat_block", "k_build_blocks", False),
    ("furniture", "place:another_furniture:*|interiors:*", "Make it home",
     "Chairs you can sit on, shelves, lamps and tables. Supplementaries adds jars, globes and flags too.",
     "another_furniture:oak_chair", "k_build_decor", False),
    ("paintings", "item:immersive_paintings:painting|etched:etching_table", "Your own art",
     "Paint your own pictures with Immersive Paintings, and burn your own music discs at an Etching Table.",
     "immersive_paintings:painting", "k_build_decor", False),
    ("schematics", "item:create:schematic_table|create:empty_schematic|create:schematic_and_quill", "Schematics",
     "Save a build with the Schematic and Quill and rebuild it with a Schematicannon. Share good designs with "
     "friends.", "create:schematic_table", "k_build_schematics", False),
    ("trains", "item:create:track|create:track_station", "Trains",
     "There are no teleporters here; rails are how bases connect. Hold W on a Train Station for the whole setup.",
     "create:track_station", "k_build_travel", False),

    # ---------------------------------------------------------------- diplomat
    ("storage_chute", "item:toms_storage:inventory_connector|accords:storage_chute", "Drop it in",
     "A Storage Chute on a connector, interface or cable empties whole containers into your storage and sorts them: "
     "priorities first, then filters, then where the item already is. Create's Chute and Smart Chute do it too, slower.",
     "accords:storage_chute", "e_power_automation", False),
    ("thrusters", "item:createpropulsion:thruster|createpropulsion:solid_fuel_thruster", "Thrusters",
     "They push a flying build while they get a redstone signal. The Thruster runs on liquid fuel such as "
     "diesel or biodiesel, piped into its front; the small solid one on coal. Keep the exhaust free, and stand clear.",
     "createpropulsion:thruster", "g_wings_aircraft", False),
    ("coins", "item:numismatics:spur|numismatics:cog", "Money",
     "Numismatics coins are real money between players. A Vendor block sells for you while you're away.",
     "numismatics:spur", "j_social_money", False),
    ("radio", "item:simpleradio:walkie_talkie", "Radio",
     "Walkie-talkies on the same frequency hear each other across the map. Great for a division far apart.",
     "simpleradio:walkie_talkie", "j_social_radio", False),
    ("standard", "item:accords:siege_standard", "Siege Standard",
     "This starts a siege, and only between divisions that are both open to war. Read Sieges in Field Notes "
     "first.", "accords:siege_standard", "x_politics_sieges", False),
    ("siege_target", "event:siege_target", "You are besieged",
     "A siege against your division was declared. /accords status shows when and where. Friends can join your "
     "side.", "accords:siege_standard", "x_politics_sieges", True),
]

# Notes that only make sense where land can be claimed (True) or where the server has claims switched off (False).
CLAIMS = {"claim": True, "claim_other": True, "peace": True, "standard": True, "siege_target": True, "open_land": False}
