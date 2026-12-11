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
- **✍️ Autocorrect, fully offline.** It uses a bundled list of the 30,000 most common English words, finds matches one or two typos away, and gives a bonus to letters that sit next to each other on the keyboard (`hrllo` → `hello`). The word space will insert is highlighted in the strip. **Backspace right after a correction brings back what you typed**, and Ghostboard won't correct that word again. Contractions too: `dont` → `don't`, `im` → `I'm`.
- **🔮 Completion and next-word prediction.** It completes the word you're typing and, between words, predicts the next one. Predictions work from day one using about 6,000 bundled word pairs ("want" → "to", "I" → "don't / think / know"). After that, *your* own pairs ("see" → "you") take priority. They're counted on the device and never sent anywhere.
- **🧠 Local learning only.** Everything learned is stored in app-private, no-backup storage, and the panic wipe erases it. Learning is off in password fields and incognito fields (`IME_FLAG_NO_PERSONALIZED_LEARNING`). Autocorrect is off in password, email and URL fields.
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

[`GuardTest.kt`](app/src/test/java/dev/ghostboard/GuardTest.kt) covers the leak detectors: cards, one-time codes, passwords and plain text that should pass. [`LexiconTest.kt`](app/src/test/java/dev/ghostboard/LexiconTest.kt) covers autocorrect, completion, prediction and saving what was learned.

## Roadmap

- [x] Autocorrect and next-word prediction
- [ ] Swipe typing
- [ ] Encrypted learned-words store (Android Keystore)
- [ ] Address detection in the leak guard
- [ ] Auto-capitalization at sentence start
- [ ] More layouts and languages

## License

Code: MIT.

The word list in `app/src/main/assets/words_en.txt` is trimmed from [FrequencyWords](https://github.com/hermitdave/FrequencyWords) by Hermit Dave, built from OpenSubtitles 2018, and licensed [CC-BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Changes: kept plain lowercase words and the top 30,000 entries.

The next-word pairs in `app/src/main/assets/pairs_en.txt` are counted from English sentences by [Tatoeba](https://tatoeba.org), licensed [CC-BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/). They're rebuilt with [`tools/build_pairs.py`](tools/build_pairs.py), which keeps the top 3 next words for the 6,000 most common previous words and drops Tatoeba's stock character names.
