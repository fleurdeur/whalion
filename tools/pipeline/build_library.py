import json
import os
import re
import sqlite3
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import seeds_a, seeds_b, seeds_c, seeds_d, seeds_e, seeds_f
from seeds_a import POOLS

API = "https://en.wikipedia.org/w/api.php"
UA = "WhalionContentBot/1.1 (offline study corpus; contact: local app)"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "assets", "whalion_library.db")

def norm(s):
    s = unicodedata.normalize("NFKD", s)
    s = "".join(c for c in s if not unicodedata.combining(c))
    s = s.lower().replace("&", " and ")
    s = re.sub(r"['\u2019]", "", s)
    s = re.sub(r"[^a-z0-9]+", " ", s)
    s = re.sub(r"\s+", " ", s).strip()
    if s.startswith("the "):
        s = s[4:]
    return s

def clean(s, max_len=620):
    s = re.sub(r"<[^>]+>", " ", s or "")
    s = s.replace("&quot;", '"').replace("&amp;", "&").replace("&#39;", "'").replace("&nbsp;", " ")
    s = re.sub(r"\s+", " ", s).strip()
    if len(s) > max_len:
        s = s[:max_len].rsplit(" ", 1)[0].rstrip(",;:") + "…"
    return s

def request(params):
    url = API + "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "application/json"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(req, timeout=25) as response:
                return json.loads(response.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            if exc.code == 429:
                wait = exc.headers.get("Retry-After")
                time.sleep(float(wait) if wait and wait.isdigit() else 8 * (attempt + 1))
            else:
                time.sleep(2 * (attempt + 1))
        except Exception:
            time.sleep(2 * (attempt + 1))
    print("batch failed after retries", file=sys.stderr)
    return None
    return None

entries = {}
for key, meta in POOLS.items():
    genre = meta.get("genre", key)
    sub = meta.get("sub", meta.get("label", key))
    label = meta.get("label", key.replace("_", " ").title())
    desc = ("A collection of " + meta.get("noun", "answers") + " studied in Whalion.")
    for raw in meta.get("items", []):
        title = re.sub(r"\s+", " ", str(raw)).strip()
        if not title:
            continue
        n = norm(title)
        if not n:
            continue
        if n not in entries:
            entries[n] = {"title": title, "genre": genre, "sub": sub, "pools": []}
        if label not in entries[n]["pools"]:
            entries[n]["pools"].append(label)

print("unique items:", len(entries))
titles = sorted({e["title"] for e in entries.values()}, key=str.lower)
extracts = {}
missing = []
for i in range(0, len(titles), 50):
    batch = titles[i:i+50]
    data = request({
        "action": "query",
        "prop": "extracts",
        "exintro": 1,
        "explaintext": 1,
        "exsentences": 4,
        "format": "json",
        "formatversion": 2,
        "redirects": 1,
        "titles": "|".join(batch),
    })
    pages = (((data or {}).get("query") or {}).get("pages") or [])
    returned = {}
    for page in pages:
        if page.get("missing") is not None:
            continue
        title = page.get("title") or ""
        text = clean(page.get("extract") or "")
        if text:
            returned[norm(title)] = (title, text)
    for title in batch:
        n = norm(title)
        if n in returned:
            real_title, text = returned[n]
            extracts[n] = (real_title, text)
        elif n in extracts:
            pass
        else:
            missing.append(title)
    print("fetch", min(i + 50, len(titles)), "/", len(titles), "found", len(extracts), "missing", len(missing), flush=True)
    time.sleep(1.05)

# A second, narrower pass by search catches items whose title differs slightly.
for idx, title in enumerate(list(missing)[:80]):
    data = request({
        "action": "query",
        "generator": "search",
        "gsrsearch": title,
        "gsrlimit": 1,
        "prop": "extracts",
        "exintro": 1,
        "explaintext": 1,
        "exsentences": 3,
        "format": "json",
        "formatversion": 2,
        "redirects": 1,
    })
    pages = (((data or {}).get("query") or {}).get("pages") or [])
    for page in pages:
        text = clean(page.get("extract") or "")
        if text and norm(page.get("title") or "") == norm(title):
            extracts[norm(title)] = (page.get("title"), text)
            break
    if idx % 100 == 0:
        print("retry", idx, "/", len(missing), "found", len(extracts), flush=True)
    time.sleep(1.05)

print("resolved:", len(extracts), "of", len(entries))

rows = []
for n, entry in entries.items():
    found = extracts.get(n)
    if found:
        real_title, text = found
        source = "WIKIPEDIA"
    else:
        real_title = entry["title"]
        text = ("A " + entry["sub"].lower() + " entry in the " + entry["genre"].replace("_", " ") +
                " region of Whalion. It belongs to the " + entry["sub"] + " study pool" +
                (" (" + " · ".join(entry["pools"][:3]) + ")" if entry["pools"] else "") +
                ". Bundled offline for research; no Wikipedia summary was available at build time.")
        source = "DEEP LIBRARY"
    url = "https://en.wikipedia.org/wiki/" + urllib.parse.quote(real_title.replace(" ", "_"), safe="()_,!~*'")
    rows.append((real_title, n, text, url, source, entry["genre"], entry["sub"]))

# Regional field-guide pages, useful even when a specific item is obscure.
for key, meta in POOLS.items():
    label = meta.get("label", key.replace("_", " ").title())
    genre = meta.get("genre", key)
    sub = meta.get("sub", label)
    desc = ("A collection of " + meta.get("noun", "answers") + " studied in Whalion.").strip()
    examples = ", ".join(list(dict.fromkeys(meta.get("items", [])))[:18])
    body = clean((desc + " " if desc else "") + "A Whalion study region holding " + str(len(meta.get("items", []))) +
                 " indexed answers. Examples: " + examples + ".", 900)
    n = norm("region " + label)
    rows.append(("Region · " + label, n, body, "https://en.wikipedia.org/w/index.php?search=" +
                 urllib.parse.quote(label), "DEEP LIBRARY", genre, sub))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
if os.path.exists(OUT):
    os.remove(OUT)
db = sqlite3.connect(OUT)
db.execute("PRAGMA journal_mode=OFF")
db.execute("PRAGMA synchronous=OFF")
db.execute("CREATE TABLE articles (id INTEGER PRIMARY KEY, title TEXT NOT NULL, norm_title TEXT NOT NULL UNIQUE, summary TEXT NOT NULL, url TEXT NOT NULL, source TEXT NOT NULL, genre TEXT, subgenre TEXT)")
db.execute("CREATE VIRTUAL TABLE articles_fts USING fts5(title, summary, content='articles', content_rowid='id', tokenize='porter unicode61')")
db.executemany("INSERT OR IGNORE INTO articles (title, norm_title, summary, url, source, genre, subgenre) VALUES (?,?,?,?,?,?,?)", rows)
db.execute("INSERT INTO articles_fts(articles_fts) VALUES('rebuild')")
db.commit()
db.execute("VACUUM")
db.close()
print("database:", OUT, os.path.getsize(OUT), "bytes", len(rows), "articles")