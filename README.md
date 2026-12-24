# InkKeys: Typewriter Keyboard

Your keyboard, like a typewriter. Small round keys standing on thin
metal lever rods that gather into a basket comb at the top, one red
backspace, a real clack on every press, a bell at the end of the
line — in WhatsApp, notes, everywhere. English and Hindi.

By **Atollix Global**. Version 4.0.0.

## Features

- **Lever keys** — 29dp round faces with a thin 1.8dp metal ring on
  a plain plate, air between the keys, every key on its own lever
  rod with a basket loop and type slug up top; press a key and the
  rod bends, the slug jumps, neighbours tremble; the long space
  pill (no text) and 123/enter sit on spring coils; committed
  stroke on every press (plunge → dwell → spring return), preview
  bubble on top
- **One red key** — backspace is red on every theme; red appears
  nowhere else except tiny accents (caps dot, voice-wave centre,
  selected states)
- **Heavy original sound** — five synthesized 3-layer clacks
  (strike + platen thock + mechanism tail, ~220 ms, never the same
  variant twice in a row), deep space thock, key-release tick,
  margin bell; first tap never silent
- **English + full Hindi (Devanagari)** — every akshar and matra:
  the shift layer carries श ष स ह, क्ष त्र ज्ञ, vowels and
  ु ू ृ े ै ो ौ ं ः ँ ् ़; grapheme-safe backspace; Hindi bottom
  row keeps its matra keys and gets its own emoji key
- **Plain top strip** — language switch, three plain suggestion
  slots (no pills), mic, clipboard and a ghost; emoji lives on the
  bottom row, comma on the period key's long-press
- **Ghost menu** — tap the ghost for incognito (suggestions,
  clipboard and learning off, session only), keyboard size,
  cursor buttons, number row, theme cycle and settings
- **Suggestions that know words** — offline dictionary in the APK:
  12,000+ English words (contractions, Hinglish, India place and
  people names) and 5,000+ Hindi words, frequency ordered, with
  next-word prediction (empty field: I'm · I · The / मैं · आप ·
  यह), typo fixes (teh → the), case matching (Hel → Hello,
  HEL → HELLO), emoji in the third slot for the exact word, and
  on-device learning: words you finish are remembered on the
  phone only so your names rank first (clear anytime in
  Settings → Privacy)
- **Keyboard size 80–118%**, one-hand mode (left/right), optional
  number row — rods stay aligned to key centres at every size
- **Vibration levels** — Off / Light / Medium / Strong, as a
  two-part strike-and-settle waveform (a machine "thak", not a
  phone buzz)
- **Clipboard history** — last 12 copies, paste/delete, on-device
  only; off in password fields and incognito
- **Emoji panel** — Recent + 7 categories, plain plate style
- **Long-press symbols** — slide-select popup (à á â, क़ क्ष ज्ञ,
  digits, and , ? ! ; ' on the period key)
- **Space-swipe cursor**, double-space period, auto-capital with
  a dark armed shift key; letters show lowercase until shift
- **Tap Map + next-letter hitbox** — learns where your thumbs
  really land, and likely next letters get a bigger invisible
  target, so borderline taps pick the letter you meant; dots on a
  key-grid in Settings, all on-device
- **Voice typing, possessed mode** — tap the mic and speak: words
  type live as you talk, their keys leap (Hindi and digits too),
  the wave breathes with your voice, bell at the end (uses your
  phone's speech service; Hindi voice in Hindi mode)
- **4 themes** — Porcelain (white plate), Midnight Black, Sage,
  Rosewood; the settings app follows the theme you pick

## Privacy

A keyboard can see everything you type — so InkKeys is built so
nothing can leave:

- **No internet permission.** Android itself blocks any network
  access.
- No account, no ads, no analytics.
- Clipboard history (last 12), Tap Map, recent emoji and learned
  words live only in this app's storage on your phone — never
  synced, never sent. Sensitive clips flagged by password
  managers are never stored.
- In password fields, sound, suggestions, clipboard, learning and
  voice turn off automatically, and taps are not recorded.
  Incognito (ghost) does the same on demand.
- Microphone is requested only when you use voice typing.
- Only two permissions: `VIBRATE` and `RECORD_AUDIO` (voice only).

## Build

Kotlin + Jetpack Compose (Canvas lever layer), `InputMethodService`
IME. minSdk 26, targetSdk 36, package `com.atollixglobal.inkkeys`.

```bash
./gradlew assembleRelease
```

Release signing in CI uses GitHub Secrets
(`INKKEYS_KEYSTORE_BASE64`, `INKKEYS_STORE_PASSWORD`,
`INKKEYS_KEY_PASSWORD`, `INKKEYS_KEY_ALIAS`). The keystore itself
is never committed.

## License

All rights reserved © Atollix Global. Sounds and artwork are
original.
