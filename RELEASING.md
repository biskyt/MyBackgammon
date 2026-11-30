# Releasing

## Signing
- Debug builds use `app/debug.keystore`, a public key that the sister apps share. A debug build from any machine installs over another.
- Release builds read the key from `MYBACKGAMMON_KEYSTORE` and `MYBACKGAMMON_KEYSTORE_PASSWORD`. `MYBACKGAMMON_KEY_ALIAS` defaults to `mybackgammon`. Without them, a release build uses the debug key.

## Releases
- `release.yml` (a copy of MyTVLauncher's, without Google Play) builds the signed APK and publishes a GitHub release
  with it and `SHA256SUMS.txt`. Start it from the Actions tab on `main` ("Run workflow"): it tags `v<versionName>`.
- It does not run the tests again. It checks that the commit is a merged pull request whose CI passed.
- The release key: add the repository secrets `MYBACKGAMMON_KEYSTORE_BASE64` (the keystore file in base64) and
  `MYBACKGAMMON_KEYSTORE_PASSWORD`. `MYBACKGAMMON_KEY_ALIAS` and `MYBACKGAMMON_KEY_PASSWORD` are needed only when the
  keystore has more than one key or the key has its own password. Without the secrets, the release is a pre-release
  signed with the public debug key.
- To make a keystore: `keytool -genkeypair -v -keystore mybackgammon.jks -alias mybackgammon -keyalg RSA -keysize 4096
  -validity 10000`, then `base64 -w0 mybackgammon.jks` gives the secret's value. Keep the file and its password safe:
  an update must be signed with the same key.
- Versions `0.x` are pre-releases.
