// Seat placement for the arena map's seat view ("Vietos"). Shared by the page (index.html) and
// tools/widget_seats.js, which gives the phone widget the same dot positions as the page.
"use strict";

// label point of a section outline: area-weighted centroid (a notch or an extra corner
// doesn't pull it toward the edge), the corner average if the outline is degenerate
function polyCenter(n){
  let A = 0, x = 0, y = 0;
  for (let i = 0; i < n.length; i++){
    const [x0, y0] = n[i], [x1, y1] = n[(i + 1) % n.length], c = x0 * y1 - x1 * y0;
    A += c; x += (x0 + x1) * c; y += (y0 + y1) * c;
  }
  if (Math.abs(A) < 1e-6) return [n.reduce((a, p) => a + p[0], 0) / n.length, n.reduce((a, p) => a + p[1], 0) / n.length];
  return [x / (3 * A), y / (3 * A)];
}

// Seat view of the arena map. Seat positions come from each section's own seat plan (its own
// coordinates), so every section's seats are fitted into its shape on the map: turned so that
// row 1 faces the court, stretched to the shape, then shrunk until every seat is inside it.
const COURT = { x0: 390, x1: 615, y0: 170, y1: 600 };   // the court on the map
function inPoly(x, y, n){
  let c = false;
  for (let i = 0, j = n.length - 1; i < n.length; j = i++){
    const [xi, yi] = n[i], [xj, yj] = n[j];
    if ((yi > y) !== (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c;
  }
  return c;
}
// smallest rectangle around a shape: its two axes (the shape's own orientation)
function rectAxes(n){
  const p = n.slice().sort((a, b) => a[0] - b[0] || a[1] - b[1]), cr = (o, a, b) => (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
  const lo = [], hi = [];
  for (const q of p){ while (lo.length > 1 && cr(lo[lo.length - 2], lo[lo.length - 1], q) <= 0) lo.pop(); lo.push(q); }
  for (const q of p.slice().reverse()){ while (hi.length > 1 && cr(hi[hi.length - 2], hi[hi.length - 1], q) <= 0) hi.pop(); hi.push(q); }
  const h = lo.slice(0, -1).concat(hi.slice(0, -1));
  let best = null;
  for (let i = 0; i < h.length; i++){
    const a = h[i], b = h[(i + 1) % h.length], l = Math.hypot(b[0] - a[0], b[1] - a[1]); if (!l) continue;
    const e = [(b[0] - a[0]) / l, (b[1] - a[1]) / l], m = [-e[1], e[0]];
    const pe = h.map((q) => q[0] * e[0] + q[1] * e[1]), pm = h.map((q) => q[0] * m[0] + q[1] * m[1]);
    const area = (Math.max(...pe) - Math.min(...pe)) * (Math.max(...pm) - Math.min(...pm));
    if (!best || area < best.area) best = { area, e, m };
  }
  return best || { e: [1, 0], m: [0, 1] };
}
function polyEdgeDist(x, y, n){
  let best = Infinity;
  for (let i = 0; i < n.length; i++){
    const a = n[i], b = n[(i + 1) % n.length], dx = b[0] - a[0], dy = b[1] - a[1], l = dx * dx + dy * dy;
    let k = l ? ((x - a[0]) * dx + (y - a[1]) * dy) / l : 0; k = Math.max(0, Math.min(1, k));
    best = Math.min(best, Math.hypot(x - a[0] - k * dx, y - a[1] - k * dy));
  }
  return best;
}
// Some section outlines overlap on the map (VIP over 120-121, 113 over 114): the larger
// section keeps its seats clear of the smaller one's outline, so no two dots sit on each other.
function polyArea(n){ let a = 0; for (let i = 0; i < n.length; i++){ const p = n[i], q = n[(i + 1) % n.length]; a += p[0] * q[1] - q[0] * p[1]; } return Math.abs(a) / 2; }
function polysOverlap(a, b){
  const bx = (p) => [Math.min(...p.map((q) => q[0])), Math.max(...p.map((q) => q[0])), Math.min(...p.map((q) => q[1])), Math.max(...p.map((q) => q[1]))];
  const A = bx(a), B = bx(b);
  if (A[0] >= B[1] || B[0] >= A[1] || A[2] >= B[3] || B[2] >= A[3]) return false;
  if (a.some(([x, y]) => inPoly(x, y, b)) || b.some(([x, y]) => inPoly(x, y, a))) return true;
  const cr = (o, p, q) => (p[0] - o[0]) * (q[1] - o[1]) - (p[1] - o[1]) * (q[0] - o[0]);
  for (let i = 0; i < a.length; i++) for (let j = 0; j < b.length; j++){
    const p1 = a[i], p2 = a[(i + 1) % a.length], q1 = b[j], q2 = b[(j + 1) % b.length];
    if (cr(p1, p2, q1) * cr(p1, p2, q2) < 0 && cr(q1, q2, p1) * cr(q1, q2, p2) < 0) return true;
  }
  return false;
}
function neighbours(n, all){
  const area = polyArea(n);
  return all.filter((o) => o !== n && polyArea(o) < area && polysOverlap(n, o));
}
function fitSeats(list, n, others = []){
  const [cx, cy] = polyCenter(n);
  // the shape's own axes: u away from the court (from the nearest point of the court), v along it
  const out = [cx - Math.max(COURT.x0, Math.min(COURT.x1, cx)), cy - Math.max(COURT.y0, Math.min(COURT.y1, cy))];
  const { e, m } = rectAxes(n);
  const de = out[0] * e[0] + out[1] * e[1], dm = out[0] * m[0] + out[1] * m[1];
  let u = Math.abs(de) > Math.abs(dm) ? e : m;
  if (u[0] * out[0] + u[1] * out[1] < 0) u = [-u[0], -u[1]];
  const v = [-u[1], u[0]];
  const P = n.map((q) => [q[0] * u[0] + q[1] * u[1], q[0] * v[0] + q[1] * v[1]]);
  const u0 = Math.min(...P.map((q) => q[0])), u1 = Math.max(...P.map((q) => q[0]));
  const spanAt = (t) => {                                  // the shape's extent along the court at depth t
    const xs = [];
    for (let i = 0; i < P.length; i++){
      const [a0, b0] = P[i], [a1, b1] = P[(i + 1) % P.length];
      if ((a0 - t) * (a1 - t) <= 0 && a0 !== a1) xs.push(b0 + (b1 - b0) * (t - a0) / (a1 - a0));
    }
    return xs.length >= 2 ? [Math.min(...xs), Math.max(...xs)] : null;
  };
  // distance from a point (in u,v terms) to the shape's outline
  const edgeDist = (t, sv) => {
    let best = Infinity;
    for (let i = 0; i < P.length; i++){
      const [a0, b0] = P[i], [a1, b1] = P[(i + 1) % P.length], du = a1 - a0, dv = b1 - b0, l = du * du + dv * dv;
      let k = l ? ((t - a0) * du + (sv - b0) * dv) / l : 0; k = Math.max(0, Math.min(1, k));
      best = Math.min(best, Math.hypot(t - a0 - k * du, sv - b0 - k * dv));
    }
    return best;
  };
  const inside = (t, sv) => inPoly(u[0] * t + v[0] * sv, u[1] * t + v[1] * sv, n);
  const near = others.map((o) => ({ p: o, box: [Math.min(...o.map((q) => q[0])), Math.max(...o.map((q) => q[0])), Math.min(...o.map((q) => q[1])), Math.max(...o.map((q) => q[1]))] }));
  const valid = (t, sv, m) => {
    if (!inside(t, sv) || edgeDist(t, sv) < m) return false;
    const x = u[0] * t + v[0] * sv, y = u[1] * t + v[1] * sv;
    for (const o of near){
      const b = o.box;
      if (x < b[0] - m || x > b[1] + m || y < b[2] - m || y > b[3] + m) continue;
      if (inPoly(x, y, o.p) || polyEdgeDist(x, y, o.p) < m) return false;
    }
    return true;
  };
  // the usable stretch of a row at depth t: inside the shape and at least m from any outline
  const usable = (t, m) => {
    const sp = spanAt(t); if (!sp) return null;
    // the longest unbroken stretch (a notch in the outline splits a row)
    let best = null, run = null; const stp = Math.max(0.3, (sp[1] - sp[0]) / 80);
    for (let sv = sp[0]; sv <= sp[1] + 1e-9; sv += stp){
      if (valid(t, sv, m)){ run = run ? [run[0], sv] : [sv, sv]; if (!best || run[1] - run[0] > best[1] - best[0]) best = run.slice(); }
      else run = null;
    }
    return best;
  };
  // the seat plan's own rows and columns: depth axis where the row numbers grow (snapped to the plan's x/y)
  const rnum = list.map((q) => parseFloat(q[0]));
  let dd = [0, 1];
  const pts = list.filter((_q, i) => isFinite(rnum[i]));
  if (new Set(pts.map((q) => q[0])).size > 1){
    const rs = pts.map((q) => parseFloat(q[0])), mr = rs.reduce((a, r) => a + r, 0) / rs.length;
    const mx = pts.reduce((a, q) => a + q[2], 0) / pts.length, my = pts.reduce((a, q) => a + q[3], 0) / pts.length;
    let sx = 0, sy = 0; pts.forEach((q, i) => { sx += (q[2] - mx) * (rs[i] - mr); sy += (q[3] - my) * (rs[i] - mr); });
    dd = Math.abs(sx) > Math.abs(sy) ? [Math.sign(sx) || 1, 0] : [0, Math.sign(sy) || 1];
  }
  const da = [-dd[1], dd[0]];
  const A = list.map((q) => q[2] * da[0] + q[3] * da[1]), B = list.map((q) => q[2] * dd[0] + q[3] * dd[1]);
  // rows exactly as in the seat plan (its row labels), in order front to back; columns in units of the
  // usual distance between neighbouring seats of a row (gaps and aisles kept, half steps for staggering)
  const byRow = {};
  list.forEach((q, i) => { (byRow[q[0]] = byRow[q[0]] || []).push(i); });
  const rowKeys = Object.keys(byRow).sort((x, y) => byRow[x].reduce((a, i) => a + B[i], 0) / byRow[x].length - byRow[y].reduce((a, i) => a + B[i], 0) / byRow[y].length);
  const nb = [];
  for (const k of rowKeys){ const xs = byRow[k].map((i) => A[i]).sort((a, b) => a - b); for (let i = 1; i < xs.length; i++) if (xs[i] - xs[i - 1] > 0.5) nb.push(xs[i] - xs[i - 1]); }
  nb.sort((a, b) => a - b);
  const seatGap = nb.length ? nb[Math.floor(nb.length / 2)] : 1;
  const minA = Math.min(...A);
  const cI = A.map((x) => Math.round((x - minA) / seatGap * 2) / 2);
  const means = rowKeys.map((k) => byRow[k].reduce((a, i) => a + B[i], 0) / byRow[k].length);
  const rg = means.slice(1).map((x, i) => x - means[i]).filter((g) => g > 0.5).sort((a, b) => a - b);
  const rowGap = rg.length ? rg[Math.floor(rg.length / 2)] : 1;
  const rI = new Array(list.length);
  rowKeys.forEach((k, j) => { const ri = Math.round((means[j] - means[0]) / rowGap * 2) / 2; for (const i of byRow[k]) rI[i] = ri; });
  const nR = Math.max(...rI) + 1, rowsOf = {};
  list.forEach((_q, i) => { (rowsOf[rI[i]] = rowsOf[rI[i]] || []).push(i); });
  const place = (m) => {
    // rows evenly from front to back: the first and last row where a row has (nearly) its full width,
    // i.e. not squeezed by a slanted front or back edge
    const D = u1 - u0;
    const roomy = (t) => { const a = usable(t, m), b = spanAt(t); return a && b && a[1] - a[0] >= 0.85 * (b[1] - b[0] - 2 * m); };
    let tA = u0 + m, tB = u1 - m;
    while (tA < u0 + D / 2 && !roomy(tA)) tA += Math.max(0.2, m / 4);
    while (tB > u0 + D / 2 && !roomy(tB)) tB -= Math.max(0.2, m / 4);
    if (tB <= tA){ tA = u0 + D * 0.25; tB = u0 + D * 0.75; }
    let stepD = nR > 1 ? (tB - tA) / (nR - 1) : D;
    // widest row stretch at the middle depth, for the spacing along a row
    const midU = usable((u0 + u1) / 2, m) || spanAt((u0 + u1) / 2) || [0, 1];
    const nC = Math.max(...cI) - Math.min(...cI);
    let stepA = nC > 0 ? (midU[1] - midU[0]) / nC : stepD || 1;
    // keep the spacing along a row and between rows within 1.4x of each other (no stripes)
    stepA = Infinity;                                   // each row is stretched across the shape (spacing may differ)
    const t0 = nR > 1 ? tA : u0 + D / 2;
    const rowSteps = [];
    const pos = new Array(list.length), cap = new Array(list.length);
    // first each row's stretch and how far apart its seats would be if it filled it
    const rows = Object.entries(rowsOf).map(([r, idx]) => {
      const t = t0 + Number(r) * stepD;
      const c0 = Math.min(...idx.map((i) => cI[i])), c1 = Math.max(...idx.map((i) => cI[i]));
      // the row's stretch at least m inside the outline; if nothing qualifies, the shape's width there less m
      let sp = usable(t, m);
      if (!sp){ const full = spanAt(t) || midU, w = full[1] - full[0], inset = Math.min(m, w / 2 - 0.01); sp = [full[0] + inset, full[1] - inset]; }
      return { idx, t, c0, c1, sp, fill: c1 > c0 ? (sp[1] - sp[0]) / (c1 - c0) : null };
    });
    // a short row (113's 2-seat front rows) is not pulled apart to the shape's edges: no row is spaced
    // more than 1.5x the section's usual spacing, it stays compact at its place in the plan
    const fills = rows.map((x) => x.fill).filter((x) => x).sort((a, b) => a - b);
    const usual = fills.length ? fills[Math.floor(fills.length / 2)] : stepD;
    const cMid = (Math.min(...cI) + Math.max(...cI)) / 2;
    for (const { idx, t, c0, c1, sp, fill } of rows){
      const rowStep = fill ? Math.min(fill, 1.5 * usual) : stepD;
      if (fill) rowSteps.push(rowStep);
      // the row centred where the plan has it relative to the section's columns, kept inside its stretch
      const rowMid = (sp[0] + sp[1]) / 2, half = (c1 - c0) / 2 * rowStep;
      let off = rowMid + ((c0 + c1) / 2 - cMid) * rowStep;
      off = Math.max(sp[0] + half, Math.min(sp[1] - half, off));
      for (const i of idx){ pos[i] = [t, off + (cI[i] - (c0 + c1) / 2) * rowStep]; cap[i] = 0.45 * Math.min(rowStep, stepD); }
    }
    // the section's usual spacing (between rows, and in a typical row); each seat also has its own row's limit
    rowSteps.sort((a, b) => a - b);
    const typical = rowSteps.length ? rowSteps[Math.floor(rowSteps.length / 2)] : stepD;
    return { pos, cap, step: Math.min(stepD, typical) };
  };
  // two passes: the margin from the outline follows the spacing
  let res = place(0.42 * (u1 - u0) / nR);
  const margin = 0.47 * res.step;
  res = place(margin);
  // [x, y, category, the largest dot that keeps clear of its row neighbours and of the outline]
  const seats = list.map((q, i) => {
    const [t, sv] = res.pos[i], x = u[0] * t + v[0] * sv, y = u[1] * t + v[1] * sv;
    let room = edgeDist(t, sv);                                   // never larger than the distance to an outline
    for (const o of near){ const bb = o.box; if (x > bb[0] - 10 && x < bb[1] + 10 && y > bb[2] - 10 && y < bb[3] + 10) room = Math.min(room, polyEdgeDist(x, y, o.p)); }
    return [x, y, q[4], Math.min(res.cap[i], 0.98 * margin, 0.98 * room)];
  });
  seats.step = res.step;
  return seats;
}

// one dot size for every seat: from the tightest section's grid step (so no dots touch)
function seatRadius(fitted){
  const steps = fitted.filter((f) => f.length >= 20).map((f) => f.step).filter((x) => x > 0).sort((a, b) => a - b);
  const tight = steps.length ? steps[Math.floor(steps.length * 0.2)] : 4;      // the tighter sections set the size
  return Math.min(2.6, tight * 0.42);
}

if (typeof module !== "undefined") module.exports = { COURT, polyCenter, inPoly, polyArea, neighbours, fitSeats, seatRadius };
