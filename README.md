# InkKeys: Typewriter Keyboard

Your keyboard, like a typewriter. Round keys, a real clack on every press,
a bell at the end of the line — in WhatsApp, notes, everywhere.

By **Atollix Global**.

## Features

- **Round typewriter keys** — QWERTY with number/symbol layer and emoji panel
- **Press animation** — every key dabs down and springs back like the real machine
- **Original sounds** — clack, space thock, backspace and margin bell, synthesized
  by us (no recordings, nothing copyrighted)
- **Haptics** — a small vibration under every press
- **Shift / Caps** — double-tap shift for caps lock, auto-capital after a full stop
- **Backspace long-press repeat**, multi-touch fast typing
- **Emoji suggestions** — type "love", get ❤️ above the keys (offline dictionary)
- **Tap Map** — learns where your thumbs really land so borderline taps pick the
  letter you meant; dots visible in Settings, all on-device
- **Voice typing, possessed mode** — tap the mic, speak, and the keys wave and
  type by themselves (uses your phone's speech service)
- **4 themes** — Cream Classic, Midnight, Sage, Rosewood

## Privacy

A keyboard can see everything you type — so InkKeys is built so nothing can leave:

- **No internet permission.** Android itself blocks any network access.
- No account, no ads, no analytics.
- In password fields, sound and suggestions turn off and taps are not recorded.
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
