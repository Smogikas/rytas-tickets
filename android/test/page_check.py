"""Page check before publishing a page change: the branch's site/ with the live data, served
locally, in Chromium: arena seat view (light, dark) and the games tab, no script errors.
Also builds widget-seats.json with tools/widget_seats.js. Screenshots go to shots/."""
import json
import os
import subprocess
import sys
import urllib.request
from pathlib import Path

from playwright.sync_api import sync_playwright

LIVE = "https://smogikas.github.io/rytas-tickets/"
site = Path("preview")
(site / "seats").mkdir(parents=True, exist_ok=True)
for f in ("data.json", "widget.json"):
    (site / f).write_bytes(urllib.request.urlopen(LIVE + f, timeout=30).read())
gid = json.loads((site / "widget.json").read_text())["game"]["id"]
(site / "seats" / f"{gid}.json").write_bytes(urllib.request.urlopen(f"{LIVE}seats/{gid}.json", timeout=30).read())
for f in ("index.html", "seatfit.js"):
    (site / f).write_bytes(Path("site", f).read_bytes())
# a neutral test picture for the court's centre circle (the real one comes from the Sheet)
(site / "center.svg").write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><circle cx="50" cy="50" r="46" '
                                 'fill="#E08A1E" stroke="#5A2E0E" stroke-width="4"/><path d="M4 50h92M50 4v92" stroke="#5A2E0E" '
                                 'stroke-width="4" fill="none"/></svg>')
d = json.loads((site / "data.json").read_text())
d["center"] = "center.svg?v=test"
(site / "data.json").write_text(json.dumps(d))
subprocess.run(["node", "tools/widget_seats.js", str(site)], check=True)
os.makedirs("shots", exist_ok=True)
(Path("shots") / "widget-seats.json").write_bytes((site / "widget-seats.json").read_bytes())

server = subprocess.Popen([sys.executable, "-m", "http.server", "8765", "-d", str(site)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
errors = []
try:
    with sync_playwright() as p:
        b = p.chromium.launch()
        for theme in ("light", "dark"):
            pg = b.new_page(viewport={"width": 1200, "height": 1400}, color_scheme=theme)
            pg.on("pageerror", lambda e: errors.append(str(e)))
            pg.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
            pg.goto("http://localhost:8765/", wait_until="networkidle")
            pg.wait_for_timeout(1500)
            if theme == "light":
                pg.screenshot(path="shots/page-games.png")
            pg.get_by_role("button", name="Arenos planas").first.click()
            pg.wait_for_timeout(1200)
            if pg.locator('svg.map image[href^="center.svg"]').count() < 1:
                errors.append(f"no centre picture on the arena map ({theme})")
            pg.screenshot(path=f"shots/page-arena-{theme}.png")
            pg.get_by_role("button", name="Vietos").first.click()
            pg.wait_for_timeout(2500)
            n = pg.locator("#mapSeats circle").count()
            print(theme, "seat dots on the page:", n)
            if n < 100:
                errors.append(f"only {n} seat dots in the page's seat view ({theme})")
            pg.screenshot(path=f"shots/page-seats-{theme}.png")
        b.close()
finally:
    server.terminate()
print("errors:", errors)
sys.exit(1 if errors else 0)
