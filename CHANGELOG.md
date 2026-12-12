<!-- Mad By Jamal • Asynctric -->
# Changelog

All notable changes to DeepAI Code for Android are documented here. The format
follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-13

First stable Asynctric release.

### Added

- Official DeepAI Code launcher icon extracted from the 0.3.59 ARM64 AppImage.
- Asynctric Edition setup screen with the official icon, runtime facts, and
  credits for Asynctric and developer Mellouki Jamal.
- Android permission center: notifications, shared storage / all-files access,
  and battery-optimization exemption, with live status.
- Foreground engine notification with port, Open and Stop actions, and a
  dedicated Asynctric notification channel.
- Boot receiver that restores the engine after a reboot when setup is complete.
- Real Chrome integration: mints a short-lived pairing credential from the
  active WebView session and opens a paired `127.0.0.1` session in Chrome
  Custom Tabs (falling back to the system browser).
- Native engine menu inside the web UI: reload, open in Chrome, desktop mode,
  restart, stop, and About Asynctric.
- Download handling for files exported from the web UI.
- PRoot runtime self-check and a visible private-storage path.
- Android environment bridge inside PRoot: `/workspace`, `/storage`,
  `/system`, `/vendor`, and Android environment variables.
- Single-source versioning (`version.properties`) and a release checklist.
- Long-lived release signing key stored as GitHub Actions secrets.
- New public repository `Asynctric/DeepAiCode-android` with MIT licensing,
  architecture, signing, security, contribution, and release documentation.
- Fast download asset `DeepAICode-Android-latest.apk` on every release.

### Changed

- Application id is now `com.asynctric.deepai`; all runtime data lives under
  `/data/user/0/com.asynctric.deepai/files`.
- Default project workspace is `/storage/emulated/0/Asynctric/DeepAI`.
- External authentication pages open in Chrome Custom Tabs; the originating
  WebView popup is kept alive so DeepAI's local sign-in listener is not
  cancelled.
- Setup screen redesigned with cards, permission checklist, step progress,
  RTL/Arabic strings, and Asynctric branding.
- Notification small icon is a white DeepAI dolphin silhouette.

### Fixed

- Browser callback to the local DeepAI sign-in port no longer depends on a
  WebView page that was torn down; loopback is shared with Chrome on Android.
- AppImage release URL resolution accepts absolute URLs from the official YAML.
- Removed placeholder/example naming from every app-owned folder and label.
<!-- Mad By Jamal • Asynctric -->
