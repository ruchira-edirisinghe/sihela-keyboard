"""Builds app/src/main/assets/emoji_keywords.tsv for emoji search and emoji suggestions.

Sources:
  English keywords  CLDR annotations  https://raw.githubusercontent.com/unicode-org/cldr/release-46/common/annotations/en.xml
  Sinhala/Singlish  tools/emoji_si.tsv (written by hand)

Usage:  python tools/build_emoji_keywords.py tools/dl/en.xml
Output lines: emoji<TAB>name|keyword|...<TAB>curated|words  (only emoji in emoji.txt).
The third column holds the hand-written Sinhala/Singlish words (and English ones such as love),
which win over the CLDR keywords when several emoji share a word.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "app", "src", "main", "assets")


def strip_fe0f(s):
    return s.replace("️", "")


def main(cldr_path):
    known = {}
    with open(os.path.join(ASSETS, "emoji.txt"), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line or line.startswith("@"):
                continue
            base = line.split("\t")[0]
            known[strip_fe0f(base)] = base
    words = {}
    curated = {}
    root = ET.parse(cldr_path).getroot()
    for a in root.iter("annotation"):
        cp = a.get("cp")
        base = known.get(strip_fe0f(cp))
        if base is None:
            continue
        entry = words.setdefault(base, [])
        if a.get("type") == "tts":
            entry.insert(0, a.text.strip().lower())
        else:
            entry.extend(w.strip().lower() for w in a.text.split("|"))
    with open(os.path.join(HERE, "emoji_si.tsv"), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            emoji, kws = line.split("\t")
            base = known.get(strip_fe0f(emoji))
            if base is None:
                print("not in emoji.txt:", emoji, file=sys.stderr)
                continue
            curated.setdefault(base, []).extend(w.strip().lower() for w in kws.split("|"))
    out = os.path.join(ASSETS, "emoji_keywords.tsv")
    n = 0
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        def clean(ws):
            out = []
            for w in ws:
                w = re.sub(r"\s+", " ", w)
                if w and w not in out and "\t" not in w and "|" not in w:
                    out.append(w)
            return out
        for base in known.values():
            kws = clean(words.get(base, []))
            cur = clean(curated.get(base, []))
            if kws or cur:
                f.write(base + "\t" + "|".join(kws) + "\t" + "|".join(cur) + "\n")
                n += 1
    print(f"emoji_keywords.tsv: {n} emoji")


if __name__ == "__main__":
    main(sys.argv[1])
