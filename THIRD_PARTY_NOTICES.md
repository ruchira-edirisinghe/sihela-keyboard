# Third-party notices

සිhela's own code is under the [GNU GPL v3.0](LICENSE). It includes or uses the following, each under its own
licence.

## Data bundled in the app

| What | Where in the app | Source | Licence |
|---|---|---|---|
| Sinhala word frequencies | `assets/si_words.tsv` | [Leipzig Corpora Collection](https://wortschatz.uni-leipzig.de/en/download), Sinhala Wikipedia 2021 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| Sinhala and English word frequencies | `assets/si_words.tsv`, `assets/en_words.tsv` | [FrequencyWords](https://github.com/hermitdave/FrequencyWords) by Hermit Dave (OpenSubtitles 2018) | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| Word pairs for next-word prediction | `assets/si_next.tsv`, `assets/en_next.tsv` | Leipzig Corpora Collection: Sinhala Wikipedia 2021, English web 2018, English news 2023 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| Emoji list and groups | `assets/emoji.txt` | [Unicode emoji data](https://unicode.org/Public/emoji/) | [Unicode License v3](https://www.unicode.org/license.txt) |
| Emoji names and keywords (English) | `assets/emoji_keywords.tsv` | [Unicode CLDR annotations](https://github.com/unicode-org/cldr) (release 46) | [Unicode License v3](https://www.unicode.org/license.txt) |
| Twemoji colour font | `assets/fonts/` | Graphics by Twitter, Inc and other contributors; font build [twemoji-colr](https://github.com/mozilla/twemoji-colr) v0.7.0 by Mozilla | Graphics [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), font build Apache 2.0 |
| Noto Color Emoji font | `assets/fonts/` | [googlefonts/noto-emoji](https://github.com/googlefonts/noto-emoji) by Google | [SIL Open Font License 1.1](https://openfontlicense.org) |
| Noto Sans Sinhala font | `assets/fonts/` | [notofonts/sinhala](https://github.com/notofonts/sinhala) by the Noto Project Authors | [SIL Open Font License 1.1](https://openfontlicense.org) |
| Abhaya Libre font | `assets/fonts/` | [google/fonts](https://github.com/google/fonts/tree/main/ofl/abhayalibre) by Pushpananda Ekanayake and Sol Matas | [SIL Open Font License 1.1](https://openfontlicense.org) |

The word lists were changed (filtered, merged and counted) by [`tools/build_assets.py`](tools/build_assets.py) and
[`tools/build_bigrams.py`](tools/build_bigrams.py). The derived lists keep their sources' licences: the parts from
FrequencyWords are shared under CC BY-SA 4.0. The emoji and font licence texts ship in the app under `assets/licenses/`.

## Libraries

| Library | Licence |
|---|---|
| Kotlin standard library | Apache 2.0 |
| AndroidX Core, Customview, Activity, Autofill | Apache 2.0 |
| Jetpack Compose (UI, Material 3) | Apache 2.0 |
| Google ML Kit GenAI (rewriting, proofreading, summarisation) | [ML Kit Terms of Service](https://developers.google.com/ml-kit/terms) (not open source) |

Test-only: JUnit 4 (EPL 1.0), org.json (Public Domain), Robolectric (MIT), AndroidX Test (Apache 2.0).

## Additional permission for ML Kit

ML Kit isn't open source, so the GPL alone wouldn't let anyone share the app with it. As the copyright holder, the
author adds this permission under section 7 of the GNU GPL v3.0:

> If you modify this program, or any covered work, by linking or combining it with Google ML Kit (or a modified
> version of that library), containing parts covered by the terms of the ML Kit Terms of Service, the licensors of
> this program grant you additional permission to convey the resulting work.

Everything else in the app, and any changes you make to it, stays under the GPL.
