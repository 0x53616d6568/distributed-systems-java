# NULL//ACCESS

**A LAN-only, server-authoritative university knowledge trial for 2–6 players.**

Six operators. One grimy terminal room. A curriculum's worth of questions and a shrinking row of hearts. Answer on your turn, burn a 50:50, survive the clock, and be the last operator standing.

NULL//ACCESS is a local-network party game built for a classroom, a lab or a student lounge. One laptop runs the Java server; everyone else joins from a phone or another laptop through a browser. No cloud account, no internet dependency, no app install.

```
  ███╗   ██╗██╗   ██╗██╗     ██╗     ██╗     █████╗  ██████╗ ██████╗███████╗███████╗███████╗
  ████╗  ██║██║   ██║██║     ██║     ██║    ██╔══██╗██╔════╝██╔════╝██╔════╝██╔════╝██╔════╝
  ██╔██╗ ██║██║   ██║██║     ██║     ██║    ███████║██║     ██║     █████╗  ███████╗███████╗
  ██║╚██╗██║██║   ██║██║     ██║     ██║    ██╔══██║██║     ██║     ██╔══╝  ╚════██║╚════██║
  ██║ ╚████║╚██████╔╝███████╗███████╗██║    ██║  ██║╚██████╗╚██████╗███████╗███████║███████║
  ╚═╝  ╚═══╝ ╚═════╝ ╚══════╝╚══════╝╚═╝    ╚═╝  ╚═╝ ╚═════╝ ╚═════╝╚══════╝╚══════╝╚══════╝
```

---

## What is in the box

| Area | Detail |
| --- | --- |
| Players | 2–6, one room code, join from any modern browser |
| Match | Turn-based questions, timed turns, hearts, elimination, last operator standing |
| Question bank | **140 reviewed questions**, **33 modules**, all **3 academic years**, **6 semesters** |
| Formats | 130 multiple-choice, 5 true/false, 5 numeric (with tolerance) |
| Power-up | 50:50 — burns two wrong options on a multiple-choice turn |
| Authority | Every timer, answer, heart, score and winner is decided by the server |
| Transport | HTTP for session grants, raw JSON WebSocket for live state |
| Frontend | Plain HTML, CSS and ES modules — no framework, no build step |
| Backend | Java 21, Spring Boot 3.5, single process, in-memory rooms |
| Network | LAN only; the client never calls a third-party service at runtime |
| Tests | 113 automated Java tests + a 136-check real-socket end-to-end match + a 16-check solo match |
| Art | Dark industrial game-show / hacking-room set, tungsten amber, CRT panels, film grain |

### Documentation

| Document | Contents |
| --- | --- |
| [docs/PROTOCOL.md](docs/PROTOCOL.md) | HTTP API, WebSocket envelopes, phases, errors, reconnect rules |
| [docs/CURRICULUM.md](docs/CURRICULUM.md) | Module map, question schema, coverage, validation and authoring |
| [docs/LAN-SETUP.md](docs/LAN-SETUP.md) | Host setup, firewall, classroom runbook, troubleshooting |
| [docs/ART-DIRECTION.md](docs/ART-DIRECTION.md) | Palette, type, atmosphere, component and accessibility rules |
| [docs/SKILLS.md](docs/SKILLS.md) | Skills sources used, routing map and how to extend the playbook |

---

## Quick start

### Requirements

- **JDK 21 or newer** (the build targets Java 21; it has also been verified on JDK 25).
- No separate Maven install: the Maven wrapper is committed.
- A laptop and a LAN. Phones and guests only need a browser.

### Build and run

Windows (PowerShell):

```powershell
.\mvnw.cmd clean package
java -jar target\null-access.jar
```

macOS / Linux:

```bash
./mvnw clean package
java -jar target/null-access.jar
```

Then open:

- **Host machine:** <http://localhost:8080>
- **Everyone else:** `http://<host-lan-ip>:8080` — the startup banner prints the exact address.

The server binds `0.0.0.0:8080`. To use another port:

```powershell
$env:PORT = 9090
java -jar target\null-access.jar
```

### Development loop

The `dev` profile serves the client straight from `src/main/resources/static/`, so HTML/CSS/JS edits appear on refresh without repackaging:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Java or question-bank changes still require a rebuild and restart.

---

## How a match runs

1. **Create** — the host picks a display name and a room is issued a four-character code such as `DHYK`.
2. **Join** — guests enter the code (or open the invite link `/?room=DHYK`) and choose a name.
3. **Ready** — every guest marks ready; the host is always ready. The host can edit rules until start.
4. **Start** — the server locks the rules, deals hearts, and runs a countdown.
5. **Turns** — join order decides who answers. The active player gets a question and a deadline.
6. **Resolve** — the server judges the answer, reveals the correct answer and explanation, applies score or heart loss, and advances.
7. **Eliminate** — at zero hearts a player is out; the match ends when one operator remains.
8. **Rematch** — the room returns to the lobby with fresh hearts; guests re-ready and play again.

A correct answer awards score and a 50:50 charge (capped at three). A wrong answer or a timeout costs exactly one heart. Eliminated players may keep watching when the host allows it.

### Formats

- **Multiple choice** — four options; served order is shuffled per turn.
- **True / false** — two options; `T` and `F` work as shortcuts.
- **Numeric** — a decimal value with a server-side tolerance; `,` or `.` is accepted.

Keyboard: `1`–`6` select an option, `T`/`F` answer true/false, `H` fires the 50:50, `Enter` submits a numeric answer.

---

## Features

### Game
- 2–6 players, four-character room codes, invite links.
- Host-only start, rule editing, skip and close.
- Year / semester / module / difficulty filters.
- Configurable hearts (1–5) and turn clock (10/15/20/30/45 s).
- 50:50 power-up, optional per room; one charge to start, more for correct answers.
- Last-player-standing finish with placements and a ranked results table.
- Rematch without recreating the room.
- Solo mode: the host can run a match alone against the question clock, hearts and scoring. Useful for practice, demos and testing.

### Fairness and safety
- Authoritative timers; late answers are rejected and scored as timeouts.
- Duplicate answers rejected by question id and client request id.
- Off-turn answers rejected.
- Correct answers never appear in a client snapshot before resolution.
- Session tokens are 256-bit, URL-safe, and never echoed in state.
- Reconnect grace of 60 seconds with a single live session per player.
- Sanitised display names (Unicode letters/numbers, 2–20 characters).
- Sliding-window rate limits on room creation, joins and WebSocket messages.
- CSP, `nosniff`, `DENY` framing, no-referrer and restrictive permissions headers.

### Client
- Single-page app: title, create, join, lobby, countdown, question, resolution, results.
- Responsive from phone portrait to projector.
- CSS-only industrial set: bulb, cone, pipes, CRT, grain, scanlines, vignette, dust.
- Self-hosted fonts, no external requests.
- Keyboard shortcuts, focus-visible states, reduced-motion support, live regions.
- Reconnect banner and graceful session restoration from `localStorage`.

---

## Project layout

```
.
├─ pom.xml                     Maven build, Spring Boot 3.5.16, Java 21
├─ mvnw / mvnw.cmd             Maven wrapper
├─ scripts/
│  ├─ e2e-match.mjs            Real HTTP + WebSocket full-match test
│  └─ e2e-solo.mjs             Real HTTP + WebSocket solo-session test
├─ docs/                       Protocol, curriculum, LAN, art, skills
└─ src/
   ├─ main/java/com/nullaccess/
   │  ├─ config/               Clock, properties, Jackson, security headers, WebSocket
   │  ├─ game/                 MatchEngine, Turn, Resolution, config, scheduler
   │  ├─ player/               Authoritative player state
   │  ├─ question/             JSON bank, filters, validator, curriculum index
   │  ├─ room/                 Room, RoomService, room-code generator
   │  ├─ security/             Names, tokens, rate limiting
   │  ├─ transport/            WebSocket controller, snapshots, error envelopes
   │  └─ web/                  REST controllers, LAN discovery, exception mapping
   ├─ main/resources/
   │  ├─ application.yml       Production defaults
   │  ├─ application-dev.yml   Source-served client for development
   │  ├─ questions/            140-question bank + curriculum index
   │  └─ static/               index.html, CSS, ES modules, fonts, favicon
   └─ test/java/com/nullaccess/
      ├─ support/              Deterministic harness, clock, scheduler, fake bank
      ├─ game/                 Engine, config and validator tests
      ├─ room/                 Room service tests
      ├─ question/             Bank integrity tests
      ├─ security/             Name validation tests
      ├─ transport/            Snapshot and WebSocket protocol tests
      └─ web/                  HTTP contract and security-header tests
```

---

## Configuration

Defaults live in [`src/main/resources/application.yml`](src/main/resources/application.yml) under `nullaccess`:

| Key | Default | Meaning |
| --- | --- | --- |
| `protocol-version` | `1` | WebSocket protocol version |
| `reconnect-grace-seconds` | `60` | Seat reservation after a drop |
| `answer-resolution-millis` | `3200` | Answer reveal window |
| `countdown-millis` | `2200` | Match countdown |
| `turn-transition-millis` | `1100` | Gap between turns |
| `room-idle-minutes` | `45` | Idle-room sweep |
| `max-rooms` | `200` | Concurrent room cap |
| `max-players` | `6` | Seats per room |
| `min-players` | `2` | Players needed to start |

Any Spring Boot property can be overridden on the command line:

```powershell
java -jar target\null-access.jar --server.port=9090 --nullaccess.reconnect-grace-seconds=90
```

Per-room rules are chosen in the lobby, not in configuration: hearts, turn clock, year/semester/module filters, difficulty band, repeats, 50:50, spectating, host skip and solo.

---

## Testing

### Automated suite

```powershell
.\mvnw.cmd test
```

113 tests across nine classes, with no sleeps and no Spring context in the gameplay tests:

- `MatchEngineTest` (29) — turns, scoring, hearts, timeout, duplicates, 50:50, numeric tolerance, elimination, rematch, filters, rounds, solo.
- `RoomServiceTest` (24) — creation, joins, codes, names, capacity, reconnect, ready, rules, leave/close, isolation.
- `QuestionBankTest` (12) — integrity, coverage, metadata, formats, filters.
- `ApiIntegrationTest` (11) — HTTP contract, status codes, security headers.
- `GameConfigTest` (7), `GameConfigValidatorTest` (8), `PlayerNamesTest` (8), `SnapshotFactoryTest` (9), `WebSocketProtocolTest` (5).

### End-to-end match

With the server running:

```powershell
node scripts/e2e-match.mjs
```

Node 22+ is required (global `fetch` and `WebSocket`). The script reads the authored bank to derive correct answers, then drives three real WebSocket clients through a full match: 50:50, correct and wrong answers, a spectator rejection, a duplicate rejection, heart loss, elimination, a timeout, last-player-standing, rankings, rematch and room close. It asserts **136 checks** and exits non-zero on any failure.

Set `BASE_URL` to test another host:

```powershell
$env:BASE_URL = "http://192.168.1.20:8080"
node scripts/e2e-match.mjs
```

### Solo session match

With the server running:

```powershell
node scripts/e2e-solo.mjs
```

Node 22+ is required. Drives a real WebSocket solo session end-to-end: a host-only start, correct answers, heart loss and the final-heart finish. Asserts **16 checks** and exits non-zero on any failure.

---

## Security posture

- The server is the only source of truth; clients render snapshots.
- Answers, explanations and correctness flags are withheld until the resolution phase.
- Room codes avoid `I`, `O`, `0` and `1` so they can be read aloud.
- Session tokens live in `localStorage` and travel in the `HELLO` frame or `X-Session-Token` header, never in a URL or snapshot.
- A second live socket for the same player is refused with `SESSION_IN_USE`.
- The app is designed for a trusted LAN. It is not hardened for exposure to the public internet: use it behind the LAN, not a port-forward.

See [docs/PROTOCOL.md](docs/PROTOCOL.md) for the complete contract.

---

## Curriculum note

The 33-module map is a **seed curriculum** for a three-year engineering programme (ENICAR — École Nationale d'Ingénieurs de Carthage). Codes, titles and semester placement are planning placeholders. Before a graded or officially assessed event, reconcile the map and every question against the current official syllabus and have a subject lecturer sign off the review status.

The bank is data, not code: add or correct questions in `src/main/resources/questions/year-*.json`, then run the tests. The server refuses to start on a malformed bank. See [docs/CURRICULUM.md](docs/CURRICULUM.md).

---

## Credits

- Design and implementation: NULL//ACCESS project.
- Built with Java 21, Spring Boot, and a dependency-free browser client.
- Art direction follows the dark industrial game-show brief in [docs/ART-DIRECTION.md](docs/ART-DIRECTION.md).
- Skill sources and attribution: [docs/SKILLS.md](docs/SKILLS.md).

NULL//ACCESS is an educational project. It is not affiliated with any television format or game show.
