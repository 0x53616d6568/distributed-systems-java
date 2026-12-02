# NULL//ACCESS — Skills & Agent Playbook

This document records the agent-skill sources that drove the build of NULL//ACCESS, which of them
were actually applied, and how the playbook is maintained. It is the skill-side companion to
[ART-DIRECTION.md](ART-DIRECTION.md) (the visual brief) and [PROTOCOL.md](PROTOCOL.md) (the machine
contract); gameplay discipline comes from the routed game-development skills themselves.

---

## 1. Source table

| # | Source | URL | License | Status | Install route |
| --- | --- | --- | --- | --- | --- |
| 1 | **claude-skill-registry** (catalog) | `majiayu000/claude-skill-registry` — <https://github.com/majiayu000/claude-skill-registry> | MIT | **Catalog / browse only** in this build. Searchable catalog with source-linked guides and generated registry artifacts; no single runtime skill was installed from it during this project. | n/a (catalog) |
| 2 | **Agent Team Plugins** (team workflow source) | `DavinciDreams/Agent-Team-Plugins` — <https://github.com/DavinciDreams/Agent-Team-Plugins> (repo now canonicalizes to **MonumentalSystems/Atlas-Agent-Teams**) | MIT | Referenced for the multi-agent team workflow; not a game-logic skill. Used conceptually for the engine→discipline→genre composition step. | Claude Code plugin marketplace |
| 3 | **awesome-gamedev-agent-skills** (main set) | `gamedev-skills/awesome-gamedev-agent-skills` — <https://github.com/gamedev-skills/awesome-gamedev-agent-skills> | **Apache-2.0** | **Installed and actively used.** 79 game-dev skills plus a master router, checked against real engines. Local install root: `C:\Users\samee\.claude\skills` (84 skill entries incl. router, art, feel, audio, input, performance, AI, testing). | `npx skills add gamedev-skills/awesome-gamedev-agent-skills` |
| 4 | **Game Development** (marketplace skill) | <https://mdskills.ai/skills/game-development> — by **sickn33** — <https://github.com/sickn33/game-development> (per mdskills listing) | MIT | **Browsed and routed.** The mdskills marketplace entry is the "Game Development orchestrator" that routes to platform-specific skills. During this build it resolved to the same families later covered by the awesome-gamedev set; no separate install was kept. | `npx mdskills install sickn33/game-development` |
| 5 | **MCP Market** (discovery source) | <https://mcpmarket.com/skills> (game-development category) | n/a (directory) | **Discovery only.** Browsed the Game Development category for candidate skills; no runtime MCP server was wired into the build. | n/a (directory) |
| 6 | **three-agent-skills** | `emalorenzo/three-agent-skills` — <https://github.com/emalorenzo/three-agent-skills> | MIT | **Not applicable.** Three.js/R3F-only skill set; NULL//ACCESS uses plain HTML/CSS/ES modules and no renderer framework. | n/a (not needed) |

### Source notes and honest status

- **awesome-gamedev-agent-skills** is the spine of this build. Its router (`router`) fingerprints the
  target, classifies the task, resolves the minimal specialized set, reads only the chosen skill
  bodies, then composes engine → discipline → genre → workflow. That exact sequence was followed for
  UI/UX, game feel, audio, input, performance, security and testing work.
- **mdskills.ai** and **MCP Market** supplied the marketplace/discovery layer; the adopted runtime
  content came from the awesome set, which keeps licensing and philosophy consistent (Apache-2.0,
  engine-agnostic prose).
- **claude-skill-registry** and **Agent Team Plugins** were consulted for catalog and team-workflow
  context; neither contributed code-level guidance during this build.

---

## 2. Applied-skill → artifact map

| Agent skill (source) | Question it answered during the build | Artifact(s) it drove |
| --- | --- | --- |
| **router** (`awesome-gamedev-agent-skills`) | Which skill applies to "build a game"? | Dispatched the whole build: picked a vanilla-JS browser client + Java backend instead of an engine-specific client, and composed backend authority + client render layers. See `docs/ART-DIRECTION.md` §11 CSS map and the project layout docs. |
| **game-ui-ux** (`awesome-gamedev-agent-skills`) | How should menus, lobby, HUD, question card, results be structured for playability and accessibility? | `src/main/resources/static/js/views/*` (title/create/join/lobby/game/resolution/results/rules), `static/css/{layout,components,screens,theme}.css`, `static/index.html` templates, keyboard & focus patterns, live regions. |
| **game-feel** (`awesome-gamedev-agent-skills`) | How does it feel when the operator answers? | Feedback choreography: correct/wrong flash + shake, heart-break animation, winner rise, countdown slam, option-press micro-interaction, toast choreography. `static/js/fx.js`, `static/css/animations.css`, `static/js/audio.js`. |
| **audio-design** (`awesome-gamedev-agent-skills`) | How to make the room feel alive without assets? | Generated WebAudio cues (no audio files shipped); UI/device sounds (countdown tick, answer, error, win) synthesized at runtime; mute state. |
| **input-systems** (`awesome-gamedev-agent-skills`) | How do keys/buttons/touch map to intent? | `static/js/app.js` keyboard handler (`1`–`6`, `T`/`F`, `H`, `Enter`, `Esc`), button wiring, touch-friendly 44px targets, input buffering/feel hooks where relevant. |
| **performance-optimization** (`awesome-gamedev-agent-skills`) | Frame budget and asset cost? | Chose CSS-only atmosphere (world layers, no raster images, no heavy canvas) → single-class CSS animations; kept JS modules small and stateful; avoided layout thrash. |
| **secure-code-guardian** (opencode security skill) | Hardening? | Rate limits (create/join/WS), session tokens, name sanitization, answer-leak prevention in snapshots, CSP/security headers, reconnect grace. `security/`, `transport/SnapshotFactory`, `config/SecurityHeadersFilter`. |
| **test-master** (opencode testing skill) | How to structure tests? | Test architecture: deterministic harnesses (`support/GameHarness`, `MutableClock`, `ManualTurnScheduler`, `FakeQuestionRepository`), one class per concern, real-socket E2E (`scripts/e2e-match.mjs`). |
| **game-ai** / **game-feel** (adjacent) | Turn/decision choreography. | Turn pacing via server timers; elimination pacing. |
| **game-jam** / **prototype-fast** (adjacent) | Scope control during build. | Phase ordering (MVP → polish → docs) kept within one session. |

### Not applied (and why)

- **threejs-\*** / **generate2dmedia** / **generate2dsprite** / **video2dsprite** / **codeart2d** /
  **generate2dmap**: artwork route is CSS-only; image generation had no usable route in this
  environment. The art skill families were consulted conceptually and then the CSS-only fallback was
  used (`docs/ART-DIRECTION.md`).
- **fps-shooter**, **platformer**, **tower-defense**, **roguelike**, **card-game**, **rpg**, **visual-novel**,
  **survival-crafting**, **puzzle**, **dialogue-systems**: the genre families not represented by the
  quiz-party design; only adjacent pieces (game-ai for turn decisions, dialogue-adjacent copy for
  the "field manual") surfaced.

---

## 3. Routing map used for this build

```
Request
  → router (engine detection: "none — vanilla JS browser client + Java server")
  → task classification: backend authority, client render, art direction, game feel, audio, input, perf, security, testing
  → minimal skill set resolved per task:
      backend authority / fairness   → protocol + test-master + secure-code-guardian
      UI/UX, menus, HUD              → game-ui-ux
      feedback, juice, motion       → game-feel, audio-design
      input, keyboard, touch       → input-systems
      atmosphere, palette, type    → game-ui-ux + art direction doc
      security, rate limits        → secure-code-guardian
      test architecture            → test-master
      scope / rapid prototyping   → game-jam, prototype-fast
```

The resolved set was applied without re-routing; the only deliberate pivot was engine choice
(framework-free client), which the router recorded as a valid fallback for "custom/proprietary or
no-engine" targets.

---

## 4. Rules for extending the playbook

1. **Route before you build.** At the start of any new feature that touches gameplay, use the
   installed `router` skill and read the resolved skill(s) before writing code.
2. **Read, then compose.** Per the router: open only the chosen `SKILL.md`, pull `references/` on
   demand, compose engine → discipline → genre → workflow, don't re-teach from memory.
3. **Stay engine-agnostic where the game allows.** NULL//ACCESS keeps the authoritative simulation in
   one place and renders from snapshots; prefer adding a discipline skill (feel, UI, audio, perf) over
   forking per-engine code.
4. **Security skills stay mandatory.** Any new player-facing feature must pass the
   secure-code-guardian checklist (answer secrecy, rate limits, token handling, sanitization, CSP).
5. **Tests stay in the test-master structure.** New gameplay behaviour ships with a harness-level test
   first; new transports get protocol tests.
6. **Art direction stays CSS-first.** Do not introduce image/audio assets without checking the art and
   audio skill references and updating `docs/ART-DIRECTION.md`.
7. **Keep docs current.** Skill changes that alter a discipline must update the matching doc:
   `docs/ART-DIRECTION.md` (art/feel), `docs/PROTOCOL.md` (transport), `docs/CURRICULUM.md` (content).

---

## 5. Source attribution summary

| Source | Contribution to NULL//ACCESS | License |
| --- | --- | --- |
| gamedev-skills/awesome-gamedev-agent-skills | Primary design + discipline guidance (router, UI, feel, audio, input, perf, AI, testing) | Apache-2.0 |
| sickn33 / mdskills (game-development) | Orchestration/routing concept adopted during discovery | MIT |
| majiayu000/claude-skill-registry | Catalog/discovery context | MIT |
| MonumentalSystems/Atlas-Agent-Teams (Agent Team Plugins) | Team workflow model | MIT |
| emalorenzo/three-agent-skills | Rejected — out of scope (no renderer framework) | MIT |
| MCP Market | Discovery only | directory |

---

## 6. Continuing the build with skills

- For gameplay feel work: load the **game-feel** skill.
- For HUD/menus/accessibility: load the **game-ui-ux** skill.
- For new sensory direction: load the **audio-design** skill (or **generate2dsprite**/**generate2dmedia**
  only if artwork is actually requested).
- For performance work: load **performance-optimization**.
- For new input schemes: load **input-systems**.
- For new backend authority/security behaviour: load **secure-code-guardian`.
- For new tests or coverage strategy: load **test-master**.
- For AI/turn-decision design: load **game-ai**.
- For anything ambiguous: run the **router** first.
