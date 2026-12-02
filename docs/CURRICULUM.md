# NULL//ACCESS — Curriculum & Question Bank

The bank is **data**, not code. It ships as JSON under `src/main/resources/questions/`, is validated at startup, and can be extended without touching the engine.

Current state:

| Metric | Value |
| --- | --- |
| Reviewed questions | **140** |
| Curriculum modules | **33** |
| Academic years | 3 |
| Semesters | 6 (2 per year) |
| Multiple-choice | 130 |
| True/false | 5 |
| Numeric | 5 |
| Difficulty 1 / 2 / 3 / 4 | 55 / 71 / 14 / 0 |

> **Caveat — read before a graded event.** The module map is a *seed curriculum* for a three-year engineering programme at ENICAR (École Nationale d'Ingénieurs de Carthage). Codes, titles and semester placement are planning placeholders. Reconcile every module and question with the current official syllabus and have a subject lecturer sign off before using the game for assessment.

---

## 1. Files

| File | Role |
| --- | --- |
| `questions/curriculum-index.json` | Institution, note, version and the 33 module definitions |
| `questions/year-1.json` | 42 questions |
| `questions/year-2.json` | 46 questions |
| `questions/year-3.json` | 52 questions |

The three year files are loaded in filename order and merged. Question ids must be globally unique.

### `curriculum-index.json`

```json
{
  "version": 1,
  "institution": "ENICAR — École Nationale d'Ingénieurs de Carthage",
  "note": "Seed curriculum map for the three-year engineering programme…",
  "modules": [
    {
      "id": "MTH101",
      "name": "Mathematics I",
      "year": 1,
      "semester": 1,
      "family": "mathematics",
      "description": "Limits, derivatives, integrals and sequences."
    }
  ]
}
```

### A question

```json
{
  "id": "MTH101-005",
  "academicYear": 1,
  "semester": 1,
  "moduleId": "MTH101",
  "moduleName": "Mathematics I",
  "chapter": "Integration",
  "learningOutcome": "Evaluate a definite integral",
  "category": "mathematics",
  "difficulty": 2,
  "type": "numeric",
  "prompt": "Evaluate the definite integral of f(x) = 2x from x = 0 to x = 3.",
  "options": [],
  "correctValue": 9,
  "tolerance": 0.01,
  "explanation": "The antiderivative of 2x is x²; evaluating from 0 to 3 gives 3² − 0² = 9.",
  "sourceReference": "MTH101 - integration",
  "reviewStatus": "reviewed",
  "version": 1
}
```

For multiple-choice use `options` (exactly four) and `correctOption` (0–3). For true/false use exactly two options and `correctOption` 0 or 1.

---

## 2. Metadata contract

| Field | Type | Rules |
| --- | --- | --- |
| `id` | string | Unique, stable, `MODULE-NNN` convention |
| `academicYear` | int | 1–3, must equal the module's year |
| `semester` | int | 1–2, must equal the module's semester |
| `moduleId` | string | Must exist in `curriculum-index.json` |
| `moduleName` | string | Display name; kept in sync with the module |
| `chapter` | string | Non-blank topic label |
| `learningOutcome` | string | Non-blank outcome statement |
| `category` | string | Family used by analytics/UI (e.g. `signals`) |
| `difficulty` | int | 1 (foundation) … 4 (advanced) |
| `type` | enum | `multiple-choice`, `true-false`, `numeric` |
| `prompt` | string | Non-blank; plain text |
| `options` | string[] | 4 for MC, 2 for true/false, empty for numeric |
| `correctOption` | int | Index into `options`; omitted for numeric |
| `correctValue` | number | Required for numeric |
| `tolerance` | number | Required for numeric, non-negative |
| `explanation` | string | Non-blank; shown after resolution |
| `sourceReference` | string | Non-blank; lecture, chapter or reference |
| `reviewStatus` | string | Must be `reviewed` for production startup |
| `version` | int | ≥ 1; bump on any edit |

Difficulty is an authoring judgement, not a statistical calibration:

- **1 — Foundation:** recall or one-step application.
- **2 — Core:** two-step application or a standard derivation.
- **3 — Advanced:** multi-concept reasoning, edge cases, quantitative work.
- **4 — Stretch:** reserved for genuinely hard synthesis; currently unused.

---

## 3. Coverage

| Year | Semester | Modules | Questions |
| --- | --- | ---: | ---: |
| 1 | 1 | 5 | 21 |
| 1 | 2 | 5 | 21 |
| 2 | 1 | 5 | 22 |
| 2 | 2 | 6 | 24 |
| 3 | 1 | 6 | 27 |
| 3 | 2 | 6 | 25 |
| **Total** | | **33** | **140** |

### Module map

| Code | Module | Year | Sem | Family | Qs |
| --- | --- | ---: | ---: | --- | ---: |
| CSC101 | Programming I | 1 | 1 | programming | 4 |
| ELE101 | Circuit Analysis I | 1 | 1 | electrical | 4 |
| ENG101 | Engineering Practice & Communication | 1 | 1 | engineering-practice | 4 |
| MTH101 | Mathematics I | 1 | 1 | mathematics | 5 |
| PHY101 | Physics I — Mechanics | 1 | 1 | physics | 4 |
| CSC102 | Programming II | 1 | 2 | programming | 4 |
| DIG101 | Digital Logic | 1 | 2 | digital | 5 |
| ELE102 | Circuit Analysis II | 1 | 2 | electrical | 4 |
| MTH102 | Mathematics II | 1 | 2 | mathematics | 4 |
| PHY102 | Physics II — Electromagnetism | 1 | 2 | physics | 4 |
| ARC201 | Computer Architecture | 2 | 1 | architecture | 4 |
| CSC201 | Data Structures | 2 | 1 | algorithms | 4 |
| MTH201 | Discrete Mathematics | 2 | 1 | mathematics | 4 |
| NET201 | Computer Networks I | 2 | 1 | networking | 5 |
| SIG201 | Signals and Systems | 2 | 1 | signals | 5 |
| ANA201 | Analog Electronics | 2 | 2 | analog | 4 |
| CSC202 | Algorithms | 2 | 2 | algorithms | 4 |
| DB201 | Databases | 2 | 2 | data | 4 |
| MCU201 | Microcontrollers | 2 | 2 | embedded | 4 |
| NET202 | Network Protocols | 2 | 2 | networking | 4 |
| OS201 | Operating Systems | 2 | 2 | systems | 4 |
| AI301 | Artificial Intelligence | 3 | 1 | ai | 4 |
| DSP301 | Digital Signal Processing | 3 | 1 | signals | 5 |
| EMB301 | Embedded Systems | 3 | 1 | embedded | 5 |
| NET301 | Telecommunications | 3 | 1 | telecom | 4 |
| SEC301 | Cybersecurity | 3 | 1 | security | 5 |
| SWE301 | Software Engineering | 3 | 1 | software | 4 |
| AI302 | Machine Learning | 3 | 2 | ai | 5 |
| CTL301 | Control Systems | 3 | 2 | control | 4 |
| EMB302 | Real-Time Embedded Systems | 3 | 2 | embedded | 4 |
| IOT301 | IoT & Instrumentation | 3 | 2 | embedded | 4 |
| PRJ301 | Capstone Engineering Project | 3 | 2 | engineering-practice | 4 |
| TEL302 | Wireless Communications | 3 | 2 | telecom | 4 |

### Format coverage

Numeric items:

| Id | Module | Prompt theme | Answer | Tolerance |
| --- | --- | --- | ---: | ---: |
| MTH101-005 | Mathematics I | Definite integral | 9 | 0.01 |
| SIG201-005 | Signals and Systems | Nyquist rate (Hz) | 400 | 0.5 |
| DSP301-001 | Digital Signal Processing | Nyquist frequency at 8 kHz (Hz) | 4000 | 1 |
| DSP301-005 | Digital Signal Processing | 8-bit ADC resolution (mV) | 19.53 | 0.05 |
| AI302-005 | Machine Learning | Classification accuracy (%) | 75 | 0.5 |

True/false items:

| Id | Module | Statement theme | Correct |
| --- | --- | --- | ---: |
| ENG101-003 | Engineering Practice & Communication | Citation / plagiarism | False |
| DIG101-005 | Digital Logic | Two's complement `−1` | True |
| NET201-005 | Computer Networks I | UDP ordering guarantee | False |
| EMB301-005 | Embedded Systems | Watchdog reset | True |
| SEC301-005 | Cybersecurity | Publishing a private key | False |

Multiple-choice dominates by design: it is the fastest format to read on a phone and the easiest to run at a party pace. Numeric and true/false are deliberately rarer so a whole match does not turn into arithmetic.

---

## 4. Filtering

A room's host selects:

- `years` — any subset of {1, 2, 3}; empty means all.
- `semesters` — any subset of {1, 2}; empty means all.
- `modules` — any subset of the 33 ids; empty means all.
- `difficultyMin` / `difficultyMax` — inclusive, 1–4.

A question is eligible only when **all** filters pass. The eligible set becomes the room's question pool; the start is refused with `NO_QUESTIONS` if the pool is empty. The snapshot reports `match.questionPoolSize`.

Served option order is shuffled per turn. `correctOption` in a snapshot's resolution refers to the **served** list; the authored file's index is not exposed during the active turn.

---

## 5. Startup validation

`QuestionValidator` refuses the bank if any of the following is true:

- The index has no modules, or a module id is blank/duplicated.
- A module year is outside 1–3 or a semester is outside 1–2; a module name is blank.
- A question id is blank or duplicated.
- `moduleId` is unknown, or the question's year/semester disagree with the module.
- `difficulty` is outside 1–4.
- `prompt`, `explanation` or `sourceReference` is blank.
- `reviewStatus` is not `reviewed`.
- `version` is below 1.
- Multiple-choice does not have exactly four options, or `correctOption` is out of range.
- True/false does not have exactly two options, or `correctOption` is not 0/1.
- Numeric has no `correctValue`, or no non-negative `tolerance`.

The build also runs `QuestionBankTest`, which checks:

- 140 loaded questions and 33 modules.
- Year counts 42 / 46 / 52.
- Every module has at least one question.
- Unique ids, reviewed status, full teaching metadata.
- Format shape and usable tolerances.
- Filter behaviour and id lookup.
- Every question's `moduleId` exists in the index.

A malformed bank is a deployment error, not a runtime surprise.

---

## 6. Adding or editing questions

1. Pick the module in `curriculum-index.json` and confirm its year/semester.
2. Append the item to the matching `year-N.json`, following an existing entry.
3. Use a new unique id (`MODULE-NNN`, next free number).
4. Include `chapter`, `learningOutcome`, `explanation` and `sourceReference` — they are part of the player-facing reveal and the audit trail.
5. Bump `version` when editing an existing item.
6. Keep `reviewStatus` as `reviewed` only when a human has checked the answer.
7. Run:

   ```powershell
   .\mvnw.cmd test
   ```

8. Restart the server and confirm `/api/health` reports the new total.

### Authoring guidance

- **One defensible answer.** No “all of the above”, no trick wording, no negative stems that are easy to misread.
- **Serve the concept, not trivia.** Ask for a derivation step, a unit, a trade-off, a failure mode.
- **Keep prompts phone-sized.** Roughly 25 words or fewer; move context into the options.
- **Make distractors plausible.** Use common misconceptions, not obviously wrong values.
- **Explain the why.** The explanation is the teaching moment after the reveal.
- **Numeric tolerance must match precision.** A value asked “to two decimals” needs a tolerance that accepts both rounded and exact working (e.g. ±0.05).
- **Avoid characters that break plain text.** The client renders text, not LaTeX. Prefer `x²`, `2^8`, `≤`, `≈` or plain words; do not rely on a math renderer.
- **No images.** The current format is text-only.

### Review workflow

| Status | Meaning |
| --- | --- |
| `draft` | Authored, not yet checked; the server refuses to start in production |
| `reviewed` | A subject reviewer has checked answer, wording and explanation |

Suggested review pass: subject accuracy → unambiguous wording → distractor quality → difficulty → explanation → source reference. Record the reviewer and date in the source reference or an external review log if the institution requires it.

---

## 7. Known gaps and next steps

1. **Thin format coverage.** Only 5 numeric and 5 true/false items. A match filtered to a single module may serve only multiple-choice. Add at least one numeric and one true/false item to every quantitative module.
2. **Placeholder syllabus.** Module codes and semester placement must be reconciled with the official programme.
3. **Difficulty 4 unused.** Either author stretch items or collapse the scale to 1–3 in the UI.
4. **No per-chapter blueprint.** A future version can weight questions by chapter or exam blueprint so a match samples the syllabus proportionally.
5. **No diagram questions.** Circuit, waveform and graph questions would need an image or SVG field plus a rendering and alt-text policy.
6. **No localisation.** Prompts are English-only; the client already handles Unicode names, so an `i18n` field could be added without changing the engine.
7. **No statistical calibration.** Difficulty is authored, not measured. If the game is used repeatedly, log per-question correctness and review outliers.
8. **No duplicate-concept detection.** Two items may test the same fact; a reviewer should deduplicate by learning outcome.
