# DeepAI Code for Android

An Android shell that runs **DeepAI Code's own desktop web UI** on your phone.

DeepAI does not publish an Android build. The desktop app is a Linux/glibc program, so this
project bundles a small Ubuntu ARM64 userspace, runs it with PRoot inside the app's private
storage, launches the official DeepAI Code server unchanged, and shows its web UI in a WebView.

The app does **not** patch, crack, re-host, or redistribute DeepAI Code. At first run it downloads
the official Linux ARM64 AppImage from `downloads.deepai.org`, verifies it, extracts it with the
AppImage's own runtime, and executes it as published. You sign in with your own DeepAI account, so
usage and billing work exactly as they do in the desktop app.

## How it works

```
MainActivity (Kotlin)
  └── ServerService (foreground service)
        └── PRoot (Termux build, bundled)
              └── Ubuntu 24.04 arm64 rootfs (bundled, app-private)
                    └── Node.js 24.24.0 (bundled)
                          └── /app/apps/server/dist/bin.mjs serve   ← official DeepAI Code
                                └── 127.0.0.1:PORT  → WebView + pairing URL
```

- The rootfs lives in app-private storage because shared storage is mounted `noexec`.
- The official AppImage is downloaded from DeepAI's release channel at first run; SHA-512 from the
  publisher metadata is checked when available, with a pinned SHA-256 fallback.
- The AppImage is expanded with its own `--appimage-extract` runtime, then `app.asar` is unpacked
  into a normal directory with a small Node reader (`tools/asar-extract.mjs`).
- The server prints a one-time pairing URL. The app loads it once in the WebView, which pairs the
  browser session exactly like the desktop app's "open in browser" flow.
- Git, curl and CA certificates are installed into the guest on first run with the guest's own apt,
  so coding agents can use repositories. Setup still works if that step fails.

## Requirements

- Android 8.0+ (API 26), arm64 device.
- About 3 GB free during setup, about 1.5 GB afterwards.
- A network connection for the first-run download (AppImage is ~390 MB).
- Your own DeepAI account for sign-in and billing.

## Building

The APK is built in GitHub Actions; no local Android SDK is needed.

```bash
# Repo layout
deepai-android/
  app/                     Android app (Kotlin, WebView, PRoot launcher)
  tools/build-runtime.sh   downloads pinned Ubuntu/Node/PRoot and builds the APK payload
  tools/asar-extract.mjs   Electron app.asar reader executed inside the guest
  .github/workflows/build.yml
```

The workflow runs `tools/build-runtime.sh`, then `gradle :app:assembleRelease`, and uploads the APK
as an artifact. Pushing a `v*` tag also publishes a GitHub Release.

Pinned inputs (all SHA-256 verified in `tools/build-runtime.sh`):

| Component | Version |
| --- | --- |
| Ubuntu base | 24.04.4 arm64 |
| Node.js | 24.24.0 linux-arm64 |
| PRoot (Termux) | 5.1.107.105 |
| libtalloc / libandroid-shmem | 2.5.0 / 0.7 |

### Signing

By default CI signs the release APK with the throwaway Android debug key, which means every build
has a different signature and updates require uninstalling the previous APK.

For stable upgrades, add these repository secrets and CI will sign with your own key:

| Secret | Meaning |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | base64 of a JKS/PKCS12 keystore |
| `ANDROID_KEYSTORE_PASSWORD` | store password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |

## Install

1. Download the APK from the Actions artifact or the Release page.
2. Allow installing unknown apps for your browser/file manager.
3. Open the app, tap **Set up**, optionally grant shared-storage access first.
4. Wait for the Linux runtime, the official AppImage download, and extraction to finish.
5. The DeepAI Code UI opens. Sign in with your DeepAI account.

Shared storage access is optional. Without it, projects live in the app's private workspace. With
it, `/storage/emulated/0/DeepAI` is used and mounted as `/workspace` inside the guest.

## Notes and limits

- This is a wrapper, not a port. The UI is the same web UI the desktop app serves; heavy native
  desktop integrations (screen capture, global shortcuts, auto-update) are not available.
- The app targets API 28 on purpose: Android only allows executing app-private binaries for apps
  whose target SDK is 28 or lower. This is the same constraint every PRoot-based Android app has.
- The DeepAI Code AppImage is downloaded from DeepAI at runtime and is never stored in this
  repository or in the APK.
- Keep the APK/bundle private if you add your own signing key or provider credentials.
- If setup fails, open **Show logs** in the app. The last lines show which step failed.

## Legal

Use only with artifacts and accounts you are authorized to use. DeepAI Code remains the property of
its publisher and is governed by its own license; this project only automates running the official
Linux build on Android. The wrapper code in this repository is MIT licensed.
