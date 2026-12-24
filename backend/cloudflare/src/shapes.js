// Sudoku boards made of joined grids: the same shapes as the app's game/SudokuShape.kt. Each grid
// is a 9 x 9 Sudoku at a (row, column) in cells; overlapping boxes belong to every grid covering
// them. A board is size x size characters, row-major: digits, '0' for empty, '-' off the board.
// A twist is one grid with a rule added; Jigsaw, Sums and Hidden word also carry `marks`.

export const SHAPES = {
  classic: [[0, 0]],
  twin: [[0, 0], [6, 6]],
  stairs: [[0, 0], [6, 6], [12, 12]],
  cross: [[0, 0], [0, 12], [6, 6], [12, 0], [12, 12]],
  windmill: [[0, 3], [3, 12], [6, 6], [12, 9], [9, 0]],
  butterfly: [[0, 0], [0, 3], [3, 0], [3, 3]],
  fan: [[0, 0], [3, 3], [6, 6]],
  heart: [[0, 0], [0, 6], [6, 3]],
  // Wider than tall: the three empty rows above and below keep the board square.
  smile: [[3, 0], [3, 12], [9, 3], [9, 9]],
  ring: [[0, 6], [6, 0], [6, 12], [12, 6]],
  diagonal: [[0, 0]],
  windows: [[0, 0]],
  rainbow: [[0, 0]],
  jigsaw: [[0, 0]],
  sums: [[0, 0]],
  word: [[0, 0]],
};

const NINE = [...Array(9).keys()];
/** The groups of nine a twist adds to its one grid, the same in every puzzle. */
const EXTRA = {
  diagonal: [NINE.map((i) => i * 10), NINE.map((i) => i * 9 + 8 - i)],
  windows: [[1, 1], [1, 5], [5, 1], [5, 5]].map(([r, c]) => NINE.map((i) => (r + Math.floor(i / 3)) * 9 + c + (i % 3))),
  // The same place in every box.
  rainbow: NINE.map((p) => NINE.map((b) => (Math.floor(b / 3) * 3 + Math.floor(p / 3)) * 9 + (b % 3) * 3 + (p % 3))),
};

const cache = {};
/** The shape's size, which cells are on the board, and its units (rows, columns, boxes, a twist's own groups). Jigsaw's pieces are in its marks, so it has no boxes here. */
export function geometry(key) {
  if (cache[key]) return cache[key];
  const grids = SHAPES[key];
  if (!grids) return null;
  const size = Math.max(...grids.map(([r, c]) => Math.max(r, c) + 9));
  const on = new Array(size * size).fill(false);
  const units = [];
  const boxes = new Set();
  for (const [gr, gc] of grids) {
    for (let r = 0; r < 9; r++) for (let c = 0; c < 9; c++) on[(gr + r) * size + gc + c] = true;
    for (let k = 0; k < 9; k++) {
      units.push([...Array(9)].map((_, i) => (gr + k) * size + gc + i));
      units.push([...Array(9)].map((_, i) => (gr + i) * size + gc + k));
      const br = gr + Math.floor(k / 3) * 3, bc = gc + (k % 3) * 3;
      if (key !== 'jigsaw' && !boxes.has(br * size + bc)) { boxes.add(br * size + bc); units.push([...Array(9)].map((_, i) => (br + Math.floor(i / 3)) * size + bc + (i % 3))); }
    }
  }
  units.push(...(EXTRA[key] || []));
  return (cache[key] = { key, size, cells: size * size, on, units, playable: on.filter(Boolean).length });
}

/** Whether [text] is a board of [shape]: '-' exactly off the board, digits ('0' for empty) on it. */
export function fits(shape, text) {
  const g = geometry(shape);
  if (!g || typeof text !== 'string' || text.length !== g.cells) return false;
  for (let i = 0; i < g.cells; i++) {
    const ch = text[i];
    if (g.on[i] ? !(ch >= '0' && ch <= '9') : ch !== '-') return false;
  }
  return true;
}

/** Whether the squares of a 9 x 9 board are all joined side by side. */
function joined(cells) {
  const left = new Set(cells);
  const queue = [cells[0]];
  left.delete(cells[0]);
  while (queue.length) {
    const i = queue.pop();
    for (const x of [i % 9 ? i - 1 : -1, i % 9 < 8 ? i + 1 : -1, i - 9, i + 9]) if (left.delete(x)) queue.push(x);
  }
  return left.size === 0;
}

const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz';

/**
 * What a puzzle's marks add to [shape]'s rules: `units` of nine (Jigsaw's pieces) and `sums`
 * ({ cells, total } for each group). Null when the marks don't make sense for the shape.
 */
export function readMarks(shape, marks) {
  const none = { units: [], sums: [] };
  if (shape === 'jigsaw') {
    if (typeof marks !== 'string' || !/^[0-8]{81}$/.test(marks)) return null;
    const units = NINE.map((p) => [...marks].flatMap((ch, i) => (ch === String(p) ? [i] : [])));
    return units.every((u) => u.length === 9 && joined(u)) ? { ...none, units } : null;
  }
  if (shape === 'sums') {
    const found = typeof marks === 'string' && /^([A-Za-z]{81}):([1-9][0-9]?(?:,[1-9][0-9]?)*)$/.exec(marks);
    if (!found) return null;
    const groups = [];
    for (let i = 0; i < 81; i++) {
      const g = LETTERS.indexOf(found[1][i]);
      // A new letter must be the next one in line.
      if (g > groups.length) return null;
      (groups[g] ||= []).push(i);
    }
    const totals = found[2].split(',').map(Number);
    if (totals.length !== groups.length || !groups.every((c) => c.length <= 9 && joined(c))) return null;
    return { ...none, sums: groups.map((cells, g) => ({ cells, total: totals[g] })) };
  }
  if (shape === 'word') {
    const inOrder = typeof marks === 'string' && /^[A-Z]{9}$/.test(marks) && [...marks].every((ch, i) => !i || ch > marks[i - 1]);
    return inOrder ? none : null;
  }
  return marks === undefined || marks === null || marks === '' ? none : null;
}

/**
 * Checks a puzzle a phone made: both boards fit the shape, its marks make sense, the solution is
 * full and breaks no rule, the puzzle's digits are the solution's and it leaves something to do.
 * Returns an error message, or null when it's fine.
 */
export function checkPuzzle(shape, puzzle, solution, marks = null) {
  const g = geometry(shape);
  if (!g || shape === 'classic') return 'Unknown board shape.';
  if (!fits(shape, puzzle) || !fits(shape, solution)) return 'That puzzle doesn’t fit the board.';
  const extra = readMarks(shape, marks);
  if (!extra) return 'The puzzle’s marks don’t fit the board.';
  if (solution.includes('0')) return 'The puzzle’s answer isn’t complete.';
  for (const unit of [...g.units, ...extra.units]) {
    const seen = new Set(unit.map((i) => solution[i]));
    if (seen.size !== 9) return 'The puzzle’s answer breaks the rules.';
  }
  for (const { cells, total } of extra.sums) {
    const digits = cells.map((i) => Number(solution[i]));
    if (new Set(digits).size !== digits.length || digits.reduce((a, b) => a + b, 0) !== total) return 'The puzzle’s answer breaks the rules.';
  }
  let empty = 0;
  for (let i = 0; i < g.cells; i++) {
    if (puzzle[i] === '0') empty++;
    else if (puzzle[i] !== solution[i]) return 'The puzzle doesn’t match its answer.';
  }
  if (empty < g.playable / 4) return 'The puzzle has too few empty squares.';
  return null;
}
