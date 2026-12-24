import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import {
  CAPS, COOP_LIVES, COOP_LIVES_BIG, coopPlace, createRoom, joinRoom, openGame, setConnected, setOptions, setReady,
  submitBoard, view,
} from '../src/room.js';
import { checkPuzzle, geometry } from '../src/shapes.js';

// The puzzles the app checks too, so both sides agree on what is good and what is wrong with a bad one.
const CASES = JSON.parse(readFileSync(new URL('../../../app/src/test/resources/sudokulayouts-cases.json', import.meta.url), 'utf8'));
const JOINED = ['butterfly', 'fan', 'heart', 'smile', 'ring'];
const TWISTS = ['diagonal', 'windows', 'rainbow', 'jigsaw', 'sums', 'word'];
const NEW = [...JOINED, ...TWISTS];
const good = (shape) => CASES.find((c) => c.shape === shape && !c.error);
const big = ({ puzzle, solution, marks }) => ({ puzzle, solution, marks });

let ids = 0;
const uuid = () => `id-${++ids}`;
const T0 = 1_700_000_000_000;
const NEW_APP = ['sudoku', 'sudoku-big', 'sudoku-opener', 'sudoku-layouts'];
const OLDER_APP = ['sudoku', 'sudoku-big', 'sudoku-opener'];

function room(guestGames = NEW_APP) {
  const r = createRoom('LAY123', 'Alice', T0, uuid, null, null, 'sudoku', NEW_APP);
  setConnected(r, 'host', true, T0);
  setConnected(r, joinRoom(r, 'Bob', null, T0, uuid, null, null, guestGames), true, T0);
  return r;
}

function start(shape, mode, r = room()) {
  setOptions(r, 'host', { mode, shape, level: 'easy' });
  setReady(r, 'guest', true, null, T0);
  setReady(r, 'host', true, 'easy', T0, undefined, big(good(shape)));
  assert.equal(r.status, 'started');
  return r;
}

const gaps = (puzzle) => [...puzzle].flatMap((c, i) => (c === '0' ? [i] : []));

test('the new layouts have their squares and groups', () => {
  assert.deepEqual(JOINED.map((s) => geometry(s).playable), [144, 171, 189, 261, 288]);
  assert.deepEqual(TWISTS.map((s) => geometry(s).units.length), [29, 31, 36, 18, 27, 27]);
  const smile = geometry('smile');
  assert.equal(smile.size, 21);
  assert.ok(smile.on.every((on, i) => !on || (i >= 3 * 21 && i < 18 * 21)));
});

test('the shared cases are all judged as written', () => {
  for (const shape of NEW) assert.ok(good(shape), shape);
  for (const c of CASES) assert.equal(checkPuzzle(c.shape, c.puzzle, c.solution, c.marks), c.error, c.name);
  // A layout without marks takes none, however that is said.
  for (const marks of [null, undefined, '']) assert.equal(checkPuzzle('diagonal', good('diagonal').puzzle, good('diagonal').solution, marks), null);
});

test('every new layout runs as a race, with its marks in the room', () => {
  for (const shape of NEW) {
    const c = good(shape);
    const r = start(shape, 'race');
    for (const now of [r.startAt - 1, r.startAt]) {
      const v = view(r, 'guest', now);
      assert.equal(v.shape, shape);
      assert.equal(v.puzzle, c.puzzle);
      assert.equal(v.marks, c.marks);
      assert.equal(v.solution, null);
    }
    const one = [...c.puzzle];
    for (const i of gaps(c.puzzle).slice(0, 5)) one[i] = c.solution[i];
    assert.equal(submitBoard(r, 'guest', one.join(''), r.startAt), true);
    assert.ok(r.players.guest.progress > 0);
    submitBoard(r, 'host', c.solution, r.startAt + 1000);
    const done = view(r, 'host', r.startAt + 1000);
    assert.equal(done.winner, 'me');
    assert.equal(done.solution, c.solution);
    assert.equal(done.marks, c.marks);
  }
});

test('together: a twist has Classic’s lives, joined grids have more', () => {
  for (const shape of NEW) {
    const c = good(shape);
    const r = start(shape, 'together');
    const lives = JOINED.includes(shape) ? COOP_LIVES_BIG : COOP_LIVES;
    assert.equal(view(r, 'guest', r.startAt).coop.maxLives, lives, shape);
    assert.equal(view(r, 'guest', r.startAt).coop.lives, lives, shape);
    gaps(c.puzzle).forEach((cell) => coopPlace(r, 'guest', cell, Number(c.solution[cell]), r.startAt));
    assert.equal(r.endReason, 'solvedTogether', shape);
  }
});

test('a new layout needs everyone on an app that knows it; the first joined ones don’t', () => {
  assert.ok(CAPS.includes('sudoku-layouts'));
  for (const shape of NEW) {
    const r = room(OLDER_APP);
    setOptions(r, 'host', { shape });
    assert.throws(() => setReady(r, 'host', true, 'easy', T0, undefined, big(good(shape))), { message: 'Bob needs the latest Pip & Pop for this layout.' });
    assert.throws(() => setReady(r, 'guest', true, null, T0), { message: 'Bob needs the latest Pip & Pop for this layout.' });
    // The same player on an updated app.
    joinRoom(r, 'Bob', r.players.guest.id, T0, uuid, null, null, NEW_APP);
    setReady(r, 'guest', true, null, T0);
  }
  const r = room(['sudoku']);
  setOptions(r, 'host', { shape: 'twin' });
  assert.throws(() => setReady(r, 'guest', true, 'easy', T0), { message: 'Bob needs the latest Pip & Pop for big boards.' });
});

test('the token goes with the player to the next game, and marks don’t', () => {
  const r = start('jigsaw', 'race');
  submitBoard(r, 'host', good('jigsaw').solution, r.startAt);
  openGame(r, 'host', 'dots', r.startAt);
  assert.equal(view(r, 'host', r.startAt).marks, null);
  openGame(r, 'host', 'sudoku', r.startAt);
  openGame(r, 'guest', 'sudoku', r.startAt);
  assert.equal(r.players.guest.sudokuLayouts, true);
  assert.equal(r.marks, undefined);
  start('sums', 'race', r);
});

test('marks are replaced on the next round', () => {
  const r = start('word', 'race');
  submitBoard(r, 'host', good('word').solution, r.startAt);
  setOptions(r, 'host', { shape: 'classic' });
  setReady(r, 'guest', true, null, r.startAt);
  setReady(r, 'host', true, 'easy', r.startAt);
  assert.equal(r.status, 'started');
  assert.equal(view(r, 'host', r.startAt).marks, null);
});

test('a room stored before there were marks keeps working', () => {
  const r = start('diagonal', 'race');
  delete r.marks;
  for (const p of [r.players.host, r.players.guest]) delete p.sudokuLayouts;
  assert.equal(view(r, 'host', r.startAt).marks, null);
  submitBoard(r, 'host', good('diagonal').solution, r.startAt);
  assert.equal(r.status, 'finished');
});

test('Hidden word’s word isn’t sent before the round is over', () => {
  const c = good('word');
  const word = [...c.solution.slice(36, 45)].map((d) => c.marks[d - 1]).join('');
  assert.equal(word, 'BLUEPRINT');
  for (const mode of ['race', 'together']) {
    const r = room();
    setOptions(r, 'host', { mode, shape: 'word' });
    setReady(r, 'host', true, 'easy', T0, undefined, big(c));
    const seen = [view(r, 'host', T0), view(r, 'guest', T0)];
    setReady(r, 'guest', true, null, T0);
    for (const now of [r.startAt - 1, r.startAt]) seen.push(view(r, 'host', now), view(r, 'guest', now));
    for (const v of seen) {
      assert.equal(v.solution, null);
      const text = JSON.stringify(v);
      for (const secret of [word, c.solution, c.solution.slice(36, 45)]) assert.ok(!text.includes(secret));
    }
  }
});
