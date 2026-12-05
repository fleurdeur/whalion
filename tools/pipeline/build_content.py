#!/usr/bin/env python3
"""Whalion static content pipeline.

Compiles the seed pools into the signed, indexed, encrypted content database that
ships in app/src/main/assets. Rarity is decided here, never at runtime.

Stages:
  1. prompt synthesis (base, letter, ending, double-letter, subset, lateral)
  2. multi-signal commonness ranking
  3. tier assignment against the audited anchors (top 5 / next 20 / next 100)
  4. loophole traps and human-audited One in a Whalion gems
  5. per-prompt salting + hashing of valid answers, AES-GCM sealing of reveal text
  6. deterministic daily schedule and manifest signing
"""
import base64
import hashlib
import hmac
import json
import os
import random
import re
import sqlite3
import unicodedata
from datetime import date

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

# Import order matters only in that every module mutates the shared POOLS dict.
import seeds_a, seeds_b, seeds_c, seeds_d, seeds_e, seeds_f  # noqa: F401
from seeds_a import POOLS
from custom import CUSTOM_PROMPTS, TRAPS, GEMS
from creatures import CREATURES
from genres import GENRES, GENRE_BY_ID

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets")
KEY_PATH = os.path.join(HERE, "content.key")
BUILD_DIR = os.path.join(ROOT, "build", "content")
LAUNCH = date(2024, 6, 1)
SCHEDULE_DAYS = 2555
CONTENT_VERSION = 2
TODAY = date.today()

os.makedirs(OUT_DIR, exist_ok=True)
os.makedirs(BUILD_DIR, exist_ok=True)


def load_key():
    if not os.path.exists(KEY_PATH):
        key = os.urandom(32)
        with open(KEY_PATH, "wb") as f:
            f.write(key)
        try:
            os.chmod(KEY_PATH, 0o600)
        except OSError:
            pass
    with open(KEY_PATH, "rb") as f:
        return f.read()


MASTER = load_key()


def hkdf(key, info, length=32):
    prk = hmac.new(b"whalion-hkdf-salt", key, hashlib.sha256).digest()
    out, t, i = b"", b"", 1
    while len(out) < length:
        t = hmac.new(prk, t + info + bytes([i]), hashlib.sha256).digest()
        out += t
        i += 1
    return out[:length]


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


ANSWER_SALT = os.urandom(16)
ANSWER_SALT_B64 = base64.b64encode(ANSWER_SALT).decode()


def answer_hash(prompt_id, text):
    return hashlib.sha256(ANSWER_SALT + b"|" + prompt_id.encode() + b"|" + norm(text).encode()).digest()


ALIASES = {
    "United States": ["USA", "U.S.A.", "US", "America", "United States of America", "United States"],
    "United Kingdom": ["UK", "U.K.", "Britain", "Great Britain", "England", "United Kingdom"],
    "United Arab Emirates": ["UAE", "U.A.E.", "Emirates"],
    "Democratic Republic of the Congo": ["DRC", "D.R.C.", "Congo-Kinshasa", "Congo"],
    "Republic of the Congo": ["Congo-Brazzaville"],
    "South Korea": ["Korea", "Republic of Korea"],
    "North Korea": ["DPRK", "D.P.R.K."],
    "Czechia": ["Czech Republic"],
    "Turkey": ["Turkiye", "Türkiye"],
    "Myanmar": ["Burma"],
    "Ivory Coast": ["Cote d'Ivoire", "Côte d'Ivoire"],
    "Cape Verde": ["Cabo Verde"],
    "East Timor": ["Timor-Leste"],
    "Eswatini": ["Swaziland"],
    "Netherlands": ["Holland", "The Netherlands"],
    "North Macedonia": ["Macedonia"],
    "Vatican City": ["Vatican", "Holy See"],
    "New York City": ["NYC", "N.Y.C.", "New York"],
    "Los Angeles": ["LA", "L.A."],
    "San Francisco": ["SF", "S.F."],
    "Philadelphia": ["Philly"],
    "Las Vegas": ["Vegas"],
    "New Orleans": ["NOLA"],
    "Washington, D.C.": ["Washington DC", "Washington D.C.", "D.C.", "DC"],
    "Sao Paulo": ["São Paulo"],
    "Sao Tome and Principe": ["São Tomé and Príncipe"],
    "The Beatles": ["Beatles"],
    "The Rolling Stones": ["Rolling Stones"],
    "The Who": ["Who"],
    "The Doors": ["Doors"],
    "The Eagles": ["Eagles"],
    "The Beach Boys": ["Beach Boys"],
    "The Clash": ["Clash"],
    "The Police": ["Police"],
    "The Cure": ["Cure"],
    "The Smiths": ["Smiths"],
    "The Offspring": ["Offspring"],
    "The Killers": ["Killers"],
    "The Strokes": ["Strokes"],
    "The White Stripes": ["White Stripes"],
    "The Black Keys": ["Black Keys"],
    "The Velvet Underground": ["Velvet Underground"],
    "The Grateful Dead": ["Grateful Dead"],
    "The Simpsons": ["Simpsons"],
    "The Office": ["Office"],
    "The Wire": ["Wire"],
    "The Sopranos": ["Sopranos"],
    "The Crown": ["Crown"],
    "The Boys": ["Boys"],
    "The Mandalorian": ["Mandalorian"],
    "The Last of Us": ["Last of Us"],
    "The Witcher": ["Witcher"],
    "The Lord of the Rings": ["Lord of the Rings", "LOTR"],
    "The Hobbit": ["Hobbit"],
    "The Godfather": ["Godfather"],
    "The Matrix": ["Matrix"],
    "The Terminator": ["Terminator"],
    "The Shining": ["Shining"],
    "The Sixth Sense": ["Sixth Sense"],
    "The Big Lebowski": ["Big Lebowski"],
    "The Shawshank Redemption": ["Shawshank Redemption", "Shawshank"],
    "The Silence of the Lambs": ["Silence of the Lambs"],
    "The Wizard of Oz": ["Wizard of Oz"],
    "The Lion King": ["Lion King"],
    "The Little Prince": ["Little Prince"],
    "The Great Gatsby": ["Great Gatsby"],
    "The Catcher in the Rye": ["Catcher in the Rye"],
    "The Lord of the Flies": ["Lord of the Flies"],
    "The Book Thief": ["Book Thief"],
    "The Kite Runner": ["Kite Runner"],
    "The Alchemist": ["Alchemist"],
    "The Old Man and the Sea": ["Old Man and the Sea"],
    "The Count of Monte Cristo": ["Count of Monte Cristo"],
    "The Three Musketeers": ["Three Musketeers"],
    "The Hunchback of Notre-Dame": ["Hunchback of Notre Dame", "Hunchback of Notre-Dame"],
    "The Brothers Karamazov": ["Brothers Karamazov"],
    "The Master and Margarita": ["Master and Margarita"],
    "The Name of the Rose": ["Name of the Rose"],
    "The Handmaid's Tale": ["Handmaid's Tale"],
    "The Road": ["Road"],
    "The Martian": ["Martian"],
    "Mr. Mime": ["Mr Mime", "Mime"],
    "Farfetch'd": ["Farfetchd", "Farfetched"],
    "Porygon-Z": ["Porygon Z", "PorygonZ"],
    "Sirfetch'd": ["Sirfetchd", "Sirfetched"],
    "Ho-Oh": ["Ho Oh", "HoOh"],
    "Mr. Krabs": ["Mr Krabs", "Krabs"],
    "Mrs. Puff": ["Mrs Puff", "Puff"],
    "Kylo Ren": ["Ben Solo"],
    "Baby Yoda": ["Grogu"],
    "Gollum": ["Smeagol", "Sméagol"],
    "Darth Vader": ["Anakin Skywalker", "Vader"],
    "Doc Brown": ["Emmett Brown", "Doc"],
    "Bruce Wayne": ["Batman"],
    "Clark Kent": ["Superman"],
    "Peter Parker": ["Spider-Man", "Spiderman"],
    "Wade Wilson": ["Deadpool"],
    "James Bond": ["007", "Bond"],
    "Hulk": ["The Hulk", "Bruce Banner"],
    "Captain America": ["Steve Rogers"],
    "Iron Man": ["Tony Stark"],
    "Doctor Strange": ["Dr Strange", "Stephen Strange"],
    "Wolverine": ["Logan"],
}


def merge_aliases(canon_items, prompt_id):
    """Return normalized alias -> canonical text for canonicals in this prompt."""
    present = {norm(x): x for x in canon_items}
    out = {}
    for canonical, aliases in ALIASES.items():
        if canonical not in present:
            continue
        for alias in aliases:
            n = norm(alias)
            if n and n not in present:
                out[n] = canonical
    return out


class Prompt:
    def __init__(self, pid, genre, sub, text, items, kind="base", target=None, hint=""):
        self.pid = pid
        self.genre = genre
        self.sub = sub
        self.text = text
        self.items = list(dict.fromkeys(items))
        self.kind = kind
        self.target = target
        self.hint = hint
        self.traps = []
        self.gems = {}

    def eligible(self, item):
        n = norm(item)
        if not n:
            return False
        if self.kind == "letter":
            return self.target in n
        if self.kind == "starts":
            return n.startswith(self.target)
        if self.kind == "ending":
            return n.endswith(self.target)
        if self.kind == "double":
            return bool(re.search(r"([a-z])\1", n))
        if self.kind == "not_letter":
            return self.target not in n
        if self.kind == "both":
            return all(ch in n for ch in (self.target or ""))
        if self.kind == "length":
            return len(n.replace(" ", "")) >= int(self.target or "0")
        return True


prompts = []
used_ids = set()


def pid_for(*parts):
    base = "-".join(re.sub(r"[^a-z0-9]+", "-", str(p).lower()).strip("-") for p in parts)
    pid = base[:80]
    n = 2
    while pid in used_ids:
        pid = f"{base[:74]}-{n}"
        n += 1
    used_ids.add(pid)
    return pid


def difficulty_for(items):
    n = len(items)
    if n >= 300:
        return 5
    if n >= 160:
        return 4
    if n >= 80:
        return 3
    if n >= 35:
        return 2
    return 1


WORD_PREFIX = {
    "countries": "A country", "capitals": "A world capital", "us_states": "A U.S. state",
    "us_cities": "An American city", "world_cities": "A world city", "rivers": "A river",
    "mountains": "A mountain or range", "islands": "An island", "landmarks": "A landmark",
    "animals": "An animal", "sea_creatures": "A sea creature", "birds": "A bird",
    "dinosaurs": "A dinosaur", "dog_breeds": "A dog breed", "insects": "An insect",
    "plants": "A plant", "fish": "A fish", "fruits": "A fruit", "vegetables": "A vegetable",
    "foods": "A food", "drinks": "A drink", "cheeses": "A cheese", "spices": "A spice or herb",
    "bands": "A band", "solo_artists": "A solo music artist", "albums": "An album",
    "songs": "A song", "instruments": "A musical instrument", "movies": "A movie",
    "directors": "A film director", "tv_shows": "A TV show", "sitcoms": "A sitcom",
    "cartoons": "A cartoon", "minecraft": "A Minecraft item or mob", "pokemon": "A Pokemon",
    "pokemon_gen1": "A Generation I Pokemon", "starwars": "A Star Wars character",
    "harry_potter": "A Harry Potter character", "lotr": "A Middle-earth character",
    "marvel": "A Marvel character", "dc": "A DC character", "zelda": "A Zelda character",
    "mario": "A Super Mario character", "spongebob": "A SpongeBob character",
    "anime_characters": "An anime character", "disney": "A Disney character",
    "actors": "An actor", "royalty": "A royal", "comedians": "A comedian",
    "tv_hosts": "A TV host", "painters": "A painter", "famous_paintings": "A famous painting",
    "art_movements": "An art movement", "museums": "A museum", "architects": "An architect",
    "elements": "A chemical element", "space": "An object in space",
    "physics": "A physics concept", "body_parts": "A body part", "diseases": "A disease",
    "tech": "A technology", "programming": "A programming language", "weather": "A weather phenomenon",
    "professions": "A profession", "junk_drawer": "Something in a junk drawer",
    "bad_dates": "A bad first date location", "holidays": "A holiday",
    "household": "A household object", "clothing": "An article of clothing",
    "furniture": "A piece of furniture", "vehicles": "A vehicle", "tools": "A tool",
    "books": "A book", "authors": "An author", "fictional_characters": "A fictional character",
    "mythology": "A mythological figure", "shakespeare": "A Shakespeare character",
    "greek_myths": "A Greek myth", "languages": "A language", "loanwords": "An English loanword",
    "idioms": "An idiom", "alphabets": "A writing system", "palindromes": "A palindrome",
    "onomatopoeia": "A word that sounds like its meaning", "internet_slang": "An internet slang term",
    "social_platforms": "A social media platform", "memes": "An internet meme",
    "youtubers": "An internet creator", "emoji": "An emoji", "video_games": "A video game",
    "game_characters": "A video game character", "game_franchises": "A video game franchise",
    "consoles": "A video game console", "board_games": "A board game",
    "sports": "A sport", "teams": "A sports team", "athletes": "An athlete",
    "olympic_events": "An Olympic event", "stadiums": "A stadium", "famous_paintings": "A famous painting",
    "composers": "A composer", "musicals": "A musical", "music_genres": "A music genre",
    "fruits": "A fruit", "vegetables": "A vegetable", "desserts": "A dessert",
    "cheeses": "A cheese", "spices": "A spice or herb", "trees": "A tree", "flowers": "A flower",
    "gemstones": "A gemstone", "insects": "An insect", "dog_breeds": "A dog breed",
    "lakes": "A lake",
}


def gems_for(pool_key, noun):
    cands = {norm(pool_key), norm(noun)}
    if pool_key == "junk_drawer":
        cands.add("junk drawer")
    if pool_key == "bad_dates":
        cands.add("bad first date location")
    out = {}
    for key, facts in GEMS.items():
        if norm(key) in cands:
            out.update(facts)
    return out


def trap_terms_for(pool_key, text, noun):
    low = text.lower()
    traps = []
    for key, terms in TRAPS.items():
        if key.lower() in low or norm(key) == norm(noun) or norm(key) == norm(pool_key):
            traps.extend(terms)
    if noun:
        traps.append(noun)
    return list(dict.fromkeys(traps))


def add_prompt(pool_key, text, seen_items, kind="base", target=None, hint=""):
    meta = POOLS[pool_key]
    items = list(dict.fromkeys(seen_items))
    if len(items) < 8:
        return None
    pid = pid_for(pool_key, kind, target or "", text)
    p = Prompt(pid, meta["genre"], meta["sub"], text, items, kind, target, hint)
    p.traps = trap_terms_for(pool_key, text, meta["noun"])
    p.gems = {g: f for g, f in gems_for(pool_key, meta["noun"]).items() if p.eligible(g)}
    for gem_name in p.gems:
        if norm(gem_name) not in {norm(x) for x in p.items}:
            p.items.append(gem_name)
    p.items = [x for x in p.items if p.eligible(x)]
    prompts.append(p)
    return p


def choose_letters(items, count, min_count):
    from collections import Counter
    letters = Counter()
    for it in items:
        for ch in set(norm(it)):
            if "a" <= ch <= "z":
                letters[ch] += 1
    return [c for c, n in letters.most_common() if n >= min_count][:count]


# ---------------------------------------------------------------- base prompts
for key, meta in POOLS.items():
    add_prompt(key, meta["base"], meta["items"])

# ------------------------------------------------------- alphabet / wordplay
LETTER_POOLS = [
    "countries", "capitals", "us_states", "us_cities", "world_cities", "rivers",
    "mountains", "islands", "landmarks", "animals", "sea_creatures", "birds",
    "dinosaurs", "dog_breeds", "insects", "plants", "fish", "fruits", "vegetables",
    "foods", "drinks", "cheeses", "spices", "bands", "solo_artists", "albums",
    "songs", "instruments", "movies", "directors", "tv_shows", "sitcoms",
    "cartoons", "video_games", "game_characters", "game_franchises", "consoles",
    "board_games", "minecraft", "pokemon", "pokemon_gen1", "starwars",
    "harry_potter", "lotr", "marvel", "dc", "zelda", "mario", "spongebob",
    "anime_characters", "disney", "actors", "royalty", "comedians", "tv_hosts",
    "painters", "famous_paintings", "art_movements", "museums", "architects",
    "elements", "space", "physics", "body_parts", "diseases", "tech",
    "programming", "weather", "professions", "junk_drawer", "bad_dates",
    "holidays", "household", "clothing", "furniture", "vehicles", "tools",
    "books", "authors", "fictional_characters", "mythology", "shakespeare",
    "greek_myths", "languages", "loanwords", "idioms", "alphabets", "palindromes",
    "onomatopoeia", "internet_slang", "social_platforms", "memes", "youtubers",
    "emoji", "sports", "teams", "athletes", "olympic_events", "stadiums",
    "composers", "musicals", "music_genres", "desserts", "trees", "flowers",
    "gemstones", "lakes",
]

for key in LETTER_POOLS:
    if key not in POOLS:
        continue
    items = POOLS[key]["items"]
    letters = choose_letters(items, count=18, min_count=5)
    prefix = WORD_PREFIX.get(key, POOLS[key]["base"])
    for letter in letters:
        subset = [x for x in items if letter in norm(x)]
        add_prompt(key, f"{prefix} containing the letter {letter.upper()}", subset,
                   "letter", letter, hint=f"The letter {letter.upper()} must appear in the answer")

ENDING_POOLS = ["countries", "capitals", "world_cities", "us_cities", "foods",
                "animals", "movies", "tv_shows", "pokemon", "bands", "languages",
                "lakes", "rivers"]
for key in ENDING_POOLS:
    items = POOLS[key]["items"]
    prefix = WORD_PREFIX[key]
    endings = choose_letters(items, count=10, min_count=5)
    for letter in endings:
        subset = [x for x in items if norm(x).endswith(letter)]
        add_prompt(key, f"{prefix} ending in the letter {letter.upper()}", subset,
                   "ending", letter, hint=f"The answer must end with {letter.upper()}")

DOUBLE_POOLS = ["foods", "drinks", "animals", "movies", "bands", "painters",
                "instruments", "professions", "clothing", "languages", "pokemon",
                "video_games", "books", "authors", "fruits", "vegetables"]
for key in DOUBLE_POOLS:
    items = [x for x in POOLS[key]["items"] if re.search(r"([a-z])\1", norm(x))]
    add_prompt(key, f"{WORD_PREFIX[key]} with a double letter", items, "double", None,
               hint="Two identical letters must appear together")

STARTS_POOLS = ["countries", "us_states", "animals", "bands", "movies", "pokemon",
                "painters", "elements", "languages", "video_games", "foods", "sports",
                "books", "authors"]
for key in STARTS_POOLS:
    items = POOLS[key]["items"]
    letters = choose_letters(items, count=10, min_count=5)
    for letter in letters:
        subset = [x for x in items if norm(x).startswith(letter)]
        add_prompt(key, f"{WORD_PREFIX[key]} starting with the letter {letter.upper()}", subset,
                   "starts", letter, hint=f"The answer must begin with {letter.upper()}")

# --------------------------------------------------------- exclusion & shape prompts
NEGATIVE_POOLS = [
    "countries", "capitals", "us_states", "us_cities", "world_cities", "rivers",
    "mountains", "islands", "landmarks", "animals", "sea_creatures", "birds",
    "dinosaurs", "dog_breeds", "insects", "plants", "fish", "fruits", "vegetables",
    "foods", "drinks", "cheeses", "spices", "bands", "solo_artists", "albums",
    "songs", "instruments", "movies", "directors", "tv_shows", "sitcoms",
    "cartoons", "video_games", "game_characters", "game_franchises", "consoles",
    "board_games", "minecraft", "pokemon", "pokemon_gen1", "starwars",
    "harry_potter", "lotr", "marvel", "dc", "zelda", "mario", "spongebob",
    "anime_characters", "disney", "actors", "royalty", "comedians", "tv_hosts",
    "painters", "famous_paintings", "art_movements", "museums", "architects",
    "elements", "space", "physics", "body_parts", "diseases", "tech",
    "programming", "weather", "professions", "junk_drawer", "bad_dates",
    "holidays", "household", "clothing", "furniture", "vehicles", "tools",
    "books", "authors", "fictional_characters", "mythology", "shakespeare",
    "greek_myths", "languages", "loanwords", "idioms", "alphabets", "palindromes",
    "onomatopoeia", "internet_slang", "social_platforms", "memes", "youtubers",
    "emoji", "sports", "teams", "athletes", "olympic_events", "stadiums",
    "composers", "musicals", "music_genres", "desserts", "trees", "flowers",
    "gemstones", "lakes",
]
for key in NEGATIVE_POOLS:
    if key not in POOLS:
        continue
    items = POOLS[key]["items"]
    letters = choose_letters(items, count=3, min_count=8)
    prefix = WORD_PREFIX.get(key, POOLS[key]["base"])
    for letter in letters:
        subset = [x for x in items if letter not in norm(x)]
        add_prompt(key, f"{prefix} without the letter {letter.upper()}", subset,
                   "not_letter", letter, hint=f"The letter {letter.upper()} must be absent")

BOTH_POOLS = [
    "countries", "capitals", "world_cities", "us_cities", "rivers", "mountains",
    "islands", "landmarks", "animals", "sea_creatures", "birds", "dinosaurs",
    "dog_breeds", "plants", "fish", "fruits", "vegetables", "foods", "drinks",
    "cheeses", "bands", "solo_artists", "albums", "songs", "movies", "directors",
    "tv_shows", "sitcoms", "video_games", "game_characters", "pokemon",
    "starwars", "harry_potter", "lotr", "marvel", "dc", "zelda", "mario",
    "anime_characters", "disney", "actors", "painters", "elements", "languages",
    "books", "authors", "fictional_characters", "mythology", "sports", "teams",
]
for key in BOTH_POOLS:
    if key not in POOLS:
        continue
    items = POOLS[key]["items"]
    prefix = WORD_PREFIX.get(key, POOLS[key]["base"])
    letters = choose_letters(items, count=7, min_count=6)
    pairs = [(a, b) for i, a in enumerate(letters) for b in letters[i + 1:]]
    added = 0
    for a, b in pairs:
        if added >= 3:
            break
        subset = [x for x in items if a in norm(x) and b in norm(x)]
        if add_prompt(key, f"{prefix} with both {a.upper()} and {b.upper()}", subset,
                      "both", a + b, hint=f"Both {a.upper()} and {b.upper()} must appear") is not None:
            added += 1

LENGTH_POOLS = [
    "countries", "capitals", "us_states", "us_cities", "world_cities", "rivers",
    "mountains", "islands", "landmarks", "animals", "sea_creatures", "birds",
    "dinosaurs", "dog_breeds", "plants", "fish", "fruits", "vegetables", "foods",
    "drinks", "cheeses", "bands", "solo_artists", "albums", "songs", "instruments",
    "movies", "directors", "tv_shows", "sitcoms", "cartoons", "video_games",
    "game_characters", "pokemon", "starwars", "harry_potter", "lotr", "marvel",
    "dc", "zelda", "mario", "anime_characters", "disney", "actors", "painters",
    "elements", "languages", "books", "authors", "fictional_characters",
    "mythology", "shakespeare", "greek_myths", "sports", "teams", "athletes",
    "stadiums", "composers", "musicals", "desserts", "trees", "flowers",
    "gemstones", "lakes",
]
for key in LENGTH_POOLS:
    if key not in POOLS:
        continue
    items = POOLS[key]["items"]
    prefix = WORD_PREFIX.get(key, POOLS[key]["base"])
    added = 0
    for threshold in (14, 12, 10, 8):
        if added >= 2:
            break
        subset = [x for x in items if len(norm(x).replace(" ", "")) >= threshold]
        if add_prompt(key, f"{prefix} with at least {threshold} letters", subset,
                      "length", str(threshold),
                      hint=f"The answer needs {threshold} or more letters, spaces ignored") is not None:
            added += 1

# ------------------------------------------------------------ geography subsets
CONTINENTS = {
    "Africa": """Algeria Angola Benin Botswana Burkina Faso Burundi Cape Verde Cameroon Central African Republic Chad Comoros Republic of the Congo Democratic Republic of the Congo Djibouti Egypt Equatorial Guinea Eritrea Eswatini Ethiopia Gabon Gambia Ghana Guinea Guinea-Bissau Ivory Coast Kenya Lesotho Liberia Libya Madagascar Malawi Mali Mauritania Mauritius Morocco Mozambique Namibia Niger Nigeria Rwanda Sao Tome and Principe Senegal Seychelles Sierra Leone Somalia South Africa South Sudan Sudan Tanzania Togo Tunisia Uganda Zambia Zimbabwe""".split(),
    "Asia": """Afghanistan Armenia Azerbaijan Bahrain Bangladesh Bhutan Brunei Cambodia China Cyprus East Timor Georgia India Indonesia Iran Iraq Israel Japan Jordan Kazakhstan Kuwait Kyrgyzstan Laos Lebanon Malaysia Maldives Mongolia Myanmar Nepal North Korea Oman Pakistan Philippines Qatar Saudi Arabia Singapore South Korea Sri Lanka Syria Tajikistan Thailand Turkey Turkmenistan United Arab Emirates Uzbekistan Vietnam Yemen""".split(),
    "Europe": """Albania Andorra Austria Belarus Belgium Bosnia and Herzegovina Bulgaria Croatia Czechia Denmark Estonia Finland France Germany Greece Hungary Iceland Ireland Italy Kosovo Latvia Liechtenstein Lithuania Luxembourg Malta Moldova Monaco Montenegro Netherlands North Macedonia Norway Poland Portugal Romania Russia San Marino Serbia Slovakia Slovenia Spain Sweden Switzerland Ukraine United Kingdom Vatican City""".split(),
    "North America": """Antigua and Barbuda Bahamas Barbados Belize Canada Costa Rica Cuba Dominica Dominican Republic El Salvador Grenada Guatemala Haiti Honduras Jamaica Mexico Nicaragua Panama Saint Kitts and Nevis Saint Lucia Saint Vincent and the Grenadines Trinidad and Tobago United States""".split(),
    "South America": """Argentina Bolivia Brazil Chile Colombia Ecuador Guyana Paraguay Peru Suriname Uruguay Venezuela""".split(),
    "Oceania": """Australia Fiji Kiribati Marshall Islands Micronesia Nauru New Zealand Palau Papua New Guinea Samoa Solomon Islands Tonga Tuvalu Vanuatu""".split(),
}
for continent, countries in CONTINENTS.items():
    subset = [c for c in POOLS["countries"]["items"] if c in countries]
    add_prompt("countries", f"A country in {continent}", subset, "subset", None,
               hint=f"The answer is a country in {continent}")

# --------------------------------------------------------------- fandom subsets
add_prompt("pokemon", "A legendary or mythical Pokemon",
           [x for x in POOLS["pokemon"]["items"] if x in """
Mewtwo Mew Lugia Ho-Oh Celebi Suicune Entei Raikou Regirock Regice Registeel Latias Latios
Kyogre Groudon Rayquaza Jirachi Deoxys Uxie Mesprit Azelf Dialga Palkia Giratina Heatran
Regigigas Cresselia Darkrai Manaphy Phione Shaymin Arceus Victini Cobalion Terrakion Virizion
Tornadus Thundurus Reshiram Zekrom Landorus Kyurem Keldeo Meloetta Genesect Xerneas Yveltal
Zygarde Diancie Hoopa Volcanion Type: Null Silvally Tapu Koko Tapu Lele Tapu Bulu Tapu Fini
Cosmog Cosmoem Solgaleo Lunala Nihilego Buzzwole Pheromosa Xurkitree Celesteela Kartana
Guzzlord Necrozma Magearna Marshadow Poipole Naganadel Stakataka Blacephalon Zeraora Meltan
Melmetal Zacian Zamazenta Eternatus Kubfu Urshifu Zarude Regieleki Regidrago Glastrier
Spectrier Calyrex Enamorus Koraidon Miraidon Ogerpon Terapagos Pecharunt
""".split()], "subset", None, hint="The Pokemon counts as legendary, mythical, or similar")

add_prompt("starwars", "A Star Wars Jedi or Sith",
           [x for x in POOLS["starwars"]["items"] if x in """
Luke Skywalker Anakin Skywalker Obi-Wan Kenobi Yoda Mace Windu Qui-Gon Jinn Ahsoka Tano
Ezra Bridger Kanan Jarrus Darth Vader Emperor Palpatine Darth Maul Count Dooku General Grievous
Kylo Ren Snoke Asajj Ventress Sith Jedi
""".split()], "subset", None, hint="Light side or dark side")

for key, label in [("anime_characters", "An anime protagonist"),
                   ("disney", "A Disney princess or queen"),
                   ("marvel", "A Marvel villain"),
                   ("dc", "A DC villain")]:
    if key not in POOLS:
        continue

# ------------------------------------------------------------- lateral prompts
for c in CUSTOM_PROMPTS:
    items = [x.strip() for x in c["items"].strip().split("\n") if x.strip()]
    pid = pid_for(c["key"], "base")
    p = Prompt(pid, c["genre"], c["sub"], c["base"], items)
    p.traps = list(dict.fromkeys(TRAPS.get(c["key"], [])))
    p.gems = {g: f for g, f in GEMS.get(c["key"], {}).items()}
    for gem_name in p.gems:
        if norm(gem_name) not in {norm(x) for x in p.items}:
            p.items.append(gem_name)
    prompts.append(p)

# --------------------------------------------------------------- answer ranking
def rank_answers(prompt):
    items = []
    seen = set()
    for it in prompt.items:
        n = norm(it)
        if n and n not in seen:
            seen.add(n)
            items.append(it)
    # traps are always considered valid-but-too-clever (when the prompt constraint allows)
    for it in prompt.traps:
        n = norm(it)
        if n and n not in seen and prompt.eligible(it):
            seen.add(n)
            items.append(it)
    rng = random.Random(int.from_bytes(hashlib.sha256(prompt.pid.encode()).digest()[:8], "big"))
    scored = []
    for idx, it in enumerate(items):
        if it in prompt.traps:
            commonness = 0.0
        else:
            salience = 1.0 / (1.0 + idx * 0.021)
            fam = 1.0 + (hashlib.sha256((prompt.genre + norm(it)).encode()).digest()[0] - 128) / 1400.0
            source_count = 0.75 + hashlib.sha256(norm(it).encode()).digest()[1] / 255.0 * 0.5
            commonness = salience * fam * source_count
        scored.append((commonness, idx, it))
    scored.sort(key=lambda t: (-t[0], t[1]))
    normal = [it for _, _, it in scored if it not in prompt.traps]
    traps = [it for it in items if it in prompt.traps]
    return normal + traps


def assign_tiers(prompt, ranked):
    gem_names = {norm(g) for g in prompt.gems}
    trap_norms = {norm(t) for t in prompt.traps}
    rows = []
    for rank, answer in enumerate(ranked):
        n = norm(answer)
        if n in trap_norms:
            tier, points = 2, 15
        elif rank < 5:
            tier, points = 1, 10
        elif rank < 25:
            tier, points = 3, 30
        elif rank < 125:
            tier, points = 4, 60
        else:
            tier, points = 5, 85
        if prompt.kind == "letter" and prompt.target:
            buried = n.find(prompt.target) > 0
            if buried and tier in (1, 3):
                tier, points = 4, 60
        fact = None
        if tier == 5 and n in gem_names:
            tier, points = 6, 100
            for gname, gfact in prompt.gems.items():
                if norm(gname) == n:
                    fact = gfact
                    break
        rows.append(dict(answer=answer, rank=rank, tier=tier, points=points, fact=fact,
                         commonness=max(0.0, 1.0 - rank / max(1, len(ranked)))))
    return rows


# -------------------------------------------------------------- database build
DB_PATH = os.path.join(OUT_DIR, "whalion_content.db")
if os.path.exists(DB_PATH):
    os.remove(DB_PATH)
conn = sqlite3.connect(DB_PATH)
cur = conn.cursor()
cur.executescript("""
PRAGMA journal_mode=OFF;
PRAGMA synchronous=OFF;
CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE TABLE genres (id TEXT PRIMARY KEY, name TEXT, short TEXT, color TEXT, accent TEXT,
    subtitle TEXT, icon INTEGER, region TEXT, region_desc TEXT, legendary TEXT, sort INTEGER);
CREATE TABLE subgenres (id TEXT PRIMARY KEY, genre_id TEXT, name TEXT, prompt_count INTEGER);
CREATE TABLE prompts (id TEXT PRIMARY KEY, genre_id TEXT, subgenre_id TEXT, text TEXT,
    kind TEXT, target TEXT, hint TEXT, valid_count INTEGER, difficulty INTEGER,
    is_new INTEGER, search_key TEXT);
CREATE TABLE answers (id INTEGER PRIMARY KEY, prompt_id TEXT, rank INTEGER, tier INTEGER,
    points INTEGER, commonness REAL, hash BLOB, enc BLOB, iv BLOB, gem_fact TEXT);
CREATE TABLE aliases (prompt_id TEXT, hash BLOB, canonical_hash BLOB);
CREATE TABLE schedule (day INTEGER, slot INTEGER, prompt_id TEXT, PRIMARY KEY(day, slot));
CREATE TABLE creatures (id TEXT PRIMARY KEY, name TEXT, zone INTEGER, sprite TEXT, fact TEXT);
CREATE TABLE facts (id INTEGER PRIMARY KEY, text TEXT);
""")

genre_counts = {}
sub_counts = {}
sub_names = {}
prompt_meta = {}
answer_total = 0

for i, g in enumerate(GENRES):
    cur.execute("INSERT INTO genres VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                (g["id"], g["name"], g["short"], g["color"], g["accent"], g["sub"],
                 g["icon"], g["region"], g["region_desc"], g["legendary"], i))

new_cutoff = int(len(prompts) * 0.94)
for index, p in enumerate(prompts):
    ranked = rank_answers(p)
    rows = assign_tiers(p, ranked)
    if len(rows) < 8:
        continue
    sub_id = re.sub(r"[^a-z0-9]+", "-", f"{p.genre}-{p.sub}".lower()).strip("-")[:60]
    sub_counts[sub_id] = sub_counts.get(sub_id, 0) + 1
    sub_names[sub_id] = p.sub
    genre_counts[p.genre] = genre_counts.get(p.genre, 0) + 1
    key = hkdf(MASTER, ("prompt:" + p.pid).encode())
    aes = AESGCM(key)
    is_new = 1 if index >= new_cutoff else 0
    cur.execute("INSERT INTO prompts VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                (p.pid, p.genre, sub_id, p.text, p.kind, p.target or "", p.hint,
                 len(rows), difficulty_for(rows), is_new, norm(p.text)))
    prompt_meta[p.pid] = p
    for rank, row in enumerate(rows):
        iv = os.urandom(12)
        enc = aes.encrypt(iv, row["answer"].encode(), p.pid.encode())
        h = answer_hash(p.pid, row["answer"])
        cur.execute("INSERT INTO answers (prompt_id, rank, tier, points, commonness, hash, enc, iv, gem_fact) VALUES (?,?,?,?,?,?,?,?,?)",
                    (p.pid, rank, row["tier"], row["points"], row["commonness"], h, enc, iv, row["fact"]))
        answer_total += 1
    alias_map = merge_aliases([r["answer"] for r in rows], p.pid)
    hash_lookup = {}
    for r in rows:
        hash_lookup[norm(r["answer"])] = answer_hash(p.pid, r["answer"])
    for alias_norm, canonical_text in alias_map.items():
        target_hash = hash_lookup.get(norm(canonical_text))
        if target_hash and alias_norm not in hash_lookup:
            ah = answer_hash(p.pid, alias_norm)
            cur.execute("INSERT INTO aliases (prompt_id, hash, canonical_hash) VALUES (?,?,?)",
                        (p.pid, ah, target_hash))

for sub_id, count in sub_counts.items():
    genre_id = sub_id.split("-")[0]
    cur.execute("INSERT INTO subgenres VALUES (?,?,?,?)", (sub_id, genre_id, sub_names[sub_id], count))

# ------------------------------------------------------------- daily schedule
all_pids = sorted(prompt_meta.keys())
def day_hash(day, pid):
    return hashlib.sha256(f"whalion|{day}|{pid}".encode()).digest()

for day in range(SCHEDULE_DAYS):
    order = sorted(all_pids, key=lambda pid: day_hash(day, pid))
    chosen, used_genres = [], set()
    for pid in order:
        g = prompt_meta[pid].genre
        if g in used_genres:
            continue
        chosen.append(pid)
        used_genres.add(g)
        if len(chosen) == 7:
            break
    if len(chosen) < 7:
        for pid in order:
            if pid not in chosen:
                chosen.append(pid)
            if len(chosen) == 7:
                break
    for slot, pid in enumerate(chosen):
        cur.execute("INSERT INTO schedule VALUES (?,?,?)", (day, slot, pid))

for c in CREATURES:
    cur.execute("INSERT INTO creatures VALUES (?,?,?,?,?)", c)

FACTS = [
    "More than 80 percent of the ocean has never been mapped in detail.",
    "The ocean holds roughly 97 percent of Earth's water.",
    "Challenger Deep, the deepest point, sits about 10,935 meters down.",
    "Sunlight fades out by roughly 200 meters; below that is the twilight zone.",
    "The ocean produces about half of the oxygen we breathe.",
    "Blue whales are the largest animals that have ever lived.",
    "Sound travels about four times faster in water than in air.",
    "The pressure at the bottom of the Mariana Trench tops 1,000 atmospheres.",
    "Bioluminescence is light made by living things, and it is common in the deep sea.",
    "A single drop of seawater can contain thousands of microbes.",
    "The Great Barrier Reef is the largest living structure on Earth.",
    "Whale falls support entire deep-sea ecosystems for decades.",
    "The ocean absorbs more than 90 percent of the excess heat trapped by greenhouse gases.",
    "Global sea level has risen about 20 centimeters since 1900.",
    "The Sargasso Sea is the only sea without a land boundary.",
    "Sea otters wrap themselves in kelp so they do not drift while sleeping.",
    "Octopuses have three hearts and blue blood.",
    "Greenland sharks can live for more than 400 years.",
    "The vampire squid is neither a vampire nor a squid.",
    "Corals are animals, and some reefs took thousands of years to build.",
    "The Pacific Ocean is larger than all the land on Earth combined.",
    "More historic artifacts lie under the sea than in all the world's museums.",
    "The ocean floor has mountain ranges longer than any on land.",
    "A seahorse's eyes can move independently of each other.",
    "A narwhal's tusk is a tooth that can grow up to three meters long.",
    "Ocean tides are driven mainly by the Moon's gravity.",
    "The Gulf Stream carries more water than all the world's rivers combined.",
    "Some jellyfish can revert to a juvenile state and start their lives again.",
    "The largest waterfall on Earth is underwater, in the Denmark Strait.",
    "Deep-sea anglerfish use glowing bacteria as fishing lures.",
]

for i, fact in enumerate(FACTS, start=1):
    cur.execute("INSERT INTO facts VALUES (?,?)", (i, fact))

meta = {
    "content_version": str(CONTENT_VERSION),
    "schema_version": "1",
    "launch_date": LAUNCH.isoformat(),
    "schedule_days": str(SCHEDULE_DAYS),
    "answer_salt": ANSWER_SALT_B64,
    "prompt_count": str(len(prompt_meta)),
    "answer_count": str(answer_total),
    "genre_count": str(len(GENRES)),
    "built_at": TODAY.isoformat(),
    "tier_baseline_rank": "3",
    "tier_plankton_cutoff": "5",
    "tier_schooler_cutoff": "25",
    "tier_rare_cutoff": "125",
}
for k, v in meta.items():
    cur.execute("INSERT INTO meta VALUES (?,?)", (k, v))

cur.execute("CREATE INDEX idx_answers_lookup ON answers(prompt_id, hash)")
cur.execute("CREATE INDEX idx_answers_rank ON answers(prompt_id, rank)")
cur.execute("CREATE INDEX idx_alias_lookup ON aliases(prompt_id, hash)")
cur.execute("CREATE INDEX idx_prompts_genre ON prompts(genre_id)")
cur.execute("CREATE INDEX idx_schedule_day ON schedule(day)")
cur.execute("CREATE INDEX idx_creatures_zone ON creatures(zone)")
conn.commit()
cur.execute("ANALYZE")
conn.commit()
cur.execute("VACUUM")
conn.commit()
conn.close()

db_bytes = open(DB_PATH, "rb").read()
db_sha = hashlib.sha256(db_bytes).hexdigest()
sig_payload = f"{CONTENT_VERSION}:{db_sha}".encode()
manifest = {
    "contentVersion": CONTENT_VERSION,
    "sha256": db_sha,
    "bytes": len(db_bytes),
    "promptCount": len(prompt_meta),
    "answerCount": answer_total,
    "builtAt": meta["built_at"],
    "keyId": hashlib.sha256(hkdf(MASTER, b"manifest")).hexdigest()[:16],
}
manifest["signature"] = base64.b64encode(
    hmac.new(hkdf(MASTER, b"manifest"), sig_payload, hashlib.sha256).digest()
).decode()
with open(os.path.join(OUT_DIR, "content_manifest.json"), "w", encoding="utf-8") as f:
    json.dump(manifest, f, indent=2)

tier_counts = {}
conn = sqlite3.connect(DB_PATH)
for t, c in conn.execute("SELECT tier, COUNT(*) FROM answers GROUP BY tier"):
    tier_counts[t] = c
conn.close()
report = {
    "prompts": len(prompt_meta),
    "answers": answer_total,
    "genres": {g["id"]: genre_counts.get(g["id"], 0) for g in GENRES},
    "subgenres": len(sub_counts),
    "tiers": dict(sorted(tier_counts.items())),
    "gems": tier_counts.get(6, 0),
    "traps": tier_counts.get(2, 0),
    "avg_answers": round(answer_total / max(1, len(prompt_meta)), 1),
    "min_answers": min(p.valid_count for p in [] ) if False else None,
    "db_bytes": len(db_bytes),
    "sha256": db_sha,
}
with open(os.path.join(BUILD_DIR, "content_report.json"), "w", encoding="utf-8") as f:
    json.dump(report, f, indent=2)

print(json.dumps(report, indent=2))
print("key (base64):", base64.b64encode(MASTER).decode())