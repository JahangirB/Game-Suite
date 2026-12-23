#!/usr/bin/env node
// How the two hard puzzle makers work, Jigsaw and Sums, tested before the build. The app's Kotlin
// versions follow this. Run: node reference.mjs [puzzles of each kind, 40]
let seed = 20261223;
const rnd = () => { seed = (seed + 0x6d2b79f5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 2 ** 32; };
const pick = (a) => a[Math.floor(rnd() * a.length)];
const shuffle = (a) => { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const N9 = [...Array(9).keys()], CELLS = [...Array(81).keys()], ALL = 0b1111111110;
const beside = (i) => [i % 9 ? i - 1 : -1, i % 9 < 8 ? i + 1 : -1, i - 9, i + 9].filter((x) => x >= 0 && x < 81);
const BOXES = CELLS.map((i) => 3 * Math.floor(i / 27) + Math.floor((i % 9) / 3));

/** Solver over units of nine cells; [allow](i, grid) can narrow a cell further (Sums). */
class Solver {
  constructor(regions, allow = null) {
    this.units = [...N9.map((r) => N9.map((c) => r * 9 + c)), ...N9.map((c) => N9.map((r) => r * 9 + c)), ...N9.map((g) => CELLS.filter((i) => regions[i] === g))];
    this.of = CELLS.map((i) => this.units.flatMap((u, k) => (u.includes(i) ? [k] : [])));
    this.grid = Array(81).fill(0); this.used = Array(27).fill(0); this.allow = allow;
  }
  set(i, d) { this.grid[i] = d; for (const k of this.of[i]) this.used[k] |= 1 << d; }
  unset(i) { for (const k of this.of[i]) this.used[k] &= ~(1 << this.grid[i]); this.grid[i] = 0; }
  /** The empty cell with the fewest choices, and those choices (-1: the board is full). */
  next() {
    let best = [-1, 0], fewest = 10;
    for (const i of CELLS) {
      if (this.grid[i]) continue;
      let m = ALL; for (const k of this.of[i]) m &= ~this.used[k];
      if (this.allow) m &= this.allow(i, this.grid);
      let n = 0; for (let t = m; t; t &= t - 1) n++;
      if (n < fewest) { best = [i, m]; fewest = n; if (n <= 1) break; }
    }
    return best;
  }
  /** Up to [limit] answers; more than [budget] steps counts as too many. [order] fills at random and stops at one. */
  search(limit, budget, order = (a) => a, keep = false) {
    let steps = 0, found = 0;
    const go = () => {
      if (++steps > budget) return;
      const [i, m] = this.next();
      if (i < 0) { found++; return; }
      for (const d of order(N9.map((x) => x + 1).filter((x) => (m >> x) & 1))) {
        this.set(i, d); go();
        if (keep && found) return;
        this.unset(i);
        if (found >= limit || steps > budget) return;
      }
    };
    go();
    return steps > budget ? Infinity : found;
  }
}

/** Nine pieces of nine joined cells: start from the boxes, swap cells across borders, keep half-turn symmetry. */
export function pieces(swaps = 26) {
  let R = BOXES.slice();
  const joined = (T, g) => { const c = CELLS.filter((i) => T[i] === g); const seen = new Set([c[0]]), q = [c[0]]; while (q.length) for (const x of beside(q.pop())) if (T[x] === g && !seen.has(x)) { seen.add(x); q.push(x); } return c.length === 9 && seen.size === 9; };
  for (let done = 0, tries = 0; done < swaps && tries < 20000; tries++) {
    const a = pick(CELLS), g = R[a], h = pick(beside(a).map((x) => R[x]).filter((x) => x !== g));
    if (h === undefined) continue;
    const b = pick(CELLS.filter((i) => R[i] === h && i !== a && beside(i).some((x) => R[x] === g)));
    if (b === undefined) continue;
    const T = R.slice(); T[a] = h; T[b] = g;
    if (80 - a !== b) { T[80 - a] = 8 - h; T[80 - b] = 8 - g; }
    if (N9.every((k) => joined(T, k)) && T.every((v, i) => T[80 - i] === 8 - v)) { R = T; done++; }
  }
  return R;
}

/** Takes numbers out in random order while one answer remains. */
function thin(regions, solution, holes, allow = null) {
  const s = new Solver(regions, allow); solution.forEach((d, i) => s.set(i, d));
  let removed = 0;
  for (const i of shuffle(CELLS.slice())) { if (removed >= holes) break; const d = s.grid[i]; s.unset(i); if (s.search(2, 20000) === 1) removed++; else s.set(i, d); }
  return { puzzle: s.grid.slice(), removed };
}

/** Some piece sets have no quick full board (one took 18 s), so give up after 1,500 steps, twice, and cut new pieces. */
export function jigsaw(holes) {
  for (;;) {
    const regions = pieces();
    for (let t = 0; t < 2; t++) { const s = new Solver(regions); if (s.search(1, 1500, shuffle, true) === 1) return { regions, solution: s.grid.slice(), ...thin(regions, s.grid, holes) }; }
  }
}

/** Groups of 2 to 4 joined cells (5 when a lone cell joins one) with no repeated number, and their totals. */
export function sums(holes) {
  const full = new Solver(BOXES); while (full.search(1, 20000, shuffle, true) !== 1) full.grid.forEach((d, i) => d && full.unset(i));
  const sol = full.grid.slice(), of = Array(81).fill(-1), groups = [];
  const fits = (g, x) => !g.some((y) => sol[y] === sol[x]);
  for (const i of shuffle(CELLS.slice())) {
    if (of[i] >= 0) continue;
    const g = [i], want = 2 + Math.floor(rnd() * 3); of[i] = groups.length;
    while (g.length < want) { const x = pick(g.flatMap(beside).filter((y) => of[y] < 0 && fits(g, y))); if (x === undefined) break; g.push(x); of[x] = groups.length; }
    groups.push(g);
  }
  for (const g of groups) if (g.length === 1) { const k = beside(g[0]).map((y) => of[y]).find((n) => groups[n] !== g && groups[n].length < 5 && fits(groups[n], g[0])); if (k !== undefined) { groups[k].push(g[0]); of[g[0]] = k; g.length = 0; } }
  const total = groups.map((g) => g.reduce((a, i) => a + sol[i], 0));
  // What a group's total still allows in cell i, from the smallest and largest its other empty cells can add.
  const allow = (i, grid) => {
    const g = groups[of[i]]; let left = total[of[i]], seen = 0, others = -1;
    for (const x of g) if (grid[x]) { left -= grid[x]; seen |= 1 << grid[x]; } else others++;
    const free = N9.map((x) => x + 1).filter((d) => !((seen >> d) & 1)), add = (a) => a.slice(0, others).reduce((x, y) => x + y, 0);
    const lo = left - add(free.slice().reverse()), hi = left - add(free);
    return free.filter((d) => d >= lo && d <= hi).reduce((m, d) => m | (1 << d), 0);
  };
  return { groups, of, total, allow, solution: sol, ...thin(BOXES, sol, holes, allow) };
}

const count = Number(process.argv[2] || 40);
for (const [name, make, levels] of [['Jigsaw', jigsaw, [30, 38, 46, 50, 54, 56]], ['Sums', sums, [40, 50, 58, 64, 68, 72]]]) for (const holes of levels) {
  let worst = 0, wrong = 0, short = 0;
  for (let n = 0; n < count; n++) {
    const t = Date.now(), p = make(holes); worst = Math.max(worst, Date.now() - t);
    const s = new Solver(p.regions || BOXES, p.allow); p.puzzle.forEach((d, i) => d && s.set(i, d));
    const right = s.search(2, 5e6) === 1 && new Solver(p.regions || BOXES).units.every((u) => new Set(u.map((i) => p.solution[i])).size === 9) && (!p.groups || p.groups.every((g) => new Set(g.map((i) => p.solution[i])).size === g.length));
    if (!right) wrong++; if (p.removed < holes) short++;
  }
  console.log(`${name}, ${holes} to fill: ${count} puzzles, ${wrong} wrong, ${short} with fewer to fill, slowest ${worst} ms`);
}
