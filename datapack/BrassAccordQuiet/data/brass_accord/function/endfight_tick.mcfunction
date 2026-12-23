# The dragon fight mod looks through every entity about ten times a tick. Do that only while somebody is in the End,
# and otherwise once a second (so its music still stops after leaving).
scoreboard players add #accord_end accord_timer 1
execute in minecraft:the_end if entity @a[distance=0..] run scoreboard players set #accord_end accord_timer 20
execute if score #accord_end accord_timer matches 20.. run function brass_accord:endfight_run
