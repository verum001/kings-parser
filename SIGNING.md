# Owner signing and safe updates

Only the repository owner should create the release identity. Use a private Linux machine with JDK 21 and Android SDK 35. Run commands from the project root with ANDROID_HOME set as in README.md. Never send a keystore or password through chat, GitHub or a build log.

## First release under the permanent key

1. Review the checkout and run `./build.sh && ./sign.sh --init`. Enter a new unique password from a password manager at the terminal prompts. The script creates an encrypted PKCS12 key under `~/.kings-parser-signing/owner.p12` (alias kings-parser), signs twice and compares certificate fingerprints. If interrupted after key generation, run `./sign.sh` with the existing key.
2. Back up that directory including certificate.sha256 in a private encrypted backup outside the repository. Keep the password in your password manager. Test the backup by restoring to a separate private directory and running `KINGS_KEY_DIR=/absolute/path/to/restored ./sign.sh`. Confirm the same SHA-256 certificate fingerprint. Losing either the password or key can require a new migration.
3. Supply only KingsParser.apk and the public certificate SHA-256 fingerprint for verification. Confirm the private backup was tested. The maintainer should pin the verified certificate digest in owner-cert.sha256 before the next release. Verify the signed APK against the reviewed build, including manifest, DEX, resources and data. The certificate digest identifies the signer. The APK file digest changes with each version.

## Subsequent releases

Keep application ID offline.kings. Increment versionCode and versionName. Run `./test.sh && ./build.sh && ./flow.sh && ./sign.sh` using the original key. Do not initialize a replacement. The script rejects a mismatch against the local fingerprint and the repository pin when present. Verify with `"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs KingsParser.apk`. Check an update on a test phone with `adb install -r KingsParser.apk` and confirm saved outputs still appear.

## From 1.0 or 1.1

The old temporary signing keys were discarded. Before uninstalling, copy any exports you need from Documents/king's parser to a safe location and verify those copies. Wait for a signed 1.2 APK before uninstalling. Public Documents files normally remain, but the app's local file associations are lost. Use Files to open older exports. Future in-place updates require the same signing key and a higher versionCode.
