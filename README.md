<!-- Mad By Jamal • Asynctric -->
<p align="center">
  <a href="https://github.com/Asynctric/DeepAiCode-android">
    <img src="docs/assets/banner.png" alt="DeepAI Code for Android — the official DeepAI Code engine inside a private Ubuntu ARM64 PRoot runtime">
  </a>
</p>

<p align="center">
  <strong>The official DeepAI Code desktop engine, running unmodified inside a private Ubuntu ARM64 PRoot runtime on Android.</strong><br>
  <sub>Asynctric Edition · Developed by Mellouki Jamal</sub>
</p>

<p align="center">
  <a href="https://github.com/Asynctric/DeepAiCode-android/releases/latest"><img src="https://img.shields.io/badge/version-1.0.0-7C5CFF?style=flat-square" alt="Version"></a>
  <a href="https://github.com/Asynctric/DeepAiCode-android/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/Asynctric/DeepAiCode-android/build.yml?style=flat-square&label=CI" alt="CI"></a>
  <a href="https://github.com/Asynctric/DeepAiCode-android/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-MIT-3DA639?style=flat-square" alt="MIT"></a>
  <a href="https://github.com/Asynctric/DeepAiCode-android"><img src="https://img.shields.io/badge/platform-Android%208%2B%20arm64-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8+ arm64"></a>
  <a href="https://github.com/Asynctric/DeepAiCode-android"><img src="https://img.shields.io/badge/runtime-Ubuntu%2024.04%20%2B%20PRoot-E95420?style=flat-square&logo=ubuntu&logoColor=white" alt="Ubuntu 24.04 + PRoot"></a>
  <a href="https://github.com/Asynctric/DeepAiCode-android"><img src="https://img.shields.io/badge/engine-DeepAI%20Code%200.3.59-0A0714?style=flat-square" alt="DeepAI Code 0.3.59"></a>
</p>

<p align="center">
  <a href="https://github.com/Asynctric/DeepAiCode-android/releases/latest/download/DeepAICode-Android-latest.apk"><strong>Download the latest APK</strong></a>
  ·
  <a href="https://github.com/Asynctric/DeepAiCode-android/releases/latest">Releases</a>
  ·
  <a href="https://github.com/Asynctric/DeepAiCode-android/archive/refs/heads/main.zip">Source ZIP</a>
  ·
  <a href="https://github.com/Asynctric/DeepAiCode-android/blob/main/CHANGELOG.md">Changelog</a>
  ·
  <a href="https://github.com/Asynctric/DeepAiCode-android/blob/main/docs/SIGNING.md">Signing</a>
</p>

---

## Download

| Package | Link | Notes |
| --- | --- | --- |
| Latest signed APK | [DeepAICode-Android-latest.apk](https://github.com/Asynctric/DeepAiCode-android/releases/latest/download/DeepAICode-Android-latest.apk) | Always points at the newest release |
| Version 1.0.0 APK | [DeepAICode-Android-1.0.0.apk](https://github.com/Asynctric/DeepAiCode-android/releases/download/v1.0.0/DeepAICode-Android-1.0.0.apk) | Reproducible, signed release |
| Source archive | [main.zip](https://github.com/Asynctric/DeepAiCode-android/archive/refs/heads/main.zip) · [main.tar.gz](https://github.com/Asynctric/DeepAiCode-android/archive/refs/heads/main.tar.gz) | Full source, MIT |
| Git clone | `git clone https://github.com/Asynctric/DeepAiCode-android.git` | Build it yourself |

The APK is signed with the long-lived Asynctric release key. Verify it before installing:

```bash
apksigner verify --print-certs DeepAICode-Android-latest.apk
```

The certificate must contain `CN=Asynctric` and the SHA-256 fingerprint published in [docs/SIGNING.md](docs/SIGNING.md).

## What it is

DeepAI does not publish an Android build. DeepAI Code is a Linux/glibc desktop application. This project packages a small Ubuntu 24.04 ARM64 userspace, runs it with a bundled PRoot, starts the official DeepAI Code server unchanged, and presents its own web UI inside a native Android shell.

The app does not patch, crack, re-host, or redistribute DeepAI Code. At first run it downloads the official Linux ARM64 AppImage from `downloads.deepai.org`, verifies the published SHA-512, extracts it with the AppImage's own runtime, and executes it as published. You sign in with your own DeepAI account, so models, usage, and billing work exactly as they do on the desktop.

## Features

| Area | What you get |
| --- | --- |
| Official engine | DeepAI Code 0.3.59 ARM64, downloaded from DeepAI at first run |
| Runtime | Ubuntu 24.04.4 ARM64, Node.js 24.24.0, Termux PRoot 5.1.107.105 |
| Storage | Fully app-private runtime at `/data/user/0/com.asynctric.deepai/files` |
| Android bridge | `/workspace`, `/storage`, `/system`, `/vendor`, and the branded project bridge |
| Workspace | Shared project folder at `/storage/emulated/0/Asynctric/DeepAI` |
| Chrome | Custom Tabs sign-in plus a real paired Chrome hand-off using a short-lived credential |
| Background | Foreground `dataSync` service, wake lock, battery-optimization exemption, boot restore |
| Notifications | DeepAI dolphin icon, live port, Open and Stop actions, Asynctric identity |
| Permissions | In-app notification, shared-storage, and battery checklist with live status |
| Interface | Asynctric setup screen, official icon, step progress, runtime log, Arabic and English |
| Engine menu | Reload, Open in Chrome, desktop mode, restart, stop, about |
| Downloads | Files exported by the web UI are saved to Android Downloads |
| Source | Fully open source under MIT, built only by GitHub Actions |

## Architecture

```text
MainActivity (Kotlin, WebView, setup UI, Chrome hand-off)
  └── ServerService (foreground dataSync service + notification)
        └── PRoot (Termux, bundled in app-private storage)
              └── Ubuntu 24.04.4 ARM64 rootfs (bundled)
                    └── Node.js 24.24.0 (bundled)
                          └── /app/apps/server/dist/bin.mjs serve
                                └── 127.0.0.1:PORT
                                      ├── WebView pairing session
                                      └── Chrome paired session
```

Key paths:

| Path | Purpose |
| --- | --- |
| `/data/user/0/com.asynctric.deepai/files/runtime/rootfs` | Ubuntu ARM64 userspace |
| `/data/user/0/com.asynctric.deepai/files/deepai/app` | Expanded official `app.asar` |
| `/data/user/0/com.asynctric.deepai/files/deepai/home` | Guest home, mapped to `/t3home` |
| `/storage/emulated/0/Asynctric/DeepAI` | Default project workspace |
| `127.0.0.1:PORT` | Local DeepAI Code server, never exposed to the network |

## Requirements

- Android 8.0 or newer, arm64 device.
- About 3 GB free during setup and about 1.5 GB afterwards.
- A network connection for the first-run AppImage download.
- Your own DeepAI account for sign-in and billing.
- Chrome or another Custom Tabs browser for the Chrome hand-off.

## Install

1. Download the latest APK from the table above.
2. Allow installation from your browser or file manager when prompted.
3. Open **DeepAI Code** and grant notifications, shared storage, and battery exemption.
4. Tap **Set up DeepAI Code**. The app downloads and verifies the official release.
5. Sign in with your DeepAI account when the engine opens.
6. Use the **⋮** menu to reload, open the paired session in Chrome, switch to desktop mode, restart, or stop the engine.

Upgrades keep the same application id and signing key. If you previously installed an older package signed with a different key, uninstall it once before installing 1.0.0.

## Android integration

- **Chrome Custom Tabs** handle external authentication. The originating WebView and DeepAI's temporary auth listener stay alive for the whole flow, so the local callback port is never closed early.
- **Paired Chrome hand-off** calls the web app's own `/api/auth/pairing-token` endpoint with the WebView session cookie, then opens `/pair` in Chrome with the fresh one-time credential. Chrome gets an independent session for the same local engine.
- **PRoot bridge** keeps Android paths visible: `/storage/emulated/0`, `/system`, `/vendor`, and the branded `/workspace` mapping.
- **Foreground service** keeps the engine alive while Chrome or another app is in front. The battery-optimization exemption protects long agent runs from Doze.
- **Boot receiver** restores the engine after a reboot once setup is complete.

## Build

The APK is built exclusively by GitHub Actions. No local Android SDK is required.

The workflow performs these steps:

1. Validates `version.properties` and source signatures.
2. Requires the four signing secrets and refuses to publish an unsigned release.
3. Builds the pinned Ubuntu + Node + PRoot runtime with `tools/build-runtime.sh`.
4. Builds and signs the release APK.
5. Verifies the certificate with `apksigner`.
6. Uploads `DeepAICode-Android-<version>.apk` and `DeepAICode-Android-latest.apk`.
7. Publishes a GitHub Release for `v*` tags.

Local build:

```bash
git clone https://github.com/Asynctric/DeepAiCode-android.git
cd DeepAiCode-android
bash tools/check-version.sh
bash tools/build-runtime.sh
bash tools/check-signature.sh
gradle :app:assembleRelease
```

Pinned inputs are SHA-256 verified in `tools/build-runtime.sh`.

## Versioning

The project follows Semantic Versioning 2.0.0 and Android's monotonic `versionCode` rule.

| Version | versionCode |
| --- | --- |
| `1.0.0` | `10000` |
| `1.0.1` | `10001` |
| `1.1.0` | `10100` |
| `2.0.0` | `20000` |

`versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`.

Read [docs/VERSIONING.md](docs/VERSIONING.md) for the release checklist. Every release is recorded in [CHANGELOG.md](CHANGELOG.md).

## Signing

| Field | Value |
| --- | --- |
| Alias | `asynctric` |
| Type | PKCS12, RSA 4096 |
| Validity | 10,000 days, until 2054-04-29 |
| Certificate SHA-256 | `3A:82:FA:59:BC:A0:63:CC:D8:B4:98:14:64:98:6F:A6:B8:F9:A8:7A:06:18:B5:C9:33:5C:61:D6:EF:10:14:C2` |
| Subject | `CN=Asynctric, O=Asynctric, OU=Android Release, C=MA` |

The keystore is stored only in GitHub Actions secrets. See [docs/SIGNING.md](docs/SIGNING.md).

## Security and privacy

- The local engine binds to `127.0.0.1` only.
- The runtime, the AppImage, and all extracted files stay in app-private storage.
- The app never modifies the official DeepAI Code payload.
- The official AppImage is verified against the publisher metadata before extraction.
- Shared storage is optional. Without it, the workspace falls back to app-private storage.
- No analytics, no telemetry, no third-party SDKs.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Versioning](docs/VERSIONING.md)
- [Signing](docs/SIGNING.md)
- [Contributing](CONTRIBUTING.md)
- [Code of conduct](CODE_OF_CONDUCT.md)
- [Security](SECURITY.md)
- [Changelog](CHANGELOG.md)

## Legal

This is an independent community project by Asynctric. It is not affiliated with, endorsed by, or sponsored by DeepAI. DeepAI Code, its name, and its icon belong to their respective owner. You must use your own DeepAI account and comply with DeepAI's terms.

The Android wrapper, build system, documentation, and integration code are released under the [MIT License](LICENSE).

## Credits

- **Asynctric** — product identity, Android integration, release engineering.
- **Mellouki Jamal** — developer.
- **DeepAI** — the official DeepAI Code engine and icon.
- **Termux** — PRoot and Android runtime pieces.
- **Ubuntu** and **Node.js** — the bundled userspace and JavaScript runtime.

<p align="center">
  <sub>Mad By Jamal • Asynctric</sub>
</p>
<!-- Mad By Jamal • Asynctric -->
