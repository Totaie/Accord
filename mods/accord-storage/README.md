# Accord Storage

A server add-on for [Tom's Simple Storage](https://modrinth.com/mod/toms-storage) 2.4.2 (NeoForge 1.21.1). With a big
network, hoppers and terminals made the server search every slot again on every tick. With this mod:

- an item that did not fit anywhere is tried again after 0.4 seconds, not every tick (or at once when something left the
  network);
- finding the inventory behind a slot is a direct lookup instead of a search;
- an open terminal reads the storage 4 times a second, and at once after the player's own clicks, instead of every tick;
- shift + left click on the result of a crafting terminal crafts what lies in the grid, like a crafting table; shift + right click
  makes a full stack from the storage (before, both did);
- two bugs are gone: an inventory without slots no longer shifts the others, and a network no longer stays blocked after
  an error in one of its inventories.

It is only needed on the server.

Build: `python3 ../../tools/fetch_libs.py accord-storage`, then `./gradlew build`.
