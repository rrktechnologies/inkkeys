# InkKeys: Typewriter Keyboard

Your keyboard, like a typewriter. Small round keys standing on thin
metal lever rods that gather into a basket comb at the top, one red
backspace, a real clack on every press, a bell at the end of the
line — in WhatsApp, notes, everywhere. English and Hindi.

By **Atollix Global**. Version 5.0.0.

## Features

- **Lever keys, one size** — every round key has the same face
  diameter (27dp on a 360dp phone, 30dp on 390dp), thin solid
  metal ring on a white plate, air between the keys. Every key
  stands on ONE clean 2.2dp lever rod running to its slot in the
  basket comb (slots evenly spaced, loops in one row); press a
  key and the rod bends, the slug jumps, neighbours tremble; the
  long space pill (no text) and 123/enter sit on spring coils;
  committed stroke on every press, preview bubble on top
- **One red key** — backspace is red on every theme. Red appears
  nowhere else except the caps-lock dot and the voice recording
  dot; toggles, sliders, nav and selected states use a calm
  control colour
- **Glide typing** — swipe over letters to type a word, with a
  tapered trail, live preview and alternatives in the strip.
  Offline decoder written for InkKeys (64-point trail resample,
  Gaussian key scoring, trie beam search, letter-crossing
  fallback). English layout; Hindi glide is not in yet
- **Auto-correct** — teh → the, dont → don't, im → I'm on space,
  with an undo strip and one-backspace undo. Names, ALL-CAPS,
  learned words and password/email fields are never corrected
- **Suggestions that know words** — offline dictionary in the APK:
  12,000+ English words and 5,000+ Hindi words, frequency
  ordered, next-word prediction (empty field: I'm · I · The /
  मैं · आप · यह), raw typed word always visible in the strip,
  emoji in the third slot, and on-device learning (personal
  dictionary you can inspect and delete in Settings → Privacy)
- **English + full Hindi (Devanagari)** — every akshar and matra,
  grapheme-safe backspace. Switch language with the globe key
  (long-press for a list) or by long-pressing the space bar
- **Plain top strip** — menu, three plain suggestion slots, mic
  in a soft circle, clipboard. No pills, no clutter
- **Menu panel** — incognito (suggestions, clipboard and
  learning off, session only; auto-on when an app asks for no
  personalised learning), keyboard size, auto-correct and swipe
  toggles, cursor buttons, edit actions (select all / copy /
  cut / paste / undo), number row, theme cycle, settings
- **Emoji search** — 195 emoji with English keywords, common
  ones with Hindi keywords too (heart / dil / दिल all find ❤️),
  plus Recent + 7 categories. Search typing stays in the panel
- **Clipboard history with pin + search** — last 12 copies,
  pinned clips survive clear, search inside the panel,
  on-device only; off in password fields and incognito
- **Keyboard size 85–115%**, one-hand mode (left/right, flip
  arrow on the keyboard), optional number row
- **Vibration levels** — Off / Light / Medium / Strong, as a
  two-part strike-and-settle waveform
- **Heavy original sound** — five synthesized clacks, deep space
  thock, key-release tick, margin bell; first tap never silent
- **Long-press symbols** — slide-select popup; backspace
  swipe-left deletes the whole word
- **Space-swipe cursor**, double-space period, auto-capital
- **Tap Map + next-letter hitbox** — learns where your thumbs
  really land (finger taps only, voice is not counted), dots on
  a key-grid in Settings, all on-device
- **Voice typing, possessed mode** — tap the mic and speak:
  words type live, ONE key at a time lifts at most 4dp (keys
  never scatter), wavy line breathes with your voice, bell at
  the end (uses your phone's speech service; Hindi voice in
  Hindi mode)
- **4 themes** — Porcelain (white plate), Midnight Black, Sage,
  Rosewood; the settings app follows the theme you pick

## Privacy

A keyboard can see everything you type — so InkKeys is built so
nothing can leave:

- **No internet permission.** Android itself blocks any network
  access.
- No account, no ads, no analytics.
- Clipboard history (last 12, plus pinned), Tap Map, recent emoji and learned
  words live only in this app's storage on your phone — never
  synced, never sent. Sensitive clips flagged by password
  managers are never stored.
- In password fields, sound, suggestions, clipboard, learning and
  voice turn off automatically, and taps are not recorded.
  Incognito (menu panel) does the same on demand.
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

InkKeys is an original keyboard by Atollix Global. Its design was
informed by studying open-source keyboards: TypewriterIME,
Typewriter and Runeboard (MIT License), FlorisBoard and
AnySoftKeyboard (Apache License 2.0). No code, artwork or sounds
from those projects are included. HeliBoard and OpenBoard
(GPL-3.0) were studied for feature ideas only; no GPL code is
used.
