# 👻 Ghostboard

**An Android keyboard that hides *how* you type, not just *what* you type.**

Most "private" keyboards stop at "we don't send your text to a server." That's table stakes. Ghostboard goes after the leak nobody talks about: your **typing rhythm**.

Apps and websites can measure the milliseconds between your keystrokes. That rhythm is about as unique as a fingerprint. Behavioral-biometrics SDKs use it to recognize you across accounts, devices and VPNs. Your keyboard hands them that data with every key you press.

Ghostboard doesn't.

| You type, the app sees nothing | Space: the word arrives whole | Secrets get stopped |
|---|---|---|
| ![typing](docs/ghost-typing.png) | ![sent](docs/ghost-sent.png) | ![guard](docs/leak-guard.png) |

## Features

- **👻 Ghost mode (default).** The word you're typing stays inside the keyboard, shown in the top strip. When you press space or enter, the whole word is committed at once, after a random 40–220 ms delay and batched with any other finished words. The app gets no per-key events, so there's no rhythm to fingerprint. Tap the ghost to switch to live mode, where letters appear as you type.
- **🛑 Leak guard.** Before a word lands in a normal text field, Ghostboard checks it. If it looks like a **card number** (Luhn-checked, including numbers typed with spaces or dashes), a **6-digit one-time code**, or a **password-like string**, a red bar appears with **Erase** and **Send** buttons. Erase removes the whole secret, including any part already in the field. The guard is off in password, number and phone fields, where secrets belong.
- **⏳ Self-destructing clipboard.** Anything copied is cleared after 60 seconds.
- **🔥 Panic wipe.** Long-press space to erase every word Ghostboard has learned, plus the clipboard, instantly.
- **📴 No internet. Provably.** The APK requests **zero permissions**. Check it yourself:
  ```bash
  aapt dump permissions app-debug.apk
  # package: dev.ghostboard      ← that's the whole output
  ```
- **🧠 Local learning only.** Word suggestions come from what you type, stored in app-private, no-backup storage. Learning is off in password fields and incognito fields (`IME_FLAG_NO_PERSONALIZED_LEARNING`).
- **Zero dependencies.** Plain Kotlin and Android Views. No AndroidX, no analytics, no crash reporter, nothing that could phone home.

## Install

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Open **Ghostboard**, tap **Enable Ghostboard**, then **Switch to Ghostboard**.

Requires Android 9 (API 28) or newer.

## How ghost mode works

```
normal keyboard:   h·i·␣·t·h·e·r·e      ← 8 events, each timestamped by the app
ghostboard:        "hi there "          ← 1 commit, sent after a random delay
```

The whole idea is about 20 lines: [`GhostIme.kt`](app/src/main/java/dev/ghostboard/GhostIme.kt), see `send()` and `flush`.

**Limits, honestly:** the app can still see *when* each burst of words arrives, so pause-level timing between words is blurred, not erased. Ghost mode also has no effect on a field that reads raw hardware key events, which is rare.

## Tests

```bash
./gradlew testDebugUnitTest
```

[`GuardTest.kt`](app/src/test/java/dev/ghostboard/GuardTest.kt) covers the leak detectors: cards, one-time codes, passwords and plain text that should pass.

## Roadmap

- [ ] Autocorrect
- [ ] Swipe typing
- [ ] Encrypted learned-words store (Android Keystore)
- [ ] Address detection in the leak guard
- [ ] Auto-capitalization at sentence start
- [ ] More layouts and languages

## License

MIT
