# Releasing

## Signing
- Debug builds use `app/debug.keystore`, a public key that the sister apps share. A debug build from any machine installs over another.
- Release builds read the key from `MYBACKGAMMON_KEYSTORE` and `MYBACKGAMMON_KEYSTORE_PASSWORD`. `MYBACKGAMMON_KEY_ALIAS` defaults to `mybackgammon`. Without them, a release build uses the debug key.

## Releases
- The release workflow is not set up yet (see ROADMAP.md, 0.3.0). It will be a copy of MyTVLauncher's `release.yml`.
- Versions `0.x` are pre-releases.
