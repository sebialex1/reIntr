# reIntr

Android companion for **authorised** runtime analysis: compact traces, APK/trace bundles for a decompiler or agent, a chat tab for an OpenAI-compatible provider, Shizuku/ADB support, update checks, and signed GitHub releases.

> Scope of this MVP: the app shell, Shizuku gateway, trace event model, bundle builder, chat client, update checker and signed release workflow are implemented. Deep Frida hooking, automated patching and re-signing of third-party APKs are deliberately stubbed and gated — see [Roadmap](#roadmap).

## Legal and consent

Use this only on devices and apps you own or are explicitly authorised to inspect. Do not use it to bypass DRM, anti-cheat, licensing or another party's protections. The app never repackages or reinstalls another app automatically; any future patch flow will require an explicit per-app confirmation and will only work for apps reIntr itself previously installed with your key.

## Build

```sh
./gradlew assembleDebug
```

Requirements: JDK 21, Android SDK 36 (Android 16), Gradle 8.13 wrapper (included). CI builds the APK for you on tag push, so you do not need a local Android SDK.

For a locally signed release, put a keystore **outside** the repo and export:

```sh
export REINTR_KEYSTORE_PATH=/sdcard/reIntr/signing/reintr.jks
export REINTR_STORE_PASSWORD=...
export REINTR_KEY_ALIAS=reintr
export REINTR_KEY_PASSWORD=...
./gradlew assembleRelease
```

## Shizuku

Install Shizuku, start it (wireless debugging on Android 11+, or `adb` on older versions), then grant reIntr permission from the Trace tab. Root users can use Sui. The app reports whether the backend is ADB shell (uid 2000) or root (uid 0); ADB cannot read another app's private data directory, which is expected.

Runtime commands go through Shizuku's privileged process. Long-lived tracing will migrate to a Shizuku `UserService`.

## Provider / chat

The chat tab talks to an OpenAI-compatible endpoint. Defaults:

- Base URL: `https://bansos.cc.cd/v1`
- Model: auto-detected from `/v1/models` — `tinsel` if offered, otherwise the 4M `subq/subq-savant-1.4` (`tinsel` itself is not enabled on this key)

**The API key is never committed.** Enter it in Settings; it is stored in `EncryptedSharedPreferences`. For CI, no key is needed.

## Trace and analysis bundle

The Trace tab shows a compact event stream (`HOOK`, `CALL`, `LOG`, `NETWORK`, `FILE`, `NATIVE`, `ERROR`). The current MVP probes the target with `pm path` through Shizuku and records what is visible. `PackageRepository.bundleForAnalysis()` copies the APK, writes `trace.jsonl` and a `README.md` into the app's external files dir for hand-off to a decompiler or coding agent.

## Updates

The Apps tab checks `https://api.github.com/repos/sebialex1/reIntr/releases/latest`; when a newer tag is found the chip becomes **Install update**, downloads the APK through Shizuku and runs `pm install -r`.

## Signed releases

`.github/workflows/release.yml` builds on tag push (`v*`) or manual dispatch with JDK 21 / SDK 36. If the signing secrets are present it produces a signed release APK; otherwise it publishes an explicitly named unsigned debug APK so you still get a build. Add these repository secrets so CI uses the **same key** as your local release:

- `REINTR_KEYSTORE_BASE64` — base64 of the `.jks`
- `REINTR_STORE_PASSWORD`
- `REINTR_KEY_ALIAS`
- `REINTR_KEY_PASSWORD`

Generate the base64 locally:

```sh
base64 -w0 path/to/reintr.jks
```

## Roadmap

1. Frida server as a Shizuku `UserService`; attach to target and stream structured hooks.
2. Compact trace format: one line per event with scope, stack frame, args and result.
3. APK + trace bundle viewer with symbol hints for an agent.
4. Patch/reinstall flow: explicit consent, track reIntr-installed packages, re-sign with the configured external keystore, `pm install -r`. No silent updates of third-party apps.
5. Optional story/video export of the unslopping pass for UI demos.

## Design notes

The UI follows the `unslop` craft rules: one tinted neutral ramp, three text roles, one muted accent, a 4px spacing grid, quiet navigation, one subtle frosted surface used only for chrome, no gradients, glows or emoji.
