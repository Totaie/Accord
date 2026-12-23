"""Building & Design chapter of the Field Notes. Mods checked against the 2026-12-18 profile."""
from book_stages import cat, entry

BUILD = cat("k_build", "Building & Design", "rechiseled:chisel",
            "Blocks, shapes, furniture, art and getting around - for people who'd rather build than grind.", [
    entry("blocks", "More Blocks, Any Shape", "rechiseled:chisel",
          [("h", "Chisel"),
           "Put stone, wood, bricks and more in a $(l)Chisel$() to pick from dozens of patterns of the same block. "
           "Create's Mechanical Saw can chisel in bulk (Rechiseled: Create).",
           ("h", "Copycats"),
           "A $(l)Copycat$() block takes the look of any block you right-click it with: slabs, steps, panels, "
           "beams and stairs in any material."],
          [("h", "Industrial look"),
           ["Create Deco: metal sheets, bars, catwalks, lamps and doors.",
            "Design n' Decor and Framed: more trims, frames and supports.",
            "Connectible Chains: hang chains between fences and walls."],
           "EMI ($(l)E$()) with $(l)@rechiseled$(), $(l)@createdeco$() or $(l)@copycats$() lists everything."]),
    entry("decor", "Furniture and Art", "another_furniture:oak_chair",
          ["Another Furniture and Interiors add chairs, tables, shelves, sofas and lamps you can sit on and use. "
           "Supplementaries adds the small things: jars, signs, globes, hourglasses, flags.",
           "Armor Statues lets you pose armor stands; banners can carry text and hang as flags."],
          [("h", "Art"),
           ["$(l)Immersive Paintings$(): paint your own pictures, or use any image, in any size.",
            "$(l)Etched$(): burn your own music discs at an Etching Table.",
            "Map Atlases keep all your maps in one book."]]),
    entry("schematics", "Schematics", "create:schematic_table",
          ["Create can save a build and rebuild it. Draw a box with $(l)Schematic and Quill$() to save, load it "
           "in a $(l)Schematic Table$(), then a $(l)Schematicannon$() places it from a chest of materials.",
           "Pattern Schematics repeat a pattern over an area: walls, roads, fields."],
          ["Share designs: schematic files can be passed between friends, so a good house design can become a "
           "whole street.",
           "The Schematicannon uses real blocks and gunpowder - nothing is free."]),
    entry("travel", "Getting Around", "create:track",
          ["There are $(l)no teleporters$() on this server. Every road, rail line and airship is something someone "
           "built, and that is the point.",
           ["Early: boats on rivers, horses, a road of path blocks.",
            "Create trains (with Steam 'n' Rails): stations, schedules and signals.",
            "Airships and planes (Create Aeronautics)."]],
          ["Shared lines between divisions are a great first alliance. A station in every base and the map gets "
           "small fast.",
           "Ping Wheel (side mouse button) marks a spot for everyone nearby to see."]),
])
