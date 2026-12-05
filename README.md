<div align="center">

  <img src="docs/screenshots/home.png" width="300" alt="Whalion home screen" />

  <h1>Whalion</h1>

  <p><strong>A daily reverse-trivia dive through a living ocean.</strong><br />
  <em>Seven prompts. Three hearts. The deeper the answer, the deeper you go.</em></p>

  <p>
    <a href="https://github.com/fleurdeur/whalion/releases/latest"><img src="https://img.shields.io/github/v/release/fleurdeur/whalion?style=for-the-badge&color=45b8ac&labelColor=071a24&logo=github" alt="Latest release" /></a>
    <a href="https://github.com/fleurdeur/whalion/releases"><img src="https://img.shields.io/github/downloads/fleurdeur/whalion/total?style=for-the-badge&color=45b8ac&labelColor=071a24&logo=github" alt="Downloads" /></a>
    <a href="https://github.com/fleurdeur/whalion"><img src="https://img.shields.io/github/stars/fleurdeur/whalion?style=for-the-badge&color=45b8ac&labelColor=071a24" alt="Stars" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&labelColor=071a24&logo=android" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-Compose-7f52ff?style=for-the-badge&labelColor=071a24&logo=kotlin" alt="Kotlin Compose" />
  </p>

  <p>
    <a href="#download"><b>Download</b></a> •
    <a href="#screenshots"><b>Screenshots</b></a> •
    <a href="#the-dive"><b>The dive</b></a> •
    <a href="#how-it-thinks"><b>How it thinks</b></a> •
    <a href="#build-from-source"><b>Build</b></a>
  </p>

</div>

---

Whalion is a free Android game built around a simple inversion: instead of asking a question with one right answer, it asks for **any valid answer** and pays you for knowing an unusual one. A question about a living fossil accepts *nautilus*, *chambered nautilus* and *Nautilus pompilius*; the last one is worth more because fewer people reach for it.

It is an independent, whale-shaped tribute to [Krillion](https://krillion.io), with the same daily rhythm and scoring spine, rebuilt as a native Kotlin/Jetpack Compose app with no account, no ads, no purchases and no analytics.

> **Not a static quiz.** The Daily dive starts from the day's public [Krillion](https://krillion.io) prompt set when it is reachable and mappable, then rebuilds each answer set from live Wikipedia lists, category members, pageview rarity, an open country atlas and World Bank population data. Archive, Practice, Unlimited and Party draw from the same live layer. Every live answer is checked against the data that produced it, then scored by how obscure it is. The signed offline bank is the fallback, not the ceiling. If the phone has no connection, Whalion says so and keeps playing from the signed bank.

## Why it feels different

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Questions that are made for today</h3>
      <p>The Daily dive uses Krillion's public prompt set for the day — the actual wording, not a lookalike — and maps each prompt onto a current Wikipedia list or category, so the obvious answer is actually accepted. Archive, Practice and Unlimited draw broad prompts from the same live rotation: coffee drinks, cat breeds, board games, gemstones, spices, instruments, dances, film and TV libraries, programming languages and more. Every answer set is ranked by pageviews or population and cached so a day stays stable through relaunches.</p>
    </td>
    <td width="50%" valign="top">
      <h3>Answers that are checked, not guessed</h3>
      <p>Typed answers go through the live set first. Alternate spellings are resolved through Wikipedia redirects; an answer outside the list is accepted when its Wikipedia description genuinely fits the prompt; country answers are matched against the live country atlas. A near miss is offered as an <strong>autocorrect</strong> that the player confirms with DIVE, never silently substituted. A wrong or duplicate guess is <strong>free</strong>: only the clock or PASS costs a heart. If the live check cannot reach the network, Whalion says so and does not touch a heart.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Score you can see</h3>
      <p>Every point is ten metres. After an accepted answer the prompt and dock fade, the scene becomes a full-screen descent, and the whale passes live tier rungs at 100, 150, 300, 600, 850 and 1,000 m before the reveal card rises. The HUD fills a depth rail, and the card names the tier, the accepted count, the obvious answers, the gems you missed and the source.</p>
    </td>
    <td width="50%" valign="top">
      <h3>Game feel, not decoration</h3>
      <p>Chunky pixel cards answer to touch with spring scale and shadow. Hearts crack and shake. The 25-second rail ticks audibly in the last three seconds. The soundtrack is a generated lo-fi bed — electric piano, sub bass, brushed drums and an ocean wash — with separate begin, submit, reject, tier, landing, miss and surface cues. One song per day, all synthesized on the device.</p>
    </td>
  </tr>
</table>

## Live, but beginner-friendly

Whalion is online-first without being hostile to a new player.

- **Daily is Krillion's real prompt set.** When the public feed answers and all seven prompts can be mapped, the prompts are exactly the day's prompts. Whalion supplies the accepted answers from live data rather than a hand-written bank. If the feed is unavailable or a prompt has no mapping yet, the generated daily set takes over.
- **Every mode asks live questions.** Daily, Archive, Practice, Unlimited and Party all use the live builder. There is no "beginner mode" that quietly drops back to a tiny static pack.
- **The prompt is broad; the answers are common.** Prompts look like *Name a board game*, *Name a coffee drink* or *Name an HBO original series* — not a clue about an obscure entity. The answer set comes from the corresponding Wikipedia list, so *Catan*, *Latte* and *The Sopranos* are accepted.
- **Obvious answers are first-class.** Screens, aliases and redirects are normalised before comparison. A disambiguated list entry such as *Tango (dance)* also accepts *Tango*. Wikipedia descriptions broaden acceptance when a valid answer is missing from the list but genuinely fits the prompt.
- **Near misses ask before they act.** If a guess is one or two letters away from a canonical answer, the field fills with the correction and the DIVE button becomes **CONFIRM**. The player can accept it or edit; nothing is silently rewritten.
- **Curated safety seeds close the gaps.** Public list pages are imperfect. A small, hand-checked seed sits beside the live list for flowers, trees and writing systems, so *Rose*, *Oak* and *Latin alphabet* cannot fall through a missing list entry.
- **Offline is a fallback, not the product.** If the phone has no usable connection, the app says so, serves the signed offline bank and does not pretend a live check happened. When the connection returns, the next dive is live again.
- **No rate-limit punishment.** List, category and pageview requests are sent in small batches. A throttled request is treated as unreachable, never as a wrong answer.

## Screenshots

<div align="center" id="screenshots">
  <img src="docs/screenshots/dive.png" width="24%" alt="Daily dive question" />
  <img src="docs/screenshots/reveal.png" width="24%" alt="Answer reveal and descent" />
  <img src="docs/screenshots/atlas.png" width="24%" alt="Atlas of regions" />
  <img src="docs/screenshots/stats.png" width="24%" alt="Dive log and quests" />
</div>
<div align="center">
  <img src="docs/screenshots/fishdex.png" width="24%" alt="Fish-Dex" />
  <img src="docs/screenshots/unlimited.png" width="24%" alt="Unlimited mode" />
  <img src="docs/screenshots/party.png" width="24%" alt="Puffer Party lobby" />
  <img src="docs/screenshots/settings.png" width="24%" alt="Settings" />
</div>

<sub>Rendered from the shipped Compose screens at Pixel 7 resolution. The profile data in the screenshots is demo data so the log and Fish-Dex have something to show.</sub>

## The dive

- **Seven prompts a day**, refreshed at **00:00 America/New_York**. A perfect day is **7,000 m**.
- **25 seconds per prompt.** The clock is visible, audible in the last three seconds, and survives the answer check.
- **Three hearts.** A wrong answer and a duplicate are free — keep trying. A near miss is a confirmable autocorrect, not a strike. A **PASS** or an empty clock costs one heart. Three lost hearts end the dive.
- **Six tiers**, ranked from live prominence and rarity:

  | Tier | Points | Depth |
  | --- | ---: | ---: |
  | Plankton | 10 | 100 m |
  | Too Clever | 15 | 150 m |
  | Schooler | 30 | 300 m |
  | Rare | 60 | 600 m |
  | Deep Cut | 85 | 850 m |
  | One in a Whalion | 100 | 1,000 m |

- After every answer, the box and question fade out. The whale makes a full-screen descent for the tier: 3.4 s for Plankton, 3.0 s for Too Clever and Schooler, 3.4 s for Rare, 4.3 s for Deep Cut and 4.6 s for One in a Whalion. It passes each depth rung it earns, with a tier chime on the crossing, then the reveal card rises with the accepted count, obvious answers, gems and a source link. A miss settles in 0.9 s.
- A lost heart reveals the answer instead of hiding it. A perfect dive is seven accepted prompts with no hearts lost.

## Modes

| Mode | What it is |
| --- | --- |
| **Daily dive** | The shared seven prompts for today. Live Wikipedia lists and the open country atlas when the network is there, signed offline content otherwise. |
| **The Daily Archive** | Every past daily dive, free forever. |
| **Unlimited** | Endless seven-prompt sets with Warm-up, Standard and Abyss difficulty. Live questions merge with the offline bank. |
| **Practice a region** | Seven prompts from one Atlas region. Practice never touches the daily streak. |
| **Puffer Party** | Two to four divers on one phone, or a host-authoritative room over local Wi-Fi. Bots fill empty seats. Classic rounds or endless rapid-fire. |

Every mode is free. There is no energy system, no locked region and no paid answer pack.

## How it thinks

```
             ┌──────────────────────────────┐
             │  Wikipedia lists/categories  │
             │  pageviews · country atlas   │
             │  World Bank population       │
             └──────────────┬───────────────┘
                            │ throttled batches, bounded calls
                            ▼
  ┌───────────────┐   ┌──────────────┐   ┌────────────────┐
  │ live question │──▶│ tier ranking │──▶│ prompt + answer │
  │   builder     │   │ by obscurity │   │ set + source    │
  └───────┬───────┘   └──────────────┘   └────────┬───────┘
          │ fallback when offline                  │
          ▼                                        ▼
  ┌───────────────┐                        ┌────────────────┐
  │ signed SQLite │                        │ live validation│
  │ content bank  │                        │ or hash lookup │
  └───────────────┘                        └────────────────┘
```

- **Question generation.** The Daily builder reads `https://krillion.io/api/today`, verifies the seven prompt texts, classifies each one (coffee and tea, cities with a starting letter, animated villains, wind instruments, board games, currencies, ice-cream brands) and loads the matching Wikipedia lists. Other modes rotate through broad category prompts. Each list page (or direct category when that is the better source) becomes accepted answers; Wikipedia pageviews over 30 days rank them. Country prompts are built from the open country atlas and ranked by World Bank population. Requests are throttled in small batches so a first dive stays clear of Wikimedia rate limits.
- **Answer checking.** A direct answer is matched locally against the generated aliases, including the base title from a disambiguated link. An unknown spelling is resolved through the Wikipedia redirect API. If the page description fits the prompt's keyword set, the answer is accepted as a semantic hit; otherwise a close canonical spelling is offered for confirmation. An unknown country is matched against the current country atlas. If a live check cannot reach the network, the game returns an `unreachable` verdict and explicitly does not take a heart.
- **Stable dailies.** The assembled daily set is cached for 18 hours, so the same day is consistent across relaunches. A cached country list keeps offline generation cheap. The Krillion feed itself is never cached past the day.
- **Offline integrity.** The bundled content is a prebuilt SQLite database. Answer text is encrypted per prompt with AES-GCM; guesses are checked against salted SHA-256 hashes; the manifest is HMAC-signed and verified before play. The app never ships a plaintext answer list.
- **No server.** There is no Whalion backend. The live layer reads public Wikimedia, jsDelivr and World Bank endpoints directly; party rooms stay on the local network.

## Content

| | |
| --- | --- |
| Bundled prompts | **2,736** across **120 subgenres** and **17 genres** |
| Accepted answers | **104,457**, including **53 hand-audited gems** and **1,722 traps** |
| Schedule | **2,555 days** starting 2024-06-01 |
| Offline library | **9,678 research articles** in a separate full-text database |
| Network sources | Wikipedia list pages and categories, Wikipedia pageviews, open country atlas, World Bank |

Prompts span general knowledge and academia, wordplay and orthography, pop culture and fandom, and everyday lateral thinking. The compiler lives in `tools/pipeline/`:

```bash
python tools/pipeline/build_content.py   # prompts, answers, schedule, manifest
python tools/pipeline/build_library.py   # offline research articles
```

## Download

<div id="download">

| Build | Architecture | File |
| --- | --- | --- |
| Universal | `arm64-v8a`, `armeabi-v7a` (+ x86 emulator libs) | `whalion-universal-release.apk` |
| Modern phones | `arm64-v8a` | `whalion-arm64-v8a-release.apk` |
| Older phones | `armeabi-v7a` | `whalion-armeabi-v7a-release.apk` |

Grab them from the [latest release](https://github.com/fleurdeur/whalion/releases/latest). Minimum Android 8.0 (API 26). The APKs are signed with the Whalion release key; the certificate SHA-256 fingerprint is published with each release.

</div>

## Build from source

**Requirements:** JDK 17+ (JDK 21 is used for builds), Android SDK 36, Gradle wrapper included.

```bash
# Debug
./gradlew :app:assembleDebug

# Signed release (reads signing/keystore.properties, ignored by git)
./gradlew :app:assembleRelease
```

On Windows use `gradlew.bat`. Release builds enable R8 and resource shrinking. The signing file is never committed:

```properties
# signing/keystore.properties
storeFile=signing/whalion-release.jks
storePassword=...
keyAlias=whalion
keyPassword=...
```

Credentials can also come from Gradle properties: `whalion.storeFile`, `whalion.storePassword`, `whalion.keyAlias`, `whalion.keyPassword`.

ABI splits produce a universal APK plus `arm64-v8a` and `armeabi-v7a` APKs.

Unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

## Privacy

- **No account, no analytics, no ad SDK.**
- **No guess upload.** Answers are checked on-device for the offline bank, or against the public source article for live questions. Whalion has no server of its own.
- **Bounded network use.** Live question generation is throttled into small batches; answer checks use short timeouts and are cached. If the network is missing, the signed offline bank takes over.
- **Local profile only.** Streaks, gems, Fish-Dex residents and settings live in DataStore on the device. Export is a local JSON share. Delete wipes the local database and preferences.
- **Optional switches.** Living questions and Open Water lookup can each be turned off in Settings.

## Accessibility

- TalkBack labels for hearts, tiers, depth, prompt cards, timer and answer field.
- 48 dp touch targets, scrollable cards and no colour-only meaning.
- Optional OpenDyslexic body font with extra line spacing, alongside the Press Start 2P pixel headings.
- Voice answers use the Android speech recognizer; spelling suggestions come from a neutral dictionary, never from answer data.
- Reduce motion stops the drifting ocean, whale bob and non-essential transitions while keeping the game fully playable.

## Honest limits

- Puffer Party is pass-and-play, bots, or devices on the same local Wi-Fi. There is no online matchmaking or public room directory.
- The content update endpoint is intentionally unset. The app verifies the bundled signed content; the signed delta install path exists for a future hosted feed.
- Rankings, leagues, friend graphs and cloud sync are not present by design.
- UI copy and bundled prompts are English. The live layer follows English Wikipedia.
- Live questions depend on public Wikipedia, jsDelivr and World Bank availability. The Krillion daily feed is best-effort: if it is missing or the prompt cannot be mapped, the generated daily set is used. The offline fallback is deliberate, not an afterthought.
- The semantic acceptance layer is intentionally generous. If a Wikipedia description is broad enough to fit the prompt, the answer counts; a rare false positive is preferable to telling a player who knew the answer that they were wrong.
- Whalion is an independent tribute to Krillion and is not affiliated with it. Krillion and its marks belong to their respective owners.

## Credits

- **Design and code:** [fleurdeur](https://github.com/fleurdeur)
- **Daily prompts and format inspiration:** [Krillion](https://krillion.io)
- **Live data:** [Wikimedia](https://www.wikimedia.org/), [Wikipedia](https://www.wikipedia.org/), [mledoze/countries](https://github.com/mledoze/countries), [World Bank](https://data.worldbank.org/)
- **Type:** Press Start 2P, OpenDyslexic

---

<div align="center"><sub>Built for people who like being asked something they almost know.</sub></div>
