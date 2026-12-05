# CLAUDE.md: working on MyBackgammon

MyBackgammon is a free backgammon game for Android, for two players on one device. It has no ads, no tracking and no analytics, and it makes no network calls. It is written in Kotlin with Jetpack Compose (Material 3).
- minSdk 26, targetSdk 36. Kotlin 2.3.21 with AGP 8.13.2 and Gradle 8.14.3, as the sister apps.
- Modules: `app` (Android) and `core` (pure Kotlin: the board, the rules, the dice, the match and the stats).
- The repo is `biskyt/MyBackgammon` on GitHub.
- The sister apps are MyTVLauncher, MyTVPlayer and MyPlexPlayer. The build set-up, CI and process are copies of MyTVLauncher's.

See also:
- `ROADMAP.md`: what is planned.
- `CHANGELOG.md`: what changed in each version.
- `RELEASING.md`: signing and releases.

## Standing instructions from the owner
- **Write in plain English.** Use the `plain-english` skill (`.claude/skills/plain-english/SKILL.md`) for all documentation, code comments that explain behaviour, commit messages, PR descriptions and release notes.
- **Run `/simplify` and `/code-review` before every commit.** Apply their findings, or note why one is skipped.
- **Always build a test APK** (the owner, 2026-11-30, until they say otherwise): after each change, build the debug
  APK (`./gradlew :app:assembleDebug`, signed with the shared debug key) and send it to the owner in the conversation.
  - Build it only from `main` after the PR is merged: never while fixes are outstanding (review findings, a red check)
    or before CI has passed.
- **Keep overhead and risk low.** Prefer small, well-tested changes.
- **Flaky tests must be root-caused and fixed.** Do not re-run CI to get a pass. Never skip, disable or quarantine a test.
- **Long waits (CI, test loops, agents) go in the background.**
- **Answer the owner's questions straight away**, then carry on.
- **Release notes are short:** a bullet list, one brief sentence for each change.
- **No versions that cannot be used** (the owner, 2026-11-30): finish every step of a feature before it gets a version
  number and a build. Work in progress adds to the unreleased version's CHANGELOG section, with no new number.

## Process for each change
1. Make the change with tests. Check that a new test fails without the fix.
2. Run the CI checks locally:
   - `./gradlew ktlintCheck detekt lintDebug`
   - `./gradlew :core:test :app:testDebugUnitTest`
   - `./gradlew ktlintFormat` fixes most style issues. Run `ktlintCheck` again after it.
3. Run `/simplify`, then `/code-review`, then apply their fixes.
4. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts` only for the first PR after a release (see
   the standing instructions: no versions that cannot be used).
5. Add a `## x.y.z` section at the top of `CHANGELOG.md`, written for the players.
6. Commit, push to the working branch and open a PR to `main`. CI runs on pull requests only.
7. When CI is green, merge the PR (merge commit).
8. When a version is complete, start `release.yml` on `main` (see RELEASING.md) and give the owner the release link.

## Product decisions from the owner (2026-11-30)
- **Two players, one device** (pass and play). No computer player and no online play.
- **Fully random dice:** `SecureDice` (core/Dice.kt) uses `SecureRandom.nextInt(6) + 1`. Nothing about the game changes a roll. `DiceTest` checks the faces with a chi-squared test.
- **Full match rules:** a match to 1, 3, 5, 7, 9 or 11 points, or unlimited play. The doubling cube, gammons, backgammons and the Crawford rule.
- **Best of games** (the owner, 2026-12-04): a match can be the best of 3, 5, 7 or 9 games ("Best of (games)" on the
  New match screen, `MatchState.games`, `MatchOptions`). The first player to win more than half the games wins
  (`MatchState.target`). Each game counts one, whatever its kind, so there is no cube (not drawn, no Double) and no
  Crawford game. Each panel shows "best of 3" under the score, and the win texts show the games score. A gammon has
  no celebration, and the stats count each game won as one point (`MatchSummary.inGames`).
- **Automatic doubles** (the owner, 2026-12-03): an option for unlimited play only, off by default ("Automatic doubles"
  on the New match screen, `MatchState.automaticDoubles`, remembered by `Settings`). The first tie in a game's opening
  roll doubles the cube to 2, which stays in the middle (`Matches.openingRoll`: one automatic double in each game). The
  other money-play rules (Jacoby, beavers) are not wanted.
- **Face to face:** the top player's panel is turned 180°. The phone lies flat between the players. Black sits at the
  top by default; "At the bottom: White or Black" (New match and the menu, `BoardOptions.top`) changes it. The
  board is drawn with White at the bottom and turned round on the screen when White is at the top, so every text on it
  still faces its player. The menu and Stats face the player who opened them.
- **Board options** (`data/BoardOptions.kt`, kept by `Settings.options`): the look, the way White plays and the seats.
- **Each panel** shows the player's own pips left (large), the opponent's pips left (smaller and lighter), the match score and the buttons for that player.
  A tap on either count changes that panel to the checkers left ("MEN LEFT") and back (`UiState.menShown`, the owner,
  2026-12-02). The score's label is "MATCH", with "of 5" in small text for a match to 5 points
  (`PanelInfo.matchOf`).
  Beside the opponent's pips is the player's lead (the owner, 2026-12-01): "+32" in green when ahead (fewer pips
  left), "−6" in red when behind, "0" when level (`leadText`).
- **The opening roll** (`Phase.Opening`, the owner, 2026-12-02): the app rolls nothing by itself. At the start of each
  game, each player taps Roll in their own panel and rolls one die. It rolls in, then rests where that player's dice
  go. The higher die moves first, with both dice as its roll. On a tie, both roll again (`Matches.openingRoll`). Both
  opening dice stay where they landed until the first move (`UiState.opening`).
- **The status after a roll** says "rolled 5 and 3", or "rolled double 6" for a double (`rolledText`).
- **Moves:** tap a checker, then tap where it goes. Drag also works. With a checker on the bar, a tap where it can
  enter moves it there, with no tap on the bar first (the owner, 2026-12-04, `GameViewModel.tap`). One tap can use
  more than one die: the app makes each move on the way, by the way with the fewest hits (`Matches.pathTo`). The turn ends by itself after the
  last move. With no legal move left (none at all, or none after some moves: `Matches.mustPass`), the turn waits, and
  passes 2.2 seconds after the dice stop, or after the move that leaves no more moves (`rollMs`, `NO_MOVE_READ_MS`). Once the dice stop, a banner says "No moves
  available" or "No more moves available" to the mover (the owner, 2026-12-02). It springs up and shakes, in the half
  of the board away from the dice, so the dice and the bar stay in view (`NoMoveBanner`).
- **Undo** is one round button in the middle of the tray, for both players. It takes back plays, also into the
  previous player's turn, until the next roll. It never takes back a roll or a finished game.
- **Direction:** White plays anticlockwise (home bottom right, the default) or clockwise (home bottom left), on the
  New match screen and in the menu (`BoardOptions.whiteClockwise`). `BoardLayout(clockwise = true)` is the mirror image.
- **Landing** (`ui/game/Flight.kt`, the owner, 2026-11-30): each checker that a play (or an undo) moved flies to where
  it lands, 0.26 s for each point. A play goes through each point on the way (`UiState.lastPlay`). A hit is a stomp:
  the checker speeds down onto the blot, a gold shock ring and dust spread, and the board shakes. The blot waits for
  the stomp, then flies to the bar. A dragged checker flies from the finger. A new game or match does not fly.
- **Win banner** (`Banner`, with `win`): "Toby wins a gammon!" with the points (or the match score) springs up in
  the middle of the board with gold sparks, facing the winner.
- **Gammon, backgammon and match** (`Celebration`, `CelebrationLayer`, the owner, 2026-12-02): behind the win
  banner, confetti falls over the board toward the winner, for 3.5 s after a gammon. A backgammon has more confetti
  and five bursts of fireworks, for 5 s. A match won has the most, for 6 s, whatever its last game was. A single win
  has only the banner's sparks. A celebration plays only when the game ends (`UiState.endedAt`).
- **No finished game on opening** (the owner, 2026-12-02): when the app opens on a finished game, its next game
  starts, or after the match's last game, the New match screen shows (`GameViewModel` init).
- **Double banner** (`Banner`, `BannerKind.DOUBLE`, the owner, 2026-12-02): when a player doubles, a banner with "Sam
  doubles to 2" and "Take or drop?" appears with gold sparks. It is in the half of the board of the player who must
  answer, and faces them, so the cube stays in view. It pulses until they take or drop, and so does their Take button
  (`PanelButton.pulses`).
- **Refused tap:** a tap on the player's own checker that cannot move shakes it (`UiState.refused`).
- **Dice** (`ui/game/Dice.kt`, the owner, 2026-12-01) are cubes drawn in 3D, seen nearly from above, as the board
  is: at rest, the top face shows with only a thin edge of two sides. Each one rolls over its edges from the player's
  side and stops with the roll on top (`diePose`, `DicePoseTest`), in up to 1.1 s. Each die moves its own way: its
  heading, its turns, its start and its stop are new for each roll (`dieMotions`, seeded by the roll's number and the
  game). The two end dice move toward the middle, so their paths do not cross. A double rolls two dice too. Once
  they stop, each one splits into two, which tip apart into a row of four (`dicePlaces`, `SPLIT_MS`, the owner,
  2026-12-01). The dice, the "No moves" banner and the turn pass all time from the roll (`UiState.rolledAt`), so they
  agree after a turn of the phone. This is only a picture: the roll is made first, by `SecureDice`. The spots are a quarter of the face
  from each edge, and sunk into the face.
- **Panels** are 70 dp high (48 dp on a short screen), so the board has more room. The score's label is "MATCH ·
  CRAWFORD" in the Crawford game.
- **Contrast:** white checkers have a dark rim and black ones a light rim. The Classic look's light points are bone,
  darker than the white checkers.
- **The panel of the player who must act now** always has the accent frame, also while they move.
- **No point shows a highlight for a possible move.** A picked-up checker lifts and gets a pulsing gold ring and glow.
- **Looks:** traditional, with depth, not futuristic. Classic (red and white points on a dark grey board) is the default. Navy and turquoise (on a cream board) is the second. Both have black and white checkers on a dark screen.
- **Wood look** (the owner, 2026-12-04, `Look.WOOD`): a light cherry frame with mitred corners, light oak fields,
  burgundy and pale stained points (drawn with Multiply and Screen over the wood: `PaintedPoint.blend` in
  `paintBoard`), sunk trays, a fold seam and two brass hinges on the bar (`ui/game/WoodBoard.kt`). The checkers are
  boxwood and ebony. Only this look uses wood. The pictures are in `res/drawable-nodpi` (`WoodSkin`, loaded only for
  this look, by `rememberBoardTheme`). The cherry and oak are Poly Haven CC0 veneers with their colours changed
  (`assets/licences/PolyHaven-CC0.txt`), and the boxwood and ebony are made by a script.
- **Turned checkers** (`drawChecker` in BoardView.kt, every look): a side, lathe rings, a sunk centre and a rounded
  edge. Each look gives its colours (`CheckerColours`). On the Wood look the face is the wood picture, which moves
  with the checker.
- **Foldable phones (Galaxy Z Fold 6):** the open screen in either orientation, and the cover screen held sideways. A narrow screen held upright shows "Turn your phone sideways".
- **Stats:** the game in play (its cube and dice, `Totals.forGame`), this match, each pair of players and all players,
  with Clear stats (after a question). "Doubles not used in full" (the owner, 2026-12-05, `SideStats.doublesNotUsed`,
  counted in `Matches.endTurn`) counts the doubles with no move at all, or fewer than four moves.
- **Stacks** (the owner, 2026-12-05, `BoardLayout.checkerCentre`): the checkers on a point stand apart: a diameter
  and half of `SHADOW_DROP` from centre to centre (`stackStep`), so a checker's side and shadow do not cover the next. When the point
  has no room for that, they close up evenly.

## Gotchas
- **Board numbers** (core/Board.kt): points 1 to 24. White moves from 24 down to 1, Black from 1 up to 24. White's bar is 25 and its off is 0. Black's bar is 0 and its off is 25. `Target` (ui/game/BoardLayout.kt) keeps the bar and the tray apart from the points, so one number never means two places.
- **Legal moves** (core/Turn.kt): `Turn` does not list every play, because a double in a spread position has thousands of them. It works out the most dice that each position can use, and keeps the counts for the roll. A move is legal when the play can still use that many dice after it. It also applies the higher-die rule. `Matches.turn` keeps the last roll's `Turn` (`TurnCache`). `Rules.legalPlays` lists whole plays for tests only. `RulesTest` compares the plays with a plain list of every order of moves, on 300 random positions.
- **Actions** (core/Match.kt): `Matches.actions(state, side)` says what each player can do now. The panels build their buttons from it, and `GameViewModel.act` performs an action only when it is open. A second fast press of a button does nothing.
- **The board drawing and the taps** use the same `BoardLayout`, so they always agree. A UI test taps a point at `BoardLayout.column(point).center`, mirrored (`width - x`, `height - y`) when White sits at the top and the board is turned round (`GameScreenUiTest.tapPoint`).
- **The saved match** is one JSON file (`MatchStore`, `match.json`, written with `AtomicFile`). Each change is saved in the background, and each save writes the newest match. `MainActivity.onStop` saves at once, so a move just before the app closes is kept. A file that cannot be read starts a new match, and a failed save keeps the last saved one.
- **Stats** (core/StatsBook.kt): `StatsBook` keeps each match's finished games under the match's id (its start time), in `stats.json`. A player is their name, in either colour. `Totals` adds them up. Clear stats keeps the games of the match in play that finished before it out of the book (`clearedMatch`, `clearedGames`).
- **Fonts** (DM Serif Display, Source Sans 3) are bundled in `res/font`, with their licences in `assets/licences`. The app loads nothing from the network.
- **Never run `pkill -f <pattern>`** where the pattern is also in your own command line.
