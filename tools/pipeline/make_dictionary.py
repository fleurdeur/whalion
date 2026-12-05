import os
words = []
seen = set()
src = os.path.join(os.path.dirname(__file__), "..", "..", "build", "words_raw.txt")
out = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "dictionary.txt")
for line in open(src, encoding="utf-8"):
    w = line.strip().lower()
    if not w.isalpha() or len(w) < 3 or len(w) > 14:
        continue
    if w in seen:
        continue
    seen.add(w)
    words.append(w)
with open(out, "w", encoding="utf-8") as f:
    f.write("\n".join(words))
print(len(words))
