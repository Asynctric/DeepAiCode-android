<!-- Mad By Jamal • Asynctric -->
# Security policy

## Supported versions

| Version | Supported |
| --- | --- |
| 1.0.x | Yes |
| Earlier | No |

## Reporting a vulnerability

Do not open a public issue for a security problem. Contact the Asynctric maintainers privately through GitHub Security Advisories on this repository:

```text
https://github.com/Asynctric/DeepAiCode-android/security/advisories/new
```

Include:

- Affected version and Android version.
- Reproduction steps.
- Impact and affected component.
- Relevant logs with account tokens, cookies, and personal data removed.

## Scope

In scope:

- The Android shell, service, WebView integration, PRoot launcher, and build scripts.
- Local server exposure beyond `127.0.0.1`.
- Pairing-token handling and Chrome hand-off.
- Permission handling and storage boundaries.
- Supply-chain integrity of the runtime payload.

Out of scope:

- The official DeepAI Code engine itself. Report those issues to DeepAI.
- DeepAI accounts, billing, models, and service availability.
- Devices that are already rooted or running modified system software.
- Social engineering and physical access attacks.

## Design commitments

- The engine listens on loopback only.
- The official AppImage is verified before use.
- Runtime files stay in app-private storage.
- Chrome receives a short-lived pairing credential, not the WebView cookie.
- No analytics, telemetry, or third-party tracking is included.

## Disclosure

We aim to acknowledge reports within seven days and to publish a fixed release after a validated issue. Credit is given to the reporter unless anonymity is requested.
<!-- Mad By Jamal • Asynctric -->
