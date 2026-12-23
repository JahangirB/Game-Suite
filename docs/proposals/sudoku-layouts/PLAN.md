# Eleven new Sudoku layouts: plan

The owner chose eleven layouts and one way to arrange them from the two layout catalogues: **Heart,
Butterfly, Ring, Fan, Smile** (joined grids), **Diagonal, Windows, Rainbow, Jigsaw, Sums, Hidden
word** (one grid with a twist), arranged in **Groups**. With today's five that makes sixteen.

The owner said to start on 23 December 2026, with the choices in section 8 as they are.

## 1. Rules

1. **Nothing reaches the live branch** (`ccr-d293cbfe-amy86v`) until the owner clearly approves that
   release. All work goes to `between-the-boards`; check `git branch --show-current` before every push.
2. **Servers are never deployed from here.** Server changes only add; older apps keep working.
3. **Saved games are never lost.** A game saved by today's app opens after the update.
4. **No brand names**, and no private data, keys or personal names in code or docs.
5. Look, words and accessibility follow `docs/COPY.md` and the design tokens: light and dark, 48 dp
   targets, contrast 4.5:1, nothing by colour alone, reduced motion.

## 2. How to work

A builder does one step. A checker checks it against this plan: the stronger one for steps 1, 2, 3
and 7, the cheaper one for the rest. The manager ticks `CHECKLIST.md` in the same commit
(`Layouts step N: <title>`) and pushes. One step per commit. A rule that runs in more than one place
(solo, the nearby room, Cloudflare) is the same everywhere and shares its test cases.

## 3. The layouts

**Joined grids** need only a new line in both tables (`SudokuShape.kt`, `shapes.js`). Positions are
(row, column) of each grid's first square.

| Key | Name | Grids | Squares | One line for the player |
|---|---|---|---|---|
| `butterfly` | Butterfly | (0,0) (0,3) (3,0) (3,3) | 144 | Four grids almost on top of each other. |
| `fan` | Fan | (0,0) (3,3) (6,6) | 171 | Three grids spread like cards in a hand. |
| `heart` | Heart | (0,0) (0,6) (6,3) | 189 | Two grids at the top, one hanging below. |
| `smile` | Smile | (3,0) (3,12) (9,3) (9,9) | 261 | Two grids at the top corners, two joined below. |
| `ring` | Ring | (0,6) (6,0) (6,12) (12,6) | 288 | Four grids around an empty middle. |

Smile is wider than it is tall. It sits in the middle of a square 21 x 21 board, with three empty rows
above and below, so the board drawing and the text form stay square.

**One grid with a twist** is a 9 x 9 board with a rule added. The last column is what a puzzle carries
besides its numbers: its **marks**, one text.

| Key | Name | Rule | Marks |
|---|---|---|---|
| `diagonal` | Diagonal | Both diagonals also hold 1 to 9. | none |
| `windows` | Windows | Four windows also hold 1 to 9. (3 x 3 each, from (1,1) (1,5) (5,1) (5,5).) | none |
| `rainbow` | Rainbow | The same place in every box is one colour. Each colour holds 1 to 9. | none |
| `jigsaw` | Jigsaw | Nine odd-shaped pieces hold 1 to 9 instead of the boxes. | 81 digits, `0` to `8`: each square's piece |
| `sums` | Sums | The numbers inside a dashed line add up to its total and never repeat. | 81 letters (`A`-`Z`, `a`-`z`): each square's group; then `:` and the totals with commas, in letter order |
| `word` | Hidden word | Nine letters instead of numbers. The coloured middle row spells a word. | the nine letters in A to Z order; the first is digit 1 |

Hidden word is played and sent as digits; only what the player sees and hears is letters. Its marks
are in A to Z order, so they never give the word away. The word appears once the game is over.

## 4. What changes in the code

- **One question becomes two.** `SudokuShape.big` means "not Classic" today and decides several
  things at once. Split it: **joined** (more than one grid: zooming board, shared gold boxes, five
  mistakes, five hints, five team lives) and **made on the phone** (everything but Classic: the
  opener's phone makes the puzzle and the room checks it). A twist is made on the phone but plays
  with Classic's three mistakes, hints and lives.
- **A board's rules come from its layout and its marks.** `BoardState` asks one object for rows,
  columns, boxes or pieces, extra groups, and what clashes. Jigsaw replaces the boxes. Sums adds
  groups that may not repeat a number and that clash when full with the wrong total.
- **Puzzle making.** `BigGenerator` gains the extra groups (Diagonal, Windows, Rainbow). Jigsaw and
  Sums follow `reference.mjs`. Hidden word takes any full board, swaps its digits so the middle row
  spells the word, then clears squares, leaving at most two letters in that row.
- **Rooms.** The app sends a new token, `sudoku-layouts`, and the room lists it in its `caps`. The
  app offers the new layouts online only when the room has it. With an older app in the room, the
  message is "NAME needs the latest Pip & Pop for this layout." The opener's Ready carries
  `{ puzzle, solution, marks }`; the room state gains `marks`.
- **The room checks every puzzle it's sent**: the numbers fit the layout and its extra groups, Jigsaw
  has nine joined pieces of nine, Sums has joined groups whose totals match and never repeat, Hidden
  word has nine different letters in order.
- **Saving.** Saves become version 3, with the marks at the end. Versions 1 and 2 still open.
- **Words.** No list in the app has nine-letter words. A new list, `isograms.txt`, holds 150 or more
  everyday nine-letter words with no repeated letter, from SCOWL (size 35 and below, which has about
  180 after plurals and similar endings are left out), read through by hand and clear of the blocklist.

## 5. The Groups screen

In every Sudoku setup (solo, the room, the in-game menu) the row of small pictures becomes one button:
the layout's picture, its name, "4 joined grids" or "One grid", and "Change". It shows the layout
played last. Others in the room see the same button greyed, without "Change".

"Change" opens a full screen, "Choose a layout":

- **One grid** (big squares): Classic, Diagonal, Windows, Rainbow, Jigsaw, Hidden word, Sums.
- **Joined grids** (small to big): Butterfly, Twin, Fan, Heart, Staircase, Smile, Ring, Windmill, Big
  Cross.
- Four pictures to a row, each with its name. Sixteen need five rows, so the list scrolls.
- A panel fixed at the bottom shows the chosen layout bigger, its one-line rule, its number of squares
  and one button, "Use Heart". Back leaves the choice as it was.
- With large text the pictures go to three or two to a row; names are never cut.

## 6. Steps

1. **Layout rules.** The split in section 4, the rules object, the five joined grids and the six
   twists, in the app. Tests: every layout's groups, squares and clashes; marks that make no sense are
   refused.
2. **Puzzle makers.** All eleven, at all six levels, plus the word list and its script. Tests: 200
   puzzles of each layout, each with exactly one answer; no puzzle over 2 seconds on the test machine;
   the same seed gives the same puzzle.
3. **Rooms.** Cloudflare and the nearby room: token, `caps`, marks, checks, lives. Shared test cases for
   good and bad puzzles. An older app and an older server both keep working.
4. **Drawing the boards.** Diagonal, Windows and the word row tinted; Rainbow's nine colours; Jigsaw's
   coloured pieces with thick borders; Sums' dashed lines and small totals clear of numbers and notes;
   letters on the board, in notes and on the keys. Choosing a square lights up every group it's in, so
   Rainbow is readable without telling colours apart. A finished group glows as rows do today.
5. **The Groups screen** (section 5) in solo, the room and the in-game menu.
6. **Solo.** Start, save, continue, hints, mistakes, result. Hidden word's result shows the word.
7. **With a partner.** Race and Together on every layout, online and nearby, start to result.
8. **Words around it.** How to play shows the current layout's rule; screen readers hear letters, piece
   and total; README.
9. **The last pass.** Every check, every new screen in light and dark, a report for the owner with
   screenshots, and the question whether to release.

Squares to fill, Beginner to Master: as today (30, 38, 46, 50, 54, 56 of 81, scaled up for joined
grids), except Sums, which gives fewer numbers because its totals help: 40, 50, 58, 64, 68, 72.

## 7. What was tested before planning

- Joined grids: over 1,600 puzzles across both catalogues, no failures, slowest 0.24 s.
- Diagonal, Windows, Rainbow: 120 each, no failures, slowest 0.06 s.
- Jigsaw: some sets of pieces take very long to fill (the worst took 18 s). Giving up early and cutting
  new pieces fixes it: 600 puzzles, no failures, slowest 0.13 s.
- Sums: 240 puzzles over all six levels, no failures, slowest 0.7 s.

These ran on a computer. Phones are slower, so step 2 measures the app's own version, and the "making
your puzzle" wait covers the rest.

## 8. Choices made for the owner

Each is a small change if the owner prefers otherwise.

- Best times stay for Classic only, as for joined grids today.
- Hidden word uses everyday English words, one word for each puzzle, and the word isn't hinted at.
- Every layout has all six levels, Race and Together.
- The next version is 1.2.000.
