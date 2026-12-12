<!-- Mad By Jamal • Asynctric -->
# Signing

Release APKs are signed with a dedicated, long-lived Asynctric key. Android only
accepts an update when the signing certificate is identical to the installed
version, so this key must never be replaced while the app is distributed.

## Key

| Field | Value |
| --- | --- |
| Alias | `asynctric` |
| Type | PKCS12, RSA 4096 |
| Validity | 10,000 days (until 2054-04-29) |
| Certificate SHA-256 | `3A:82:FA:59:BC:A0:63:CC:D8:B4:98:14:64:98:6F:A6:B8:F9:A8:7A:06:18:B5:C9:33:5C:61:D6:EF:10:14:C2` |
| Subject | `CN=Asynctric, O=Asynctric, OU=Android Release, C=MA` |

## GitHub Actions secrets

The `build` workflow reads four repository secrets in
`Asynctric/DeepAiCode-android`:

| Secret | Contents |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 of `asynctric-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | `asynctric` |
| `ANDROID_KEY_PASSWORD` | Key password (same as the keystore password) |

The workflow **fails** when these are missing. It never falls back to debug
signing for a release. Do not put the keystore or passwords in the repository.

## Local builds

Place a `keystore.properties` in the repository root (ignored by Git):

```properties
storeFile=/absolute/path/asynctric-release.jks
storePassword=…
keyAlias=asynctric
keyPassword=…
storeType=PKCS12
```

Then run `gradle :app:assembleRelease`. Without this file, a release build is
unsigned; use `assembleDebug` for local testing.

## Recovery

A private backup of the keystore and passwords is kept by the project owner.
If the GitHub secrets are lost, decode `ANDROID_KEYSTORE_BASE64` from a trusted
backup and restore the four secrets with `gh secret set`. Losing the key means
users must uninstall the old app before installing the next release.
<!-- Mad By Jamal • Asynctric -->
