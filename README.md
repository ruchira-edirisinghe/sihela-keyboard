<p align="center">
  <img src="docs/hero.jpg" alt="The සිhela logo beside four phone screens: the intro page, the home screen, the theme customiser in dark mode and the OTP settings" width="100%">
</p>

<h1 align="center">සිhela</h1>

<p align="center">
  <b>Type Sinhala the way it sounds.</b><br>
  A Singlish keyboard for Android with OTP codes in the keyboard, emoji, clipboard history and glass themes.
</p>

> [!CAUTION]
> **Android only, and it installs only with ADB.** සිhela reads incoming SMS to show OTP codes, which Google Play's
> rules don't allow for a keyboard, so it isn't on Google Play. For the same reason Google Play Protect blocks the
> APK when you open it on the phone. Install it from a computer with ADB, with **USB debugging** turned on in
> Developer options. See [Install](#install). It doesn't work on iPhone.

<p align="center">
  <a href="../../releases/latest"><img alt="Download the latest APK" src="https://img.shields.io/github/v/release/ruchira-edirisinghe/sihela-keyboard?label=download&style=for-the-badge&color=6D4AFF"></a>
  <img alt="Android 8.0 and newer" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white">
  <img alt="No tracking" src="https://img.shields.io/badge/tracking-none-141418?style=for-the-badge">
  <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white">
  <a href="LICENSE"><img alt="Licence: GPL-3.0" src="https://img.shields.io/badge/licence-GPL--3.0-2F6FEB?style=for-the-badge"></a>
</p>

---

Type `kohomadha` and get **කොහොමද**. The EN | සිං switch at the top left flips to English. Codes from SMS, WhatsApp and email
appear in the bar above the keys, ready to type with one tap. Pick a glass theme for light mode and another
for dark mode, or put your own photo behind the keys.

**Nothing you type, copy or receive leaves your phone.** The only network request is the update check on
GitHub, and you can switch it off. The optional writing tools run on the phone's own AI too; when you turn them on,
Google's ML Kit sends Google basic usage diagnostics (never your text). Only if you add your own Gemini API key and
choose online mode is the text you run a writing tool on sent to Google. Voice typing is off until you turn it on;
it uses the phone's speech service (usually Google's), which may send your voice to Google to recognise it.
The [privacy policy](PRIVACY.md) has the details. සිhela is free and open source under the [GPL-3.0](LICENSE).

## Highlights

<table>
  <tr>
    <td width="33%" valign="top">
      <h3>සිං Singlish → සිංහල</h3>
      Letters turn into Sinhala as you type, spelled the way people chat (<code>hari nee</code> → හරි නේ).
      Yansaya and rakaransaya are added for you (<code>kramaya</code> → ක්‍රමය). 60,000 Sinhala and 40,000 English words drive the suggestions,
      and loose spelling still finds the word: <code>kohomada</code> → කොහොමද, with 2–3 spellings offered. Hold a consonant for all its
      vowel forms (ක කා කැ … ක්), ශ්‍රී and ක්‍ෂ. Singlish shorthand in English mode (<code>mn</code> → මං, <code>ekk</code> → එකක්), and a
      <b>Singlish ⇄ සිංහල converter</b> for a whole message, in the keyboard or from share and text selection.
    </td>
    <td width="33%" valign="top">
      <h3>🔑 OTP codes, right where you type</h3>
      New codes show as a chip at the top of the keyboard within a moment of arriving, and stay for 10 minutes. They come from SMS, from app
      notifications (WhatsApp, Gmail, Outlook, banks) and from copied text. Tap the chip to type the code.
    </td>
    <td width="33%" valign="top">
      <h3>🎨 Make it yours</h3>
      10 themes with rounded solid colour keys, your own key colour and accent colour, key height, width, roundness and outlines,
      key gaps, space under the top bar, letter size, shadows, see-through or frosted glass keys, the EN | සිං switch on the left or right, vibration strength, a one-handed mode and a photo background. A live preview shows the real keyboard as you change it.
    </td>
  </tr>
  <tr>
    <td valign="top">
      <h3>😊 Emoji</h3>
      Every emoji, in the same groups and order as WhatsApp, with recents and remembered skin tones. <b>Search</b> in English, Singlish or Sinhala
      (<code>hinawa</code> → 😂), and get an emoji suggested as you type (love → ❤️, ආදරෙයි → ❤️). Pick the look: your phone's own
      emoji, Twemoji, Noto, or an emoji font file you choose.
    </td>
    <td valign="top">
      <h3>📋 Clipboard and 🔐 passwords</h3>
      History with pins. A fresh copy shows as a one-tap paste chip. Copies that password managers mark
      as sensitive are never saved. On Android 11+ your <b>password manager's logins</b> (Proton Pass, Bitwarden) show as
      chips in the top bar; the password manager draws them and Android fills the field, so සිhela never sees them.
    </td>
    <td valign="top">
      <h3>🔒 Private</h3>
      No accounts, no analytics. Learned words stay on the phone and are never taken from password
      fields or incognito tabs (the space bar says <b>Private</b>). A Privacy screen shows what is kept. Backups can be
      locked with a passphrase. OTP codes are kept in memory only. The keyboard itself never goes online (voice typing, if you
      turn it on, uses the phone's speech service).
    </td>
  </tr>
  <tr>
    <td valign="top">
      <h3>EN | සිං switch</h3>
      The language switch sits at the top left of the keyboard, with the emoji button right next to it.
      Each app remembers its own language. Press and hold the switch to pick another keyboard.
    </td>
    <td valign="top">
      <h3>🔄 Updates built in</h3>
      The app looks for a new version each time you open it, and a notification tells you when one is out. Download,
      checksum check and install all happen in the app, through Android's own install screen. What's new shows after each update.
    </td>
    <td valign="top">
      <h3>🧭 Guided setup and help</h3>
      The home screen shows the one step to do next, in plain words. A Help screen answers common
      questions and takes you to the right setting.
    </td>
  </tr>
  <tr>
    <td valign="top">
      <h3>⚡ Type faster</h3>
      <b>Swipe typing</b> in English and Singlish (slide over <code>kohomada</code> for කොහොමද), <b>next-word
      prediction</b> after each space, <b>autocorrect</b> (<code>teh</code> → the, <code>dont</code> → don't; backspace
      undoes it), <b>smart punctuation</b> and <b>slide left from delete</b> to delete whole words. Press and hold a
      suggestion to make the keyboard forget a word it learned; words are saved after you type them twice, and
      <b>My words</b> lists them. <b>Text shortcuts</b> (<code>@addr</code> → your address) and an <b>editing panel</b> with
      arrows, select, copy, paste and undo. Each one can be turned off.
    </td>
    <td valign="top">
      <h3>ශ Wijesekara and 🎤 voice</h3>
      Prefer the typewriter layout? Pick <b>Wijesekara</b> instead of Singlish: type the kombuva first, as on paper
      (ෙ ක ා → කො). Or tap the mic and <b>speak Sinhala or English</b>; the words appear as you talk.
    </td>
    <td valign="top">
      <h3>💾 Backup, sounds and timing</h3>
      Save your settings and learned words to one file, locked with a passphrase if you like, and restore them on a new
      phone. Choose the <b>Sinhala key font</b> (Noto Sans Sinhala, Abhaya Libre or your own), a <b>floating keyboard</b>,
      and a <b>split keyboard</b> on tablets and foldables. Under
      <b>Sound and vibration</b>, choose a key sound (the phone's own, Click, Soft, Typewriter, Mechanical, Bubble) and its
      volume. Set how long a long press takes and how easily a swipe starts.
    </td>
  </tr>
  <tr>
    <td colspan="3" valign="top">
      <h3>✨ Writing tools (optional)</h3>
      Tap ✨ above the keys to <b>rewrite</b> your text in every tone at once (rephrase, friendly, professional, shorter,
      longer, with emoji) and pick one, <b>proofread</b> it or <b>summarise</b> it. The result shows where the keys are, ready
      to copy or put in place of your text. It uses the AI built into the phone (Gemini Nano) on supported phones such as
      the Galaxy S25 or Pixel 9 series, in English. <b>Online mode</b> (optional) works on any phone and handles Sinhala and
      Singlish too, using Google's Gemini with your own free API key. It's off until you turn it on under <b>Writing tools</b>.
    </td>
  </tr>
</table>

## Screens

The settings app follows your phone's light or dark mode.

| Intro | Home | Themes and keys | OTP codes |
|:---:|:---:|:---:|:---:|
| <img src="docs/screens/01-onboarding-light.webp" width="200" alt="Intro page, light"> | <img src="docs/screens/02-home-light.webp" width="200" alt="Home screen, light"> | <img src="docs/screens/04-customize-light.webp" width="200" alt="Customiser, light"> | <img src="docs/screens/06-otp-light.webp" width="200" alt="OTP settings, light"> |
| <img src="docs/screens/01-onboarding-dark.webp" width="200" alt="Intro page, dark"> | <img src="docs/screens/02-home-dark.webp" width="200" alt="Home screen, dark"> | <img src="docs/screens/04-customize-dark.webp" width="200" alt="Customiser, dark"> | <img src="docs/screens/06-otp-dark.webp" width="200" alt="OTP settings, dark"> |

<details>
<summary><b>More screens:</b> setup, typing, clipboard, Singlish guide, help, updates, writing tools, backup</summary>
<br>

| Setup | Typing | Clipboard | Singlish guide |
|:---:|:---:|:---:|:---:|
| <img src="docs/screens/05-setup-light.webp" width="200" alt="Setup steps, light"> | <img src="docs/screens/07-typing-light.webp" width="200" alt="Typing settings, light"> | <img src="docs/screens/08-clipboard-light.webp" width="200" alt="Clipboard settings, light"> | <img src="docs/screens/09-guide-light.webp" width="200" alt="Singlish guide, light"> |
| <img src="docs/screens/05-setup-dark.webp" width="200" alt="Setup steps, dark"> | <img src="docs/screens/07-typing-dark.webp" width="200" alt="Typing settings, dark"> | <img src="docs/screens/08-clipboard-dark.webp" width="200" alt="Clipboard settings, dark"> | <img src="docs/screens/09-guide-dark.webp" width="200" alt="Singlish guide, dark"> |

| Help | Updates and about | Writing tools | Backup and restore |
|:---:|:---:|:---:|:---:|
| <img src="docs/screens/10-help-light.webp" width="200" alt="Help screen, light"> | <img src="docs/screens/11-updates-light.webp" width="200" alt="Updates screen, light"> | <img src="docs/screens/12-writing-tools-light.webp" width="200" alt="Writing tools settings, light"> | <img src="docs/screens/13-backup-light.webp" width="200" alt="Backup and restore, light"> |
| <img src="docs/screens/10-help-dark.webp" width="200" alt="Help screen, dark"> | <img src="docs/screens/11-updates-dark.webp" width="200" alt="Updates screen, dark"> | <img src="docs/screens/12-writing-tools-dark.webp" width="200" alt="Writing tools settings, dark"> | <img src="docs/screens/13-backup-dark.webp" width="200" alt="Backup and restore, dark"> |

</details>

## The keyboard

| | |
|:---:|:---:|
| <img src="docs/keyboards/01-frost-sinhala-otp.webp" alt="Frost theme typing Sinhala with an OTP chip"><br><sub><b>Frost</b> · Sinhala with an OTP chip</sub> | <img src="docs/keyboards/03-midnight-english.webp" alt="Midnight theme in English"><br><sub><b>Midnight</b> · English</sub> |
| <img src="docs/keyboards/04-neon.webp" alt="සිhela Neon theme"><br><sub><b>සිhela Neon</b> · yellow accent</sub> | <img src="docs/keyboards/05-sunset-big-keys.webp" alt="Sunset theme with bold letters and wider gaps"><br><sub><b>Sunset</b> · bold letters, wider gaps</sub> |
| <img src="docs/keyboards/06-ocean-one-handed.webp" alt="Ocean theme in one-handed mode"><br><sub><b>Ocean</b> · one-handed</sub> | <img src="docs/keyboards/07-rose-symbols.webp" alt="Rose theme showing the first of three symbol pages"><br><sub><b>Rose</b> · symbols, page 1 of 3</sub> |
| <img src="docs/keyboards/13-slate-number-row.webp" alt="Slate theme with the number row"><br><sub><b>Slate</b> · flat keys, number row</sub> | <img src="docs/keyboards/08-amoled-number.webp" alt="Pure black theme showing the number pad"><br><sub><b>Pure black</b> · number pad</sub> |
| <img src="docs/keyboards/09-frost-emoji.webp" alt="Emoji panel"><br><sub><b>Emoji</b> panel</sub> | <img src="docs/keyboards/10-midnight-clipboard.webp" alt="Clipboard panel"><br><sub><b>Clipboard</b> panel</sub> |
| <img src="docs/keyboards/11-midnight-emoji-twemoji.webp" alt="Emoji panel in the Twemoji style"><br><sub><b>Twemoji</b> emoji style</sub> | <img src="docs/keyboards/12-frost-emoji-noto.webp" alt="Emoji panel in the Noto style"><br><sub><b>Noto</b> emoji style</sub> |
| <img src="docs/keyboards/14-frost-writing-tools.webp" alt="Writing tools panel with Rewrite, Proofread and Summarise"><br><sub><b>Writing tools</b></sub> | <img src="docs/keyboards/16-frost-writing-result.webp" alt="A professional rewrite with Try again, Copy and Replace"><br><sub><b>Rewrite</b> result</sub> |
| <img src="docs/keyboards/15-midnight-rewrite.webp" alt="Rewrite tones: Rephrase, Friendly, Professional, Shorten, Elaborate, Emojify"><br><sub><b>Rewrite</b> tones</sub> | <img src="docs/keyboards/17-midnight-blue-keys.webp" alt="Midnight theme with blue keys"><br><sub><b>Your key colour</b></sub> |
| <img src="docs/keyboards/20-midnight-swipe.webp" alt="A swipe trail over k-o-h-o-m-a-d-a with කොහොමද suggested"><br><sub><b>Swipe typing</b> in Singlish</sub> | <img src="docs/keyboards/19-frost-predictions.webp" alt="Next-word predictions you, to and much above the keys"><br><sub><b>Next-word</b> prediction</sub> |
| <img src="docs/keyboards/21-ocean-wijesekara.webp" alt="Ocean theme with the Wijesekara Sinhala layout"><br><sub><b>Wijesekara</b> layout</sub> | <img src="docs/keyboards/22-frost-voice.webp" alt="Voice typing panel listening for Sinhala"><br><sub><b>Voice typing</b></sub> |
| <img src="docs/keyboards/26-photo-glass.webp" alt="Frosted glass keys over a colourful background photo"><br><sub><b>Glass keys</b> over a photo</sub> | <img src="docs/keyboards/23-neon-glass.webp" alt="සිhela Neon theme with frosted glass keys"><br><sub><b>සිhela Neon</b> · glass keys</sub> |
| <img src="docs/keyboards/24-frost-glass.webp" alt="Frost theme with frosted glass keys"><br><sub><b>Frost</b> · glass keys</sub> | <img src="docs/keyboards/25-slate-outlines-round.webp" alt="Slate theme with extra-round keys and outlines"><br><sub><b>Slate</b> · rounder keys, outlines</sub> |
| <img src="docs/keyboards/27-midnight-switch-right.webp" alt="Midnight theme with the EN and Sinhala switch on the right, next to the hide arrow"><br><sub><b>Switch on the right</b></sub> | <img src="docs/keyboards/28-frost-switch-right-otp.webp" alt="Frost theme with a code chip and the Sinhala switch folded at the right edge"><br><sub><b>Switch on the right</b> · with a code</sub> |

Every press gets a crisp click (Light, Medium or Strong), an optional sound and a soft ripple from your finger. The language
switch slides, panels glide in, popups grow out of their key, and all of it follows the phone's animation setting. Also included:
number and phone pads, long-press popups (digits on the top row, accents, punctuation on `.`), drag the space
bar to move the cursor and hold delete to repeat.

**Emoji styles** (Themes and keys → Emoji style) change how emoji look in the keyboard's emoji panel. The
text you send is the same, so the other person always sees their own phone's emoji. On a Samsung phone,
**Phone default** already shows Samsung's emoji. Apple's emoji can't be bundled because Apple doesn't allow it,
but **Your font** loads any colour emoji font file you have on the phone. The app checks that the font draws in
colour and keeps it in its private storage.

Keys keep a small fixed corner so the Sinhala hint in the corner of each key always fits.

## Install

සිhela installs only with ADB from a computer. It isn't on Google Play, because Google Play's rules don't let a
keyboard read SMS for OTP codes, and Google Play Protect blocks the APK when you open it on the phone
("App blocked to protect your device"). Play Protect doesn't block ADB installs.

1. On the phone, turn on **Developer options** (Settings → About phone → Software information → tap
   **Build number** seven times), then turn on **USB debugging** in Developer options.
   On Samsung, turn off **Auto Blocker** first (Settings → Security and privacy → Auto Blocker).
2. Download the APK (`sihela-v1.5.0.apk`) from the [latest release](../../releases/latest) to the computer,
   and install [Android platform tools](https://developer.android.com/tools/releases/platform-tools) for `adb`.
3. Connect the phone with a USB cable, allow USB debugging when the phone asks, and run:

   ```sh
   adb install -r sihela-v1.5.0.apk
   ```

   ADB installs are not treated as "restricted", so SMS and notification access can be allowed straight away.
   You can turn USB debugging off again afterwards.

### After installing

Open **සිhela**, go through the intro, then follow the steps on the home screen: turn the keyboard on, choose it,
and optionally allow SMS and notification access for OTP codes.

### Updates

From version 1.1.0, සිhela checks GitHub for a new release each time you open it and shows a card on the home
screen when one is out. Tap **Update**, and the app downloads the APK, checks it against the SHA-256 published
with the release and opens Android's install screen. The first time, Android asks you to allow installs from
සිhela. Switch automatic checks off, or check by hand, under **Updates and about**.

Version 1.0.0 has no update check, so if you have it, install the latest version from the release page once.
If Play Protect blocks an in-app update, install the new APK with `adb install -r` as above; your settings are kept.

## OTP codes on Android 15 and newer

Android 15+ hides OTP notifications from apps it doesn't trust; they arrive as "Sensitive notification content
hidden". The **Recent activity** list on the app's OTP screen shows when this happens.

- **SMS codes always work.** They are read straight from incoming SMS.
- **WhatsApp and email codes:** run this once from a computer with USB debugging on:

  ```sh
  adb shell appops set lk.sihela.keyboard RECEIVE_SENSITIVE_NOTIFICATIONS allow
  ```

  This has been reported to work, but it isn't confirmed on every phone, so check the activity list afterwards.
  The grant lasts until the app is uninstalled.
- **Link a device:** the OTP screen can link a watch or earbuds as a companion device, which Android also
  exempts. Whether this works depends on the phone.
- **Always works:** tap **Copy code** on the notification. The keyboard picks the code up from the clipboard.

## Singlish in 30 seconds

| You type | You get | Rule |
|---|---|---|
| `kohomadha` · `hari nee` · `adee` | කොහොමද · හරි නේ · අඩේ | Type how it sounds |
| `tha` · `ta` | ත · ට | `h` makes the softer letter |
| `dha` · `da` | ද · ඩ | |
| `thha` · `dhha` | ථ · ධ | A second `h` makes the aspirated letter |
| `Ta` · `Da` | ඨ · ඪ | |
| `Na` · `La` · `Sha` | ණ · ළ · ෂ | Capitals make the heavier letter |
| `kaa` · `kii` · `kee` · `koo` | කා · කී · කේ · කෝ | Double the vowel to make it long |
| `karayi` · `lassanayi` | කරයි · ලස්සනයි | `yi` is the `-යි` ending (`ai` is ෛ: `karai` → කරෛ, and `Ai` is ඇයි) |
| `kA` · `kae` | කැ · කෑ | |
| `laxkaava` | ලංකාව | `x` is ං, `H` is ඃ |
| `kya` | ක්‍ය | Yansaya and rakaransaya are automatic |

The full table is in the app under **Singlish guide**.

## Build from source

Needs JDK 17+ and the Android SDK (set `sdk.dir` in `local.properties`).

```sh
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest   # transliteration, suggestion, OTP and backup tests
./gradlew :app:lintRelease         # Android lint, must report no errors
```

Contributions are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md).

Release builds are signed with the key named in `keystore.properties` (git-ignored). Without that file the
release build stops, because an APK signed with another key can't update installed copies. For a debug-signed
test build, add `-PdebugSignedRelease=true`. The file looks like this:

```properties
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

> [!IMPORTANT]
> Keep `targetSdk` at 36. Android 17 holds OTP SMS back for 3 hours from apps that target API 37 or newer.

`KeyboardRenderTest` and `SettingsRenderTest` draw every keyboard layout and settings screen to
`app/build/keyboard-shots/` and `app/build/settings-shots/` with Robolectric, which is how the pictures above
were made. They need an x64 JDK and are skipped on Windows ARM64.

| Package | What's in it |
|---|---|
| `translit` | The Singlish → Sinhala engine (`Singlish`), the Wijesekara composer, Sinhala → Singlish for swipe typing (`Romanise`) and the loose sound key for matching (`Fuzzy`) |
| `dict` | Word lists, learned words, suggestion ranking, next-word prediction and autocorrect |
| `swipe` | The swipe-typing decoder and its word lists |
| `ai` | The writing tools: on-device (ML Kit GenAI) with the small screen that runs them for the keyboard, and the optional online mode (Gemini API) |
| `ime` | The input method service, key layouts, canvas keyboard, themes, header and emoji panel |
| `clip` | Clipboard history and its panel |
| `otp` | Code extraction, the in-memory store, SMS receiver, notification listener and activity log |
| `settings` | Intro, home, setup, customiser and settings screens, plus companion-device linking |
| `settings.ui` | The app's glass UI kit and the live keyboard preview |

## Credits

The word lists and emoji data are generated by [`tools/build_assets.py`](tools/build_assets.py) from:

- [Leipzig Corpora Collection](https://wortschatz.uni-leipzig.de/en/download), Sinhala Wikipedia 2021, CC BY
- The same collection's English web 2018 and English news 2023 sentences, CC BY: with the Sinhala sentences, they give
  the word pairs for next-word prediction ([`tools/build_bigrams.py`](tools/build_bigrams.py))
- [FrequencyWords](https://github.com/hermitdave/FrequencyWords) by Hermit Dave (Sinhala and English OpenSubtitles 2018 lists), CC BY-SA 4.0
- [Unicode emoji data](https://unicode.org/Public/emoji/)

Emoji styles:

- **Twemoji**: graphics by Twitter, Inc and other contributors, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
  The colour font is Mozilla's [twemoji-colr](https://github.com/mozilla/twemoji-colr) build (v0.7.0, Apache 2.0).
- **Noto Color Emoji**: by Google, from [googlefonts/noto-emoji](https://github.com/googlefonts/noto-emoji),
  [SIL Open Font License 1.1](https://openfontlicense.org).

Their licence texts ship in the app under `assets/licenses/`. The full list, with the libraries, is in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Licence

Copyright © 2026 Ruchira Edirisinghe.

සිhela is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License v3.0](LICENSE) as published by the Free Software Foundation. It is distributed in the
hope that it will be useful, but **without any warranty**; see the licence for details. Because the optional
writing tools use Google ML Kit, which isn't open source, the licence comes with an
[additional permission](THIRD_PARTY_NOTICES.md#additional-permission-for-ml-kit) to combine the app with it.

| Document | What it covers |
|---|---|
| [LICENSE](LICENSE) | The GNU GPL v3.0 |
| [PRIVACY.md](PRIVACY.md) | What stays on the phone and what can leave it |
| [TERMS.md](TERMS.md) | Terms of use |
| [SECURITY.md](SECURITY.md) | Supported versions and how to report a security problem privately |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Reporting bugs, Singlish fixes and pull requests |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | The Contributor Covenant 2.1 |
| [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | Word lists, emoji fonts and libraries, with their licences |
