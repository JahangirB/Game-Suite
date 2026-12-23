// Battle rules for one room, as plain functions over a JSON-serialisable object so the
// Durable Object can store it and tests can run without Cloudflare. The rules match
// ../Code.gs; the difference is that "away" means a closed connection instead of
// missing polls.

import { generatePuzzle } from './sudoku.js';
import { SHAPES, checkPuzzle, fits as shapeFits } from './shapes.js';
import * as connect4 from './connect4.js';
import * as dots from './dots.js';
import * as memory from './memory.js';
import * as words from './words.js';
import * as draw from './draw.js';
import * as ttt from './ttt.js';
import * as dominoes from './dominoes.js';
import * as numbers from './numbers.js';
import * as clash from './clash.js';
import * as ludo from './ludo.js';
import * as grid from './grid.js';
import * as balloon from './balloon.js';
import * as codeGame from './code.js';
import * as slideGame from './slide.js';
import * as bingo from './bingo.js';
import * as golf from './golf.js';
import * as blocks from './blocks.js';
import * as ladder from './wordladder.js';
import * as hunt from './wordhuntmatch.js';

// Empty cells per level; must match Difficulty in the Android app.
export const DIFFICULTY_HOLES = { beginner: 30, easy: 38, medium: 46, hard: 50, expert: 54, master: 56 };
export const COUNTDOWN_MS = 5000;
// Avatar and reaction keys the app can show; anything else is ignored. Must match the app.
export const AVATARS = ['fox', 'cat', 'dog', 'panda', 'owl', 'frog', 'tiger', 'unicorn', 'robot', 'alien', 'lion', 'penguin'];
export const EMOJIS = ['kylian', 'thumbsup', 'clap', 'fire', 'laugh', 'wow', 'sweat', 'think', 'cool', 'heart', 'hurry', 'sideeye', 'stonks', 'galaxybrain', 'thisisfine'];
// At most one reaction per player this often.
export const EMOJI_INTERVAL_MS = 1500;
/** A line of a player's own travels as a reaction under this key, its words in `text`. Today's app drops a key it does not know. */
export const LINE_KEY = 'line';
export const LINE_MAX = 24;
/** A sticker from the downloadable packs travels as a reaction under `p:<id>` (id: lower-case letters, digits and hyphens, 32 at most). Today's app drops a key it does not know. */
export const PACK_KEY = /^p:[a-z0-9-]{1,32}$/;
/** Reactions that take the game over for a while (their song): nobody can send another meanwhile. */
export const TAKEOVER_MS = { kylian: 11000 };
// A player disconnected this long during a match loses it.
export const INACTIVE_FORFEIT_MS = 45_000;
// A paused player's match waits this long for them; then they lose it.
export const PAUSE_MS = 10 * 60_000;
// A player disconnected this long outside a match is removed (a host closes the room).
export const LOBBY_ABANDON_MS = 5 * 60_000;
// A room with nobody connected is deleted after this long (1 minute once closed).
export const ROOM_IDLE_MS = 6 * 60 * 60_000;
// Turn games can go on across time zones, a move now and then: keep their rooms a week.
export const TURN_ROOM_IDLE_MS = 7 * 24 * 60 * 60_000;
const CLOSED_ROOM_MS = 60_000;

export const GAMES = ['sudoku', 'ships', 'connect4', 'dots', 'memory', 'words', 'draw', 'ttt', 'dominoes', 'numbers', 'hockey', 'clash', 'ludo', 'grid', 'balloon', 'code', 'slide', 'bingo', 'golf', 'blocks', 'ladder', 'hunt'];
// Seats in a room, in order. Two-player games use the first two.
export const ROLES = ['host', 'guest', 'p3', 'p4'];
// How many can play each game; anything not listed is for two.
export const MAX_PLAYERS = { sudoku: 4, words: 4, draw: 4, dots: 4, memory: 4, dominoes: 4, numbers: 4, clash: 4, ludo: 4, grid: 4, balloon: 4, slide: 4, bingo: 4, golf: 4, blocks: 4, hunt: 4 };
// Each seat's one-letter mark on a turn game's board.
export const MARKS = { host: 'h', guest: 'g', p3: '3', p4: '4' };
const roleOfMark = (mark) => Object.keys(MARKS).find((r) => MARKS[r] === mark) || null;
export const maxPlayers = (game) => MAX_PLAYERS[game] || 2;
// What apps from before the version check could play; they don't say which games they know.
const OLD_APP_GAMES = ['sudoku', 'ships'];

export class GameError extends Error {
  /**
   * `fatal`: the room is gone for this player; the app returns to the start screen.
   * `reason`: a stable code the app can act on (not_found, closed, not_member, full, code_taken).
   */
  constructor(message, fatal = false, reason = null) {
    super(message);
    this.fatal = fatal;
    this.reason = reason;
  }
}

export function normalizeCode(code) {
  const clean = String(code || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (clean.length < 4 || clean.length > 12) {
    throw new GameError('The secret code must be 4 to 12 letters or digits.', true, 'bad_code');
  }
  return clean;
}

export function cleanName(name) {
  return String(name || '').replace(/\s+/g, ' ').trim().slice(0, 16) || 'Player';
}

export function cleanAvatar(avatar) {
  return AVATARS.includes(avatar) ? avatar : null;
}

/** The phone's permanent id (used for invitations); anything odd is dropped. */
export function cleanDeviceId(deviceId) {
  return /^[A-Za-z0-9-]{8,64}$/.test(String(deviceId || '')) ? String(deviceId) : null;
}

// `at` is the game the player's screen is on, or null in the menu.
function newPlayer(name, avatar, now, uuid, deviceId = null, at = null) {
  return {
    id: uuid(), name: cleanName(name), avatar: cleanAvatar(avatar), deviceId: cleanDeviceId(deviceId), emoji: null, emojiAt: 0, ready: false, difficulty: null, board: null,
    progress: 0, finishedAt: null, left: false, connected: false, awaySince: now, at,
  };
}

export function createRoom(code, hostName, now, uuid, avatar = null, deviceId = null, game = 'sudoku', games = null) {
  const open = GAMES.includes(game) ? game : 'sudoku';
  const host = newPlayer(hostName, avatar, now, uuid, deviceId, open);
  host.bigSudoku = knowsBigSudoku(games);
  host.sudokuLayouts = knowsSudokuLayouts(games);
  host.sudokuOpener = knowsSudokuOpener(games);
  host.memoryPhotos = knowsMemoryPhotos(games);
  return {
    code, game: open, createdAt: now, version: 0, emojiSeq: 0, difficulty: null, status: 'waiting', round: 0,
    puzzle: null, solution: null, startAt: null, winner: null, endReason: null,
    players: { host, guest: null },
  };
}

/** Whether an app that sent [games] (what it knows) can play Sudoku boards of joined grids. */
const knowsBigSudoku = (games) => Array.isArray(games) && games.includes('sudoku-big');
/** Whether an app that sent [games] knows the layouts added after the first four joined ones. */
const knowsSudokuLayouts = (games) => Array.isArray(games) && games.includes('sudoku-layouts');
/** The layouts every app with big boards ('sudoku-big') has; any other one needs 'sudoku-layouts'. */
const BIG_SHAPES = ['twin', 'stairs', 'cross', 'windmill'];
/** Whether an app that sent [games] understands a Sudoku room where the opener picks the level. */
const knowsSudokuOpener = (games) => Array.isArray(games) && games.includes('sudoku-opener');
/** Whether an app that sent [games] can show Memory Pairs cards with the players' own photos. */
const knowsMemoryPhotos = (games) => Array.isArray(games) && games.includes('memory-photos');
/** What this server can do, sent in every room state; an app shows a control only when its cap is here. */
export const CAPS = ['sudoku-opener', 'lines', 'packs', 'faces', 'memory-photos', 'sudoku-layouts'];

/** The other player of a two-player game. */
export function otherRole(role) {
  return role === 'host' ? 'guest' : 'host';
}

/** Roles with a player in them (gone ones included until the lobby clears them). */
export function seated(room) {
  return ROLES.filter((r) => room.players[r]);
}

/** Players still in the room, wherever they are in it. */
export function inRoom(room) {
  return seated(room).filter((r) => !room.players[r].left);
}

/** Where [role]'s screen is: the open game, another game, or null for the menu. Rooms saved before there was a menu have everyone at the open game. */
function whereIs(room, role) {
  const at = room.players[role].at;
  return at === undefined ? room.game : at;
}

/** Players in the room who are at the open game (not in the menu or elsewhere). */
export function present(room) {
  return inRoom(room).filter((r) => whereIs(room, r) === room.game);
}

/** Players still playing this match: those it started with, minus any who left or timed out. */
export function playing(room) {
  return (room.inMatch || ['host', 'guest']).filter((r) => room.players[r] && !room.players[r].left && !room.players[r].out);
}

/** The seat of a player still in the room on the phone [deviceId], or null. */
export function findDevice(room, deviceId) {
  const id = cleanDeviceId(deviceId);
  if (!id) return null;
  return ROLES.find((r) => room.players[r] && !room.players[r].left && room.players[r].deviceId === id) || null;
}

export function findRole(room, playerId) {
  if (!playerId) return null;
  for (const role of ROLES) {
    if (room.players[role] && room.players[role].id === playerId) return role;
  }
  return null;
}

/**
 * Joins as guest, or reconnects when `playerId` belongs to the room. Returns the role.
 * `games` lists the games the joining app knows (null for apps that predate the list).
 */
export function joinRoom(room, name, playerId, now, uuid, avatar = null, deviceId = null, games = null) {
  if (room.status === 'closed') throw new GameError('The host closed this game.', true, 'closed');
  if (!(games || OLD_APP_GAMES).includes(room.game)) {
    throw new GameError('This game needs the latest Pip & Pop. Update the app to join.', true, 'update_needed');
  }
  const known = findRole(room, playerId);
  if (known) {
    const id = cleanDeviceId(deviceId);
    if (id) room.players[known].deviceId = id;
    // The same player on an updated app.
    room.players[known].bigSudoku = knowsBigSudoku(games);
    room.players[known].sudokuLayouts = knowsSudokuLayouts(games);
    room.players[known].sudokuOpener = knowsSudokuOpener(games);
    room.players[known].memoryPhotos = knowsMemoryPhotos(games);
    return known;
  }
  // The same phone coming back without its player id (a join retried after its answer was
  // lost, or the app forgot the room) gets its own seat back, not a second one beside it.
  const mine = findDevice(room, deviceId);
  if (mine) {
    room.players[mine].bigSudoku = knowsBigSudoku(games);
    room.players[mine].sudokuLayouts = knowsSudokuLayouts(games);
    room.players[mine].sudokuOpener = knowsSudokuOpener(games);
    room.players[mine].memoryPhotos = knowsMemoryPhotos(games);
    return mine;
  }
  if (playerId) throw new GameError("You're not in this game.", true, 'not_member');
  const max = maxPlayers(room.game);
  const seat = ROLES.slice(1, max).find((r) => !room.players[r] || room.players[r].left);
  if (!seat) {
    throw new GameError(max === 2 ? 'This game already has two players.' : `This game is full: ${max} players.`, true, 'full');
  }
  if (room.status === 'started') throw new GameError('A game is being played. Join when it ends.', true, 'busy');
  room.players[seat] = newPlayer(name, avatar, now, uuid, deviceId, room.game);
  room.players[seat].bigSudoku = knowsBigSudoku(games);
  room.players[seat].sudokuLayouts = knowsSudokuLayouts(games);
  room.players[seat].sudokuOpener = knowsSudokuOpener(games);
  room.players[seat].memoryPhotos = knowsMemoryPhotos(games);
  // Everyone gets ready again, so the newcomer is part of the next round.
  for (const r of seated(room)) Object.assign(room.players[r], { ready: false, difficulty: null });
  if (room.status === 'waiting') room.status = 'lobby';
  bump(room);
  return seat;
}

/** Throws unless there is someone to play with; used by every "ready". */
function checkCanReady(room) {
  if (room.status !== 'lobby' && room.status !== 'finished') {
    throw new GameError('You can only get ready in the lobby or after a game.');
  }
  if (present(room).length < 2) {
    if (inRoom(room).length > 1) throw new GameError('Waiting for the others to come to this game.');
    throw new GameError(seated(room).length > 1 ? 'The other player has left.' : 'Waiting for someone to join.');
  }
}

/** Whether every player in the room is ready (and there are at least two). */
function allReady(room) {
  const roles = present(room);
  return roles.length >= 2 && roles.every((r) => room.players[r].ready);
}

/** Starts a match with everyone in the room; [fields] go on the room, [reset] on each player. */
function beginMatch(room, fields, reset = {}) {
  const roles = present(room);
  Object.assign(room, { round: room.round + 1, status: 'started', winner: null, endReason: null, inMatch: roles }, fields);
  // A copy each, so no two players share a list.
  for (const r of roles) Object.assign(room.players[r], { ready: false, difficulty: null, finishedAt: null, out: false }, structuredClone(reset));
}

/**
 * Ready for a level (or not ready). The round starts when everyone picks the same level. On any
 * board but Classic the puzzle comes from the phone of whoever opened the game: their Ready
 * carries [big] ({ puzzle, solution, marks }) for their level, and the round waits for it.
 */
export function setReady(room, role, ready, difficulty, now, generate = generatePuzzle, big = null) {
  checkCanReady(room);
  const me = room.players[role];
  const { shape } = cleanSudokuOptions(room.options);
  const opener = openerMode(room);
  const opened = role === (room.openedBy || 'host');
  if (ready === false) {
    me.ready = false;
    me.difficulty = null;
  } else {
    let level = String(difficulty || '').toLowerCase();
    if (opener) {
      // The opener's level is the room's. Their Ready may carry a new one (the result's level buttons); the others'
      // Ready carries none, or whatever they tapped, and takes the opener's.
      if (opened && DIFFICULTY_HOLES[level] && level !== openerLevel(room)) {
        room.options = { ...cleanSudokuOptions(room.options), level };
        room.nextBig = null;
        for (const r of seated(room)) room.players[r].ready = false;
      }
      level = openerLevel(room);
    }
    if (!DIFFICULTY_HOLES[level]) throw new GameError('Choose a difficulty level.');
    if (shape !== 'classic') {
      const added = !BIG_SHAPES.includes(shape);
      const behind = present(room).find((r) => !room.players[r][added ? 'sudokuLayouts' : 'bigSudoku']);
      if (behind) throw new GameError(`${room.players[behind].name} needs the latest Pip & Pop for ${added ? 'this layout' : 'big boards'}.`);
      if (role === (room.openedBy || 'host')) {
        if (!big) throw new GameError('Update Pip & Pop to play big boards.');
        const why = checkPuzzle(shape, big.puzzle, big.solution, big.marks);
        if (why) throw new GameError(why);
        room.nextBig = { shape, level, puzzle: big.puzzle, solution: big.solution, marks: big.marks || null };
      }
    }
    me.ready = true;
    me.difficulty = level;
  }
  const levels = new Set(opener ? [openerLevel(room)] : present(room).map((r) => room.players[r].difficulty));
  const level = [...levels][0];
  const puzzleIn = shape === 'classic' || (room.nextBig?.shape === shape && room.nextBig?.level === level);
  if (allReady(room) && levels.size === 1 && puzzleIn) startRound(room, now, generate);
  bump(room);
}

function startRound(room, now, generate) {
  // Everyone chose the same level; the host's choice stands for all (the opener's, where they pick).
  const difficulty = openerMode(room) ? openerLevel(room) : room.players.host.difficulty;
  const { shape, mode } = cleanSudokuOptions(room.options);
  const { puzzle, solution, marks = null } = shape === 'classic' ? generate(DIFFICULTY_HOLES[difficulty]) : room.nextBig;
  room.nextBig = null;
  const lives = SHAPES[shape].length > 1 ? COOP_LIVES_BIG : COOP_LIVES;
  const coop = mode === 'together'
    ? { board: puzzle, by: '.'.repeat(puzzle.length), lives, maxLives: lives, miss: null, missSeq: 0, cursors: {}, result: null }
    : null;
  beginMatch(room, { difficulty, puzzle, solution, shape, marks, startAt: now + COUNTDOWN_MS, coop }, { board: puzzle, progress: 0, placed: 0 });
}

// ---------------------------------------------------------------------------------------
// Sudoku together: one grid for everyone. A right digit stays, in the colour of whoever put it
// there; a wrong one costs one of the three lives everyone shares. Fill the grid and you all
// win; lose the last life and you all lose.

export const COOP_LIVES = 3;
const cleanSudokuOptions = (o) => ({
  mode: o?.mode === 'together' ? 'together' : 'race', shape: SHAPES[o?.shape] ? o.shape : 'classic',
  ...(DIFFICULTY_HOLES[o?.level] ? { level: o.level } : {}),
});
/**
 * Sudoku where the opener picks: every player in the room understands it ('sudoku-opener'), so the
 * opener sets the level, Race or Together and the board, and the others only tap Ready. With anyone
 * on an older app the room works as before: everyone taps a level and it starts when they match.
 */
export const openerMode = (room) => room.game === 'sudoku' && inRoom(room).every((r) => room.players[r].sudokuOpener === true);
/**
 * Memory Pairs with the players' own photos: every player in the room has the 'memory-photos' token. With anyone
 * lacking it the deck is the animals, whatever was chosen, and no photo is kept or sent.
 */
export const memoryPhotosAllowed = (room) => room.game === 'memory' && inRoom(room).every((r) => room.players[r].memoryPhotos === true);
/** The level the opener chose for the next round. */
const openerLevel = (room) => cleanSudokuOptions(room.options).level || 'medium';
/** Lives a team shares in Sudoku together: more on a board of joined grids. */
export const COOP_LIVES_BIG = 5;

/** Whether a Sudoku together match is being played. */
function coopRunning(room, now) {
  return room.game === 'sudoku' && !!room.coop && room.status === 'started' && now >= room.startAt;
}

/** Puts [digit] in [cell] of the shared grid. Returns false when someone filled it first. */
export function coopPlace(room, role, cell, digit, now) {
  if (!coopRunning(room, now)) throw new GameError('The game is not running.');
  if (!playing(room).includes(role)) throw new GameError("You're not in this game.");
  cell = Number(cell);
  digit = Number(digit);
  if (!Number.isInteger(cell) || cell < 0 || cell >= room.puzzle.length || !Number.isInteger(digit) || digit < 1 || digit > 9) {
    throw new GameError('Invalid move.');
  }
  const c = room.coop;
  if (c.board[cell] !== '0') return false;
  const at = (str, ch) => str.slice(0, cell) + ch + str.slice(cell + 1);
  if (String(digit) === room.solution[cell]) {
    c.board = at(c.board, String(digit));
    c.by = at(c.by, MARKS[role]);
    room.players[role].placed = (room.players[role].placed || 0) + 1;
    const progress = progressOf(c.board, room.puzzle, room.solution);
    for (const r of room.inMatch || []) if (room.players[r]) room.players[r].progress = progress;
    if (c.board === room.solution) {
      c.result = 'won';
      for (const r of playing(room)) room.players[r].finishedAt = now;
      endMatch(room, null, 'solvedTogether');
    }
  } else {
    c.lives = Math.max(0, c.lives - 1);
    c.missSeq += 1;
    c.miss = { cell, digit, by: role, seq: c.missSeq };
    if (c.lives === 0) {
      c.result = 'lost';
      for (const r of playing(room)) room.players[r].finishedAt = now;
      endMatch(room, null, 'outOfLives');
    }
  }
  bump(room);
  return true;
}

/** Shows everyone which square [role] is on (-1: none). */
export function coopCursor(room, role, cell, now) {
  if (!coopRunning(room, now) || !playing(room).includes(role)) return false;
  cell = Number(cell);
  if (!Number.isInteger(cell) || cell < -1 || cell >= room.puzzle.length) throw new GameError('Invalid square.');
  if (room.coop.cursors[role] === cell) return false;
  room.coop.cursors[role] = cell;
  bump(room);
  return true;
}

/**
 * The shared grid as [role] sees it. `by` marks who put each digit there: 'm' for you, '1' to
 * '3' for `others` in their order, '.' for the givens and the gaps; `cursors` follows `others`.
 */
function coopView(room, role, status) {
  const c = room.coop;
  if (room.game !== 'sudoku' || !c || status === 'countdown') return null;
  const order = others(room, role);
  const who = (mark) => {
    if (mark === '.') return '.';
    const r = roleOfMark(mark);
    return r === role ? 'm' : String(order.indexOf(r) + 1 || 1);
  };
  return {
    board: c.board,
    by: [...c.by].map(who).join(''),
    lives: c.lives,
    maxLives: c.maxLives || COOP_LIVES,
    miss: c.miss ? { cell: c.miss.cell, digit: c.miss.digit, mine: c.miss.by === role, seq: c.miss.seq } : null,
    cursors: order.map((r) => (Number.isInteger(c.cursors[r]) ? c.cursors[r] : -1)),
    result: c.result,
  };
}


// ---------------------------------------------------------------------------------------
// Ship Battle: each player hides a fleet on a 10x10 sea; players take turns firing at the
// other's sea. A hit lets you fire again; the first to sink the whole fleet wins.

export const SEA = 10;
export const FLEET = [5, 4, 3, 3, 2];
export const FLEET_CELLS = FLEET.reduce((a, b) => a + b, 0);

/** The cells (y * 10 + x) a ship covers. */
export function shipCells(ship) {
  const cells = [];
  for (let i = 0; i < ship.len; i++) {
    cells.push(ship.horizontal ? ship.y * SEA + ship.x + i : (ship.y + i) * SEA + ship.x);
  }
  return cells;
}

/** Checks a fleet: the five classic ships, inside the sea, not overlapping. */
export function validateFleet(fleet) {
  if (!Array.isArray(fleet) || fleet.length !== FLEET.length) throw new GameError('Place all five ships.');
  const ships = fleet.map((s) => ({
    x: Number(s?.x), y: Number(s?.y), len: Number(s?.len), horizontal: !!s?.horizontal,
  }));
  const lengths = ships.map((s) => s.len).sort((a, b) => b - a);
  if (lengths.join() !== FLEET.join()) throw new GameError('The fleet must be ships of 5, 4, 3, 3 and 2.');
  const taken = new Set();
  for (const ship of ships) {
    const endX = ship.horizontal ? ship.x + ship.len - 1 : ship.x;
    const endY = ship.horizontal ? ship.y : ship.y + ship.len - 1;
    if (![ship.x, ship.y].every(Number.isInteger) || ship.x < 0 || ship.y < 0 || endX >= SEA || endY >= SEA) {
      throw new GameError('A ship is outside the sea.');
    }
    for (const cell of shipCells(ship)) {
      if (taken.has(cell)) throw new GameError('Ships cannot overlap.');
      taken.add(cell);
    }
  }
  return ships;
}

/** Ready with a fleet (or not ready). The battle starts when both fleets are in. */
export function setShipsReady(room, role, ready, fleet, now, random = Math.random) {
  checkCanReady(room);
  const me = room.players[role];
  if (ready === false) {
    me.ready = false;
    me.pendingFleet = null;
  } else {
    me.pendingFleet = validateFleet(fleet);
    me.ready = true;
  }
  if (allReady(room)) {
    beginMatch(room, { startAt: now, turn: random() < 0.5 ? 'host' : 'guest', lastShot: null });
    for (const p of [room.players.host, room.players.guest]) {
      Object.assign(p, { fleet: p.pendingFleet, pendingFleet: null, shots: [], progress: 0 });
    }
  }
  bump(room);
}

/** Fires at the opponent's sea. Returns { hit, sunk }. */
export function fire(room, role, x, y, now) {
  if (room.game !== 'ships' || room.status !== 'started') throw new GameError("The game isn't running.");
  if (room.turn !== role) throw new GameError("It's not your turn.");
  x = Number(x);
  y = Number(y);
  if (![x, y].every(Number.isInteger) || x < 0 || y < 0 || x >= SEA || y >= SEA) throw new GameError('Fire inside the sea.');
  const me = room.players[role];
  const enemy = room.players[otherRole(role)];
  if (me.shots.some((s) => s.x === x && s.y === y)) throw new GameError('You already fired there.');

  const cell = y * SEA + x;
  const ship = enemy.fleet.find((s) => shipCells(s).includes(cell));
  const hit = !!ship;
  me.shots.push({ x, y, hit });
  const sunk = hit && isSunk(ship, me.shots);
  const hits = me.shots.filter((s) => s.hit).length;
  me.progress = Math.floor((hits * 100) / FLEET_CELLS);
  room.lastShot = { by: role, x, y, hit, sunk };
  if (hits === FLEET_CELLS) {
    me.finishedAt = now;
    endMatch(room, role, 'sunk');
  } else if (!hit) {
    room.turn = otherRole(role);
  }
  bump(room);
  return { hit, sunk };
}

function isSunk(ship, shots) {
  return shipCells(ship).every((c) => shots.some((s) => s.hit && s.y * SEA + s.x === c));
}

function shipsView(room, role, status) {
  const me = room.players[role];
  const opponent = room.players[otherRole(role)];
  const last = room.lastShot;
  return {
    turn: status === 'playing' ? (room.turn === role ? 'me' : 'opponent') : null,
    // Your own fleet: the one in play, or the one you are ready with.
    myFleet: me.fleet || me.pendingFleet || [],
    myShots: me.shots || [],
    theirShots: opponent?.shots || [],
    // Enemy ships are revealed one by one as they sink, and all at the end.
    sunkEnemy: opponent?.fleet ? opponent.fleet.filter((s) => isSunk(s, me.shots || [])) : [],
    enemyFleet: status === 'finished' && opponent?.fleet ? opponent.fleet : null,
    lastShot: last ? { ...last, by: last.by === role ? 'me' : 'opponent' } : null,
  };
}

// ---------------------------------------------------------------------------------------
// Turn games (Connect Four, Dots & Boxes, Memory Pairs, Ultimate Tic-Tac-Toe): everyone gets
// ready, then players take turns round the table. Each game's own rules live in its module
// (start, play, view); the player who starts moves one seat on each round. A player may close
// the app between moves: turn games are never forfeited for being away, the room just waits.

const TURN_RULES = { connect4, dots, memory, ttt, dominoes, clash, ludo, balloon, golf, blocks, ladder, hunt };
export const TURN_GAMES = Object.keys(TURN_RULES);

/** Ready (or not ready) for the next round of a turn game; it starts when both are ready. */
export function setTurnReady(room, role, ready, now, random = Math.random) {
  checkCanReady(room);
  if (ready !== false && room.game === 'memory' && memoryPhotosAllowed(room) && memory.cleanDeck(room.options) === 'photos') {
    const missing = memory.memoryPics(room).filter((id) => id == null).length;
    if (missing) throw new GameError(`Choose ${missing} more ${missing === 1 ? 'photo' : 'photos'} to start.`);
  }
  room.players[role].ready = ready !== false;
  if (allReady(room)) {
    const roles = present(room);
    let first = room.firstTurn ? nextOf(roles, room.firstTurn, roles) : roles[Math.floor(random() * roles.length)];
    // Word Hunt is a race: a countdown, then everyone claims at once (its clock starts at startAt, and each round gets a new seed).
    const race = room.game === 'hunt';
    const startAt = race ? now + COUNTDOWN_MS : now;
    const turnState = TURN_RULES[room.game].start(random, roles.map((r) => MARKS[r]), startOptions(room), startAt);
    // Dominoes picks its own first player (the highest double).
    if (turnState.turn) first = roleOfMark(turnState.turn);
    // Word Ladder has no turn until both words are picked; its coin flip decides who moves first.
    beginMatch(room, { startAt, firstTurn: first, turn: room.game === 'ladder' || race ? null : first, turnState });
  }
  bump(room);
}

/** The host's choices for the next match (Dominoes: teams, drawing, points target). Everyone gets ready again. */
export function setOptions(room, role, options) {
  const opener = room.openedBy || 'host';
  if (role !== opener) {
    throw new GameError(opener === 'host' ? 'Only the host can change the rules.' : `Only ${room.players[opener].name} can change the rules: they opened this game.`);
  }
  if (room.status !== 'waiting' && room.status !== 'lobby' && room.status !== 'finished') {
    throw new GameError('The rules can only change between matches.');
  }
  if (room.game === 'dominoes') room.options = dominoes.cleanOptions(options);
  else if (room.game === 'numbers') room.options = numbers.cleanOptions(options);
  else if (room.game === 'words') room.options = words.cleanOptions(options);
  else if (room.game === 'slide') room.options = slideGame.cleanOptions(options);
  else if (room.game === 'ttt') room.options = ttt.cleanOptions(options);
  else if (room.game === 'golf') room.options = golf.cleanOptions(options);
  else if (room.game === 'ladder') room.options = ladder.cleanOptions(options);
  else if (room.game === 'hunt') room.options = hunt.cleanOptions(options); // never a seed: the room makes it
  else if (room.game === 'memory') {
    // The deck's pictures are the opener's to keep when a call (an older app's) leaves them out.
    const deck = memory.cleanDeck({ deck: options?.deck ?? room.options?.deck });
    // Only a call that asks for the photos is refused; a deck kept from before (an old phone joined since) stays as it is.
    if (options?.deck === 'photos' && !memoryPhotosAllowed(room)) throw new GameError('Your photos need the latest Pip & Pop on every phone.');
    const next = { ...memory.cleanOptions(options), deck };
    // Another deck or another size takes the photos away; the opener picks again (the server sweeps the stored ones).
    if (next.cards !== memory.cleanOptions(room.options).cards || next.deck !== memory.cleanDeck(room.options)) delete room.memoryPics;
    room.options = next;
  }
  else if (room.game === 'code') room.options = codeGame.cleanOptions(options);
  else if (room.game === 'dots') room.options = dots.cleanOptions(options);
  else if (room.game === 'draw') room.options = draw.cleanOptions(options);
  else if (room.game === 'sudoku') {
    // The level is the opener's to keep when a call (an older app's) leaves it out.
    room.options = cleanSudokuOptions({ ...options, level: DIFFICULTY_HOLES[options?.level] ? options.level : room.options?.level });
    room.nextBig = null;
  }
  else throw new GameError('This game has no options.');
  for (const r of seated(room)) room.players[r].ready = false;
  bump(room);
}

/** The seat after [role] in [order] (round the table) that is in [allowed]. */
function nextOf(order, role, allowed) {
  const all = ROLES.filter((r) => order.includes(r) || r === role);
  let i = all.indexOf(role);
  for (let n = 0; n < all.length; n++) {
    i = (i + 1) % all.length;
    if (allowed.includes(all[i])) return all[i];
  }
  return allowed[0];
}

/** Plays `move` for `role`: { col } in Connect Four, { line } in Dots & Boxes, { card } in Memory Pairs, { cell } in Ultimate Tic-Tac-Toe. */
export function makeMove(room, role, move, now) {
  if (!TURN_GAMES.includes(room.game) || room.status !== 'started') throw new GameError('The game is not running.');
  // Word Ladder checks the turn itself (it also says when the words are not both in yet).
  if (room.game === 'hunt') return huntMove(room, role, move, now);
  if (room.game !== 'ladder' && room.turn !== role) throw new GameError("It's not your turn.");
  let result;
  try {
    // Word Ladder needs the time for its turn timer; the others' play() take a random source there.
    result = room.game === 'ladder'
      ? ladder.play(room.turnState, MARKS[role], move, now)
      : TURN_RULES[room.game].play(room.turnState, MARKS[role], move);
  } catch (err) {
    throw new GameError(err.message);
  }
  if (result.over) {
    const winner = roleOfMark(result.winner);
    if (winner) room.players[winner].finishedAt = now;
    endMatch(room, winner, winner ? result.reason : 'draw');
  } else if (result.turn) {
    room.turn = roleOfMark(result.turn);
  } else if (!result.again) {
    room.turn = nextOf(room.inMatch || present(room), role, playing(room));
  }
  bump(room);
}

/** Word Hunt: a race, so there is no turn. `move` is { r1, c1, r2, c2 } (a claim) or { hint: true }. */
function huntMove(room, role, move, now) {
  if (!playing(room).includes(role)) throw new GameError("You're not in this game.");
  // A claim that comes after the time is up ends the round (the clock is the room's, not the phone's).
  const late = hunt.tick(room.turnState, now);
  if (late.ended) {
    finishHunt(room, late, now);
    bump(room);
    return;
  }
  let result;
  try {
    result = hunt.play(room.turnState, MARKS[role], move, now);
  } catch (err) {
    throw new GameError(err.message);
  }
  if (result.over) finishHunt(room, result, now);
  bump(room);
}

/** The round is over: the top score wins, a tie for the top is a draw (the results are in the turns view). */
function finishHunt(room, result, now) {
  const winner = roleOfMark(result.winner);
  if (winner) room.players[winner].finishedAt = now;
  endMatch(room, winner, winner ? result.reason : 'draw');
}

/**
 * Word Ladder: `role` secretly picks { word }. The other player's pick is never in any view until
 * both are in; then the coin flip sets who moves first (room.turn follows the ladder's own turn).
 */
export function pickWord(room, role, word, now, random = Math.random) {
  if (room.game !== 'ladder' || room.status !== 'started' || !room.turnState) throw new GameError('The game is not running.');
  if (!playing(room).includes(role)) throw new GameError("You're not in this game.");
  let result;
  try {
    result = ladder.setPick(room.turnState, MARKS[role], { word }, random, now);
  } catch (err) {
    throw new GameError(err.message);
  }
  if (result.over) {
    const winner = roleOfMark(result.winner);
    if (winner) room.players[winner].finishedAt = now;
    endMatch(room, winner, result.reason);
  } else if (result.revealed) {
    room.turn = roleOfMark(result.turn);
  }
  bump(room);
}

function turnView(room, role, status) {
  // Everyone else's mark shows as 'o', 'p', 'q', in the order of the view's `others`.
  const seats = {};
  others(room, role).forEach((r, i) => { seats[MARKS[r]] = 'opq'[i]; });
  const hunting = room.game === 'hunt';
  return {
    turn: status === 'playing' && !hunting ? (room.turn === role ? 'me' : 'opponent') : null,
    turnName: status === 'playing' && !hunting ? room.players[room.turn]?.name || null : null,
    ...(room.turnState ? TURN_RULES[room.game].view(room.turnState, MARKS[role], seats) : {}),
    // Nobody sees the grid until the countdown ends.
    ...(hunting && status === 'countdown' ? { rows: [] } : {}),
    // A phone without the 'memory-photos' token never sees a photo card: it gets the plain animal of the pair.
    ...(room.game === 'memory' && room.turnState && room.players[role]?.memoryPhotos !== true ? { faces: memory.view(room.turnState, MARKS[role], seats).faces.map(memory.animalFor) } : {}),
  };
}

// ---------------------------------------------------------------------------------------
// Word Race: a race like Sudoku. Both get ready, a countdown starts, and each guesses the same
// secret word on their own. Fewest tries wins; a tie goes to the faster player. The match ends
// as soon as the result is certain.

/** Ready (or not ready) for the next Word Race round; it starts when both are ready. */
export function setWordsReady(room, role, ready, now, random = Math.random) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (allReady(room)) {
    beginMatch(room, { startAt: now + COUNTDOWN_MS, answer: words.randomAnswer(random, words.cleanOptions(room.options).level) }, { guesses: [], solved: false, hard: false });
  }
  bump(room);
}

/** Air Hockey: goals to win a match. */
export const HOCKEY_GOALS = 7;

/** Air Hockey: ready (or not). The match starts when both are ready. */
export function setHockeyReady(room, role, ready, now) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (allReady(room)) beginMatch(room, { startAt: now + COUNTDOWN_MS, hockey: { score: [0, 0] } });
  bump(room);
}

/**
 * Air Hockey: the host's phone runs the table and reports the score [host, guest] after each
 * goal. The puck itself never comes through here as room state: it goes phone to phone as
 * small "live" messages. First to HOCKEY_GOALS wins.
 */
export function hockeyScore(room, role, score, now) {
  if (room.game !== 'hockey' || room.status !== 'started' || !room.hockey) throw new GameError('The game is not running.');
  if (role !== 'host') throw new GameError('Only the host keeps the score.');
  if (now < room.startAt) throw new GameError('Wait for the countdown.');
  const next = Array.isArray(score) ? score.map(Number) : [];
  const old = room.hockey.score;
  if (next.length !== 2 || next.some((n, i) => !Number.isInteger(n) || n < old[i] || n > HOCKEY_GOALS)) {
    throw new GameError('Invalid score.');
  }
  room.hockey.score = next;
  const winner = next[0] >= HOCKEY_GOALS ? 'host' : next[1] >= HOCKEY_GOALS ? 'guest' : null;
  if (winner) {
    room.players[winner].finishedAt = now;
    endMatch(room, winner, 'goals');
  }
  bump(room);
}

function hockeyView(room, role) {
  const score = room.hockey?.score || [0, 0];
  const mine = role === 'host' ? 0 : 1;
  return { mine: score[mine], theirs: score[1 - mine], target: HOCKEY_GOALS };
}

/**
 * Letter Grid: ready (or not). The host's Ready carries the grid, rolled on their phone; the
 * round starts when everyone is ready and lasts grid.ROUND_MS.
 */
export function setGridReady(room, role, ready, letters, now) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (role === 'host') {
    if (ready === false) room.nextGrid = null;
    else {
      try {
        room.nextGrid = grid.checkLetters(letters);
      } catch (e) {
        room.players[role].ready = false;
        throw new GameError(e.message);
      }
    }
  }
  if (allReady(room) && room.nextGrid) {
    const startAt = now + COUNTDOWN_MS;
    const letters = room.nextGrid;
    room.nextGrid = null;
    beginMatch(room, { startAt, letters, gridEndsAt: startAt + grid.ROUND_MS, gridResults: null }, { found: [] });
  }
  bump(room);
}

/** Letter Grid: a word found by [role]. */
export function findWord(room, role, word, now) {
  if (room.game !== 'grid' || room.status !== 'started') throw new GameError('The game is not running.');
  if (now < room.startAt) throw new GameError('Wait for the countdown.');
  if (now >= room.gridEndsAt) throw new GameError("Time's up.");
  const me = room.players[role];
  if (!playing(room).includes(role)) throw new GameError('You are not in this round.');
  let w;
  try {
    w = grid.checkWord(room.letters, word);
  } catch (e) {
    throw new GameError(e.message);
  }
  if (me.found.includes(w)) throw new GameError('You already found that one.');
  me.found.push(w);
  bump(room);
}

/** Letter Grid: time is up; score everyone and name the winner (none on a tie for the top). */
function finishGrid(room) {
  const roles = room.inMatch.filter((r) => room.players[r]);
  const results = grid.score(Object.fromEntries(roles.map((r) => [r, room.players[r].found || []])));
  room.gridResults = results;
  const ranked = roles.slice().sort((a, b) => results[b].score - results[a].score);
  const top = ranked[0];
  const tie = ranked.length > 1 && results[ranked[1]].score === results[top].score;
  endMatch(room, tie ? null : top, tie ? 'draw' : 'score');
}

function gridView(room, role, status) {
  const show = status === 'playing' || status === 'finished';
  const results = room.gridResults;
  const sideOf = (r) => (r === role ? 'me' : 'other');
  return {
    letters: show ? room.letters : null,
    endsAt: room.gridEndsAt || null,
    mine: room.players[role].found || [],
    // Everyone else's count during the round, in the order of the view's `others`.
    counts: others(room, role).map((r) => (room.players[r].found || []).length),
    results: results ? [role, ...others(room, role)].filter((r) => results[r]).map((r) => ({ who: sideOf(r), name: room.players[r].name, ...results[r] })) : null,
  };
}

/** One guess at the secret word. */
export function guessWord(room, role, word, now, hard = false) {
  if (room.game !== 'words' || room.status !== 'started') throw new GameError('The game is not running.');
  if (now < room.startAt) throw new GameError('Wait for the countdown.');
  const me = room.players[role];
  if (!playing(room).includes(role)) throw new GameError('You are not in this round.');
  if (me.finishedAt) throw new GameError('You are done with this word.');
  word = String(word || '').toLowerCase();
  const n = room.answer.length;
  if (word.length !== n || !/^[a-z]+$/.test(word)) throw new GameError(`Guess a ${n}-letter word.`);
  if (!words.isWord(word)) throw new GameError(`"${word.toUpperCase()}" isn't in the word list.`);
  // Hard mode: once on, every letter found must be used again.
  if (hard) me.hard = true;
  const miss = me.hard ? words.hardMiss(me.guesses, word) : null;
  if (miss) throw new GameError(miss + ' (hard mode).');
  const colours = words.score(word, room.answer);
  me.guesses.push({ word, score: colours });
  if (colours === 'g'.repeat(n)) {
    me.solved = true;
    me.finishedAt = now;
  } else if (me.guesses.length >= words.TRIES) {
    me.finishedAt = now;
  }
  decideWords(room);
  bump(room);
}

// ---------------------------------------------------------------------------------------
// Code Breaker: two players. After both are ready, each sets a secret code for the other; when
// both codes are in, a countdown starts and both race to crack the code they were given.

/** Code Breaker: ready (or not). The match starts with both setting their codes. */
export function setCodeReady(room, role, ready, now) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (allReady(room)) {
    // No countdown yet: it starts once both codes are set.
    beginMatch(room, { startAt: now, codePhase: 'set' }, { code: null, guesses: [], solved: false });
  }
  bump(room);
}

/** Code Breaker: [role] sets their code, or (once both are set) guesses the other's. */
export function codeMove(room, role, text, now) {
  if (room.game !== 'code' || room.status !== 'started') throw new GameError('The game is not running.');
  const me = room.players[role];
  if (!playing(room).includes(role)) throw new GameError('You are not in this round.');
  let c;
  try {
    c = codeGame.cleanCode(text, room.options || {});
  } catch (e) {
    throw new GameError(e.message);
  }
  if (room.codePhase === 'set') {
    if (me.code) throw new GameError('Your code is set.');
    me.code = c;
    if (playing(room).every((r) => room.players[r].code)) {
      room.codePhase = 'guess';
      room.startAt = now + COUNTDOWN_MS;
    }
    bump(room);
    return;
  }
  if (now < room.startAt) throw new GameError('Wait for the countdown.');
  if (me.finishedAt) throw new GameError('You are done with this code.');
  const target = room.players[others(room, role).find((r) => playing(room).includes(r))]?.code;
  if (!target) throw new GameError('The game is not running.');
  const pegs = codeGame.score(c, target);
  me.guesses.push({ word: c, ...pegs });
  if (pegs.black === codeGame.cleanOptions(room.options).pegs) {
    me.solved = true;
    me.finishedAt = now;
  } else if (me.guesses.length >= codeGame.TRIES) {
    me.finishedAt = now;
  }
  decideWords(room);
  bump(room);
}

function codeView(room, role, status) {
  const me = room.players[role];
  const other = room.players[others(room, role)[0]];
  const over = status === 'finished';
  const rows = (p, withWords) => (p?.guesses || []).map((g) => (withWords ? g : { black: g.black, white: g.white }));
  return {
    phase: room.codePhase || 'set',
    tries: codeGame.TRIES,
    ...codeGame.cleanOptions(room.options),
    myCode: me.code || null,
    theySet: !!other?.code,
    mine: rows(me, true),
    theirs: rows(other, over),
    meDone: !!me.finishedAt,
    theyDone: !!other?.finishedAt,
    // The code you were cracking, once it's over.
    theirCode: over ? other?.code || null : null,
  };
}

// ---------------------------------------------------------------------------------------
// Slide Race: the host's Ready carries the shuffled start; everyone slides the same puzzle.

export function setSlideReady(room, role, ready, tiles, now) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  const size = slideGame.LEVELS[slideGame.cleanOptions(room.options).level];
  if (role === 'host') {
    if (ready === false) room.nextSlide = null;
    else {
      try {
        room.nextSlide = slideGame.checkStart(tiles, size);
      } catch (e) {
        room.players[role].ready = false;
        throw new GameError(e.message);
      }
    }
  }
  if (allReady(room) && room.nextSlide) {
    const start = room.nextSlide;
    room.nextSlide = null;
    beginMatch(room, { startAt: now + COUNTDOWN_MS, slideStart: start, slideSize: Math.round(Math.sqrt(start.length)) }, { moves: [], progress: slideGame.progressOf(start, Math.round(Math.sqrt(start.length))) });
  }
  bump(room);
}

/** Slide Race: [role]'s whole list of moves so far, comma separated. Returns true if it changed. */
export function slideMoves(room, role, text, now) {
  const me = room.players[role];
  if (room.game !== 'slide' || room.status !== 'started' || now < room.startAt || me.finishedAt) return false;
  const moves = String(text || '').split(',').filter((x) => x !== '').map(Number);
  if (moves.length === (me.moves || []).length) return false;
  let tiles;
  try {
    tiles = slideGame.replay(room.slideStart, room.slideSize, moves);
  } catch (e) {
    throw new GameError(e.message);
  }
  me.moves = moves;
  me.progress = slideGame.progressOf(tiles, room.slideSize);
  if (slideGame.isSolved(tiles, room.slideSize)) {
    me.finishedAt = now;
    endMatch(room, role, 'solved');
  }
  bump(room);
  return true;
}

/** The biggest Slide Race photo accepted: a small square JPEG, as base64. */
export const MAX_PHOTO = 40_000;

/**
 * Slide Race: whoever opened the game sets the photo every phone slides together (a small square
 * JPEG as base64), or takes it away (null) for numbers. Between matches only; everyone gets ready
 * again. Phones fetch it once by its id ('getphoto'), so it never rides along with every move.
 */
export function setSlidePhoto(room, role, photo) {
  if (room.game !== 'slide') throw new GameError('Only Slide Race has a photo.');
  const opener = room.openedBy || 'host';
  if (role !== opener) throw new GameError('Only whoever opened the game can pick the photo.');
  if (room.status === 'started') throw new GameError('The photo can only change between games.');
  if (photo == null || photo === '') {
    room.slidePhoto = null;
  } else {
    const p = String(photo);
    if (p.length > MAX_PHOTO || !/^[A-Za-z0-9+/=]+$/.test(p)) throw new GameError('That photo is too big.');
    room.slidePhoto = p;
  }
  room.slidePhotoId = (room.slidePhotoId || 0) + 1;
  for (const r of seated(room)) room.players[r].ready = false;
  bump(room);
}

function slideView(room, role, status) {
  const show = status === 'playing' || status === 'finished';
  return {
    // The photo being slid, by id (fetch it with 'getphoto'); null for numbers.
    photoId: room.slidePhoto ? room.slidePhotoId : null,
    level: slideGame.cleanOptions(room.options).level,
    size: room.slideSize || slideGame.LEVELS[slideGame.cleanOptions(room.options).level],
    start: show ? room.slideStart || null : null,
    moves: room.players[role].moves || [],
  };
}

// ---------------------------------------------------------------------------------------
// Bingo: a card each and one shared call order; the first to claim a full line wins.

/** Bingo: ready (or not); the server deals the cards and shuffles the calls. */
export function setBingoReady(room, role, ready, now, random = Math.random) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (allReady(room)) {
    const startAt = now + COUNTDOWN_MS;
    beginMatch(room, { startAt, calls: bingo.shuffledCalls(random), bingoEndsAt: bingo.endsAt(startAt), bingoLine: null });
    for (const r of room.inMatch) room.players[r].card = bingo.dealCard(random);
  }
  bump(room);
}

/** Bingo: [role] claims a full line of numbers called so far. */
export function claimBingo(room, role, now) {
  if (room.game !== 'bingo' || room.status !== 'started') throw new GameError('The game is not running.');
  if (now < room.startAt) throw new GameError('Wait for the countdown.');
  if (!playing(room).includes(role)) throw new GameError('You are not in this round.');
  const me = room.players[role];
  const line = bingo.fullLine(me.card, room.calls.slice(0, bingo.calledCount(room.startAt, now)));
  if (!line) throw new GameError('No full line yet.');
  room.bingoLine = line;
  me.finishedAt = now;
  endMatch(room, role, 'bingo');
  bump(room);
}

function bingoView(room, role, status) {
  const show = status === 'playing' || status === 'finished';
  const winner = room.winner && room.players[room.winner];
  return {
    card: show ? room.players[role].card || null : null,
    calls: show ? room.calls || null : null,
    callMs: bingo.CALL_MS,
    endsAt: room.bingoEndsAt || null,
    // At the end: the winning card and its line.
    winCard: status === 'finished' && winner ? winner.card || null : null,
    line: status === 'finished' ? room.bingoLine || null : null,
  };
}

/** Ends the round once nobody can change the result any more. */
function decideWords(room) {
  const roles = playing(room);
  const p = (r) => room.players[r];
  // The best solver so far: fewest tries, then the fastest.
  const solvers = roles.filter((r) => p(r).solved)
    .sort((a, b) => p(a).guesses.length - p(b).guesses.length || p(a).finishedAt - p(b).finishedAt);
  const best = solvers[0];
  const open = roles.filter((r) => !p(r).finishedAt);
  if (!best) {
    if (!open.length) endMatch(room, null, 'draw');
    return;
  }
  // Someone still guessing could only win by solving in fewer tries than the best.
  if (open.every((r) => p(r).guesses.length + 1 >= p(best).guesses.length)) endMatch(room, best, 'solved');
}

// ---------------------------------------------------------------------------------------
// Draw & Guess: a team game. Each turn one player draws a secret word and the other guesses;
// a right guess adds the seconds left to the team score. The drawer swaps every turn.

/** Ready (or not ready) for a Draw & Guess match; it starts when both are ready. */
export function setDrawReady(room, role, ready, now, random = Math.random) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (allReady(room)) {
    const roles = present(room);
    beginMatch(room, {
      startAt: now + COUNTDOWN_MS, drawTurn: 0, drawTurns: draw.turnsFor(roles.length),
      drawer: roles[Math.floor(random() * roles.length)], score: 0, usedWords: [], lastTurn: null,
      drawMode: draw.cleanOptions(room.options).mode, drawScores: Object.fromEntries(roles.map((r) => [r, 0])), drawRight: [],
    });
    nextDrawTurn(room, room.startAt, random, true);
  }
  bump(room);
}

/** Starts the next turn (the next player draws), or ends the match after the last one. */
function nextDrawTurn(room, now, random = Math.random, first = false) {
  const roles = playing(room);
  // The turn just played, kept for its replay (and the sketchbook).
  if (room.lastTurn && !room.lastTurn.strokes) room.lastTurn.strokes = room.strokes || [];
  if (room.drawTurn >= (room.drawTurns || draw.TURNS) || roles.length < 2) {
    if (room.drawMode === 'race') {
      // The race: the most points wins; a tie for the most is a draw.
      const ranked = roles.map((r) => [r, room.drawScores?.[r] || 0]).sort((a, b) => b[1] - a[1]);
      const tie = ranked.length > 1 && ranked[0][1] === ranked[1][1];
      endMatch(room, tie ? null : ranked[0][0], tie ? 'draw' : 'score');
    } else {
      endMatch(room, null, 'done');
    }
    return;
  }
  room.drawTurn += 1;
  if (!first || !roles.includes(room.drawer)) {
    // Round the table in seat order, skipping anyone who has gone.
    const order = room.inMatch || roles;
    let i = order.indexOf(room.drawer);
    do i = (i + 1) % order.length; while (!roles.includes(order[i]));
    room.drawer = order[i];
  }
  room.drawWord = draw.pickWord(room.usedWords, random);
  room.usedWords.push(room.drawWord);
  Object.assign(room, { strokes: [], drawClears: 0, drawGuesses: [], drawRight: [], turnEndsAt: now + draw.TURN_MS });
}

/** The drawer takes back the last line drawn (all its pieces). */
export function undoStroke(room, role) {
  if (room.game !== 'draw' || room.status !== 'started') throw new GameError('The game is not running.');
  if (room.drawer !== role) throw new GameError("It's not your turn to draw.");
  while (room.strokes.length) {
    const s = room.strokes.pop();
    if (s.start || s.fill) break;
  }
  // Counted like a clear, so every phone takes the drawing afresh.
  room.drawClears = (room.drawClears || 0) + 1;
  bump(room);
}

/** The drawer adds a stroke. Returns its index; it is sent to the guesser on its own, not as a new state. */
export function addStroke(room, role, stroke, now) {
  if (room.game !== 'draw' || room.status !== 'started' || now < room.startAt) throw new GameError('The game is not running.');
  if (room.drawer !== role) throw new GameError("It's not your turn to draw.");
  let clean;
  try {
    clean = draw.cleanStroke(stroke, room.strokes.length);
  } catch (err) {
    throw new GameError(err.message);
  }
  room.strokes.push(clean);
  return { index: room.strokes.length - 1, stroke: clean };
}

export function clearDrawing(room, role) {
  if (room.game !== 'draw' || room.status !== 'started') throw new GameError('The game is not running.');
  if (room.drawer !== role) throw new GameError("It's not your turn to draw.");
  room.strokes = [];
  // Counted so a phone can tell a cleared drawing from one that is still arriving.
  room.drawClears = (room.drawClears || 0) + 1;
  bump(room);
}

/** The guesser tries a word. A right one scores the seconds left and moves to the next turn. */
export function drawGuess(room, role, word, now, random = Math.random) {
  if (room.game !== 'draw' || room.status !== 'started' || now < room.startAt) throw new GameError('The game is not running.');
  if (room.drawer === role) throw new GameError('You are drawing this turn.');
  if (!playing(room).includes(role)) throw new GameError('You are not in this round.');
  const text = String(word || '').trim().slice(0, 30);
  if (!text) throw new GameError('Type a guess.');
  if (room.drawMode === 'race') {
    // The race: everyone else guesses at once; right guesses score in order, the drawer for each.
    if (room.drawRight.includes(role)) throw new GameError('You got it already: wait for the others.');
    if (draw.isRight(text, room.drawWord)) {
      const points = draw.RACE_POINTS[room.drawRight.length] ?? draw.DRAWER_POINTS;
      room.drawRight.push(role);
      room.drawScores[role] = (room.drawScores[role] || 0) + points;
      room.drawScores[room.drawer] = (room.drawScores[room.drawer] || 0) + draw.DRAWER_POINTS;
      room.drawGuesses.push({ by: role, word: null, right: true, points });
      const guessers = playing(room).filter((r) => r !== room.drawer);
      if (guessers.every((r) => room.drawRight.includes(r))) {
        room.lastTurn = { word: room.drawWord, guessed: true, points, drawer: room.drawer, guesser: room.drawRight[0], rights: [...room.drawRight] };
        nextDrawTurn(room, now, random);
      }
    } else {
      room.drawGuesses.push({ by: role, word: text.toLowerCase() });
    }
    bump(room);
    return;
  }
  if (draw.isRight(text, room.drawWord)) {
    const points = Math.max(1, Math.ceil((room.turnEndsAt - now) / 1000));
    room.score += points;
    room.lastTurn = { word: room.drawWord, guessed: true, points, drawer: room.drawer, guesser: role };
    nextDrawTurn(room, now, random);
  } else {
    room.drawGuesses.push({ by: role, word: text.toLowerCase() });
  }
  bump(room);
}

function drawView(room, role, status) {
  const playing = status === 'playing' || status === 'countdown';
  const mine = room.drawer === role;
  const last = room.lastTurn;
  const nameOf = (r) => room.players[r]?.name || null;
  return {
    turn: room.drawTurn || 0,
    turns: room.drawTurns || draw.TURNS,
    drawer: playing ? (mine ? 'me' : 'opponent') : null,
    drawerName: playing ? nameOf(room.drawer) : null,
    // The race: whoever got it sees the word too.
    word: playing && (mine || (room.drawRight || []).includes(role)) ? room.drawWord : null,
    mode: room.drawMode || 'team',
    gotIt: (room.drawRight || []).includes(role),
    scores: room.drawMode === 'race' ? seated(room).filter((r) => room.drawScores?.[r] != null).map((r) => ({ name: room.players[r].name, me: r === role, points: room.drawScores[r] })) : [],
    hint: playing && room.drawWord ? draw.hint(room.drawWord) : null,
    endsAt: playing ? room.turnEndsAt : null,
    strokes: playing ? room.strokes || [] : [],
    clears: room.drawClears || 0,
    guesses: playing ? (room.drawGuesses || []).map((g) => ({ by: g.by === role ? 'me' : 'opponent', name: nameOf(g.by), word: g.word, ...(g.right ? { right: true } : {}) })) : [],
    score: room.score || 0,
    lastTurn: last ? {
      word: last.word, guessed: last.guessed, points: last.points, drewIt: last.drawer === role,
      drawerName: nameOf(last.drawer), guesserName: last.guesser ? nameOf(last.guesser) : null, guessedIt: last.guesser === role,
      // The drawing, for its replay; and in the race, everyone who got it.
      strokes: last.strokes || [], rights: (last.rights || []).map(nameOf),
    } : null,
  };
}

function wordsView(room, role, status) {
  const me = room.players[role];
  const opponent = room.players[others(room, role)[0]];
  const over = status === 'finished';
  const showWords = status === 'playing' || over;
  return {
    tries: words.TRIES,
    length: room.answer ? room.answer.length : words.LEVELS[words.cleanOptions(room.options).level][0],
    level: words.cleanOptions(room.options).level,
    mine: showWords ? (me.guesses || []) : [],
    // The opponent's colours during the round; their words too once it is over.
    theirs: showWords && opponent ? (opponent.guesses || []).map((g) => (over ? g : { score: g.score })) : [],
    meDone: !!me.finishedAt,
    theyDone: !!opponent?.finishedAt,
    answer: over && room.answer ? room.answer : null,
    // Everyone else, in the order of the view's `others`.
    others: others(room, role).map((r) => {
      const p = room.players[r];
      return { guesses: showWords ? (p.guesses || []).map((g) => (over ? g : { score: g.score })) : [], done: !!p.finishedAt };
    }),
  };
}

/**
 * Number Cross: ready (or not). The host's Ready carries the next puzzle, built on their phone;
 * the match starts when everyone is ready.
 */
export function setNumbersReady(room, role, ready, puzzle, now) {
  checkCanReady(room);
  room.players[role].ready = ready !== false;
  if (role === 'host') {
    if (ready === false) room.nextPuzzle = null;
    else {
      try {
        room.nextPuzzle = numbers.checkPuzzle(puzzle);
      } catch (e) {
        room.players[role].ready = false;
        throw new GameError(e.message);
      }
    }
  }
  if (allReady(room) && room.nextPuzzle) {
    const p = room.nextPuzzle;
    room.nextPuzzle = null;
    beginMatch(room, { numbers: p, startAt: now + COUNTDOWN_MS }, { entries: p.blanks.map(() => ''), progress: 0 });
  }
  bump(room);
}

/** Number Cross: stores a player's entries (one per blank). Returns true if anything changed. */
export function submitNumbers(room, role, entries, now) {
  const player = room.players[role];
  const p = room.numbers;
  if (room.status !== 'started' || !p || now < room.startAt || player.finishedAt) return false;
  let clean;
  try {
    clean = numbers.cleanEntries(p, entries);
  } catch (e) {
    throw new GameError(e.message);
  }
  if (clean.join(',') === (player.entries || []).join(',')) return false;
  player.entries = clean;
  player.progress = numbers.progressOf(p, clean);
  if (numbers.isSolved(p, clean)) {
    player.finishedAt = now;
    endMatch(room, role, 'solved');
  }
  bump(room);
  return true;
}

function numbersView(room, role, status) {
  const p = room.numbers;
  const show = p && (status === 'countdown' || status === 'playing' || status === 'finished');
  return {
    level: numbers.cleanOptions(room.options).level,
    puzzle: show && status !== 'countdown' ? numbers.puzzleView(p) : null,
    entries: show ? room.players[role].entries || null : null,
    solution: status === 'finished' && p ? p.grid : null,
  };
}

/** Stores a player's board during a match. Returns true if anything changed. */
export function submitBoard(room, role, board, now) {
  const player = room.players[role];
  if (room.status !== 'started' || now < room.startAt || player.finishedAt) return false;
  // Sudoku together has one grid, changed a digit at a time.
  if (room.game === 'sudoku' && room.coop) return false;
  board = String(board || '');
  if (board === player.board) return false;
  const shape = room.shape || 'classic';
  if (shape === 'classic' ? !/^[0-9]{81}$/.test(board) : !shapeFits(shape, board)) throw new GameError('Invalid board.');
  for (let i = 0; i < room.puzzle.length; i++) {
    if (room.puzzle[i] !== '0' && board[i] !== room.puzzle[i]) {
      throw new GameError('Invalid board: a given number was changed.');
    }
  }
  player.board = board;
  player.progress = progressOf(board, room.puzzle, room.solution);
  if (board === room.solution) {
    player.finishedAt = now;
    endMatch(room, role, 'solved');
  }
  bump(room);
  return true;
}

/** Percentage of the empty cells that hold the correct digit. */
export function progressOf(board, puzzle, solution) {
  let empty = 0;
  let correct = 0;
  for (let i = 0; i < puzzle.length; i++) {
    if (puzzle[i] !== '0') continue;
    empty++;
    if (board[i] === solution[i]) correct++;
  }
  return empty === 0 ? 100 : Math.floor((correct * 100) / empty);
}

function endMatch(room, winnerRole, reason) {
  room.winner = winnerRole;
  room.endReason = reason;
  room.status = 'finished';
  for (const role of seated(room)) {
    Object.assign(room.players[role], { ready: false, difficulty: null, restart: false, pausedUntil: null });
    // A player who paused the match comes back to its result.
    if (room.players[role].at === null && room.inMatch?.includes(role)) room.players[role].at = room.game;
  }
}

/**
 * Takes [role] out of the match being played (they left or lost their connection). With one
 * player left, that player wins; with more, the match goes on without them.
 */
function dropOut(room, role, reason, now) {
  if (room.status !== 'started' || !playing(room).includes(role)) return;
  const rest = playing(room).filter((r) => r !== role);
  if (rest.length < 2) {
    // Word Hunt keeps its results and the leaver's score: the round ends as 'left' before the match does.
    if (room.game === 'hunt' && room.turnState) hunt.end(room.turnState, 'left');
    return endMatch(room, rest[0] || null, reason);
  }
  // A dominoes, Colour Clash or Ludo game (or team) can't play on short: the match stops there.
  if (['dominoes', 'clash', 'ludo', 'balloon', 'golf', 'blocks'].includes(room.game)) return endMatch(room, null, 'left');
  room.players[role].out = true;
  if (room.game === 'words') decideWords(room);
  if (TURN_GAMES.includes(room.game) && room.turn === role) room.turn = nextOf(room.inMatch, role, playing(room));
  if (room.game === 'draw' && room.drawer === role) {
    room.lastTurn = { word: room.drawWord, guessed: false, points: 0, drawer: role };
    nextDrawTurn(room, now);
  }
}

/**
 * Opens [game] for [role] in the same room, so one connection plays game after game. Opening
 * the game that is open joins it. Opening another one, between matches, starts it afresh with
 * this player in its lobby; everyone else stays where they were (the menu, or the last game's
 * screen), so their phones can show where this player went and offer to follow. Whoever opens
 * a game sets its options.
 */
export function openGame(room, role, game, now) {
  if (!GAMES.includes(game)) throw new GameError('This game needs the latest Pip & Pop.', false, 'update_needed');
  const me = room.players[role];
  if (room.status === 'started') {
    // Back to the match this player is in, from the menu.
    if (game === room.game && playing(room).includes(role)) {
      Object.assign(me, { at: game, pausedUntil: null });
      bump(room);
      return;
    }
    throw new GameError('A game is being played. Join when it ends.', false, 'busy');
  }
  // Two-player games use the first two seats (their rules know only host and guest).
  if (maxPlayers(game) === 2 && role !== 'host' && role !== 'guest') {
    throw new GameError('This game is for two: the first two in the room play it.', false, 'full');
  }
  if (game === room.game) {
    if (!present(room).includes(role) && present(room).length >= maxPlayers(game)) {
      throw new GameError(`This game is full: ${maxPlayers(game)} players.`, false, 'full');
    }
    me.at = game;
    for (const r of present(room)) Object.assign(room.players[r], { ready: false, difficulty: null });
    bump(room);
    return;
  }
  // A new game: a fresh room with the same code, seats and connections. The round number
  // carries on, so phones never mistake the new game's first round for one they have seen.
  const fresh = createRoom(room.code, me.name, now, () => '', null, null, game);
  const players = {};
  for (const r of ROLES) {
    const p = room.players[r];
    if (!p || p.left) {
      players[r] = null;
      continue;
    }
    const at = r === role ? game : whereIs(room, r);
    players[r] = {
      ...newPlayer(p.name, p.avatar, now, () => p.id, p.deviceId, at),
      emoji: p.emoji, emojiAt: p.emojiAt, connected: p.connected, awaySince: p.awaySince,
      // What their app understands goes with them to the new game.
      bigSudoku: p.bigSudoku, sudokuLayouts: p.sudokuLayouts, sudokuOpener: p.sudokuOpener, memoryPhotos: p.memoryPhotos,
      // Their photo stays in storage under the same id (faces.js).
      photoId: p.photoId ?? null, faceAt: p.faceAt ?? null,
    };
  }
  const kept = { createdAt: room.createdAt, version: room.version, emojiSeq: room.emojiSeq, faceSeq: room.faceSeq, memSeq: room.memSeq, round: room.round, startPushedRound: room.startPushedRound };
  for (const key of Object.keys(room)) delete room[key];
  Object.assign(room, fresh, kept, { players, openedBy: role, status: inRoom({ players }).length >= 2 ? 'lobby' : 'waiting' });
  bump(room);
}

/** [role] goes back to the menu and stays in the room. Leaving a match being played gives it up. */
export function toMenu(room, role, now) {
  dropOut(room, role, 'forfeit', now);
  Object.assign(room.players[role], { at: null, ready: false, difficulty: null });
  bump(room);
}

/**
 * [role] pauses the match (on) and goes to the menu without giving it up, or comes back (off).
 * The match waits up to PAUSE_MS for them, even if their app closes; everyone else sees it.
 * Outside a match there is nothing to keep: pausing is just going to the menu.
 */
export function setPaused(room, role, on, now) {
  const me = room.players[role];
  if (room.status !== 'started' || !playing(room).includes(role)) {
    if (on) toMenu(room, role, now);
    return;
  }
  if (on) Object.assign(me, { at: null, pausedUntil: now + PAUSE_MS });
  else Object.assign(me, { at: room.game, pausedUntil: null });
  bump(room);
}

/**
 * [role] asks to start the match again (want), or takes it back. Once everyone still playing
 * wants it, the match ends with no winner ('restart') and the phones get ready again by themselves.
 */
export function wantRestart(room, role, want, now) {
  if (room.status !== 'started' || !playing(room).includes(role)) throw new GameError('There is no game to start again.');
  room.players[role].restart = want !== false;
  const roles = playing(room);
  if (roles.every((r) => room.players[r].restart)) endMatch(room, null, 'restart');
  bump(room);
}

export function leave(room, role, now = Date.now()) {
  dropOut(room, role, 'forfeit', now);
  // The opener's photos go with them: the deck is the animals again (the server sweeps the stored ones).
  if (room.game === 'memory' && role === (room.openedBy || 'host')) {
    delete room.memoryPics;
    if (room.options) room.options = { ...room.options, deck: 'animals' };
  }
  if (role === 'host') {
    room.status = 'closed';
    room.players.host.left = true;
  } else if (room.status === 'finished' || room.status === 'started') {
    room.players[role].left = true;
  } else {
    room.players[role] = null;
    if (inRoom(room).length < 2) room.status = 'waiting';
    for (const r of seated(room)) Object.assign(room.players[r], { ready: false, difficulty: null });
  }
  bump(room);
}

/**
 * A line of a player's own: control characters removed, trimmed, at most LINE_MAX characters
 * (counted as code points, so an emoji is never split). Empty when nothing is left.
 */
export function cleanLine(raw) {
  // Only a string counts, and only its first 256 UTF-16 units are looked at, so a huge text costs nothing.
  // Control characters and invisible format characters (soft hyphen, zero-width space, direction marks and
  // overrides, line separators, word joiner, byte-order mark) go; the zero-width joiner stays for emoji.
  const s = (typeof raw === 'string' ? raw : '').slice(0, 256).replace(/[\u0000-\u001f\u007f-\u009f\u00ad\u061c\u200b\u200e\u200f\u2028\u2029\u202a-\u202e\u2060-\u2064\u2066-\u2069\ufeff]/g, '').trim();
  return Array.from(s).slice(0, LINE_MAX).join('').trim();
}

/** Shows a predefined reaction, or a line (`emoji` is LINE_KEY and `text` its words), to the other players. Throws when it is not allowed. */
export function sendEmoji(room, role, emoji, now, text) {
  const isLine = emoji === LINE_KEY;
  if (!isLine && !(typeof emoji === 'string' && PACK_KEY.test(emoji)) && !EMOJIS.includes(emoji)) throw new GameError('Unknown reaction.');
  const line = isLine ? cleanLine(text) : '';
  if (isLine && !line) throw new GameError('Write something first.');
  if (inRoom(room).length < 2) throw new GameError('Nobody to send it to yet.');
  const player = room.players[role];
  if (now < (room.takenOverUntil || 0)) throw new GameError('Kylian Dictador has the floor.');
  if (now - (player.emojiAt || 0) < EMOJI_INTERVAL_MS) throw new GameError('Slow down a little.');
  if (TAKEOVER_MS[emoji]) room.takenOverUntil = now + TAKEOVER_MS[emoji];
  room.emojiSeq = (room.emojiSeq || 0) + 1;
  player.emoji = isLine ? { key: emoji, seq: room.emojiSeq, text: line } : { key: emoji, seq: room.emojiSeq };
  player.emojiAt = now;
  bump(room);
}

export function setConnected(room, role, connected, now) {
  const player = room.players[role];
  if (!player) return;
  player.connected = connected;
  player.awaySince = connected ? null : now;
  bump(room);
}

/**
 * Applies time-based rules: forfeits for players away during a match and removal of
 * players away from a lobby. Returns 'changed', 'expired' (delete the room) or null.
 */
export function checkTimers(room, now) {
  const result = roomTimers(room, now);
  if (result) return result;
  if (needsStartPush(room) && now >= room.startAt) {
    room.startPushedRound = room.round;
    bump(room);
    return 'changed';
  }
  return null;
}

function roomTimers(room, now) {
  const roles = seated(room);
  const away = (r) => room.players[r].connected ? 0 : now - room.players[r].awaySince;

  if (roles.every((r) => !room.players[r].connected)) {
    const awayFor = Math.min(...roles.map(away));
    if (awayFor >= idleLimit(room)) return 'expired';
  }
  if (room.status === 'started') {
    const expired = playing(room).find((r) => room.players[r].pausedUntil && now >= room.players[r].pausedUntil);
    if (expired) {
      room.players[expired].pausedUntil = null;
      dropOut(room, expired, 'timeout', now);
      bump(room);
      return 'changed';
    }
  }
  // Word Ladder's turn timer: a turn that runs out passes to the other player.
  if (ladderClockRuns(room)) {
    const { passed, turn } = ladder.tick(room.turnState, now);
    if (passed) {
      room.turn = roleOfMark(turn);
      bump(room);
      return 'changed';
    }
  }
  // Word Hunt's clock: the round ends when the time is up.
  if (huntClockRuns(room)) {
    const r = hunt.tick(room.turnState, now);
    if (r.ended) {
      finishHunt(room, r, now);
      bump(room);
      return 'changed';
    }
  }
  if (room.status === 'closed' || TURN_GAMES.includes(room.game)) return null;

  if (room.status === 'started' && room.game === 'grid' && now >= room.gridEndsAt) {
    finishGrid(room);
    bump(room);
    return 'changed';
  }
  if (room.status === 'started' && room.game === 'bingo' && now >= room.bingoEndsAt) {
    endMatch(room, null, 'draw');
    bump(room);
    return 'changed';
  }
  if (room.status === 'started' && room.game === 'draw' && now >= room.turnEndsAt) {
    room.lastTurn = { word: room.drawWord, guessed: (room.drawRight || []).length > 0, points: 0, drawer: room.drawer, rights: [...(room.drawRight || [])] };
    nextDrawTurn(room, now);
    bump(room);
    return 'changed';
  }
  if (room.status === 'started' && now >= room.startAt) {
    // The player away the longest loses; time before the start does not count.
    const gone = playing(room)
      .filter((r) => !room.players[r].connected && !room.players[r].pausedUntil && now - Math.max(room.players[r].awaySince, room.startAt) >= INACTIVE_FORFEIT_MS)
      .sort((a, b) => room.players[a].awaySince - room.players[b].awaySince);
    if (gone.length) {
      dropOut(room, gone[0], 'timeout', now);
      bump(room);
      return 'changed';
    }
    return null;
  }
  if (room.status !== 'started') {
    if (!room.players.host.connected && away('host') >= LOBBY_ABANDON_MS) {
      leave(room, 'host', now);
      return 'changed';
    }
    const gone = roles.find((r) => r !== 'host' && !room.players[r].left && !room.players[r].connected && away(r) >= LOBBY_ABANDON_MS);
    if (gone) {
      leave(room, gone, now);
      return 'changed';
    }
  }
  return null;
}

/** Games whose view hides the round (letters, tiles, card, puzzle) until the countdown ends. */
const REVEALED_AT_START = ['words', 'grid', 'slide', 'bingo', 'numbers', 'hunt'];

/**
 * True while a round of such a game has started but not yet been pushed at its start time.
 * Without that push a player sees the countdown end with nothing on the board until their
 * own next message brings a fresh view.
 */
function needsStartPush(room) {
  return room.status === 'started' && REVEALED_AT_START.includes(room.game) && room.startPushedRound !== room.round;
}

/** Word Ladder's turn timer only runs while someone is connected: with both away it would wake the room every turn for days. */
function ladderClockRuns(room) {
  return room.status === 'started' && room.game === 'ladder' && !!room.turnState && seated(room).some((r) => room.players[r].connected);
}

/** Word Hunt's clock only runs while someone is connected, like Word Ladder's. */
function huntClockRuns(room) {
  return room.status === 'started' && room.game === 'hunt' && !!room.turnState && !room.turnState.over && seated(room).some((r) => room.players[r].connected);
}

/** When checkTimers should run next, or null if nothing is pending. */
export function nextDeadline(room) {
  const roles = seated(room);
  const deadlines = [];
  if (roles.every((r) => !room.players[r].connected)) {
    const lastAway = Math.max(...roles.map((r) => room.players[r].awaySince));
    deadlines.push(lastAway + idleLimit(room));
  }
  if (needsStartPush(room)) deadlines.push(room.startAt);
  if (room.status === 'started') {
    for (const r of playing(room)) if (room.players[r].pausedUntil) deadlines.push(room.players[r].pausedUntil);
  }
  if (room.status === 'started' && room.game === 'draw') deadlines.push(room.turnEndsAt);
  if (ladderClockRuns(room) && room.turnState.turnEndsAt) deadlines.push(room.turnState.turnEndsAt);
  if (huntClockRuns(room) && room.turnState.endsAt) deadlines.push(room.turnState.endsAt);
  if (room.status === 'started' && room.game === 'grid') deadlines.push(room.gridEndsAt);
  if (room.status === 'started' && room.game === 'bingo') deadlines.push(room.bingoEndsAt);
  if (room.status !== 'closed' && !TURN_GAMES.includes(room.game)) {
    for (const role of roles) {
      const player = room.players[role];
      if (player.connected || player.left) continue;
      if (room.status === 'started') {
        if (!playing(room).includes(role) || player.pausedUntil) continue;
        deadlines.push(Math.max(player.awaySince, room.startAt) + INACTIVE_FORFEIT_MS);
      } else {
        deadlines.push(player.awaySince + LOBBY_ABANDON_MS);
      }
    }
  }
  return deadlines.length ? Math.min(...deadlines) : null;
}

function idleLimit(room) {
  if (room.status === 'closed') return CLOSED_ROOM_MS;
  return TURN_GAMES.includes(room.game) ? TURN_ROOM_IDLE_MS : ROOM_IDLE_MS;
}

/** Whether [role] shares the win: they won, or (Dominoes teams) their partner did. */
function wonWith(room, role) {
  if (room.winner === role) return true;
  const state = room.turnState;
  return room.game === 'dominoes' && !!state?.teams && dominoes.sameSide(state, MARKS[room.winner], MARKS[role]);
}

/** The winner's name, or both partners' names for a Dominoes team. */
function winnerNames(room) {
  return seated(room).filter((r) => wonWith(room, r)).map((r) => room.players[r].name).join(' & ') || null;
}

/** The other players as [role] sees them: seat order starting after their own seat. */
export function others(room, role) {
  const roles = seated(room);
  const i = roles.indexOf(role);
  return [...roles.slice(i + 1), ...roles.slice(0, i)];
}

function bump(room) {
  room.version = (room.version || 0) + 1;
}

/** Sudoku's options as sent: the level only where the opener picks it (it is no option in an old room). */
function sudokuOptionsView(room) {
  const { mode, shape } = cleanSudokuOptions(room.options);
  return openerMode(room) ? { mode, shape, level: openerLevel(room) } : { mode, shape };
}

/** Memory Pairs' options as sent: the deck's pictures and the photos' ids only where everyone has the token (an old room's are {cards}). */
function memoryOptionsView(room) {
  const base = memory.cleanOptions(room.options);
  if (!memoryPhotosAllowed(room)) return base;
  return memory.cleanDeck(room.options) === 'photos' ? { ...base, deck: 'photos', photos: memory.memoryPics(room) } : { ...base, deck: 'animals' };
}

/** Memory's start options: the photos deck only while it is allowed. */
function startOptions(room) {
  const options = room.options || {};
  return room.game === 'memory' && !memoryPhotosAllowed(room) ? { ...options, deck: 'animals' } : options;
}

/** What one player is allowed to see; the same shape the Apps Script backend sends. */
export function view(room, role, now) {
  let status = room.status;
  if (status === 'started') status = now < room.startAt ? 'countdown' : 'playing';
  const me = room.players[role];
  const otherRoles = others(room, role);
  const opponent = room.players[otherRoles[0]];
  const showPuzzle = status === 'countdown' || status === 'playing' || (status === 'finished' && room.round > 0);
  return {
    code: room.code,
    game: room.game || 'sudoku',
    caps: CAPS,
    // Sudoku: the opener picks the level while everyone in the room understands it.
    sudokuOpener: openerMode(room),
    // Memory Pairs: every player in the room has the 'memory-photos' token, so the deck may be their photos.
    memoryPhotos: memoryPhotosAllowed(room),
    version: room.version,
    role,
    status,
    difficulty: room.difficulty,
    // Sudoku: how the round's grids are joined (its puzzle is size x size).
    shape: room.game === 'sudoku' ? room.shape || 'classic' : null,
    round: room.round,
    startAt: room.startAt,
    puzzle: showPuzzle ? room.puzzle : null,
    // Sudoku: what a Jigsaw, Sums or Hidden word puzzle carries besides its numbers.
    marks: showPuzzle ? room.marks ?? null : null,
    solution: status === 'finished' ? room.solution : null,
    winner: coopResult(room) ? (coopResult(room) === 'won' && room.inMatch?.includes(role) ? 'me' : 'opponent') : room.winner ? (wonWith(room, role) ? 'me' : 'opponent') : null,
    winnerName: coopResult(room) === 'won' ? (room.inMatch || []).filter((r) => room.players[r]).map((r) => room.players[r].name).join(' & ') : room.winner ? winnerNames(room) : null,
    endReason: room.endReason,
    maxPlayers: maxPlayers(room.game),
    // Whether this player sets the open game's options: whoever opened it (the host at first).
    setsOptions: role === (room.openedBy || 'host'),
    options: room.game === 'dominoes' ? dominoes.cleanOptions(room.options) : room.game === 'numbers' ? numbers.cleanOptions(room.options) : room.game === 'words' ? words.cleanOptions(room.options) : room.game === 'slide' ? slideGame.cleanOptions(room.options) : room.game === 'ttt' ? ttt.cleanOptions(room.options) : room.game === 'golf' ? golf.cleanOptions(room.options) : room.game === 'ladder' ? ladder.cleanOptions(room.options) : room.game === 'hunt' ? hunt.cleanOptions(room.options) : room.game === 'memory' ? memoryOptionsView(room) : room.game === 'code' ? codeGame.cleanOptions(room.options) : room.game === 'dots' ? dots.cleanOptions(room.options) : room.game === 'draw' ? draw.cleanOptions(room.options) : room.game === 'sudoku' ? sudokuOptionsView(room) : null,
    // In Ship Battle both players' progress (share of the enemy fleet hit) is public.
    me: playerView(me, room, status === 'finished' || room.game === 'ships', now),
    opponent: opponent ? playerView(opponent, room, true, now) : null,
    // Everyone else in seat order; `opponent` is the first of them, for two-player games.
    others: otherRoles.map((r) => playerView(room.players[r], room, true, now)),
    ships: room.game === 'ships' ? shipsView(room, role, status) : null,
    turns: TURN_GAMES.includes(room.game) ? turnView(room, role, status) : null,
    words: room.game === 'words' ? wordsView(room, role, status) : null,
    draw: room.game === 'draw' ? drawView(room, role, status) : null,
    numbers: room.game === 'numbers' ? numbersView(room, role, status) : null,
    hockey: room.game === 'hockey' ? hockeyView(room, role) : null,
    grid: room.game === 'grid' ? gridView(room, role, status) : null,
    codeGame: room.game === 'code' ? codeView(room, role, status) : null,
    slide: room.game === 'slide' ? slideView(room, role, status) : null,
    bingo: room.game === 'bingo' ? bingoView(room, role, status) : null,
    coop: coopView(room, role, status),
  };
}

/** How a finished Sudoku together match went ('won' or 'lost'), else null. */
function coopResult(room) {
  return room.game === 'sudoku' && room.status === 'finished' ? room.coop?.result || null : null;
}

function playerView(player, room, includeProgress, now) {
  return {
    name: player.name,
    avatar: player.avatar || null,
    // The id of their photo (fetch it once with 'getface', faces.js), or null. Never the photo itself.
    photoId: player.photoId ?? null,
    deviceId: player.deviceId || null,
    // Latest reaction; the app shows it when seq goes up.
    emoji: player.emoji || null,
    ready: player.ready,
    difficulty: player.difficulty,
    // Your own progress stays hidden during a match so it can't be used to test guesses.
    progress: includeProgress ? player.progress : null,
    finishMs: player.finishedAt ? player.finishedAt - room.startAt : null,
    left: !!player.left,
    out: !!player.out,
    idleMs: player.connected ? 0 : Math.max(0, now - player.awaySince),
    // Whether the player has a live connection right now.
    online: !!player.connected,
    // The game this player's screen is on, or null in the menu.
    at: player.at === undefined ? room.game : player.at,
    // Paused mid-match: how long the match still waits for them (ms), else null.
    pausedMs: player.pausedUntil ? Math.max(0, player.pausedUntil - now) : null,
    // Asked to start this match again.
    restart: !!player.restart,
    // Word Race: playing in hard mode.
    hard: !!player.hard,
    // Sudoku together: the digits this player put in.
    placed: player.placed || 0,
  };
}
