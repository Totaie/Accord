"""Text of the Brass Accord Handbook. See genbook.py for the page format."""

TITLE = "Field Notes"
SUBTITLE = "Brass Accord"
LANDING = ("Your journal. Pages fill in as you go: the first time you place a Create block, see the Nether or get hit "
           "by a boss, a note turns up on screen and its page appears here. New places get a page too.$(br2)Nothing here is homework. Play at "
           "your own pace; open $(l)Start Here$() whenever you want the big picture.")

START = {
    "id": "a_start", "name": "Start Here", "icon": "minecraft:compass",
    "description": "What this pack is, the tools that answer every question, and your first day.",
    "entries": [
        {"id": "what", "name": "What Is Brass Accord?", "icon": "minecraft:writable_book", "pages": [
            ["A long-running world for a group of friends. Build machines and airships with Create, explore a big "
             "mountainous world full of structures and bosses, farm and cook, design builds, trade, and make "
             "alliances.",
             "There is no deadline and no single goal. Some people will reach the Moon; some will spend a month on "
             "one castle. Both are the right way to play."],
            [("h", "If you feel lost"),
             ["Walk somewhere new. The first time you reach a village, a temple or a strange biome, a small card says what you can do there, and the page stays in $(l)Places You've Been$().",
              "Type $(l)/paths$() if you'd like a next step pinned on your screen.",
              "Press $(l)U$() for a list of goals. None of them is homework."]],
        ]},
        {"id": "paths", "name": "Want Ideas? Paths", "icon": "minecraft:compass", "pages": [
            ["Entirely optional. Type $(l)/paths$() and pick one or two; the next small step of each is then pinned "
             "on your screen. Drop them the same way. Nothing is locked, with or without a path.",
             [ "$(l)Engineer$(): Create, power, steel, airships, rockets.",
               "$(l)Adventurer$(): dungeons and a ladder of bosses.",
               "$(l)Explorer$(): biomes, ruins, the far side of the map."]],
            [[ "$(l)Builder$(): blocks, furniture, chiselling, schematics.",
               "$(l)Homesteader$(): farms, cooking, animals, a cosy base.",
               "$(l)Diplomat$(): divisions, trade, radio and treaties."],
             "Each path ends with long goals worth weeks, and the $(l)Legacy$() chapter collects the big ones: every "
             "boss, a Moon base, a grand build."],
        ]},
        {"id": "tools", "name": "Tools That Answer Everything", "icon": "minecraft:spyglass", "pages": [
            [("h", "Recipes: EMI"),
             "The item list on the right of any inventory. Hover an item and press $(l)R$() for how to make it, "
             "$(l)U$() for what it is used in. Search with the box at the bottom; @create filters by mod.",
             ("h", "Create: Ponder"),
             "Hold $(l)W$() over any Create item for an animated tutorial."],
            [("h", "What am I looking at?"),
             "Jade shows the block or mob under your crosshair, its mod, and machine status.",
             ("h", "Maps"),
             "Minimap top-left; full world map on $(l)M$(). Chat is on $(l)T$().",
             ("h", "Talking"),
             "Simple Voice Chat: hold $(l)V$() to talk to anyone nearby; its group menu ($(l)J$()) makes a private channel for your division."],
        ]},
        {"id": "first_day", "name": "Your First Day", "icon": "minecraft:oak_sapling", "pages": [
            [["Trees come down chop by chop (TreeChop): keep swinging at the base.",
              "VeinMiner takes a whole ore vein at once (ores only, with a pickaxe; costs extra hunger).",
              "Craft a Sleeping Bag early (3 wool in a column): sleep through the night anywhere."],
             "Chests in structures are $(l)per player$() (Lootr): everyone gets their own loot, so nobody is too late."],
            [["If you die, a $(l)gravestone$() keeps your items. Only you can open it.",
              "Cook! Farmer's Delight meals give Nourishment (no hunger drain) and Comfort (regeneration).",
              "Find a village: Towns & Towers makes them bigger and more varied."]],
            {"claims": [["Pick a spot for a base, then read $(l)Divisions & the Accords$() before you claim it."]],
             "open": [["Pick a spot for a base. There are no land claims here: read $(l)Open Land$() in "
                       "$(l)Server Rules$() first."]]},
        ]},
    ],
}

RULES = {
    "id": "y_rules", "name": "Server Rules & Balance", "icon": "minecraft:shield",
    "description": "How this server keeps things fair between everyone, and why.",
    "entries": [
        {"id": "land", "claims": True, "name": "Land and Claims", "icon": "minecraft:map", "pages": [
            ["Claim chunks from the world map ($(l)M$(), right-click a chunk) or with $(l)/oclaims$(). "
             "Claimed land protects your blocks, chests, animals and you from other players, explosions and fire.",
             ["Each player can claim 300 chunks, within 5 chunks of where they stand.",
              "A party owns its claims together: it gets the owner's 300 plus 75 per member."]],
            ["That means a huge party has $(l)less land per person$() than several small ones. Big alliances are "
             "possible, but they are not free.",
             "Claims are fully protected, with one exception: an Accords siege (see the next chapter)."],
        ]},
        {"id": "open_land", "claims": False, "name": "Open Land", "icon": "minecraft:map", "pages": [
            ["There are $(l)no land claims$() on this server. Nothing stops another player from opening, building in or "
             "breaking a base, or a cannon from hitting it.",
             ["Distance and a good hiding place are real protection: the maps have no x-ray and don't show other "
              "players."]],
            [["A division sees each other on the map and can ally with others."],
             "Gravestones are still only for their owner, and loot chests in structures are still per player.",
             "Most of what stands here took someone many evenings. Be the neighbour you'd like to have."],
        ]},
        {"id": "fair", "name": "Fair Play Settings", "icon": "minecraft:clock", "pages": [
            [["Minimap radar does not show other players. Party members still show (they share their position).",
              "Cave mode on the maps is off: no x-ray for finding bunkers.",
              "Carry On cannot pick up players."]],
            {"claims": [["PvP is on in the wild. Inside a claim, other players cannot hurt you - except in an active "
                         "siege zone.",
                         "Any hit above 5 hearts is halved, so nothing one-shots a geared player."]],
             "open": [["PvP is on everywhere.",
                       "Any hit above 5 hearts is halved, so nothing one-shots a geared player."]]},
            {"claims": [["Always-loaded chunks: 6 claim forceloads each (+2 per party member) and 25 chunk-loader "
                         "chunks. Loaders stop after 3 days offline.",
                         "No teleporters. Travel is something you build: rails, airships, rockets."]],
             "open": [["Always-loaded chunks: 25 chunk-loader chunks. Loaders stop after 3 days offline.",
                       "No teleporters. Travel is something you build: rails, airships, rockets."]]},
        ]},
    ],
}

POLITICS = {
    "id": "x_politics", "name": "Divisions & the Accords", "icon": "accords:siege_standard",
    "description": "Divisions, treaties and bounties - the rules of power on this server.",
    "entries": [
        {"id": "peace", "claims": True, "name": "Peace by Default", "icon": "minecraft:white_banner", "pages": [
            ["Every division starts $(l)peaceful$(): nobody can besiege you, and you can't besiege anyone. Build, "
             "trade and ally without looking over your shoulder.",
             "PvP in the wild and claim protection work as usual; only sieges need both sides to agree."],
            [("h", "Opening to war"),
             "$(l)/accords stance war$() (party owner) opens your division to war after a day's notice, told to "
             "everyone. Divisions open to war can besiege each other. Once open, you stay open for at least 3 days; "
             "then $(l)/accords stance peace$() closes it again (not mid-siege)."],
        ]},
        {"id": "divisions", "name": "Divisions", "icon": "minecraft:white_banner", "pages": [
            ["A division is an Open Parties and Claims party, or a player on their own. Make one with "
             "$(l)/oparties create$(), invite friends from the party menu, and name it.",
             "Members see each other on the map, and parties can ally with each other. Banners, flags and "
             "banner letters let you fly your colours."],
            {"claims": ["A party also owns its claims together, and chunk loading is shared."],
             "open": ["Land can't be claimed on this server, so there are no sieges either."]},
            ["Use a Simple Voice Chat group for your division: only members hear it, wherever they are.",
             "Type $(l)/accords$() any time for a summary of the rules."],
        ]},
        {"id": "census", "claims": True, "name": "The Census and the Hegemon", "icon": "minecraft:gold_ingot", "pages": [
            ["$(l)/accords census$() ranks every division by power: claimed chunks plus 40 per member.",
             "A division with at least 1.5 times the runner-up's power (and 150 or more) is the $(l)Hegemon$(). "
             "Everyone is told when that changes."],
            [("h", "Being the Hegemon"),
             ["Sieges against you: 6 h notice instead of 12, a wider zone, 90 minutes long.",
              "Your own sieges: 24 h notice and a narrower zone.",
              "Your immunity after a siege is 1 day instead of 3.",
              "Small divisions are never shielded from you... but you are never shielded from them."]],
        ]},
        {"id": "sieges", "claims": True, "name": "Sieges", "icon": "accords:siege_standard", "pages": [
            ["Craft a $(l)Siege Standard$() (2 gold blocks, a diamond, 2 TNT, any banner, polished blackstone) "
             "and plant it in $(l)wilderness$() within 2 chunks of a rival's claims.",
             "The whole server is told. The siege starts after the notice period, and only while at least one "
             "defender is online."],
            ["For one hour the attackers may enter, break and blast the defender's claims within 4 chunks of the "
             "standard. Cannons and TNT work there, and attackers and defenders can fight inside the claims; nowhere else.",
             ["Topple the standard and the siege ends at once.",
              "Afterwards the defenders are immune for 3 days and the attackers rest for 2."]],
            [("h", "If nobody defends"),
             "If no defender comes online within a day of the start time, the siege lapses and the standard can "
             "be picked up again. Nobody loses their base while asleep.",
             ("h", "Joining"),
             "Right-click a standard to join the attack. Every division that joins widens the zone by a chunk "
             "(up to 3)."],
        ]},
        {"id": "shield", "claims": True, "name": "The Shield of the Small", "icon": "minecraft:shield", "pages": [
            ["You cannot besiege a division with less than a third of your power. The Accords protect the weak.",
             "The exception: if they besieged you in the last 7 days, you may answer.",
             "So a strong division cannot pick off newcomers - but a coalition of small divisions can always "
             "march on a strong one."],
        ]},
        {"id": "treaties", "name": "Treaties", "icon": "minecraft:paper", "pages": [
            {"claims": ["$(l)/accords treaty offer <player>$() offers their division a non-aggression treaty. When both "
                        "sides have offered, it is signed for 14 days.",
                        "While it stands neither side can besiege the other or join a siege against it."],
             "open": ["$(l)/accords treaty offer <player>$() offers their division a non-aggression treaty. When both "
                      "sides have offered, it is signed for 14 days.",
                      "While it stands neither side can collect a bounty on the other. The rest is your word."]},
            ["$(l)/accords treaty break <player>$() gives notice. The whole server hears, and the treaty only "
             "ends 24 hours later: no surprise betrayals.",
             "$(l)/accords treaty list$() shows every treaty in force."],
        ]},
        {"id": "bounties", "name": "Bounties", "icon": "minecraft:emerald", "pages": [
            ["Hold the reward and type $(l)/accords bounty <player>$(): the whole stack is paid to whoever kills "
             "them. Anyone can add to a bounty; $(l)/accords bounty list$() shows them all.",
             "The killer must be from another division, not an ally and not under treaty with the target. A "
             "server can pool its wealth against a tyrant."],
        ]},
        {"id": "status", "claims": True, "name": "Your Status", "icon": "minecraft:recovery_compass", "pages": [
            ["$(l)/accords status$() shows your power, immunity, siege cooldown, how many larger divisions you "
             "are shielded from, your treaties and any siege you are in.",
             "$(l)/accords sieges$() lists every siege on the server.",
             "Sieges also show a bar at the top of the screen for everyone involved."],
        ]},
    ],
}

# Stage chapters are inserted between START and POLITICS.
from book_stages import STAGES  # noqa: E402

from book_build import BUILD  # noqa: E402

BOOK = [START] + STAGES[:-2] + [BUILD] + STAGES[-2:] + [POLITICS, RULES]
