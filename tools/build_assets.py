"""Builds the keyboard's word lists and emoji table into app/src/main/assets.

Sources (download into tools/dl/, which is git-ignored):
  Sinhala Wikipedia words  https://downloads.wortschatz-leipzig.de/corpora/sin_wikipedia_2021_100K.tar.gz
                           (extract; use the *-words.txt file)          Leipzig Corpora Collection, CC BY
  Sinhala subtitle words   https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/si/si_full.txt
  English subtitle words   https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_50k.txt
                           FrequencyWords (OpenSubtitles 2018), CC BY-SA 4.0
  Emoji list               https://unicode.org/Public/emoji/latest/emoji-test.txt

Usage:
  py -I tools/build_assets.py --si-wiki <words.txt> --si-sub <si_full.txt> --en <en_50k.txt> \
      --emoji <emoji-test.txt> --out app/src/main/assets

Outputs:
  si_words.tsv   word<TAB>weight, most frequent first (subtitle words weighted up: they are
                 the colloquial words people type in chats)
  en_words.tsv   word<TAB>count
  emoji.txt      "@Group" lines, then one emoji per line, skin-tone variants after a TAB; groups and
                 order as WhatsApp's emoji keyboard (see emoji_order.py)
"""
import argparse
import collections
import os
import re

SINHALA_WORD = re.compile("^[඀-෿‍]+$")
SINHALA_LETTER = re.compile("[අ-ෆ]")
ENGLISH_WORD = re.compile("^[a-z][a-z']*$")
HAL = "්"
ZWJ = "‍"


def normalise_conjuncts(word):
    """Use the same yansaya/rakaransaya form the keyboard produces (HAL + ZWJ + ය/ර).

    Stray joiners are dropped first: older text writes ප‍්‍රධාන or ලක්‍ෂණ, which look like
    ප්‍රධාන and ලක්ෂණ but are different strings, so they'd show as duplicate suggestions.
    """
    word = word.replace(ZWJ, "")
    out = []
    for i, ch in enumerate(word):
        out.append(ch)
        if ch == HAL and i + 1 < len(word) and word[i + 1] in "යර" and i >= 1:
            prev, nxt = word[i - 1], word[i + 1]
            if (nxt == "ය" and prev not in "යර") or (nxt == "ර" and prev != "ර"):
                out.append(ZWJ)
    return "".join(out)


def read_counts(path, word_col, count_col, sep):
    counts = collections.Counter()
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            parts = line.rstrip("\n").split(sep)
            if len(parts) <= max(word_col, count_col):
                continue
            try:
                counts[parts[word_col].strip()] += int(parts[count_col])
            except ValueError:
                pass
    return counts


def sinhala_counts(counts):
    out = collections.Counter()
    for word, n in counts.items():
        if n < 2 or not SINHALA_WORD.match(word) or not SINHALA_LETTER.search(word):
            continue
        out[normalise_conjuncts(word)] += n
    return out


def build_sinhala(wiki_path, sub_path, out_path, limit=80000):
    wiki = sinhala_counts(read_counts(wiki_path, 1, 2, "\t"))
    sub = sinhala_counts(read_counts(sub_path, 0, 1, " "))
    wiki_total = sum(wiki.values()) or 1
    sub_total = sum(sub.values()) or 1
    merged = collections.Counter()
    for w, n in wiki.items():
        merged[w] += n / wiki_total * 1e6
    for w, n in sub.items():
        merged[w] += n / sub_total * 1e6 * 1.5
    rows = merged.most_common(limit)
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        for w, weight in rows:
            f.write(f"{w}\t{max(1, round(weight * 10))}\n")
    print(f"si_words.tsv: {len(rows)} words")


def build_english(en_path, out_path, limit=40000):
    counts = read_counts(en_path, 0, 1, " ")
    rows = [(w, n) for w, n in counts.most_common()
            if ENGLISH_WORD.match(w) and (len(w) > 1 or w in ("a", "i"))][:limit]
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        for w, n in rows:
            f.write(f"{w}\t{n}\n")
    print(f"en_words.tsv: {len(rows)} words")


SKIN = re.compile(r": .*skin tone")


def read_emoji_test(test_path):
    """emoji-test.txt as (group, subgroup, name, emoji, skin-tone variants), in Unicode's order."""
    items = collections.OrderedDict()
    group = subgroup = None
    with open(test_path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("# group:"):
                group = line.split(":", 1)[1].strip()
                continue
            if line.startswith("# subgroup:"):
                subgroup = line.split(":", 1)[1].strip()
                continue
            if group in (None, "Component") or not line.strip() or line.startswith("#"):
                continue
            m = re.match(r"^[0-9A-F ]+;\s*fully-qualified\s*#\s*(\S+)\s+E[\d.]+\s+(.*)$", line.strip())
            if not m:
                continue
            emoji, name = m.group(1), m.group(2)
            if SKIN.search(name):
                base = name.split(":", 1)[0]
                if base in items:
                    items[base][4].append(emoji)
                continue
            items[name] = (group, subgroup, name, emoji, [])
    return list(items.values())


def emoji_layout(entries):
    """Orders the emoji into the groups of tools/emoji_order.py (WhatsApp's). Fails loudly on a typo."""
    import sys
    import unicodedata
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))  # py -I leaves the script's folder out
    import emoji_order as order

    def norm(e):
        return e.replace("\ufe0f", "")

    by_form = {norm(e[3]): e for e in entries}
    longest = max(len(k) for k in by_form)

    def split(text):
        out, i, t = [], 0, norm(text)
        while i < len(t):
            for n in range(min(longest, len(t) - i), 0, -1):
                e = by_form.get(t[i:i + n])
                if e:
                    out.append(e)
                    i += n
                    break
            else:
                raise ValueError(f"emoji_order.py: not an emoji in emoji-test.txt: {t[i:i + 8]!r}")
        return out

    claimed = set()
    for _, pieces in order.LAYOUT:
        for piece in pieces:
            if piece.startswith("sg:") or piece == "flags-by-name":
                continue
            for e in split(piece):
                if e[2] in claimed:
                    raise ValueError(f"emoji_order.py: listed twice: {e[3]} ({e[2]})")
                claimed.add(e[2])

    def flag_key(e):
        name = e[2].split(":", 1)[1].strip()
        name = unicodedata.normalize("NFKD", name)
        return "".join(c for c in name if not unicodedata.combining(c)).casefold()

    placed, groups = set(), collections.OrderedDict()
    for title, pieces in order.LAYOUT:
        out = groups[title] = []
        for piece in pieces:
            if piece.startswith("sg:"):
                pick = [e for e in entries if e[1] == piece[3:] and e[2] not in claimed]
            elif piece == "flags-by-name":
                pick = sorted((e for e in entries if e[1] in ("country-flag", "subdivision-flag") and e[2] not in claimed),
                              key=flag_key)
            else:
                pick = split(piece)
            for e in pick:
                if e[2] not in placed:
                    placed.add(e[2])
                    out.append(e)
    left = [e for e in entries if e[2] not in placed]
    for e in left:
        groups[order.FALLBACK[e[0]]].append(e)
    if left:
        print("emoji not in emoji_order.py, put at the end of their group:", " ".join(e[3] for e in left))
    return groups


def build_emoji(test_path, out_path):
    groups = emoji_layout(read_emoji_test(test_path))
    total = 0
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        for group, items in groups.items():
            f.write(f"@{group}\n")
            for _, _, _, emoji, variants in items:
                f.write(emoji + ("\t" + " ".join(variants) if variants else "") + "\n")
                total += 1
    print(f"emoji.txt: {total} emoji in {len(groups)} groups")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--si-wiki", required=True)
    p.add_argument("--si-sub", required=True)
    p.add_argument("--en", required=True)
    p.add_argument("--emoji", required=True)
    p.add_argument("--out", required=True)
    a = p.parse_args()
    os.makedirs(a.out, exist_ok=True)
    build_sinhala(a.si_wiki, a.si_sub, os.path.join(a.out, "si_words.tsv"))
    build_english(a.en, os.path.join(a.out, "en_words.tsv"))
    build_emoji(a.emoji, os.path.join(a.out, "emoji.txt"))


if __name__ == "__main__":
    main()
