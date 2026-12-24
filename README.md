# InkKeys: Typewriter Keyboard

Your keyboard, like a typewriter. Round metal-ring keys on a cream plate,
a real clack on every press, a bell at the end of the line — in WhatsApp,
notes, everywhere. English and Hindi.

By **Atollix Global**.

## Features

- **Round typewriter keys** — cream plate, ivory faces, silver rings,
  press-down animation with a spring settle and preview bubble
- **English + full Hindi (Devanagari)** — every akshar and matra:
  the shift layer carries श ष स ह, क्ष त्र ज्ञ, vowels and
  ु ू ृ े ै ो ौ ं ः ँ ् ़; grapheme-safe backspace
- **Toolbar** — clipboard, emoji, voice, EN ⇄ हिं, cursor ◀ ▶,
  resize, settings
- **Keyboard size 80–118%**, one-hand mode (left/right), optional
  number row
- **Original sounds** — clack, space thock, backspace and margin bell,
  synthesized by us (no recordings, nothing copyrighted)
- **Vibration levels** — Off / Light / Medium / Strong
- **Suggestions** — offline English (700+ words) and Hindi (100+ words)
  dictionary, emoji suggestions (type "love", get ❤️), tap replaces
  the current word
- **Clipboard history** — last 12 copies, paste/delete, on-device only
- **Emoji panel** — 8 categories + Recent
- **Long-press symbols** — slide-select popup (à á â, क़ क्ष ज्ञ, digits…)
- **Space-swipe cursor**, double-space period, auto-capital with a
  gold armed shift key
- **Tap Map** — learns where your thumbs really land so borderline taps
  pick the letter you meant; dots visible in Settings, all on-device
- **Voice typing, possessed mode** — tap the mic, speak, watch the wave
  bar dance with your voice, and the keys wave and type by themselves
  (uses your phone's speech service; Hindi voice in Hindi mode)
- **4 themes** — Cream Classic, Midnight Ink, Sage, Rosewood

## Privacy

A keyboard can see everything you type — so InkKeys is built so nothing can leave:

- **No internet permission.** Android itself blocks any network access.
- No account, no ads, no analytics.
- Clipboard history (last 12), Tap Map and recent emoji live only in
  this app's storage on your phone — never synced, never sent.
  Sensitive clips flagged by password managers are never stored.
- In password fields, sound, suggestions, clipboard and voice turn
  off and taps are not recorded.
- Microphone is requested only when you use voice typing.
- Only two permissions: `VIBRATE` and `RECORD_AUDIO` (voice only).

## Build

Kotlin + Jetpack Compose, `InputMethodService` IME.
minSdk 26, targetSdk 36, package `com.atollixglobal.inkkeys`.

```bash
./gradlew assembleRelease
```

Release signing in CI uses GitHub Secrets
(`INKKEYS_KEYSTORE_BASE64`, `INKKEYS_STORE_PASSWORD`, `INKKEYS_KEY_PASSWORD`,
`INKKEYS_KEY_ALIAS`). The keystore itself is never committed.

## License

All rights reserved © Atollix Global. Sounds and artwork are original.
