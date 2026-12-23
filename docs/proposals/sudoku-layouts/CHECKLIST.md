# Eleven new Sudoku layouts: checklist

Tick a line in the same commit as the work. A line that is not done carries a note saying why.

## Before building

- [x] The owner has chosen the layouts and the arrangement (Groups)
- [x] The owner has said to start building (23 December 2026)
- [x] The owner has accepted the choices in PLAN.md section 8 as they are

## Steps

- [x] **Step 1. Layout rules** (stronger check)
  - [x] "Joined" and "made on the phone" are two questions; today's five layouts behave as before
  - [x] Heart, Butterfly, Ring, Fan, Smile; Diagonal, Windows, Rainbow, Jigsaw, Sums, Hidden word
  - [x] Clashes shown for every extra group, and for a full Sums group with the wrong total
- [x] **Step 2. Puzzle makers** (stronger check)
  - [x] 200 puzzles of each new layout over all levels, each with exactly one answer
  - [x] Slowest puzzle noted here for each layout; none over 2 seconds
    (worst at Master on the test machine, ms: Butterfly 31, Fan 19, Heart 28, Smile 52, Ring 60, Diagonal 2,
    Windows 17, Rainbow under 1, Jigsaw 66, Sums 23, Hidden word 9)
  - [x] Word list: 150 or more, nine different letters, everyday words, read by hand (208, picked by hand, so no script)
- [ ] **Step 3. Rooms** (stronger check)
  - [ ] Cloudflare and nearby refuse the same bad puzzles and accept the same good ones
  - [x] Cloudflare half: token, `caps`, marks, checks, lives (305 tests, 44 shared cases)
  - [ ] An older app in the room gets a clear message; an older server isn't offered new layouts
  - [ ] Hidden word's answer is in no message before the end
- [ ] **Step 4. Drawing the boards**
  - [ ] Six twists in light and dark; numbers, notes and Sums totals never touch
  - [ ] Every twist can be read without telling colours apart; contrast 4.5:1 on every tint
- [ ] **Step 5. The Groups screen**
  - [ ] One button in solo, the room and the in-game menu; it shows the last layout played
  - [ ] Sixteen layouts in two groups, the rule and "Use ..." at the bottom; Back changes nothing
  - [ ] Large text, small phone, light and dark
- [ ] **Step 6. Solo**
  - [ ] Every layout starts, saves, continues after closing, and ends
  - [ ] Games saved by today's app (versions 1 and 2) still open
- [ ] **Step 7. With a partner** (stronger check)
  - [ ] Race and Together on every layout, online and nearby
- [ ] **Step 8. Words around it**
  - [ ] How to play, screen reader, README
- [ ] **Step 9. The last pass**
  - [ ] All checks pass here and in CI
  - [ ] Every new screen looked at in light and dark
  - [ ] The owner has the report and screenshots, and has been asked about the release
- [ ] **Released:** only after the owner approves it
