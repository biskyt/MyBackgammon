# Roadmap

## 0.1.0 (this PR)
- The rules engine in `core`, with tests.
- The face-to-face game screen in two looks, the New match screen and the menu.
- The foldable layout: open, and folded and sideways. Folded and upright asks the player to turn the phone.
- The match in play is saved.

## 0.2.0: stats
- Stats for each match: games, points, normal wins, gammons, backgammons, cube values, doubles rolled, pips rolled, each face's count, hits and turns. The core counts these already (`Stats`, `GameRecord`).
- Running totals for each pair of named players, and in total, in a Room database.
- A stats sheet after each game and match, and a Stats screen with the totals and the match history.
- Clear stats, after a question.

## 0.3.0: releases
- `release.yml`, as in the sister apps: a signed APK on a GitHub release.
- Google Play later, when the owner asks. The privacy policy will say that no data leaves the device.
