"""Builds the next-word prediction tables into app/src/main/assets.

Sources (download into tools/dl/, which is git-ignored), Leipzig Corpora Collection, CC BY:
  Sinhala  https://downloads.wortschatz-leipzig.de/corpora/sin_wikipedia_2021_100K.tar.gz
  English  https://downloads.wortschatz-leipzig.de/corpora/eng-com_web-public_2018_100K.tar.gz
           https://downloads.wortschatz-leipzig.de/corpora/eng_news_2023_100K.tar.gz
  (extract; use the *-sentences.txt files)

Usage:
  py -I tools/build_bigrams.py --si <si-sentences.txt> --en <en-sentences.txt> [--en ...] \
      --assets app/src/main/assets

Outputs:
  si_next.tsv, en_next.tsv   prev<TAB>next1<TAB>next2<TAB>next3, most likely first. Only words that
                             are in si_words.tsv / en_words.tsv, pairs seen at least twice, and
                             only the most common previous words, so the files stay small.
"""
import argparse
import collections
import os
import re

HAL = "්"
ZWJ = "‍"
SI_TOKEN = re.compile(r"[඀-෿‍]+|[^\s඀-෿‍]+|\s+")
EN_TOKEN = re.compile(r"[a-z']+|[^\sa-z']+|\s+")


def normalise_conjuncts(word):
    """Same yansaya/rakaransaya form as the keyboard and build_assets.py (HAL + ZWJ + ය/ර)."""
    word = word.replace(ZWJ, "")
    out = []
    for i, ch in enumerate(word):
        out.append(ch)
        if ch == HAL and i + 1 < len(word) and word[i + 1] in "යර" and i >= 1:
            prev, nxt = word[i - 1], word[i + 1]
            if (nxt == "ය" and prev not in "යර") or (nxt == "ර" and prev != "ර"):
                out.append(ZWJ)
    return "".join(out)


def vocab(path):
    with open(path, encoding="utf-8") as f:
        return {line.split("\t", 1)[0] for line in f if "\t" in line}


def sentences(path):
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t", 1)
            yield parts[-1]


def pairs(text, token_re, is_word, norm):
    """Adjacent word pairs separated only by spaces (never across punctuation)."""
    prev = None
    gap_ok = False
    for m in token_re.finditer(text):
        tok = m.group(0)
        if tok.isspace():
            gap_ok = prev is not None
            continue
        if is_word(tok):
            w = norm(tok)
            if prev is not None and gap_ok:
                yield prev, w
            prev, gap_ok = w, False
        else:
            prev, gap_ok = None, False


def build(paths, token_re, is_word, norm, words, max_prev, per_prev):
    counts = collections.defaultdict(collections.Counter)
    prev_freq = collections.Counter()
    for path in paths:
        for s in sentences(path):
            for a, b in pairs(norm_case(s, token_re), token_re, is_word, norm):
                if a in words and b in words:
                    counts[a][b] += 1
                    prev_freq[a] += 1
    rows = []
    for prev, _ in prev_freq.most_common(max_prev):
        best = [w for w, n in counts[prev].most_common(per_prev) if n >= 2]
        if best:
            rows.append((prev, best))
    return rows


def norm_case(s, token_re):
    return s.lower() if token_re is EN_TOKEN else s


def write(rows, path):
    rows.sort()
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        for prev, nxt in rows:
            f.write(prev + "\t" + "\t".join(nxt) + "\n")
    print(path, len(rows), "rows", os.path.getsize(path) // 1024, "KB")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--si", action="append", default=[])
    ap.add_argument("--en", action="append", default=[])
    ap.add_argument("--assets", required=True)
    ap.add_argument("--max-prev", type=int, default=12000)
    ap.add_argument("--per-prev", type=int, default=3)
    a = ap.parse_args()

    if a.si:
        si_words = vocab(os.path.join(a.assets, "si_words.tsv"))
        rows = build(a.si, SI_TOKEN, lambda t: "඀" <= t[0] <= "෿", normalise_conjuncts,
                     si_words, a.max_prev, a.per_prev)
        write(rows, os.path.join(a.assets, "si_next.tsv"))
    if a.en:
        en_words = vocab(os.path.join(a.assets, "en_words.tsv"))
        rows = build(a.en, EN_TOKEN, lambda t: t[0].isalpha(), lambda t: t.strip("'"),
                     en_words, a.max_prev, a.per_prev)
        write(rows, os.path.join(a.assets, "en_next.tsv"))


if __name__ == "__main__":
    main()
