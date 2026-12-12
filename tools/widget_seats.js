// Seat dots of the next home game for the phone's big widget, placed exactly like the page's
// seat view (site/seatfit.js): <site>/widget-seats.json = {"id", "r": dot radius,
// "d": "x,y,category,max radius;..."} in map units (the page's 1000 x 1000 map).
// Usage: node tools/widget_seats.js _site
"use strict";
const fs = require("fs");
const path = require("path");
const { fitSeats, neighbours, seatRadius } = require("../site/seatfit.js");

const dir = process.argv[2] || "_site";
const widget = JSON.parse(fs.readFileSync(path.join(dir, "widget.json"), "utf8"));
const out = path.join(dir, "widget-seats.json");
if (!widget.game) { fs.writeFileSync(out, "{}"); console.log("widget-seats: no next game"); process.exit(0); }
const data = JSON.parse(fs.readFileSync(path.join(dir, "data.json"), "utf8"));
const game = data.games.find((g) => g.id === widget.game.id);
const shapes = (game && data.shapes[game.conf]) || [];
let all = {};
try { all = JSON.parse(fs.readFileSync(path.join(dir, "seats", widget.game.id + ".json"), "utf8")); } catch (e) { /* none yet */ }

// the same steps as drawMapSeats() in index.html
const polys = shapes.map(([id, pts]) => [id, pts.split(" ").map((p) => p.split(",").map(Number))]);
const allP = polys.filter(([id]) => (all[id] || []).some((q) => q[4] !== "X")).map((x) => x[1]);
const fitted = [];
for (const [id, poly] of polys) {
  const list = (all[id] || []).filter((q) => q[4] !== "X");
  if (list.length) fitted.push(fitSeats(list, poly, neighbours(poly, allP)));
}
const r = fitted.length ? seatRadius(fitted) : 0;
const dots = [];
for (const f of fitted) for (const [x, y, cat, rmax] of f) dots.push(`${x.toFixed(1)},${y.toFixed(1)},${cat},${Math.min(r, rmax).toFixed(2)}`);
fs.writeFileSync(out, JSON.stringify({ id: widget.game.id, r: +r.toFixed(2), d: dots.join(";") }));
console.log(`widget-seats: ${dots.length} seats of ${widget.game.id}`);
