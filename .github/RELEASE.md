# Android releases

The [Android release workflow](workflows/android-release.yml) runs on pushes to `main`, on manual dispatch, and on version tags such as `v1.0.0`. It runs unit tests, enables R8 and resource shrinking, builds the release APK, and signs and verifies it when these repository Actions secrets are configured:

- `ANDROID_KEYSTORE_B64`: base64-encoded JKS (alias `upload`)
- `ANDROID_KEYSTORE_PASSWORD`: the store and key password

Never commit either secret or the keystore. Keep the original key in private backup storage. The signing step runs separately from Gradle. A main build without both secrets produces an unsigned artifact; a version tag requires both secrets and publishes the signed APK and SHA-256 checksum to a GitHub Release.

Use three numeric components for tags (e.g. `v1.0.0`); the workflow derives an increasing Android version code from the tag. The repository's application ID remains unchanged. Tag only commits in `main` history. The first manual or main build is available in the workflow run's artifacts without creating a release.
