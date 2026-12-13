# Privacy policy

_Last updated: 13 December 2026_

සිhela is a free, open-source keyboard. It has no accounts, no ads and no analytics, and it doesn't collect any
data about you. This page explains what the app keeps on your phone and the few cases where something can go to
someone else, always because you turned it on.

## What stays on your phone

- **What you type.** Text is turned into Sinhala and checked for suggestions on the phone. The keyboard itself
  never goes online.
- **Learned words and word pairs.** Words you type (and which word followed which) are counted so suggestions and
  next-word predictions get better. They are stored in the app's private storage. They are never taken from
  password fields or fields that ask for no personalised learning. Press and hold a suggestion to forget a word,
  or use Typing → Forget learned words to clear them all. You can also turn learning off.
- **Clipboard history.** Kept in the app's private storage for the time you pick (1 hour, 1 day or 7 days), unless
  pinned. Codes and copies that apps mark as sensitive are never saved. Clips aren't shown on the lock screen.
- **OTP codes.** The app reads incoming SMS (and, if you allow notification access, notifications) only to find
  one-time codes. Codes are kept in memory only and are gone when the app closes. The activity log on the OTP
  screen shows which app a code came from, never its digits.
- **Password manager suggestions (Android 11+).** If your password manager (for example Proton Pass) is Android's
  autofill service, its logins can show as chips in the keyboard's top bar. The password manager draws those chips
  in its own app and Android fills the field when you tap one, so සිhela can't read the logins or passwords; it only
  places the chips. Turn this off under Typing → Password manager suggestions.
- **Settings, emoji font and keyboard photo** that you choose.
- **Backup files.** A backup holds your settings, learned words and word pairs. It goes only where you save it.

None of this is included in Android's cloud backup or phone-to-phone transfer.

## When something leaves your phone

- **Update checks.** When you open the app it asks GitHub (api.github.com) for the latest release, and downloads it
  from GitHub if you tap Update. GitHub sees your IP address, as with any web request. Switch automatic checks off
  under Settings → Updates and about. See [GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).
- **Voice typing (off by default).** When you turn it on and speak, your voice goes to the phone's speech
  recognition service, usually Google's, which may send it to Google to recognise it.
  [Google's privacy policy](https://policies.google.com/privacy) applies to that.
- **Writing tools (off by default).** Rewrite, proofread and summarise run on the phone's own AI (Gemini Nano
  through Android AICore). Your text stays on the phone. When the tools are turned on, Google's ML Kit sends Google
  basic usage diagnostics, never your text.

## Permissions

| Permission | Why |
|---|---|
| Receive SMS | Find one-time codes in incoming texts |
| Notification access (optional) | Find codes in WhatsApp, email and other notifications |
| Microphone (optional) | Voice typing, only after you turn it on |
| Internet | The update check and download from GitHub |
| Install packages | Open Android's own "Update this app?" screen for a downloaded update |
| Vibrate | Key vibration |

## Children

The app doesn't collect personal data from anyone, children included.

## Changes

Changes to this policy are made in this file, so its history is on GitHub. The date at the top shows the last
change.

## Contact

Questions: open an [issue](../../issues). Security problems: see [SECURITY.md](SECURITY.md).
