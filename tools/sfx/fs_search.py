"""Search Freesound (CC0 only) and list short sounds: id, user, duration, downloads, title, hq preview url.
Usage: fs_search.py <out.tsv> <query> [<query> ...]   (2 pages per query, by downloads)"""
import html, re, subprocess, sys, time, urllib.parse

out, queries = sys.argv[1], sys.argv[2:]
seen = {}
for q in queries:
    for page in (1, 2):
        url = ("https://freesound.org/search/?q=" + urllib.parse.quote_plus(q)
               + "&f=license%3A%22Creative+Commons+0%22&s=Downloads+%28most+first%29&page=" + str(page))
        s = subprocess.run(["curl", "-sL", "-A", "Mozilla/5.0", url], capture_output=True, text=True).stdout
        for m in re.finditer(r'<div\s+class="bw-player"(.*?)>', s, re.S):
            a = dict(re.findall(r'data-([a-z-]+)="([^"]*)"', m.group(1)))
            if "sound-id" not in a: continue
            sid = a["sound-id"]
            try: dur = float(a.get("duration", "99"))
            except ValueError: dur = 99
            if sid in seen or dur > 1.6: continue
            seen[sid] = (sid, a.get("username", ""), f"{dur:.2f}", a.get("num-downloads", "0"),
                         html.unescape(a.get("title", "")).replace("\t", " "),
                         a.get("ogg", "").replace("-lq.ogg", "-hq.ogg"), q)
        time.sleep(1.0)
with open(out, "w") as f:
    for row in sorted(seen.values(), key=lambda r: -int(r[3] or 0)):
        f.write("\t".join(row) + "\n")
print(len(seen), "sounds")
