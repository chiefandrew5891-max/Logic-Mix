#!/usr/bin/env python3
"""Stage 4D: extends assets/wordlogic/dict/en.dict with common English words (3..6 letters) from SCOWL size 50.

Source: SCOWL 2020.12.07 as packaged by Debian `wamerican-small` (/usr/share/dict/american-english-small).
Licence: SCOWL's permissive notice (copy, modify, distribute and sell for any purpose; keep the notice).
Filters: lowercase a-z only (no proper nouns, contractions or accents), length 3..6, not profane, not already present.
Safety rule: a word is dropped when it would shorten the minimal route of any shipped English ladder, so every
`minSteps` stays exactly minimal.
Usage: expand_en_ladder_dict.py <scowl-file> <en.dict> <wlad-en.json>
"""
import json, re, sys
from collections import deque
from better_profanity import profanity

OWN_BLOCK = set("""sex sexy sexes rape raped rapes rapist nazi nazis negro negros anal anus penis porn whore whores slut sluts
bitch bitchy crap damn damned hell tit tits boob boobs nude nudes nudity naked fag fags dyke kike spic wop gook chink
pimp pimps hooker hookers semen sperm vulva orgy orgies lust lusts lusty bastard bastards cum cums piss pissed""".split())


def main(scowl, dictf, packf):
    profanity.load_censor_words()
    bad = {str(x) for x in profanity.CENSOR_WORDSET} | OWN_BLOCK
    lines = open(dictf, encoding="utf8").read().split("\n")
    header = [l for l in lines if l.startswith("#")]
    rows = [l for l in lines if l and not l.startswith("#")]
    have = {l.split("\t")[0] for l in rows}
    excluded = {l.split("\t")[0] for l in rows if l.split("\t")[5:6] == ["x"]}
    cand = sorted({w.strip() for w in open(scowl, encoding="utf8")
                   if re.fullmatch(r"[a-z]{3,6}", w.strip()) and w.strip() not in have
                   and w.strip() not in bad and not profanity.contains_profanity(w.strip())})
    pack = json.load(open(packf, encoding="utf8"))["puzzles"]
    ladders = [(p["data"]["start"], p["data"]["end"], p["data"]["minSteps"]) for p in pack]
    base = {w for w in have if w not in excluded}
    added = set(cand)

    def path(words, a, b):
        prev = {a: None}
        q = deque([a])
        while q:
            cur = q.popleft()
            if cur == b:
                break
            for i in range(len(cur)):
                for c in "abcdefghijklmnopqrstuvwxyz":
                    n = cur[:i] + c + cur[i + 1:]
                    if n != cur and n in words and n not in prev:
                        prev[n] = cur
                        q.append(n)
        if b not in prev:
            return None
        out = []
        x = b
        while x:
            out.append(x)
            x = prev[x]
        return out[::-1]

    rounds = 0
    while True:
        rounds += 1
        dropped = False
        words = base | added
        for a, b, m in ladders:
            p = path(words, a, b)
            assert p is not None, (a, b)
            if len(p) - 1 < m:
                culprits = [w for w in p[1:-1] if w in added]
                assert culprits, (a, b, p)
                added.difference_update(culprits)
                dropped = True
        if not dropped:
            break
    for a, b, m in ladders:
        assert len(path(base | added, a, b)) - 1 == m
    out_header = ["#source\takynex-original+SCOWL-2020.12.07\tMIT\tcatalog-1+scowl-50" if h.startswith("#source") else h
                  for h in header]
    body = rows + [f"{w}\t4\t\t\t\t" for w in sorted(added)]
    body.sort(key=lambda l: l.split("\t")[0])
    open(dictf, "w", encoding="utf8").write("\n".join(out_header + body) + "\n")
    print(f"candidates {len(cand)}, added {len(added)}, dropped {len(cand) - len(added)}, rounds {rounds}, total {len(body)}")


if __name__ == "__main__":
    main(*sys.argv[1:4])
