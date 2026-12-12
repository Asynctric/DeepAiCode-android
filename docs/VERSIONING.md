<!-- Mad By Jamal • Asynctric -->
# Versioning & releases

The app follows [Semantic Versioning 2.0.0](https://semver.org/) and Android's
monotonic `versionCode` rule. Both values live in one place: `version.properties`.

```properties
VERSION_NAME=1.0.0
VERSION_CODE=10000
```

## Rules

| Change | Version bump | Example |
| --- | --- | --- |
| Incompatible runtime/storage change, signing change, or breaking UI | `MAJOR` | `2.0.0` |
| New feature, new integration, or a meaningful improvement | `MINOR` | `1.1.0` |
| Fix only, no new behavior | `PATCH` | `1.0.1` |

`versionCode` is computed from the version name so it can never go backwards:

```
versionCode = MAJOR * 10000 + MINOR * 100 + PATCH
```

| Version | versionCode |
| --- | --- |
| `1.0.0` | `10000` |
| `1.0.1` | `10001` |
| `1.1.0` | `10100` |
| `2.0.0` | `20000` |

The formula supports `MINOR` and `PATCH` values from `0` to `99`. If a component
would reach `100`, bump the next higher component instead.

## Release checklist

1. Update `version.properties` first, then `CHANGELOG.md`.
2. Run `bash tools/check-version.sh` (also executed by CI).
3. Commit both files together.
4. Tag the commit with the exact version: `git tag -a v1.0.0 -m "DeepAI Code for Android 1.0.0"`.
5. Push `main` and the tag: `git push origin main v1.0.0`.
6. The `build` workflow builds, signs with the long-lived Asynctric key, uploads
   the APK artifact, and publishes a GitHub Release for tag builds.

The tag must be `v<VERSION_NAME>`; CI fails if the tag and the file disagree.

## Version continuity

- `versionCode` is used by Android to accept upgrades. It must always increase.
- The signing key must stay the same for the lifetime of the app. See
  [SIGNING.md](SIGNING.md).
- Debug builds use the `com.asynctric.deepai.debug` application id and can be
  installed next to the release.
<!-- Mad By Jamal • Asynctric -->
