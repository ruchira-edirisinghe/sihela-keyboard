# Contributing

Thanks for helping make සිhela better. Bug reports, Singlish spellings that come out wrong, and code are all welcome.

## Reporting a bug

Open an [issue](../../issues/new/choose) with:

- the version (Settings → Updates and about), the phone and the Android version,
- what you typed or did, what you expected and what happened,
- a screenshot or screen recording if it helps. **Leave out anything private:** codes, passwords, messages.

Security problems go through private reporting instead: see [SECURITY.md](SECURITY.md).

## Wrong Singlish or a missing word

Say what you typed, what came out and what you expected (in Sinhala script). For a missing word, a sentence it is
used in helps.

## Code

1. Fork the repository and make a branch from `master`.
2. Build and test (see [Build from source](README.md#build-from-source)):

   ```sh
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:lintRelease
   ```

   Add tests for transliteration, suggestion or OTP changes.
3. Keep one logical change per commit, with a message that says what changed and why.
4. Open a pull request against `master`. Say how you tested it, on which phone if you could.

`master` is protected: changes go in through pull requests that pass review.

### Ground rules

- The keyboard service must never make network requests.
- Nothing may be learned or remembered from password fields or fields that ask for no personalised learning.
- New permissions need a clear reason in the pull request and in [PRIVACY.md](PRIVACY.md).
- Keep `targetSdk` at 36 (see the README).

## Licence

By contributing you agree that your contribution is licensed under the [GNU GPL v3.0](LICENSE), with the
[ML Kit permission](THIRD_PARTY_NOTICES.md#additional-permission-for-ml-kit).

Everyone taking part follows the [code of conduct](CODE_OF_CONDUCT.md).
