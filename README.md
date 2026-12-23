# Pip & Pop

<p align="center">
  <a href="https://github.com/JahangirB/Game-Suite/releases/latest/download/PipPop.apk">
    <img alt="Download the Android app" src="https://img.shields.io/badge/%E2%AC%87%20Download-Android%20APK-0072E3?style=for-the-badge&logo=android&logoColor=white">
  </a>
</p>

<p align="center">Tap the button on your phone, open the downloaded file and allow installs from your browser or file manager when Android asks. Needs Android 8.0 or newer.</p>

Pip & Pop (formerly Game Suite, and before that Arcade Sudoku) is an Android app for playing together with someone far away. Sudoku has three ways to play:

- **Solo:** Sudoku on your phone, sixteen layouts and six levels, no internet needed.
- **Online battle:** a two-player race over the internet. One player hosts the battle
  server in their own free account, either a **Google Apps Script** (easiest) or a
  **Cloudflare Worker** (fastest), and shares the **server link** and a **secret code**.
- **Nearby battle:** two phones in the same room connect directly over Bluetooth and
  Wi‑Fi. No internet and no server.

In every battle both players choose a level in the lobby; when both pick the **same
level** both phones get the **same puzzle** and the match **starts at the same moment**.
While you solve you see your opponent's progress as a live percentage, and you can send
quick **reactions** (👍 👏 🔥 😂 😮 😅 🤔 😎 ❤️ ⏰). The first player to solve the puzzle wins.

## Games

- **Sudoku:** solo, online battle against your partner, or nearby battle (details below).
- **Ship Battle:** each player hides five ships (5, 4, 3, 3 and 2 squares) on a 10×10 sea and
  you take turns firing at each other's sea. A hit lets you fire again; the first to sink the
  whole fleet wins. Play against the computer, online with your partner (Cloudflare server)
  or nearby. Tap a ship and then the square it goes to (or drag it), **Turn** to rotate it, or tap **Shuffle**, then **Ready**. The server keeps both
  fleets, so neither phone can peek; enemy ships are revealed as they sink. Pick the look of
  the ships in *Profile → Look*: **Toy Harbour** or **Pirate Wood**.
- **Connect Four:** take turns dropping discs into seven columns; four in a row across, down
  or diagonally wins, and a full board is a draw. Play against the computer (Easy, Medium,
  Hard), online with your partner (Cloudflare server) or nearby. Both tap **Ready**; who
  starts swaps every round. If one phone has an older app, it is asked to update first.
- **Dots & Boxes:** take turns drawing a line between two dots on a 5 × 5 grid; closing a box
  claims it and you draw again. Most boxes wins. Play against the computer, online or nearby.
- **Memory Pairs:** 16 face-down cards with 8 pairs of avatar pictures. Flip two; a pair is
  yours and you go again. Most pairs wins. Play alone (fewest flips) or with your partner; the
  server keeps the cards hidden, so neither phone can peek.

- **Word Race:** find the secret word in six tries; letters turn green, yellow or grey. Every
  guess must be a real word. The level sets the length: easy 4 letters, medium 5, hard 6,
  expert 7 or 8 (the host picks it for a race). Race on the same word: you see each other's
  colours, never the letters, and fewest tries wins (a tie goes to the faster). Alone:
  **today's word** (five letters, the same for everyone, new each day) or unlimited
  **practice** at any level. Secret words are common words; guesses are checked against about
  100,000 real words (SCOWL size 80, see `app/src/main/assets/words/SCOWL-Copyright.txt`).

- **Draw & Guess:** a team game for two. One of you draws a secret word while the other watches
  the drawing appear live and types guesses; a right guess adds the seconds left (out of 80) to
  your team score. Four turns, taking turns to draw. Online (Cloudflare) or nearby.

- **Tic-Tac-Toe:** Normal (one 3 × 3 board) or Ultimate, picked in the lobby. In Ultimate nine
  small boards make one big board. The square you mark sends the other player to the small
  board in the same spot; three in a row wins a small board, three small boards in a row wins
  the game. Play against the computer, online or nearby.

- **Dominoes:** double-six dominoes for two to four. Match a tile to either end of the line;
  the first to play out their hand (or the lightest hand when nobody can play) scores the pips
  left in the others' hands. The host picks the rules in the lobby: the draw game (take from the
  boneyard when stuck) or the block game (pass), a target of 50, 100 or 150 points, and with four
  players two against two, partners opposite. Play one to three computers, online or nearby.

- **Number Cross:** a crossword made of sums such as 4 + 5 = 9, crossing at shared numbers.
  Fill the blanks from the bank so every sum works, across and down. Every puzzle is new: the
  generator runs in the app, and in a race the host's phone builds the puzzle and sends it to
  everyone (the server checks it and keeps the blanks hidden). First to solve it wins. Easy,
  Medium or Hard, up to four players, or on your own against the clock.

- **Air Hockey:** live, two players. Drag your paddle (it stays in your half) to knock the
  puck into the far goal; first to 7 wins. The host's phone runs the table and the phones send
  each other small updates 20 times a second. Online, the server only passes them along: it
  never stores them (only goals change the room), which keeps a match well inside Cloudflare's
  free limits. Best nearby, where the phones talk directly; online with a partner far away,
  the delay can be felt. Play the computer at three levels, or two on one phone: lay it flat,
  each player drags a mallet in their half at the same time, and the far side's score and result
  are turned to face them. That local game keeps no records.

- **Colour Clash:** the card game everyone knows, for two to four. Match the top card by
  colour or by number or symbol; skip, reverse and +2 cards change the turn, wilds name a
  colour and +4 makes the next player draw four. Can't play? Draw one, play it if it fits.
  First to empty their hand wins. Online, nearby, or against one to three computers.

- **Ludo:** two to four players, one colour per corner. Roll (the server rolls, so no phone can
  cheat), bring tokens out with a 6, race them round and up your column home; landing on
  someone sends them back, except on the start squares and stars. First with all four home
  wins. Online, nearby, or against one to three computers.

- **Letter Grid:** sixteen letters, two minutes. Drag through touching letters to spell words;
  longer words score more and at the end a word nobody else found scores double. In a race the
  host's phone rolls the grid (always one with plenty of words) and the server checks every
  word against the same list the app has. On your own it shows the best words you missed.

- **Balloon Words:** one player types a secret word (any word: names and in-jokes work), the
  others guess letters in turn; each miss pops one of seven balloons. Everyone picks once and
  the most points wins. On your own, guess the computer's word or give it one of yours.

- **Code Breaker:** each of you hides four coloured pegs for the other to crack; red pins for
  right colour and place, white for right colour wrong place. You see each other's pins, never
  the guesses. Fewest guesses wins (a tie goes to the faster). Or crack the computer's code.

- **Slide Race:** the same shuffled sliding puzzle for everyone (3×3, 4×4 or 5×5); tap a tile in
  line with the gap to slide. The host's phone shuffles with real slides, and the server replays
  every player's slides, so only real solves count. Up to four, or on your own against the clock.

- **Bingo:** a card each (B 1–15 to O 61–75, free centre) and a number called every few
  seconds. Dab the calls on your card; the Bingo button lights up only with a full row, column
  or diagonal, and the first to press it wins. Or play against one to three computer cards.

- **Mini Golf:** a library of 1,000 designed holes, stored in
  `app/src/main/assets/golf/courses.jsonl` (one hole per line; `scripts/make-golf-courses.py`
  designs them and checks each is playable). Pick the level: **Easy** holes are one island,
  **Medium** two islands joined by a bridge, **Hard** three islands and two bridges; a game plays
  nine different holes of that level. Walls bounce, sand slows; roll off an island or stop in a
  pond and the ball goes back to the tee. Pull back like a slingshot and let go. Players take
  turns; the shooter's phone works out the roll and the others replay it, and the server (or
  the nearby host) picks the nine holes so everyone plays the same ones. A ball still out after six is
  picked up with seven; fewest strokes wins. Or play alone or against computers.

- **Corner Blocks:** 21 pieces each on a shared board (14×14 for two, 20×20 for three or
  four). Cover your start square first; after that your pieces touch only corner to corner.
  Stuck players are skipped; most squares placed wins. Or play one to three computers.

- **Word Ladder:** each of you secretly picks a real word of 4, 5 or 6 letters (Easy, Medium
  or Hard). A coin flip makes one the start and the other the target. Take turns changing one
  letter at a time, every step a real word and none used twice; whoever's move spells the
  target wins, and a player with no move left loses. An optional turn timer (30 or 60 seconds)
  passes the turn when it runs out. Play your partner online (**needs the updated Cloudflare
  server**) or nearby, or alone against the computer (Easy, Medium, Hard).

- **Word Hunt:** a race on one shared grid of letters (10×10 up to 16×20) full of hidden
  words from one big mixed vocabulary (there is no list: you spot them), reading across and down,
  and backwards from Medium up if you like. Drag a finger across a word from either end, or
  tap its first and last letters; the first to finish a word keeps it, in their colour and
  initial, and it scores its length. Each player's chip counts their finds (tap it to see their words) and a line says how many are left. Each player has one hint (it costs 2 points). Grids wider
  than 10 zoom with a pinch and a two-finger move, with a small map. The round ends when every word is
  found or the timer (3, 5 or 8 minutes, or none) runs out; a tie is a draw. Two to four play
  online (**needs the updated Cloudflare server**) or nearby; alone you race the clock (your
  best is the fastest time with no timer, or the most points in the time) or one to three
  computer finders.

**Up to four players.** Sudoku, Word Race, Draw & Guess, Dots & Boxes, Memory Pairs, Dominoes, Number Cross, Colour Clash, Ludo, Letter Grid, Balloon Words, Slide Race, Bingo, Mini Golf, Corner Blocks and Word Hunt rooms take up to four people, online
(Cloudflare server) or nearby: share the code, or let the others pick your name under Nearby.
Everyone taps **Ready** to start. In Draw & Guess the drawer goes round the table and everyone
else guesses; in Dots & Boxes, Memory Pairs and Dominoes turns go round the table. Someone leaving
mid-match drops out and the rest play on (Dominoes stops the match: a hand can't be played out). Nearby games need every
phone on this version or later. The other games are for two.

**Play across time zones.** Connect Four, Dots & Boxes, Memory Pairs, Tic-Tac-Toe and Dominoes
don't need you both online at once: close the app after your move and your partner gets a **"Your turn"**
notification (Cloudflare server with invitations set up). Tap it to make your move. Turn games
are never lost for being away, and the room waits up to a week.

## New in the latest round

- **A new home.** Every game is its picture, three to a row. One bar connects you (Nearby,
  Online, or your saved partner). **Jump back in** shows your Sudoku in progress and the games
  you played last. The **Games** row has **Scores**, **Surprise us** (it picks a game that fits
  the room). Once connected, a room bar shows everyone's faces, who is waiting in which game, and **Leave**.
- **Your shelf and the Game Store.** A phone starts with nine games on its shelf: Sudoku, Ship
  Battle, Memory Pairs, Word Race, Tic-Tac-Toe, Dominoes, Colour Clash, Ludo and Mini Golf. The
  rest wait in the **Game Store**, the card at the end of the shelf. Filter it (All, Puzzles,
  Words, Party, Quick), tap **Get** and the game is on your shelf at once: nothing is downloaded,
  every game is already inside the app. **Remove** puts a game back in the Store; its scores,
  records and saved games are kept. Phones that already had the app also start from the nine.
  Word Ladder and Word Hunt start in the Store marked **New**; the mark goes once you open the
  game's page or get the game. On a server that is older than this version, asking for either
  one says it needs the updated Cloudflare server (deploy `backend/cloudflare` again).
- **Hold a card to edit the shelf.** Hold any game card and the cards wiggle. **Drag** a card to
  move it (with TalkBack, use move up and move down), tap the round **×** to remove a game
  (a bar offers **Undo**), and a tap anywhere else ends editing. Holding never opens another screen.
- **A partner picks a game you don't have.** When an invite, the lobby or *Another game* asks you
  to play a game that is not on your shelf, a sheet says who wants to play what, with **Add and
  join** or **Not now**. *Another game* lists only the games on your shelf, plus **All games**.
- **A sheet for each game.** Tap a game to see how many play, about how long it takes and whether
  you take turns, race or play live. **Play solo** starts from there with your last setup, and
  **Change** edits it. Rules are a few short points, with **Show me how** for the walk-through.
- **Setup as rows of choices.** The lobby shows each option as a row you tap. A Ready bar under it
  shows everyone's faces and says who you are waiting for.
- **Sudoku: whoever opens it picks the level.** No more agreeing on a level in the lobby. If a phone
  or server is too old for it, the level is chosen the old way.
- **The result sits under the board.** When a game ends the board moves up and the result shows
  below it, so you can still see the last move. The winner's face, tonight's score and
  **Rematch** are all there; a gold line appears when someone beats a record. **Another game**
  opens a short list: the one who lost picks (the other can still pick), or tap **Surprise us**.
  Games where the board fills the whole screen keep the old result sheet.
- **Tonight's score.** In a game against one other player, both faces and your score since you
  connected sit in the title row.
- **Scores.** The scoreboard has **This month**, **All time** and **Solo**. See where you stand,
  the last five results, and each game's own story (longest run, quickest win, biggest win). Solo
  shows your best in each game. Each month's winner gets a gold cup (silver for a tie), and the
  first time you open the app after a month ends you see **who took it**.
- **Profile.** You (name and picture), Look, Sound and touch, then Playing online. Sound has
  **Off, Quiet, Normal and Loud**, and a switch for the sounds of other players' moves.
- **Colour themes.** Lavender, Mint, Peach and Sky, each with a dark version. Each phone picks
  its own.
- **Looks.** In the menu of Memory Pairs, Colour Clash, Connect Four and Dominoes, **Looks**
  changes the card backs, the Connect Four frame or the domino tiles. It only changes your own
  screen.
- **Reactions.** The whole tray shows at once, two rows, the ones you used last first. The **pencil**
  holds six short lines of your own, which the others see as a speech bubble. The **+** opens
  **sticker packs**: new stickers come from this repository's `stickers/` folder, so they need no
  app update (see [stickers/README.md](stickers/README.md)).
- **Your photo as your face.** In the profile, **Use a photo** crops one to a circle. The animal
  is still sent too, so a phone that can't show the photo shows the animal.
- **Memory Pairs with your photos.** Whoever opens the game can set the deck to **Your photos**.
- **Sounds and buzzes.** Fifteen new sounds (a finished Sudoku row, column or box, four in a row,
  someone joining or leaving, a record, the month's cup, a line arriving) and five new buzzes.

Lines, sticker packs, photo faces, Memory photos and the Sudoku opener need a server running the
new code; see *Which server features need the new code* below. Without them everything else
works as before.

## Playing with your partner

After your first online battle the app **remembers your partner**: the server link,
password and secret code. The home screen then shows **Play with *name***:

- **Join** (or **Play**) reopens the same room with the same code. Whoever taps first opens
  it and the other joins; nothing to type or share again.
- **Invite** opens the room and sends your partner a **notification**: *"Sam invites you to
  play"* with **Play** (opens the app straight into the game) and **Decline** (you get a
  notification that they can't play right now). Invitations need the Cloudflare server and the
  one-time Firebase setup below.

*Profile → Saved partner* shows who is saved and has a **Forget** button.

## Solo play

Tap **New Game**, pick a level and play. You get the tools of popular Sudoku apps:
**Undo**, **Erase**, **Notes** (pencil marks, cleared automatically when you place a
digit) and **3 Hints**. Highlighting shows the selected cell's row, column and box and
every cell with the same digit; wrong digits turn red and count as a mistake
(3 mistakes end the game). Digits you have placed nine times disappear from the number
pad. An unfinished game is saved, so **Continue** brings it back, even after closing
the app.

Levels: **Beginner, Easy, Medium, Hard, Expert, Master**. The harder the level, the fewer
clues you get. Every puzzle has exactly one solution.

## Sudoku layouts

**One grid** (9 × 9):

- **Classic:** every row, column and box holds 1 to 9.
- **Diagonal:** both long diagonals hold 1 to 9 too.
- **Windows:** four shaded windows hold 1 to 9 too.
- **Rainbow:** the same place in every box shares a colour, and each colour holds 1 to 9.
- **Jigsaw:** nine odd-shaped pieces take the place of the boxes.
- **Hidden word:** nine letters instead of numbers; the middle row spells a word, said when you finish.
- **Sums:** the numbers in a dashed group add up to its total and never repeat.

**Joined grids** (shared gold boxes count in each grid; pinch or double-tap to zoom):

- **Butterfly:** four grids almost on top of each other.
- **Twin:** two grids sharing a corner box.
- **Fan:** three grids spread like cards.
- **Heart:** two grids at the top, one hanging below.
- **Staircase:** three grids going down like stairs.
- **Smile:** two grids at the top corners, two joined below.
- **Ring:** four grids around an empty middle.
- **Windmill:** four grids turning around a middle one.
- **Big Cross:** a middle grid with one on each corner.

Joined grids allow five mistakes and five hints alone, and five lives Together. Best times are
kept for Classic only. Online, the eleven new layouts (Diagonal, Windows, Rainbow, Jigsaw, Hidden
word, Sums, Butterfly, Fan, Heart, Smile and Ring) need the updated Cloudflare server and the
updated app on every phone. Nearby needs only the updated app.

## Profile

The **profile icon** (top right of the home screen) holds all setup:

- your **name** and **avatar** (fox, cat, dog, panda, owl, frog, tiger, unicorn, robot, alien,
  lion or penguin, drawn by the app so both phones show the same picture), which your opponent sees
- the **server link** for online battles (Google Script or Cloudflare), the **server
  password** if the host set one, plus *Paste invite* and *Test link*
- **look**: light or dark, one of four colour themes, and the Ship Battle style
- **sound and touch**: loudness (Off, Quiet, Normal, Loud), whether other players' moves make
  sounds, and buzzes
- an optional **photo** in place of the avatar (**Use a photo**)
- your solo bests and wins live on the **Scores** screen, not here

## How a battle works

1. **One connection, many games.** Set the switch at the top of the home to **Online**
   and tap **Start a room**. The room waits on the home, connected; tap **Send the code**
   and send it (WhatsApp, SMS, etc.).
2. **The other player** taps **Join with code** on their home and types the code, or
   pastes the whole message (it fills in the server link too). The server link is saved
   in the profile, so you only do this once.
3. **Pick a game together.** Whoever taps a game and **Play with …** opens its lobby and
   sets its options; the others see "Alex is waiting in Connect Four" with a **Join**
   button. **Games** (or back) from a lobby or result returns to the home and keeps the
   connection; only **Leave** disconnects. Hold a game on the home to arrange the games
   in your own order.
4. **Sudoku: both players choose a level in the lobby** (when every phone has the new app and
   the server has the new code, whoever opens the game picks it instead). Tapping a level means
   "I'm ready for this level" (tap it again to cancel). You can see your opponent's pick. The game only
   starts when **both players have picked the same level**. If the levels differ, both
   players see a message ("Levels don't match: you chose Hard, Sam chose Easy…") and the
   game waits until someone changes their pick.
5. When the levels match, the server creates one puzzle and sets a start time 5 seconds
   ahead. Both phones count down to that same instant: the app corrects for clock
   differences between the phones and the server, and the grid stays hidden until the
   countdown ends.
6. During the match:
   - your bar shows how much of the board you have **filled**;
   - the opponent's bar shows the percentage of cells they have **solved
     correctly**. The server checks this, and never tells you your own
     correctness, so you can't use it to test guesses;
   - repeated digits in a row, column or box turn red.
7. The first correct board wins. The result screen shows times and the loser
   can reveal the solution. For a **rematch**, both players choose a level again.

Leaving a running match counts as a loss. If a player stops syncing for 45
seconds (app closed, no network), the opponent wins by timeout.

## Nearby battles (same room, no internet)

1. Both players set the home's switch to **Offline · nearby** and tap **Connect nearby**.
2. Both use the same **room code**. One taps **Start a nearby room** and reads the code out;
   the other types it and taps **Join with this code**. The code is never broadcast, so only a
   phone given it can join. Both phones keep the code, so next time you just tap.
3. Android asks once for the Bluetooth / nearby devices permissions (on Android 12 and
   older also location, which Android requires for Bluetooth scanning).

The host's phone runs the battle, so the rules, level matching, countdown and reactions
work exactly like online. Keep Bluetooth on and the phones within a few metres. If the
link drops, the guest's phone finds the host again by itself; 45 seconds away during a
match counts as leaving. Nearby battles use Google Play services (on almost every Android
phone).

## Choosing a battle server

| | Google Apps Script | Cloudflare Worker |
|---|---|---|
| Accounts | Google | Cloudflare (free, email only); GitHub for the one-click button |
| Setup | Paste one file, deploy (≈3 min) | Deploy button (≈5 min) or command line (≈10 min) |
| Speed | Moves show within 2–4 s (the app asks every few seconds) | Moves show instantly (live WebSocket connection) |
| Rooms | Kept in the script cache (can rarely be lost) | Kept in a Durable Object per room |
| Password | Not needed (the secret code protects each battle) | Optional `SERVER_PASSWORD` keeps strangers from opening rooms |
| Match log | `Matches` sheet in your Google Sheet | Not kept |

The app recognises the server from the link, so players just paste whatever link the
host shares. Both servers follow the same rules.

### Which server features need the new code

Some features need the updated server code. An older server still works for everything else: the
app simply hides the control.

| Feature | Apps Script | Cloudflare | Nearby |
|---|:-:|:-:|:-:|
| Lines of your own | yes | yes | yes |
| Sticker packs | yes | yes | yes |
| Sudoku: whoever opens it picks the level | yes | yes | yes |
| Sudoku: the eleven new layouts | no | yes, with the updated server | yes |
| Photo faces | no | yes | yes |
| Memory Pairs with your photos | no | yes | yes |
| Word Ladder and Word Hunt online | no | yes, with the updated server | yes |

Nearby needs nothing deployed: the host phone's app is the server. To update the others:

- **Cloudflare:** run `npx wrangler deploy` in `backend/cloudflare` (a Worker connected to this
  repository redeploys by itself once the code reaches the default branch).
- **Apps Script:** paste the new [`backend/Code.gs`](backend/Code.gs) over the old code, then
  **Deploy → Manage deployments → Edit → New version**.

## 1a. Host setup: Cloudflare Worker (fast, free)

**Accounts:** a free [Cloudflare](https://dash.cloudflare.com/sign-up) account (email only,
no card on the free plan; going over the free limits makes requests fail until the next
day, it doesn't bill you). For the one-click option also a free GitHub account.

**Option A: deploy button.**

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/JahangirB/Game-Suite/tree/ccr-d293cbfe-amy86v/backend/cloudflare)

1. Sign up at Cloudflare and confirm your email. The first time, Cloudflare asks you to
   pick a `workers.dev` subdomain (for example `alex`).
2. Tap the button above, sign in, connect GitHub when asked and keep the project name
   `game-suite`. Cloudflare copies the server into your GitHub and deploys it.
3. You get a link like `https://game-suite.alex.workers.dev`. That is the
   **server link**.

**Option B: command line.** Install [Node.js](https://nodejs.org), download this
repository, then:

```bash
cd backend/cloudflare
npm install
npx wrangler login     # opens the browser to approve
npx wrangler deploy    # prints your server link
```

**If the Cloudflare build fails** with *"Could not detect a directory containing static
files"*, the build ran from an old copy of the code without the root `wrangler.jsonc`.
Connect the Worker to this repository (see *Updating the server* below) and press **Retry build** in
*Workers & Pages → game-suite → Deployments*. Both the repository root and
`backend/cloudflare` can be deployed. If the log says the Worker name doesn't match, name
the Worker `game-suite` or change `name` in `wrangler.jsonc` to your Worker's name.

**Optional password (recommended).** Anyone with the link could open rooms on your
server; a password keeps it to people you invite. In the Cloudflare dashboard open
*Workers & Pages → game-suite → Settings → Variables and Secrets*, add a **Secret**
named `SERVER_PASSWORD`, or run `npx wrangler secret put SERVER_PASSWORD`.

**In the app:** *Profile → Online link*: paste the link (and the password), tap
**Test link**; it should say "Connected to the Cloudflare battle server". Then start a
room as usual. **Send the code** puts the room code and the link in one message, and the
other player's **Join with code → Paste the message instead** fills in both. The password
is never in that message: tell it separately to anyone who should be able to use your
server, and they add it once in *Profile → Online link*.

**Updating the server:** the deploy button makes a separate *copy* of the code in your
GitHub, which never receives updates. To get updates automatically, connect the Worker to
this repository instead: *Workers & Pages → your Worker → Settings → Builds*, disconnect the
copy, connect `JahangirB/Game-Suite` with the default branch, root directory `/` and deploy
command `npx wrangler deploy --name YOUR-WORKER-NAME`. Every push then redeploys the server.
(The `name` in `wrangler.jsonc` is `game-suite`; `--name` deploys under your Worker's name
instead. If Cloudflare still reports a name mismatch, name the Worker `game-suite`.) With the
command line, download the new code and run `npx wrangler deploy` again.

**Free limits** (check Cloudflare's pricing page, they change): around 100,000 requests a
day; a battle is a few hundred small messages, so thousands of matches a day fit.

## 1b. Host setup: Google Apps Script (easiest, free)

1. Create a new Google Sheet (it will store a log of finished matches). Open
   **Extensions → Apps Script**.
   *Or* create a standalone project at <https://script.google.com>. It works
   the same, just without the match log.
2. Delete the sample code and paste the contents of [`backend/Code.gs`](backend/Code.gs).
   Save.
3. Click **Deploy → New deployment**, choose type **Web app** and set:
   - **Execute as:** Me
   - **Who has access:** Anyone
4. Click **Deploy**, approve the permissions, and copy the **Web app URL**
   (`https://script.google.com/macros/s/…/exec`). That is the *script link*.
5. In the app, open the **profile** (icon at the top right), paste the link and tap
   **Test link**. You should see "Connected to the battle server."

If you change `Code.gs` later, use **Deploy → Manage deployments → Edit → New
version** so the same link keeps working.

**Where the data lives:** rooms are kept in the script's cache for up to 6
hours, so there's no setup and no storage quota to manage. When the script is
bound to a Sheet, each finished match is added to a `Matches` sheet with the
players, winner, reason, time and percentages.

**Privacy:** anyone with the link can create rooms on your script, but they can
only join a battle if they also have its secret code. The script only touches
its own cache and (if bound) its own spreadsheet.

## 1c. Invitations: one-time Firebase setup (free)

Android only delivers instant notifications to a closed app through Google's push service,
Firebase Cloud Messaging. It is free. The host does this once:

1. Open the [Firebase console](https://console.firebase.google.com), **Create a project**
   (any name, e.g. `game-suite`; Google Analytics can be off).
2. In the project, **Add app → Android**. Package name: your app id, **`com.gamesuite.app`**
   unless you set your own (see *Make your own copy*). App nickname: Pip & Pop. Register,
   then **download `google-services.json`** and skip the remaining steps (no Gradle changes
   are needed). Don't commit the file: add its content as the **`GOOGLE_SERVICES_JSON`**
   repository secret; the next build switches invitations on.
3. In Firebase: **Project settings → Service accounts → Generate new private key**. This
   downloads a JSON key, which *is* secret: don't commit or share it.
4. In Cloudflare: **Workers & Pages → your Worker → Settings → Variables and Secrets → Add**,
   type **Secret**, name **`FIREBASE_SERVICE_ACCOUNT`**, value: the whole content of that key
   file. Save and deploy.
5. Update both phones to the new app, open it once (so it registers for notifications and
   asks for the notification permission), and play one online battle together. From then on
   **Invite** works.

Check it worked: open `https://YOUR-WORKER.workers.dev/ping` (add `?password=…` if you set
one). It shows `"invitations": true` once the key is set. If it says `false`, the secret is
missing, misspelled, saved as *Text* instead of *Secret* (Cloudflare removes plain-text
variables on the next deploy from GitHub), or was added under *Build* variables instead of
the Worker's *Variables and Secrets*.

If an invitation fails with a permission error, open the Google Cloud console for the same
project and make sure **Firebase Cloud Messaging API** is enabled.

## 2. Install the Android app

> **Coming from Arcade Sudoku (version 1.0.9 or older)?** With the rename the app got a new
> internal id (`com.gamesuite.app`), so Android treats it as a new app: uninstall the old one,
> install from the Download button, and set your name, avatar and server link again in the
> profile. Play one online battle with your partner to save them again. Old apps that update
> themselves would install the new one next to the old; just remove the old one afterwards.

- **Download:** use the **Download** button at the top of this page. It always points to the
  newest build, which CI publishes as the *latest* release whenever the default branch changes.
  Builds are signed with the repository owner's private key, so a new download installs over
  the old one and keeps your saved game and settings.
- **Build it yourself:** open the project in Android Studio (Ladybug or newer)
  and press *Run*, or run `./gradlew assembleDebug` with JDK 17 and the Android
  SDK installed. The APK is written to `app/build/outputs/apk/debug/`.

**Automatic updates:** when the app starts it checks the latest release (and you can check
by hand under *Profile → App*). If a newer build exists it offers to update, downloads it and
opens Android's install screen. The first time, Android asks you to allow Pip & Pop to
install apps; after that each update is two taps. Android only accepts the update if it is
signed with the same key as the installed app, and it never installs without your
confirmation. The offer is never shown during a battle. The updater compares the build number (Android's
`versionCode`, the CI run number), not the version name, so the name can be anything.
The version people see is set in `app/version.properties` (`versionName=1.1.000`); change that
one line to release a new version.
Builds older than the updater (anything installed before it existed) need one manual download.

## Make your own copy

Everything personal lives outside the code: in **GitHub repository secrets** (signing key,
Firebase config) and in **Cloudflare** (server password, Firebase key). To run your own
Pip & Pop for you and your friends:

1. **Fork** this repository on GitHub (or use it as a template).
2. **Signing key** (so your releases can update your installed app): create one with
   `keytool -genkeypair -keystore pippop.keystore -storetype PKCS12 -alias pippop
   -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Pip & Pop"`, then add these
   secrets under *Settings → Secrets and variables → Actions*:
   - `SIGNING_KEYSTORE_BASE64`: the keystore file in base64 (`base64 -w0 pippop.keystore`)
   - `SIGNING_STORE_PASSWORD` and `SIGNING_KEY_PASSWORD`: its password
   - `SIGNING_KEY_ALIAS`: `pippop`

   Keep the keystore file private and safe: losing it means your next version can't update
   the installed app. Without these secrets CI still builds and tests, but publishes nothing.
3. **Own app id (optional):** to install your copy next to someone else's Pip & Pop, add a
   repository **variable** (*Variables* tab) `APP_ID`, e.g. `com.yourname.pippop`, and use
   that id in Firebase.
4. **Invitations (optional):** create your own Firebase project (*1c* above) and add its
   `google-services.json` content as the `GOOGLE_SERVICES_JSON` secret.
5. **Server:** deploy your own Cloudflare Worker (*1a*) or Google Script (*1b*).
6. Push to your default branch: CI builds the app and publishes it to *your* releases. The
   download button in your copy of this README and the app's updater use your repository.

Requires Android 8.0 (API 26) or newer.

## Project layout

| Path | What it is |
| --- | --- |
| `backend/Code.gs` | Apps Script web app: rooms, puzzle generator, start sync, progress, winner |
| `backend/test/` | Node tests that run `Code.gs` against mocked Apps Script services |
| `backend/cloudflare/` | Cloudflare Worker: one Durable Object per room (`src/room.js`: Sudoku, Ship Battle and turn-game rules; `src/connect4.js`, `src/dots.js`, `src/memory.js`, `src/words.js`, `src/draw.js`) and a Directory object for invitations (`src/directory.js`, `src/push.js`), with unit and end-to-end tests |
| `app/src/main/java/com/pippop/data/` | Server clients (`BattleApi` for Apps Script, `CloudflareBattle`), response models, invites, profile, updater |
| `app/src/main/java/com/pippop/game/words/` | Word Ladder and Word Hunt: the word lists, the grid maker, the rules (also in `backend/cloudflare/src/`) and the computer players |
| `app/src/main/java/com/pippop/game/ships/` | Ship Battle rules, random fleets and the computer opponent |
| `app/src/main/java/com/pippop/game/connect4/`, `dots/`, `memory/`, `ttt/`, `dominoes/`, `numbers/`, `hockey/`, `clash/`, `ludo/`, `grid/`, `balloon/`, `code/`, `slide/`, `bingo/`, `golf/`, `blocks/`, `turns/` | Turn games: Connect Four, Dots & Boxes, Memory Pairs, Tic-Tac-Toe and Dominoes rules, the computer opponents, and the shared move interface |
| `app/src/main/java/com/pippop/ui/art/` | The app's own drawings: avatars, animated reactions and the ship styles |
| `app/src/main/java/com/pippop/push/` | Invitations: Firebase setup, notifications with Play/Decline, the invite endpoints |
| `app/src/main/java/com/pippop/data/nearby/` | Nearby battles: `LocalRoom` (the rules, run on the host phone), `NearbyHost`, `NearbyGuest` |
| `app/src/main/java/com/pippop/game/` | Board, notes/undo, puzzle generator and the solo game rules |
| `app/src/main/java/com/pippop/ui/` | `BattleViewModel` (session, polling, clock sync), `SoloViewModel` and the Compose screens |

## Server API (Apps Script)

The Cloudflare server speaks the same room format over a WebSocket; its messages are
described at the top of `backend/cloudflare/src/index.js`.

For any layout but Classic, the opener's phone sends the puzzle and its answer with `ready`, and
the server checks them. Jigsaw's pieces, Sums' groups and totals and Hidden word's letters travel
with them as one string, `marks`, which the room hands to every phone with the puzzle.

Every call is `GET <script link>?action=…` and returns JSON with `ok` and
`serverTime`. If something goes wrong you get `ok: false`, an `error` message,
and `fatal: true` when the room is gone.

| Action | Parameters | Effect |
| --- | --- | --- |
| `ping` | none | Health check |
| `create` | `code`, `name` | Host opens a room; returns `playerId` |
| `join` | `code`, `name`, optional `playerId` to reconnect | Guest joins; returns `playerId` |
| `ready` | `code`, `playerId`, `difficulty`, `ready` | Marks the player ready for a level (`beginner`, `easy`, `medium`, `hard`, `expert`, `master`); `ready=false` cancels. A round starts in 5 s only when both players are ready with the same level (also used for rematches) |
| `sync` | `code`, `playerId`, optional `board` (81 digits, `0` = empty), optional `v` (last room version seen) | Uploads the board, returns room state and opponent progress, or just `unchanged: true` when the room is still at version `v` |
| `emoji` | `code`, `playerId`, `emoji` (`thumbsup`, `clap`, `fire`, `laugh`, `wow`, `sweat`, `think`, `cool`, `heart`, `hurry`) | Shows a reaction to the opponent (at most one per 1.5 s) |
| `leave` | `code`, `playerId` | Leaves; forfeits a running match, a host leaving closes the room |

## How light the backend is

- **Reads don't take the lock.** Most `sync` calls only read the room from the cache. The
  script lock (which serialises writes) is taken only to store a new board, record a timeout,
  or refresh the player's "last seen" time, which happens at most every 10 seconds.
- **Tiny replies.** The app sends the room version it already has; if nothing changed the
  reply is just `{"unchanged": true}` instead of the whole room.
- **Adaptive polling.** During a match the app checks every 2 s while the opponent is making
  progress and every 4 s otherwise; the lobby and result screens check every 4 s. Your own
  moves are sent right away (quick moves within 0.7 s go out together).
- **No polling in the background** outside a match. During a match polling continues, since
  stopping for 45 seconds counts as leaving.

## Development

```bash
node --test backend/test/*.test.js           # Apps Script server tests
cd backend/cloudflare && npm install
npm test                                     # Cloudflare rules
RUN_WORKER_TESTS=1 npm test                  # + a full battle against `wrangler dev`
npx wrangler dev                             # run the Cloudflare server locally
./gradlew testDebugUnitTest                  # Kotlin unit tests
./gradlew assembleDebug                      # build the APK
python3 scripts/test_make_stickers.py        # sticker files
```

How to add a sticker pack is in [stickers/README.md](stickers/README.md).

Sound effects: the planned sounds for every game, and how to source and wire them, are in
[docs/SFX.md](docs/SFX.md).

UX audit: problems found across strategy, journeys, accessibility, copy, the design system
and design ops, with proposed fixes and a roadmap, are in [docs/UX-AUDIT.md](docs/UX-AUDIT.md); what was decided and the order of work is in
[docs/UX-PLAN.md](docs/UX-PLAN.md).
