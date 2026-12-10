# Security policy

සිhela is a keyboard, so it sees everything you type. Security problems are taken seriously and fixed first.

## Supported versions

Only the [latest release](../../releases/latest) gets security fixes. The app checks GitHub for updates when you
open it (unless you switched that off), so please update before reporting.

| Version | Supported |
|---|---|
| Latest release | Yes |
| Anything older | No, please update |

## Reporting a vulnerability

**Please don't open a public issue for a security problem.** Report it privately instead:

1. Go to the repository's [Security tab](../../security) and choose **Report a vulnerability**
   (GitHub's private vulnerability reporting).
2. Describe the problem, the version (Settings → Updates and about), the phone and Android version, and the steps
   to reproduce it. A proof of concept helps.

You should get a first reply within 7 days. Once a fix is released, the advisory is published and you're
credited if you'd like to be.

## What counts

Examples of what to report:

- Anything that lets typed text, learned words, clipboard history or OTP codes leave the phone, or reach another app.
- Anything that makes the keyboard learn from, or show suggestions in, password and other private fields.
- A way to make the in-app updater install an APK that isn't signed with the release key.
- A backup file, picked font or photo that crashes the keyboard or makes it misbehave.
- Exported components that other apps can use in ways they shouldn't.

Not in scope: problems that need a rooted phone or ADB access to the phone, and the behaviour of Google services
the app uses when you turn them on (speech recognition for voice typing, ML Kit for the writing tools).

## How the app protects you

- **No network in the keyboard.** The keyboard service never makes network requests. The only request the app
  makes is the update check and download from GitHub, which you can switch off.
- **Updates are verified.** A downloaded APK must match the SHA-256 published with the release and be signed with
  the same key as the installed app, or it isn't installed.
- **Private fields stay private.** Nothing is learned from password fields or fields that ask for no
  personalised learning, and autocorrect, swipe typing, double-space full stop and smart punctuation are off there.
- **Codes and clips.** OTP codes are kept in memory only, and the activity log shows no digits. Clipboard history
  expires, never keeps codes or copies marked sensitive, and is hidden on the lock screen.
- **Backups.** Restoring a backup only sets known settings of the right type, kept to their allowed range.
- **No backups to the cloud.** Android backup and phone-to-phone transfer are turned off for the app's data.
- **Release builds** refuse to build without the release key, so a debug-signed APK can't be shipped by mistake.
