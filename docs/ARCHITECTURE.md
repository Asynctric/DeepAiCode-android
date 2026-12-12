<!-- Mad By Jamal • Asynctric -->
# Architecture

DeepAI Code for Android is a native Kotlin shell around the official DeepAI Code desktop engine. The engine is not ported. It runs unchanged inside a private Ubuntu ARM64 userspace on the phone.

## Components

| Component | Responsibility |
| --- | --- |
| `MainActivity` | Setup screen, permissions, WebView, Chrome hand-off, engine menu |
| `ServerService` | Foreground `dataSync` owner of the PRoot engine and its notification |
| `ServerController` | Starts the guest server, captures the pairing URL, tracks the process |
| `ProotRunner` | Builds the PRoot command line and host environment |
| `RootfsInstaller` | Unpacks the bundled Ubuntu rootfs and Node.js runtime |
| `AppImageProvisioner` | Downloads the official AppImage and verifies its digest |
| `AppImageExtractor` | Expands the AppImage with its own runtime |
| `AsarExtractor` | Expands the official `app.asar` into a normal directory |
| `RuntimeTools` | Installs Git, CA certificates, and helper tools inside the guest |
| `RuntimeSelfCheck` | Proves the runtime is private, executable, and complete |
| `ChromeHandoff` | Mints a pairing credential and opens a paired Custom Tab |
| `Notifier` | Builds the Asynctric engine and sign-in notifications |
| `BootReceiver` | Restores the engine after a reboot |

## Startup sequence

```text
Application.onCreate
  ├── RuntimePaths.init
  ├── RuntimePaths.ensureDirs
  └── Notifier.ensureChannels

MainActivity.onCreate
  ├── build setup UI
  ├── observe AppState and logs
  └── if runtime installed
        └── ServerService.start

ServerService.onCreate
  └── startForeground(notification)

ServerController
  ├── RuntimeFiles.prepare
  ├── RuntimeSelfCheck.verify
  ├── create /storage/emulated/0/Asynctric/DeepAI
  ├── launch PRoot
  ├── capture "Pairing URL: http://127.0.0.1:PORT/pair#token=..."
  ├── wait until the port answers
  └── AppState.Ready(port, pairingUrl)

MainActivity
  └── WebView.loadUrl(pairingUrl)
```

## PRoot integration

The guest receives the host Android filesystem through explicit bind mounts:

| Host | Guest | Purpose |
| --- | --- | --- |
| `files/deepai/app` | `/app` | Expanded official `app.asar` |
| `files/deepai/resources` | `/resources` | Bundled agents and resources |
| `files/deepai/home` | `/t3home` | Guest home and server base directory |
| `files/runtime/tmp` | `/tmp` | Writable temporary directory |
| `/storage/emulated/0` | `/workspace` | Branded workspace bridge |
| `/storage` | `/storage` | Native Android shared storage |
| `/system` | `/system` | Read-only Android system files |
| `/vendor` | `/vendor` | Read-only vendor files |

The guest environment exports `HOME=/t3home`, `TMPDIR=/tmp`, `ANDROID_ROOT=/system`, `ANDROID_DATA=/data`, `ANDROID_STORAGE=/storage/emulated/0`, `EXTERNAL_STORAGE=/storage/emulated/0`, and `ASYNCTRIC_*` identity variables.

The default project directory is `/workspace/Asynctric/DeepAI`, which maps to `/storage/emulated/0/Asynctric/DeepAI` when shared storage is available. Without shared storage it maps to the app-private workspace.

## Authentication and Chrome pairing

DeepAI Code's desktop login is a browser flow:

1. The web UI asks the local server for a sign-in URL.
2. The server starts a temporary loopback listener and returns a URL containing a state value, the listener port, and a PKCE challenge.
3. The URL opens DeepAI's desktop-auth page, which redirects to the selected identity provider.
4. After the provider completes, DeepAI redirects to `http://127.0.0.1:<port>/auth-callback`.
5. The local listener exchanges the code, closes, and the local session becomes authenticated.

The Android shell keeps the originating WebView and the popup producer alive during this flow. External authentication pages open in Chrome Custom Tabs. The temporary listener is owned by the Node server, so Chrome can reach it because Android loopback is shared across apps.

Chrome has a separate cookie jar. The **Open in Chrome** action calls the web app's own `POST /api/auth/pairing-token` with the WebView cookie, then opens:

```text
http://127.0.0.1:<port>/pair#token=<credential>
```

Chrome pairs itself with that short-lived credential and receives its own session. The WebView session is not copied, exported, or stored outside the app.

## Storage layout

```text
/data/user/0/com.asynctric.deepai/files/
  runtime/
    rootfs/                  Ubuntu 24.04.4 ARM64
    bin/                     proot, loader, asar-extract.mjs
    lib/                     PRoot host libraries
    tmp/                     PRoot temporary files
  deepai/
    app/                     expanded official app.asar
    resources/               bundled agents and resources
    home/                    guest /t3home
    download/                verified AppImage and imported files
    work/                    PRoot working directory
    workspace/               private fallback workspace
```

## Security boundaries

- The local server binds only to `127.0.0.1`.
- No port is forwarded, exposed, or advertised on the network.
- The official AppImage is verified before extraction.
- The runtime is app-private and executable only because the app targets API 28.
- Shared storage access is optional and controlled by the user.
- Chrome receives only a short-lived pairing credential, never the full WebView cookie.
- No analytics, telemetry, or third-party SDK is present.

## Known limitations

- The app targets API 28 so Android permits execution of app-private binaries. This is a sideloaded distribution; Play Store target-API rules do not apply.
- The official AppImage version is pinned to the DeepAI release channel. A future DeepAI release may change the server contract.
- Chrome must be installed for the paired hand-off. Without it, the app falls back to the system browser.
- Google and other providers may reject embedded WebView sign-in; the app routes those pages to Chrome.
- A changed signing key requires uninstalling the previous APK once.

## Related documents

- [Versioning](VERSIONING.md)
- [Signing](SIGNING.md)
- [Changelog](../CHANGELOG.md)
- [Contributing](../CONTRIBUTING.md)
- [Security](../SECURITY.md)
<!-- Mad By Jamal • Asynctric -->
