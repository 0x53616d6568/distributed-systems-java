# Reconstructed changes

Local project `NULL//ACCESS` (`com.nullaccess`, Java 21 + Spring Boot 3.5) reconstructed as a single clean
commit and pushed. `target/` build output and IDE files are excluded via `.gitignore`.

## Push target and reconciliation

- Pushed to `https://github.com/0x53616d6568/distributed-systems-java` on branch **`null-access`** (not `main`).
- Remote `main` contains a **separate** ENICAR course scaffold (`edu.enicar.distributed`, French README, a
  `distributed-systems-java-1.0-SNAPSHOT` skeleton, `App.java`/`AppTest.java`, `TODO.md`, `WORKFLOW.md`,
  `docs/REPORT_OUTLINE.md`). It is **not** a base for this project and is left untouched; `null-access` holds
  this project as a full snapshot. Per the remote README workflow, a pull request versus `main` can be opened,
  but a merge is not automatic.
- Remote `main` is preserved; nothing on it was force-pushed or rewritten.

## What was validated against the READMEs

- **This project's `README.md`** (reconstructed + corrected): test count corrected `109` → `113`; per-class
  counts corrected (`MatchEngineTest` 29, `GameConfigTest` 7, `GameConfigValidatorTest` 8,
  `SnapshotFactoryTest` 9); `scripts/e2e-solo.mjs` added to the project layout and testing section; **solo
  mode** documented in features and per-room rules; version/build/test/E2E instructions re-checked.
- **Remote `README.md`** (`distributed-systems-java`, private): read; its assignment requirements (Part 1
  distributed-algorithm simulator — Lamport, vector clocks, Chandy–Lamport, Ricart–Agrawala, deadlock;
  Part 2 socket/thread Java app; report/presentation; `edu.enicar.distributed`; JDK 17 + Maven) describe a
  **different** deliverable than `NULL//ACCESS`. They are not satisfied by this push; main is preserved.
- **Protocol/docs consistency:** `docs/PROTOCOL.md` updated for `solo`; snapshot `config.solo`;
  `docs/SKILLS.md`, `docs/CURRICULUM.md`, `docs/LAN-SETUP.md`, `docs/ART-DIRECTION.md` retained.

## Feature change set — SOLO MODE (reconstructed diff)

### Backend
- `GameConfig` (`src/main/java/com/nullaccess/game/GameConfig.java`): new trailing `boolean solo`; `defaults()`
  sets `false`.
- `MatchEngine.start` (`.../game/MatchEngine.java`): start gate `minimumPlayers = solo ? 1 : props.minPlayers()`.
- `MatchEngine.resolve`/`advance`: solo branch — session ends only when the sole operator's `hearts <= 0`;
  eliminated=true, placement=1, `winnerId`=solo player, `finish(...)`; correct solo answers continue; generic
  "≤1 alive" auto-finish suppressed for solo (`!solo`).
- `SnapshotFactory` (`.../transport/SnapshotFactory.java`): `ConfigView` + `solo`; wired into snapshot.

### Client (`src/main/resources/static`)
- `js/views/rules.js`: `solo` draft default, `normalizeDraft`, `read`, applied `data-toggle="solo"`.
- `index.html`: `tplRules` `data-toggle="solo"` toggle "SOLO SESSION — PLAY THE HOST ALONE".
- `js/views/lobby.js` (`renderLobby`): solo-aware start gate `enough`/`readyToStart`, status line, empty
  state, config summary `SOLO` row. (No backend "min players" change required; `min-players` stays 2 default,
  relaxed only when `solo`.)

### Tests (+4 → 113 total, all green)
- `MatchEngineTest.soloSessionStartsWithTheHostAloneAndEndsWhenHeartsRunOut` (+caught/fixed a real bug:
  `advance()` alive-count auto-finish).
- `GameConfigTest.soloDefaultsToFalseAndCanBeEnabled`.
- `GameConfigValidatorTest.acceptsASoloConfiguration`.
- `SnapshotFactoryTest.configSurfacesTheSoloFlag`.
- Existing `new GameConfig(...)` call sites updated for the new arity (main + test).

### Scripts
- `scripts/e2e-solo.mjs`: real-socket solo E2E; bank-aware correct/wrong answer reconstruction; 16 checks.

### Docs
- `docs/PROTOCOL.md`: `solo` in create/`CONFIG_UPDATE`/snapshot `config`, semantics.
- `README.md`: solo feature + corrected test counts + `e2e-solo`.
- `docs/SKILLS.md`: skills sources + routing (pre-existing build deliverable).

## Solo semantics
- Host enables **solo** → match can start with the host alone.
- Host plays until hearts run out; **correct answer continues to next turn** (no auto-finish); a wrong answer
  or timeout burns exactly one heart; at `hearts == 0` session ends, **solo survivor wins**, single-entry
  rankings; `config.solo` is visible in every snapshot; all authority remains server-side.

## Verification results (this environment)
- `mvnw test` → **113 tests, 0 failures**, BUILD SUCCESS.
- `mvnw -DskipTests package` → BUILD SUCCESS, `target/null-access.jar`.
- `node scripts/e2e-match.mjs` → **136/136** (multiplayer regression on solo-enabled build).
- `node scripts/e2e-solo.mjs` → **16/16**, SOLO E2E PASSED.
- In-browser smoke: page loads; host form; solo toggle; room creation; room view.
- Server restarted clean; `GET /api/health` → `status=ok rooms=0 questions=140 modules=33`.
