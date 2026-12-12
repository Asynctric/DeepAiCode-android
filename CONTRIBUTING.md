<!-- Mad By Jamal • Asynctric -->
# Contributing

Thanks for improving DeepAI Code for Android.

## Ground rules

- Do not modify, patch, crack, or re-host the official DeepAI Code payload.
- Use only your own DeepAI account and follow DeepAI's terms.
- Keep the local server bound to `127.0.0.1`.
- Do not add telemetry, analytics, or third-party tracking.
- Do not commit keystores, passwords, APKs, or downloaded runtime payloads.

## Source style

Every source, script, configuration, and documentation file starts and ends with exactly one signature comment. The MIT license text stays verbatim for machine detection:

```text
// Mad By Jamal • Asynctric
<!-- Mad By Jamal • Asynctric -->
# Mad By Jamal • Asynctric
```

Use the form that matches the file type. No other comments are allowed in source files.

Run the check before opening a pull request:

```bash
bash tools/check-signature.sh
bash tools/check-version.sh
```

## Build locally

The supported build path is GitHub Actions. A local build needs JDK 17, Android SDK platform 35, and the runtime payload:

```bash
bash tools/build-runtime.sh
gradle :app:assembleRelease
```

The runtime build downloads pinned Ubuntu, Node.js, PRoot, and library archives and verifies their SHA-256 digests.

## Versioning

1. Update `version.properties`.
2. Update `CHANGELOG.md`.
3. Run `bash tools/check-version.sh`.
4. Commit both files.
5. Tag the release as `v<version>`.

See [docs/VERSIONING.md](docs/VERSIONING.md) for the full checklist.

## Pull requests

- Follow the [code of conduct](CODE_OF_CONDUCT.md).
- Use the issue forms for bugs and feature requests.
- Keep changes focused and explain the user-visible effect.
- Include the Android version and device when reporting runtime behavior.
- Include logs from the in-app runtime log for engine failures.
- Do not include secrets or personal account data.
- Confirm that `bash tools/check-signature.sh` passes.

## Reporting issues

Use the GitHub issue tracker with:

- App version.
- Android version and device model.
- Steps to reproduce.
- The relevant section of the in-app runtime log.
- Whether Chrome, shared storage, and battery exemption were granted.

Security reports follow [SECURITY.md](SECURITY.md).
<!-- Mad By Jamal • Asynctric -->
