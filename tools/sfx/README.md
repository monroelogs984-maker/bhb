# Combat sound pipeline

How `assets/bromax_battle/sounds/combat/*.ogg` were made (needs ffmpeg with libvorbis; plain Python, no packages).
Sources and licenses: see `/CREDITS.md`.

1. Download the source packs from OpenGameArt into a work folder (`x/med1/` for the medieval swings,
   `x/hits/hits/` for the hits pack).
2. `cut.py "x/med1/Katana Swing.wav" cuts/katana 25 400`: cuts each swing out by its loudness peak and
   prints its signal-to-noise; repeat for Dagger, Seax and Axe. Only takes with SNR of about 40 dB or more were kept.
3. `process.py out`: high-pass, fades, loudness matched (swings -9 dBFS, hits -8 dBFS at their loudest
   10 ms), limited so the decoded Vorbis never clips, saved as 44.1 kHz mono Ogg Vorbis q5.
4. `takes.py` / `one.py` describe recordings (length, loudness, brightness) for picking takes.

Dropped on purpose: Spear and Sabre swings (too much hiss once level-matched), axe take 03 and dagger take 03
(handling clicks), the StarNinjas clashes (clipped), the qubodup punches and meat hits (ringing / messy).
