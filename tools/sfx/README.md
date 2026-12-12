# Combat sound pipeline

How `assets/bromax_battle/sounds/combat/*.ogg` were made (needs ffmpeg with libvorbis; plain Python, no packages).
Sources and licenses: see `/CREDITS.md`. Only CC0 / public domain sounds are used.

Current set (2026-12-12, second pass, after the first set sounded muffled):
1. `fs_search.py swings.tsv "sword swing" ...` lists short CC0 sounds on Freesound and their 192 kbps previews
   (the low-quality previews are cut off at ~11 kHz: never use those).
2. `crisp.py <files>` measures what made the first set sound muffled: time to reach full loudness (the old
   swings took 100-150 ms, vanilla's sweep 50 ms), length, treble above 3 and 6 kHz, and clipping.
   Picks: rise <= ~60 ms, short, unclipped, each license checked on the sound's own page.
3. `process2.py out`: trims to the sound, keeps its own attack, high-passes at 60 Hz, matches loudness
   (swings -9 dBFS, hits -8 dBFS at their loudest 10 ms), limits so decoded Vorbis never clips,
   44.1 kHz mono Ogg Vorbis q6, and writes `sources.tsv` for the credits.

`takes.py`, `cut.py`, `one.py` and `process.py` made the first set (medieval recordings + Independent.nu hits)
and are kept for splitting long multi-take recordings.
