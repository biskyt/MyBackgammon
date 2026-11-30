# MyBackgammon

A free backgammon game for Android, for two players on one phone or tablet. It has no ads, no tracking and no analytics, and it makes no network calls.

- Two players face each other across the phone. Each player's panel faces them.
- The dice are fully random.
- Each panel shows the pips left for both players, the match score and that player's buttons.
- Full match rules: match length, the doubling cube, gammons, backgammons and the Crawford rule.
- It works well on foldable phones, such as the Samsung Galaxy Z Fold 6.

## Build

- Android SDK with platform 36, and JDK 17.
- `./gradlew :core:test :app:testDebugUnitTest` runs the tests.
- `./gradlew assembleDebug` builds a debug APK.

## Licence

GPL-3.0. The fonts are under the SIL Open Font License (see `app/src/main/assets/licences`).
