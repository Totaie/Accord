# Etched 5.1.0, patched

[Etched](https://github.com/jacksonhardaway/etched) puts songs from the internet on music discs. In version 5.1.0 many
links no longer play. This patch, against the 1.21.1 (NeoForge) source of 5.1.0:

- reads SoundCloud links again, including shortened and share links;
- plays AAC streams and fragmented MP4 files, next to MP3 and OGG;
- follows playlists (`.m3u`) and radio streams with song titles in them, and reconnects when a stream drops;
- looks at the data instead of trusting the file name or the server's content type;
- cuts album cover pictures square, and shows a picture for songs that a server keeps for its players: of
  `/radio/<32 hex digits>.mp3` it asks for the same address with `.jpg`;
- comes with tests for all of that.

```sh
git clone --branch 1.21.x https://github.com/jacksonhardaway/etched && cd etched
git checkout 9cecd79   # the 5.1.0 source this patch was made against
git apply path/to/etched-5.1.0-accord3.patch
./gradlew build
```

Etched is by Moonflower Studio. Its code is GPL-3.0, and so is this patch ([LICENSE](LICENSE)). Etched's textures and
sounds are all rights reserved and are not included here.
