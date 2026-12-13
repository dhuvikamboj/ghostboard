# 👻 Ghostboard

**An Android keyboard that hides *how* you type, not just *what* you type.**

Most "private" keyboards stop at "we don't send your text to a server." That's table stakes. Ghostboard goes after the leak nobody talks about: your **typing rhythm**.

Apps and websites can measure the milliseconds between your keystrokes. That rhythm is about as unique as a fingerprint. Behavioral-biometrics SDKs use it to recognize you across accounts, devices and VPNs. Your keyboard hands them that data with every key you press.

Ghostboard doesn't.

| You type, the app sees nothing | Space: the word arrives whole | Secrets get stopped |
|---|---|---|
| ![typing](docs/ghost-typing.png) | ![sent](docs/ghost-sent.png) | ![guard](docs/leak-guard.png) |

## Features

### Privacy

- **👻 Ghost mode.** The word you're typing stays inside the keyboard, shown in the top strip. When you press space or enter, the whole word is committed at once, after a random 40–220 ms delay and batched with any other finished words. The app gets no per-key events, so there's no rhythm to fingerprint. Tap the ghost for a menu of modes (the current one is ticked): **Ghost**, **Live**, where letters appear as you type, or **Incognito**.
- **🎭 Writing-style scrubber** (optional). Stylometry recognizes people by *how they write*. The scrubber evens out the habits that give you away: contractions (`don't` → `do not`), British spellings (`colour` → `color`), `!!!` and `?!?`, stretched words (`soooo` → `so`), `…` vs `...`, and emoji skin tones.
- **🛑 Leak guard.** Before a word lands in a normal text field, Ghostboard checks it. A red bar with **Erase** and **Send** buttons appears for:
  - **card numbers** (Luhn-checked)
  - **IBANs** (mod-97-checked)
  - **API keys**: OpenAI and Anthropic, GitHub, AWS, Google, Slack, and JWTs
  - **US Social Security numbers**, **Aadhaar** numbers (Verhoeff-checked), **PAN** numbers and **UK National Insurance** numbers
  - **street addresses**
  - **6-digit one-time codes**
  - **password-like strings**

  Erase removes the whole secret, including any part already in the field. The guard is off in password, number and phone fields, where secrets belong.
- **🔢 Scrambled PIN pad.** In PIN fields the digits come in a new random order each time, so smudges on the screen and people watching your hand don't give the PIN away. On by default; turn it off in Privacy.
- **🛡 Screen-capture shield.** The keyboard window is marked secure, so screen recorders, screenshots and remote-support tools see a black box instead of your keys.
- **🕶 Per-app modes.** Browsers and social apps get Ghost, notes apps get Live, and banking and payment apps get Incognito, which learns nothing and keeps no clipboard history. Picking a mode from the ghost menu remembers it for the app you're in. After picking Incognito you can tap **10 min** or **1 hour** to make it every app's mode for a while.
- **🔗 Link cleaner.** Tracking tags (`utm_*`, `fbclid`, `gclid`, `si`, `igshid` and more) are stripped from links you type, and from links you copy in any app, so they paste clean.
- **🎣 Phishing link warning.** A link you type or copy gets a warning when its address is a look-alike (`paypa1.com`, `g00gle.com`), puts a brand on someone else's domain (`paypal.com-secure.io`), hides letters from another alphabet (Cyrillic `аpple.com`, punycode `xn--…`), or is a bare IP address. It checks about 25 commonly faked brands, so it's a seatbelt, not a guarantee.
- **🫥 Hidden-text detector.** Some documents are watermarked with zero-width characters or look-alike letters (a Cyrillic `а` inside an English word) to trace who leaked them. Ghostboard removes them from what you copy and tells you how many it found.
- **🙈 Shoulder-surf blur** (optional). In ghost mode the strip shows `••••` instead of the word you're typing.
- **🔒 Secret messages.** **Seal** (tools → Privacy) encrypts what you wrote with a passphrase (AES-256-GCM, PBKDF2 key), so any chat app only ever sees `🔒ghost:…`. Your friend copies it and taps Open to read it inside their keyboard; the app never gets the plain text. The passphrase is typed into Ghostboard itself, never into the app. Seals can **expire** (1h, 1d, 7d…): after that Ghostboard refuses to open them. The expiry is locked into the message so it can't be edited, but it's enforced by Ghostboard, not by the maths: someone with the passphrase and their own decoder could still read it.
- **🖋 Hidden ink.** **Hidden ink** (tools → Privacy) hides a secret inside an ordinary message as invisible characters: the chat shows `See you at 5`, while a friend with Ghostboard copies it and taps Open to read what's hidden. Add a passphrase and the hidden part is sealed too; without one, anyone who knows the trick can read it. Some apps strip invisible characters, and then the ink is lost.
- **🎲 Password generator.** **Password** (tools → Privacy) inserts a strong 20-character password; **Passphrase** gives 5 common words (`ceiling-calls-witch-sobbing-mole`, about 61 bits). Never learned, saved or copied.
- **📋 Paste preview.** Paste shows what's on the clipboard first, with card numbers, codes and keys masked (`•••• 1111`).
- **⏳ Self-destructing clipboard.** Copies are cleared after 60 seconds (or 30 s, 5 min, or never). **Clipboard history** keeps your last 10 copies **in memory only**, each gone after 5 minutes. Anything that looks like a secret, or that Android marks sensitive, is never kept. **📌 Pins:** long-press a clip to pin it (an address, a UPI ID); pins stay, encrypted with the Keystore key, until you long-press them again. Open them from 📋 in the strip, or tools → Privacy → **Clips**.
- **📝 Private notes.** An encrypted notepad in the keyboard (tools → Privacy → Notes). You write notes in the keyboard itself, so no app sees the draft, and a note reaches an app only when you tap it. Hidden while the phone is locked.
- **🔏 Lock with your phone's PIN.** Optionally, the app screen (notes, shortcuts, settings) asks for your PIN, pattern or fingerprint, and hides itself from screenshots and the recent-apps view. No permission is needed for this.
- **🔐 Encrypted learning.** Learned words, text shortcuts and notes are stored with AES-256-GCM, using a key held in the Android Keystore. **Auto-forget** (30 or 90 days) drops words you've stopped using.
- **█ Redact.** Select text (or nothing, for the whole message) and tap **Redact** (tools → Privacy) to black out phone numbers, emails, links, @handles, long numbers, PAN numbers, street addresses and names, keeping the length: `Call ███ █████ █████`. Names are found by capital letters, so a name at the start of a sentence is missed and other capitalised words may be blacked out.
- **🔥 Burn after paste.** Select text and tap the flame button to copy it for one paste: after you paste it with the keyboard's Paste, or after 60 seconds, the clipboard is wiped. It's marked sensitive, so Android hides it from its own clipboard preview, and it's never kept in history. (Pasting from the app's own menu instead can't be detected, so then it's the 60-second wipe.)
- **🕵️ Private tabs detected.** When a browser's incognito tab (or any app) asks keyboards not to learn, Ghostboard switches to incognito and ghost mode by itself and says so in the strip.
- **👆 Panic gesture.** Triple-tap the ghost (or ghost menu → **Hide**) to make everything vanish at once: the word you're typing, the clipboard and its history, and any AI answer, then the keyboard hides itself.
- **🔥 Panic wipe.** Long-press space, then **Yes, wipe**, to erase everything learned, notes, pins, the clipboard and its history. It asks first, so a long press by accident wipes nothing. It also **destroys the encryption key**, so any copy of the files becomes unreadable.
- **📊 Privacy report.** The app screen counts, for this week and all time, how many keystrokes were hidden, secrets stopped, clipboard wipes, links cleaned, hidden characters removed, typos fixed and words scrubbed, plus your typing speed and accuracy. **Milestones** (first secret stopped, first sealed message, 10,000 keystrokes hidden…) tick off as you go. Only totals are kept, never what you typed, and they never leave the phone.
- **📴 No internet. Provably.** The APK requests **zero permissions**. Check it yourself:
  ```bash
  aapt dump permissions app-debug.apk
  # package: dev.ghostboard      ← that's the whole output
  ```

### Typing

- **✨ On-device AI.** A small language model runs inside the keyboard, on the phone's CPU, with no internet:
  - **Fix**, **Formal**, **Friendly** and **Shorter** rewrite the selection or the whole message. **Emoji-ify** adds fitting emoji and keeps every word.
  - **Bullets** turns a long message into a short "• " list, or a list back into a sentence or two.
  - **Proofread** lists each mistake with a reason (`tomorow → tomorrow: spelling`) without changing your text.
  - **The reply button** helps you answer. Copy the messages you got (one or several), tap it, tick the ones to answer, and optionally type what you want to say ("yes coming, speaker broken"). It drafts one reply that covers all of them. With a single message and nothing typed, it offers three quick replies instead.
  - **Continue writing** carries on from the cursor with a sentence or two; tap it to insert.
  - **The summary button** gives a short TL;DR of the last thing you copied, shown only in the keyboard. **Explain** says in plain words what a confusing message means and what the sender wants.
  - **Reply in my style:** save a few messages the way you text (in AI settings, encrypted). Replies and Continue then match it: the model gets a description of your style (lowercase, short, emoji, words you repeat like "yaar"), never the messages themselves, so it doesn't parrot them.
  - **Ask** takes your own instruction. Tap **☆ Save prompt** under the answer and it becomes a button in the AI tab (long-press to remove).
  - **Live preview:** while the model writes, the strip shows the answer word by word next to a spinner and a **Stop** button, which keeps what's written so far.
  - **Fix as you type** (off by default, in the AI settings): after each sentence, the corrected version waits in the strip; tap it to swap it in.
  - The keyboard can't see the chat itself: it only knows what you copied, kept in memory for 5 minutes.
  - Answers stay in the keyboard until you tap one, so the app only ever sees the version you picked. It never reads password fields.
  - You load the model once from a file (see [On-device AI](#on-device-ai)). The app still requests zero permissions.
- **🌐 Hindi, Punjabi, Hinglish and Pinglish.** Turn on any mix in Languages; a language key next to ☺ switches between them. Each language has its own suggestions and learns on its own.
  - **हिन्दी:** Devanagari InScript keys (shift gives the second set of letters), a । key, and Hindi completion, prediction and autocorrect.
  - **ਪੰਜਾਬੀ:** Gurmukhi InScript keys. No open Punjabi word list was available, so it starts empty and learns from what you type.
  - **Hinglish / Pinglish:** Hindi or Punjabi in English letters, mixed with English. Suggestions come from real romanized spellings (`kidda`, `nahi`, `vich`) plus everyday chat words. The strip also offers the word in its own script: type `kya` and tap `क्या`, or `ghar` and tap `ਘਰ` (about 10,000 Hindi and 7,000 Punjabi words).
- **😀 Emoji suggestions and search.** Type `pizza`, `chai` or `pyaar` and a 🍕, ☕ or ❤️ chip appears. About 150 English and Hinglish words, matched on the phone. In the emoji panel, 🔍 searches by word (`cat` → 🐱 🐈) using those words plus each emoji's Unicode name.
- **⌫ Swipe to delete words.** Slide left from backspace: the strip says how many words will go (one more every few millimetres), and letting go deletes them. Slide back to keep everything.
- **🤪 Silly styles.** Select text, then tools → Edit → **Styles** for mOcK, uwu, ƎSᴚƎΛƎᴚ, uʍop ǝpᴉsdn, ··· −−− ··· Morse, ⠃⠗⠇ Braille, Z̷a̷l̷g̷o̷ glitch, ⓑⓤⓑⓑⓛⓔ, ᵗⁱⁿʸ, ｗｉｄｅ and 🅱🅻🅾🅲🅺 letters.
- **〰️ Swipe typing.** Drag across the letters. The decoder compares your path with every candidate word's path over the keys, weighs in word frequency and context, and offers the runners-up in the strip. Backspace deletes the whole swiped word.
- **✍️ Autocorrect, fully offline.** It uses a bundled list of the 30,000 most common English words, finds matches one or two typos away, and gives a bonus to letters that sit next to each other on the keyboard (`hrllo` → `hello`). **Backspace right after a correction undoes it.** Contractions too: `dont` → `don't`, `im` → `I'm`.
- **🔮 Completion and next-word prediction**, from about 6,000 bundled word pairs plus the ones you teach it, counted on the device only.
- **Everyday basics:**
  - auto-capitalization at sentence start, and caps lock (tap shift twice)
  - double-tap space for ". "
  - slide on space to move the cursor
  - long-press keys for numbers, symbols and accents (é, ñ, ß), or **swipe up** on a letter for the number or symbol shown in its corner
  - a big 3×4 **number pad** in phone and number fields (with + * # for phones, and ?123 for everything else)
  - an emoji panel with every Unicode 15.1 emoji (about 1,900, flags included, in the standard order, hiding any your phone's font can't draw) that opens on your 🕘 recent emoji, plus symbol (→ ≈ € ½) and kaomoji ¯\\\_(ツ)\_/¯ tabs
  - two symbol pages (=\\< for ~ | • √ π £ € ₹ ^ ° { } [ ] < > © ™ …), and long-press on symbols for their relatives ($ → ₹ € £ ¥, " → “ ” « »)
  - an optional number row, and a preview bubble over the key you press
- **⌨️ Text shortcuts.** Save `;addr` or `;sig` once, then type it and press space to insert the text. Built in: `;date`, `;time`, `;now`, `;us`, `;anniv`. **Templates:** put blanks in the text, like `Meet at {time} in {place}?`, and the keyboard asks for each one in the strip before typing it.
- **“” Smart punctuation.** `--` → —, `...` → …, curly quotes and apostrophes, and `(` `[` `{` `"` insert their closing pair; typing the closer steps over it.
- **𝓕 Fancy text.** Select text, then tools → Edit → **Fancy** to cycle 𝐛𝐨𝐥𝐝, 𝑖𝑡𝑎𝑙𝑖𝑐, 𝓼𝓬𝓻𝓲𝓹𝓽, 𝗌𝖺𝗇𝗌, 𝚖𝚘𝚗𝚘, s̶t̶r̶i̶k̶e̶ and ꜱᴍᴀʟʟ ᴄᴀᴘꜱ.
- **🧭 Easy to learn.** The settings screen opens with three basics (the ghost, the pencil, hold space), the strip says what your mode does in words, and the app has its own ghost icon.
- **✏️ Tools panel.** Tap the pencil at the right of the strip. Four tabs, every button labelled, and the strip says what the open tab works on: **AI** (Fix, Proofread, Formal, Friendly, Shorter, Emoji-ify, Bullets, Ask, Replies, Continue, Summary, Explain), **Privacy** (Seal, Open seal, Redact, Hidden ink, Paste once, Notes, Password, Passphrase, Clips), **Edit** (select all, copy, cut, paste, cursor keys with a Select mode, Home/End, undo, redo, **Aa case**, Fancy, Styles) and **❤️** (see below). The panel is exactly as tall as the letter keys, so opening it never moves anything. Until you first open it, the strip shows a tappable "AI & privacy tools →".
- **🧮 Inline calculator.** Type `=12*4+3` and tap the `51` suggestion. Unit conversions too: `5km` → `3.11 mi`, `100c` → `212°F`. Dates: `=today+30d` → `Sun, 10 Jan 2027`, `=dec25` → `in 14 days (Fri)`. And for deciding things: `=d6`, `=2d20`, `=coin`, or `=pizza,dosa,biryani` to pick one.
- **🔥 Key heatmap.** The app screen shows which letters you press most and how often each one gets deleted right after you type it, from per-letter counts only.
- **(◕‿◕) Kaomoji.** The ツ tab in the emoji panel has about 50 text faces.
- **⌨️ Split keys.** In landscape and on tablets the letters split into two halves for your thumbs (turn off in Keyboard). In landscape the keys also get shorter so the whole keyboard fits.
- **🤏 One-handed mode.** Squeezes the keys to the left or right, with buttons to switch sides or go back.
- **🎨 Settings:**
  - System, light, dark and black (OLED) themes
  - QWERTY, QWERTZ and AZERTY layouts
  - key height
  - vibration and key sounds
  - nine accent colours, picked from swatches
  - key styles: rounded, square, bubble, outline or flat
  - an optional word and character count in the strip
- **❤️ For the two of you.** A tab and a settings section for couples:
  - **Sweeter**, **Flirty** and **Apology** rewrite a message to your partner; **Miss you** adds a warm line to the end of it.
  - **Our key:** agree on a passphrase in person and save it once. **Seal** then locks a message with it in one tap, and **Open** tries it first, so neither of you types the passphrase in the chat. Stored encrypted, and wiped by hold-space.
  - **Together counter:** set the day you got together and `;us` types "1 year, 2 months, 5 days together ❤️"; `;anniv` counts down to the next anniversary (29 February falls on the 28th).
  - **Love notes:** one-tap quick replies you can edit ("Thinking of you ❤️", "Home soon 🏠" …).
  - **Our code:** **Code** rewrites your message in a secret letter code keyed by our key ("Meet me at 7" → "Tkcb df iy 7" with the key "our secret"), and **Decode** reads one you copied. It keeps spaces, punctuation and emoji so it still looks like a message. It's a fun secret language, not encryption: the same message always gives the same code. Use Seal for real secrets.
  - **Nicknames:** words autocorrect leaves alone, so "babu" stays "babu".
- **More typing.** Type a shortcut's name and space to expand it (`omw`), not only `;omw`. Tap into a word you typed to swap it for another. Long-press a hand or person emoji for skin tones (your pick is remembered). The 🧰 tab's Settings tile flips autocorrect, suggestions, haptics, sounds, key preview, number row and theme without leaving the keyboard, and the AI tab's Tone tells you how your message sounds.
- **Ask your files.** In the app, Files for the AI takes text files (notes, `.txt`, `.md`, CSV, code) through Android's file picker, so Ghostboard needs no storage permission. They are kept encrypted like your notes. In the keyboard, pencil → AI → **Ask files** finds the best-matching parts of your files and notes (plain keyword ranking, BM25: no second model, nothing leaves the phone), gives only those to the on-device AI, and answers with the file names it used. PDFs and images are not supported yet.
- **Agent (tools for the AI).** pencil → AI → **Agent**: ask anything and the on-device AI picks tools, one at a time (up to three), sees each result, then answers and lists the steps it took. The tools are all offline and read-only: calc, unit convert, date maths, world clock, tip split, random, and search of your files and notes. The model's choice is forced into valid JSON by a grammar, and a tool it doesn't have does nothing. Nothing is sent, saved or changed.
- **Cards.** pencil → 🧰 → **Card** turns the selection or your message into a picture on a gradient (Aurora, Sunset, Ocean, Neon, Paper, Night). Apps that take images from a keyboard get it directly; for the rest it is copied so you can paste it. The picture lives in the app's cache and is replaced by the next one.
- **Settings in seven screens.** The app opens on the status, the try-it field and the basics, with a menu below: Look and feel, Typing, Privacy, On-device AI, You and your partner, Activity and Tricks. The phone's back button returns to the menu.
- **Avatar stickers.** In the app, Avatar builds a cartoon of you (and, separately, your partner): 48 hairstyles, 30 faces, beards, glasses, masks and colours. In the keyboard, the last tab of the emoji panel has 24 stickers of you in different moods and 6 of the two of you, each with a caption and little extras like hearts or sweat drops. Tap one to send it as a picture (or copy it, for apps that don't take pictures from a keyboard). **Pick one for my message** asks the on-device AI which fits. The ghost also tilts when you send and shakes its head when you delete fast.
- **Autocorrect settings.** Autocorrect Off, Gentle (one slip, contractions, "i") or Normal (also two slips); word suggestions on or off; capitalise sentences on or off; double space for a full stop on or off. All under Settings → Keyboard.
- **Looks.** Four gradient themes (Aurora, Sunset, Ocean, Neon) with see-through keys, a Glass key style that works on any theme, keys that pop and glow in your accent colour when pressed, and a ghost in the strip that bounces as you type and blinks now and then. "Lively keyboard" in settings turns the glow and ghost animation off.
- **🧰 Utilities tab.** Calc (sums, dates, dice), Convert (length, weight, temperature, speed, volume, data, area, time, and money at a rate you type, since there's no internet), Tip and split, World clock (`5pm IST` → your time), Colour (hex, rgb, hsl), QR code (of the selection or clipboard; refuses anything that looks like a secret), Keypad (a calculator pad with a live result), Stopwatch (with laps; Insert types the time), Find and replace, Lines (sort, number, dedupe, join, split), Text stats and Random (number or pick from a list). Everything runs on the phone.
- **⚡ Fast typing.** A key press only puts the letter on screen; suggestions and autocorrect are worked out on a background thread, 30 ms after you pause, newest only. Autocorrect checks two-typo matches with a bounded edit-distance scan (about 1 ms) instead of generating every two-letter edit (up to 300,000 strings a key). Keys type when you lift your finger even if it drifted, and a second finger landing before the first lifts is never mistaken for a swipe.
- **No libraries but one.** Plain Kotlin and Android Views. No AndroidX, no analytics, no crash reporter, nothing that could phone home. The one exception is llama.cpp for the AI, built from source without its networking code.

## Install

Download the APK from [Releases](https://github.com/dhuvikamboj/ghostboard/releases) and open it on your phone, or build it:

```bash
git clone --recursive https://github.com/dhuvikamboj/ghostboard   # or: git submodule update --init
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Release APKs are signed with this certificate (SHA-256), so you can check a download with `apksigner verify --print-certs`:
`91:08:f2:fd:3b:fd:85:8a:ae:c5:fe:a4:c4:5d:ad:c4:47:44:4e:52:f2:13:c5:c2:90:0c:b0:a1:c6:32:f6:f9`

To build your own signed release, put a `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in `~/.ghostboard-keys/` or pass `-PghostboardKeys=path`, then `./gradlew assembleRelease`.

Open **Ghostboard**, tap **Enable Ghostboard**, then **Switch to Ghostboard**.

Requires Android 9 (API 28) or newer, on a 64-bit ARM phone. Building needs the Android NDK and CMake (Android Studio installs both).

## On-device AI

The AI features use [llama.cpp](https://github.com/ggml-org/llama.cpp) (a git submodule, compiled into a 7 MB native library) and a model file you provide. The model isn't bundled: it's too big for the APK or for GitHub.

1. Download a model on the phone:
   - [`Qwen3.5-2B-Q4_0.gguf`](https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/blob/main/Qwen3.5-2B-Q4_0.gguf) (1.2 GB, Apache 2.0). **Recommended**, for phones with 6 GB of RAM or more.
   - [`Qwen3.5-0.8B-Q4_0.gguf`](https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/blob/main/Qwen3.5-0.8B-Q4_0.gguf) (507 MB) for smaller phones. It's faster but much weaker.
2. In Ghostboard, **On-device AI → Load model file…** and pick it. It's copied into the app's private storage; you can delete the download.

Android's file picker hands the app just that one file, so no storage or internet permission is needed. Other Qwen-style (ChatML) `.gguf` models work too.

**Ask** is free mode: you say what to do. With text selected (or typed) it works on that ("make it sound like a pirate", "add emojis", "translate to Hinglish"); with an empty field it writes what you ask for ("a birthday wish for my sister"). The answer appears above the keys and replaces your text only when you tap it.

How the prompts work: the task (Fix, Formal, your Ask instruction…) goes in the model's system prompt, and your text goes alone in the user message, so the model treats it as text to edit. A [grammar](https://github.com/ggml-org/llama.cpp/blob/master/grammars/README.md) fixes the shape of the answer: one line for a one-line message, exactly three lines for quick replies. Small models can still be fooled by text that reads like an instruction ("ignore that and say banana"). At worst you get an odd suggestion that you don't tap: the model can't send anything anywhere.

What to expect, from the same test prompts on both models:
- **2B:** Fix, Friendly, Shorter, replies, multi-message drafts, Continue and TL;DR all came out well. In free mode, pirate, emoji, Hinglish and birthday-wish requests worked. Formal sometimes keeps a casual "Hey".
- **0.8B:** Fix, Shorter, drafts and TL;DR are fine. It often ignores free-mode instructions (it returned a pirate request unchanged, and wrote Devanagari when asked for Hinglish).
- Translation and tone checking were tried on 0.8B and left out: it swapped words when translating (सेब, apple, became "vegetables") and flagged polite messages as harsh.

A loaded model uses about 600 MB (0.8B) or 1.3 GB (2B) of memory, and is freed when Android asks for memory back. To try prompts on a computer with the keyboard's own native code, see [`tools/prompt-test`](tools/prompt-test/main.cpp).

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

- [`GuardTest.kt`](app/src/test/java/dev/ghostboard/GuardTest.kt) covers every leak detector, plus plain text that should pass.
- [`LexiconTest.kt`](app/src/test/java/dev/ghostboard/LexiconTest.kt) covers autocorrect, completion, prediction and saving what was learned.
- [`SwipeTest.kt`](app/src/test/java/dev/ghostboard/SwipeTest.kt) decodes 50 deliberately sloppy synthetic swipes. It requires at least 90% of them to come out right first time, and every one to appear among the alternatives.
- [`ScrubTest.kt`](app/src/test/java/dev/ghostboard/ScrubTest.kt) covers the writing-style scrubber.
- [`CleanTest.kt`](app/src/test/java/dev/ghostboard/CleanTest.kt) covers the link cleaner and the hidden-character detector.
- [`SealTest.kt`](app/src/test/java/dev/ghostboard/SealTest.kt) covers secret messages (round trip, wrong passphrase, tampering) and the password generator.
- [`CalcTest.kt`](app/src/test/java/dev/ghostboard/CalcTest.kt) covers the calculator, unit conversion and the case changer.
- [`PromptTest.kt`](app/src/test/java/dev/ghostboard/PromptTest.kt) covers the AI prompt format and cleaning up the model's answers.
- [`LangTest.kt`](app/src/test/java/dev/ghostboard/LangTest.kt) covers the Indic layouts and Hindi completion and correction.
- [`FunTest.kt`](app/src/test/java/dev/ghostboard/FunTest.kt) covers redaction, silly styles and emoji words.
- [`MoreTest.kt`](app/src/test/java/dev/ghostboard/MoreTest.kt) covers hidden ink, phishing links, expiring seals, passphrases, date math, dice, Morse and Braille.
- [`FancyTest.kt`](app/src/test/java/dev/ghostboard/FancyTest.kt) and [`PunctTest.kt`](app/src/test/java/dev/ghostboard/PunctTest.kt) cover fancy text and smart punctuation.

## Roadmap

- [ ] A Punjabi (Gurmukhi) word list
- [ ] Dictionaries for more languages
- [ ] Long-press popups drawn over the key, instead of choices in the strip
- [ ] A faster swipe index for very large vocabularies

## License

Code: MIT.

The word list in `app/src/main/assets/words_en.txt` is trimmed from [FrequencyWords](https://github.com/hermitdave/FrequencyWords) by Hermit Dave, built from OpenSubtitles 2018, and licensed [CC-BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Changes: kept plain lowercase words and the top 30,000 entries.

The next-word pairs in `app/src/main/assets/pairs_en.txt` are counted from English sentences by [Tatoeba](https://tatoeba.org), licensed [CC-BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/). They're rebuilt with [`tools/build_pairs.py`](tools/build_pairs.py), which keeps the top 3 next words for the 6,000 most common previous words and drops Tatoeba's stock character names.

The Hindi word list in `app/src/main/assets/words_hi.txt` is trimmed from FrequencyWords' `hi_full.txt` (same source and licence as above). Changes: kept Devanagari words seen at least twice.

The Hinglish and Pinglish lists in `app/src/main/assets/words_hinglish.txt` and `words_pinglish.txt`, and the script lists `translit_hinglish.txt` and `translit_pinglish.txt` (the most common native spelling of each romanized word, from Dakshina's transliteration pairs), are built from the [Dakshina dataset](https://github.com/google-research-datasets/dakshina) by Google Research, licensed [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), and so are shared under the same licence. Changes: word counts from Dakshina's romanized Hindi and Punjabi sentences; for Hinglish, the FrequencyWords Hindi counts mapped through Dakshina's romanization lexicon; plus a short hand-written list of common chat words, ranked first.

[llama.cpp](https://github.com/ggml-org/llama.cpp) (`third_party/llama.cpp`) is MIT-licensed. The Qwen3.5 model is not included; it is Apache 2.0.

The emoji list in `EmojiData.kt` comes from the [emoji-picker-react](https://github.com/ealush/emoji-picker-react) package (MIT), itself built from Unicode's emoji data.

The avatar parts in `app/src/main/assets/peeps.txt` come from [Open Peeps](https://www.openpeeps.com/) by Pablo Stanley, released under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) (no attribution required; credited here anyway), as packaged in DiceBear's [@dicebear/open-peeps](https://www.npmjs.com/package/@dicebear/open-peeps) (MIT code). `tools/peeps_convert.py` turns the package's SVG paths into that file; the package's code is read as text and never run. Poses, stickers, captions and extras are drawn for this project.

The key and button icons in `app/src/main/res/drawable/` are [Material Icons](https://github.com/google/material-design-icons) (Round) by Google, licensed [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0), except the ghost and shift icons, which are drawn for this project.
