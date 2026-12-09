# Store listing

Everything for MyBackgammon's Google Play listing: the graphics, the screenshots, the gameplay video, the text to
paste in, and the answers for Play Console's forms.

## Graphics

| File | Play Console field | Size |
|---|---|---|
| `graphics/icon-512.png` | App icon | 512 × 512, 32-bit PNG |
| `graphics/feature-graphic.png` | Feature graphic | 1024 × 500, 24-bit PNG |
| `screenshots/phone/*.png` | Phone screenshots | 1920 × 1080, 24-bit PNG |
| `screenshots/tablet/*.png` | 7-inch and 10-inch tablet screenshots | 2560 × 1600, 24-bit PNG |
| `video/gameplay.mp4` | Video (a YouTube link) | 1920 × 1080, 30 frames a second, about 52 s |

- The phone screenshots show the folded Galaxy Z Fold 6 (its cover screen, held sideways), with a caption over it.
- The tablet screenshots show the open Fold 6, with a caption on the left. The open Fold has a tablet's shape, so the
  same set goes in both tablet fields.
- Play takes a video only as a YouTube link. Upload `video/gameplay.mp4` to YouTube (public or unlisted, with ads
  off), then put its link in *Store listing › Video*. The MP4 is not in the repository: `make-assets.py` makes it.

Upload the screenshots in this order (the phone set has no `8-new-match.png`: on the cover screen it needs a scroll):
1. `1-classic.png`: Backgammon for two (the Classic board)
2. `2-wood.png`: A wood board
3. `3-navy.png`: Three boards (Navy and turquoise)
4. `4-double.png`: Full match rules (a double)
5. `5-gammon.png`: Big wins are celebrated
6. `6-opening.png`: Face to face (the opening roll)
7. `7-stats.png`: Stats
8. `8-new-match.png`: Your kind of match (tablet only)

The video shows, in order: the opening roll, tap-and-tap moves, two hits, a double with four moves, a double of the
cube, each of the three boards, a gammon with its confetti, and the stats.

### Make them again

The app draws every picture itself (`app/src/test/.../ui/StoreAssetsTest.kt`). The players' names are Toby and Sam.
After a change to the app's look, run these from the repository's root:

```
./gradlew :app:testDebugUnitTest --tests '*StoreAssetsTest*' -PstoreAssets
python3 store/make-assets.py
```

- The first command writes the raw screens and the video's frames to `app/build/store/raw/`. The video's frames take
  about 8 minutes.
- The second adds the captions and makes the files above. It needs Pillow and ffmpeg (with libx264).
  `--no-video` skips the video.
- The captions are in `CAPTIONS` in `make-assets.py`, and the video's captions are in the test.

## Privacy policy

`docs/privacy.html`. Play needs its address in *App content › Privacy policy*.

- The repository is private, so GitHub Pages cannot publish it on the free plan. Publish it from a public place
  first: a public repository's GitHub Pages, or any web page you own.
- Change the policy, with a new date, if the app ever starts to use information, a permission or the network.

## Listing text

Write it in English (United Kingdom), the listing's default language. Keep the feature list in step with README.md.

**App name** (30 characters max): `MyBackgammon`

**Short description** (80 characters max):

> Backgammon for two on one phone or tablet. Free, with no ads and no tracking.

**Full description** (4000 characters max):

> MyBackgammon is backgammon for two players on one phone or tablet. Put the device flat on the table between you,
> and play face to face. It is free, with no ads, no tracking, no account and no internet use.
>
> • Face to face: each player's side of the screen faces them, with their own Roll, Double and other buttons
> • Full match rules: matches to 1, 3, 5, 7, 9 or 11 points, with the doubling cube, gammons, backgammons and the
> Crawford rule
> • Best of 3, 5, 7 or 9 games, or unlimited play with an option for automatic doubles
> • Three boards: Classic, Navy and turquoise, and Wood with turned checkers and brass hinges
> • Tap a checker, then tap where it goes, or drag it. One tap can use both dice
> • Undo for each play, until the next roll
> • 3D dice that roll across the board, and fully random rolls
> • The pips left for both players, and who leads
> • Hits land with a stomp, and gammons and backgammons are celebrated
> • Stats for the game, the match, each pair of players and all players: wins, gammons, the cube, the dice and more
> • White can play clockwise or anticlockwise, and either player can sit at the bottom
> • Made for foldable phones such as the Galaxy Z Fold: the open screen, or the cover screen held sideways
>
> Fair dice: each die comes from Android's secure random number generator. Nothing in the game changes a roll.
>
> Private: the app asks for no permissions that need your consent, and it makes no network calls. Your matches and stats stay on your device.
>
> No computer player and no online play: MyBackgammon is for two people at the same table.

**What's new:** each release sends its own notes from CHANGELOG.md (see RELEASING.md).

**Category:** *Board* (Games). **Tags** (if asked): backgammon, board game, two players.

**Contact email:** the developer account's email.

## Answers for Play Console

- **Price:** free. **In-app purchases:** none.
- **Ads:** no ads.
- **Data safety:** *No data collected* and *No data shared*.
  - The app asks for no runtime permissions. It has no server, no analytics and no crash reporting, and it makes no network calls.
  - The players' names, the match in play and the stats stay in the app's own storage on the device.
  - The developer has no data to delete. Uninstalling the app, or clearing its storage, removes everything.
- **Content rating (IARC questionnaire):** a board game (category *Puzzle or board game*, or the closest that the
  questionnaire offers).
  - No violence, no fear, no sexual content, no bad language and no drugs.
  - No gambling and no simulated gambling: no bets, no money, no currency of any kind. The doubling cube changes the
    points of a game in the match only.
  - No user-to-user features, no chat, no shared location and no purchases.
  - The usual result is PEGI 3 / Everyone.
- **Target audience:** 13 and over. The listing does not aim at children, so Play's Families rules do not apply.
- **App access:** all functionality is available without special access (no sign-in).
- **Government, financial, health, news or COVID-19 app:** no.
- **Sensitive permissions:** none. The app asks for no runtime or sensitive permission. The only entry in its
  manifest is the app's own internal permission (`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`), which AndroidX adds.
