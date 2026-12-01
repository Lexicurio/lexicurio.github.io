"""Builds Lexicurio/Resources/words.json.

Synonym sources (both free for commercial use):
  * WordNet 3.0 (Princeton) via nltk: synsets, similar-to, also-see, verb hyponyms.
  * Moby Thesaurus II (Grady Ward, public domain): https://github.com/words/moby
Each accepted synonym carries a wordfreq Zipf score that sets its points.

Usage: python3 tools/build_words.py path/to/moby/words.txt
"""
import json, re, sys
from nltk.corpus import wordnet as wn
from wordfreq import zipf_frequency as z

OUT = 'Lexicurio/Resources/words.json'
HEADWORDS = [(e['w'], e['pos']) for e in json.load(open(OUT))]
BAD = set("""fucker twat ass jackass cock prick dick bastard bitch shit crap piss tit tits cunt wanker bugger
arse damn hell nigger nigga fag faggot whore slut screw bang hump balls nuts sod pussy retard retarded spastic
cripple gay homo queer dyke tranny wop kike spic chink gook coon darky jap paki negro""".split())
WNPOS = {'a': (wn.ADJ, wn.ADJ_SAT), 'v': (wn.VERB,), 'n': (wn.NOUN,)}

def ok_word(w, head):
    return (re.fullmatch(r"[a-z]+", w) and w != head and w not in BAD
            and not w.startswith(head[:max(4, len(head) - 1)]))

def wordnet_syns(head, pos):
    syns = [s for p in WNPOS[pos] for s in wn.synsets(head, pos=p)]
    out = set()
    for i, s in enumerate(syns[:10]):
        groups = [s]
        if pos == 'a': groups += s.similar_tos() + s.also_sees()
        elif pos == 'v' and i < 3: groups += s.hyponyms()
        for g in groups:
            out.update(l.lower() for l in g.lemma_names() if l == l.lower())
    return out

def pos_fits(w, pos):
    """Keep a Moby word only if WordNet knows it in the headword's part of speech
    (Moby mixes senses), or WordNet doesn't know it at all."""
    sets = wn.synsets(w)
    if not sets: return True
    return any(s.pos() in WNPOS[pos] for s in sets)

moby = {}
for line in open(sys.argv[1], encoding='latin-1'):
    parts = line.rstrip('\n').split(',')
    moby[parts[0].lower()] = parts[1:]
moby_sets = {k: {x.strip().lower() for x in v} for k, v in moby.items()}

out = []
for head, pos in HEADWORDS:
    cand = {w for w in wordnet_syns(head, pos) if ok_word(w, head)}
    for w in moby.get(head, []):
        w = w.strip().lower()
        # Moby lists every sense loosely; keep a word only when its own entry lists the
        # headword back (a two-way link), which drops most far-fetched associations.
        if ok_word(w, head) and pos_fits(w, pos) and head in moby_sets.get(w, ()): cand.add(w)
    syn = {}
    for w in cand:
        f = z(w, 'en')
        if f >= 1.0: syn[w] = round(f, 2)
    out.append({'w': head, 'pos': pos, 'syn': dict(sorted(syn.items(), key=lambda kv: -kv[1]))})
    print(f"{head:10} {len(syn)}")

json.dump(out, open(OUT, 'w'), separators=(',', ':'))
print('headwords', len(out), 'synonyms', sum(len(e['syn']) for e in out))
