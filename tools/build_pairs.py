import sys, re, collections
# Build app/src/main/assets/pairs_en.txt from Tatoeba eng_sentences.tsv:
#   python3 tools/build_pairs.py eng_sentences.tsv app/src/main/assets/words_en.txt app/src/main/assets/pairs_en.txt 6000 3
corpus, words_path, out_path, n_prev, n_next = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5])
vocab = {l.split(' ')[0] for l in open(words_path, encoding='utf-8')}
# Tatoeba's stock characters would dominate every prediction.
names = {"tom", "mary", "tom's", "mary's", "john", "jim", "ken", "muiriel", "sami", "layla", "boston", "australia"}
tok = re.compile(r"[a-z']+|[.,!?;:]")
ok = lambda w: (w in vocab or "'" in w) and w not in names and not w.startswith("'") and not w.endswith("'")
pairs = collections.defaultdict(collections.Counter)
for line in open(corpus, encoding='utf-8'):
    parts = line.rstrip('\n').split('\t')
    if len(parts) < 3: continue
    prev = "^"
    for t in tok.findall(parts[2].lower().replace("’", "'")):
        if t in ".!?": prev = "^"; continue
        if t in ",;:": prev = None; continue
        if not ok(t): prev = None; continue
        if prev is not None: pairs[prev][t] += 1
        prev = t
ranked = sorted(pairs.items(), key=lambda kv: -sum(kv[1].values()))[:n_prev]
with open(out_path, 'w', encoding='utf-8') as f:
    for p, c in ranked:
        f.write(p + "\t" + ",".join(f"{w}:{n}" for w, n in c.most_common(n_next)) + "\n")
