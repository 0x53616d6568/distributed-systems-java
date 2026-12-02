# NULL//ACCESS — Protocol Reference

Protocol version **1**. The server is authoritative for every phase, timer, answer, heart, score and winner. Clients send intents; the server broadcasts state.

---

## 1. Transport

| Purpose | Endpoint |
| --- | --- |
| Session grant, room lookup, health | HTTP `http://<host>:8080/api/...` |
| Live game state and commands | WebSocket `ws://<host>:8080/ws` |

- JSON is UTF-8. Requests use `Content-Type: application/json`.
- WebSocket frames are plain JSON text; there is no STOMP, no subprotocol and no binary frame.
- HTTP responses use the envelope `{ "error": { "code": "...", "message": "..." } }` on failure.
- The server never trusts a client clock, score, heart count or claimed answer.

### Session flow

```
POST /api/rooms            -> { token, playerId, room, wsPath }
        |
        v
WS connect /ws             <- HELLO_REQUIRED { protocolVersion }
client HELLO { token }     -> SESSION_OK { room, playerId, ... } + STATE broadcast
```

The token is a 256-bit URL-safe secret. Keep it in `localStorage`; send it in `HELLO` or in the `X-Session-Token` header. It is never present in a room snapshot or URL.

---

## 2. HTTP API

### `POST /api/rooms`

Create a room. The creator becomes host, is marked ready automatically, and cannot unready.

```json
{
  "hostName": "NIGHT SHIFT",
  "config": {
    "startingHearts": 3,
    "turnSeconds": 20,
    "years": [1, 2, 3],
    "semesters": [1, 2],
    "modules": [],
    "difficultyMin": 1,
    "difficultyMax": 4,
    "allowRepeats": false,
    "powerUpsEnabled": true,
    "spectateEliminated": true,
    "hostCanSkip": true,
    "solo": false
  }
}
```

`config` may be omitted for defaults. Empty `years`/`semesters` mean all; empty `modules` means every module. `solo` is a host-authored flag (`false` by default) that arms a solo session.

`201 Created`:

```json
{
  "room": { "type": "STATE", "code": "DHYK", "phase": "LOBBY", "...": "..." },
  "playerId": "p_3f9k2",
  "token": "…",
  "wsPath": "/ws"
}
```

`config` may be omitted for defaults. Empty `years`/`semesters` mean “all”; empty `modules` means “every module”.

### `POST /api/rooms/{code}/join`

```json
{ "name": "WIRE TAP" }
```

Returns the same session envelope. Requires the lobby and a free seat.

### `GET /api/rooms/{code}`

Returns the current room snapshot without tokens. Useful for a pre-join preview.

### `POST /api/rooms/{code}/start`

Header: `X-Session-Token: <host token>`. Starts the match and returns the snapshot. Requires at least two connected players, every connected guest ready, the host caller and a non-empty filtered question pool.

### `POST /api/rooms/{code}/rematch`

Header: `X-Session-Token: <host token>`. From `MATCH_FINISHED`, resets the room to `LOBBY` with fresh hearts, clears score/elimination/winner and unreadies guests. Returns the snapshot.

### `DELETE /api/rooms/{code}`

Header: `X-Session-Token: <host token>`. Closes the room and invalidates every token in it.

```json
{ "closed": true, "roomCode": "DHYK" }
```

### `GET /api/health`

```json
{
  "status": "ok",
  "game": "NULL//ACCESS",
  "version": "1.2.0",
  "protocolVersion": 1,
  "questions": 140,
  "modules": 33,
  "rooms": 0,
  "uptimeSeconds": 128,
  "time": "2026-12-02T15:48:00Z",
  "mode": "LAN-only"
}
```

### `GET /api/curriculum`

```json
{
  "institution": "ENICAR — École Nationale d'Ingénieurs de Carthage",
  "note": "Seed curriculum map…",
  "totalQuestions": 140,
  "modules": [
    {
      "id": "MTH101",
      "name": "Mathematics I",
      "year": 1,
      "semester": 1,
      "family": "mathematics",
      "description": "…",
      "questionCount": 5
    }
  ]
}
```

### `GET /api/lan-info`

```json
{
  "port": 8080,
  "mode": "LAN-only",
  "primaryUrl": "http://192.168.1.20:8080",
  "localUrl": "http://localhost:8080",
  "addresses": [
    { "interface": "Wi-Fi", "address": "192.168.1.20", "url": "http://192.168.1.20:8080" },
    { "interface": "loopback", "address": "127.0.0.1", "url": "http://localhost:8080" }
  ]
}
```

Only site-local and link-local IPv4 interfaces are listed.

### HTTP error codes

| HTTP | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_NAME`, `INVALID_CONFIG`, `INVALID_INPUT` | Bad name or rule set |
| 403 | `MISSING_SESSION`, `HOST_ONLY`, `INVALID_SESSION`, `SESSION_EXPIRED` | Caller is not allowed or the token is dead |
| 404 | `NOT_FOUND` | Unknown room |
| 409 | `ROOM_FULL`, `NAME_TAKEN`, `MATCH_RUNNING`, `PLAYERS_NOT_READY`, `NOT_ENOUGH_PLAYERS`, `NO_QUESTIONS` | State conflict |
| 429 | `TOO_MANY_REQUESTS` | Rate limit hit |
| 500 | `INTERNAL` | Unexpected server failure |

---

## 3. WebSocket handshake

On open, the server sends:

```json
{ "type": "HELLO_REQUIRED", "protocolVersion": 1 }
```

The client must then send:

```json
{ "type": "HELLO", "protocolVersion": 1, "token": "<session token>" }
```

On success:

```json
{
  "type": "SESSION_OK",
  "protocolVersion": 1,
  "roomCode": "DHYK",
  "playerId": "p_3f9k2",
  "room": { "type": "STATE", "...": "..." }
}
```

The server also broadcasts a fresh `STATE` to everyone in the room. Any command before a successful `HELLO` returns `NOT_AUTHENTICATED`. A mismatched `protocolVersion` returns `PROTOCOL_VERSION`.

A second live socket for the same player is refused with `SESSION_IN_USE`. After a disconnect, the same token may reconnect within the grace window.

---

## 4. Client commands

All frames are a JSON object with a `type`. Unknown fields are ignored; unknown types return `UNKNOWN_TYPE`.

| `type` | Payload | Allowed in | Effect |
| --- | --- | --- | --- |
| `HELLO` | `protocolVersion`, `token` | any open socket | Attach or resume the session |
| `PING` | — | authenticated | Replies `PONG` with server time |
| `READY` | `ready: boolean` | `LOBBY` | Toggle ready (guests only; host is always ready) |
| `CONFIG_UPDATE` | `config` | `LOBBY`, host | Replace room rules; resets hearts |
| `START` | — | `LOBBY`, host | Begin the countdown |
| `ANSWER` | `questionId`, `answer`, `clientRequestId` | active turn, active player | Submit once |
| `USE_POWERUP` | — | active turn, active player | Burn two wrong options (MC only) |
| `SKIP` | — | active turn, host | Skip a disconnected operator's turn |
| `REMATCH` / `RETURN_LOBBY` | — | `MATCH_FINISHED`, host | Return to the lobby |
| `LEAVE` | — | lobby (host or guest) | Leave; the host leaving closes the room |

### Answer payloads

Multiple choice and true/false:

```json
{
  "type": "ANSWER",
  "questionId": "SIG201-003",
  "answer": { "option": 2 },
  "clientRequestId": "0b7a1c0e-..."
}
```

Numeric:

```json
{
  "type": "ANSWER",
  "questionId": "MTH101-005",
  "answer": { "value": 9 },
  "clientRequestId": "ab12..."
}
```

`option` is the index in the **served** option list, not the authored order. Numeric values accept a decimal point; the server applies the question's tolerance.

`clientRequestId` is an idempotency key. Resending the same id on the same turn is rejected rather than double-scored. A different id on an already-answered turn is also rejected.

### `CONFIG_UPDATE` shape

The full config object is required. Omitted collections fall back to “all”.

```json
{
  "type": "CONFIG_UPDATE",
  "config": {
    "startingHearts": 2,
    "turnSeconds": 30,
    "years": [2, 3],
    "semesters": [1],
    "modules": ["SIG201", "NET201"],
    "difficultyMin": 2,
    "difficultyMax": 4,
    "allowRepeats": false,
    "powerUpsEnabled": true,
    "spectateEliminated": true,
    "hostCanSkip": false,
    "solo": false
  }
}
```

Validity: hearts 1–5, turn seconds one of 10/15/20/30/45, years ⊆ {1,2,3}, semesters ⊆ {1,2}, modules must exist in the curriculum, difficulty 1–4 with `min ≤ max`. Any change resets every player's hearts to the new maximum. A `solo` session requires only the host; see the solo semantics below.

---

## 5. Server messages

| `type` | When | Notes |
| --- | --- | --- |
| `HELLO_REQUIRED` | On socket open | Includes `protocolVersion` |
| `SESSION_OK` | After a valid `HELLO` | Includes the initial snapshot |
| `STATE` | Every authoritative change | Full snapshot, broadcast to the room |
| `PONG` | After `PING` | `serverTime` in epoch millis |
| `ERROR` | Rejected command | `{ type, code, message }` |

`STATE` is always a complete snapshot. Clients replace their state; they do not merge patches.

---

## 6. Snapshot

```json
{
  "type": "STATE",
  "protocolVersion": 1,
  "serverTime": 1790000000000,
  "code": "DHYK",
  "phase": "QUESTION_ACTIVE",
  "hostId": "p_host",
  "config": {
    "startingHearts": 3,
    "turnSeconds": 20,
    "years": [1, 2, 3],
    "semesters": [1, 2],
    "modules": [],
    "difficultyMin": 1,
    "difficultyMax": 4,
    "allowRepeats": false,
    "powerUpsEnabled": true,
    "spectateEliminated": true,
    "hostCanSkip": true,
    "solo": false
  },
  "players": [
    {
      "id": "p_host",
      "name": "NIGHT SHIFT",
      "host": true,
      "ready": true,
      "connected": true,
      "hearts": 3,
      "maxHearts": 3,
      "score": 250,
      "correctAnswers": 2,
      "wrongAnswers": 0,
      "streak": 2,
      "powerUps": 1,
      "eliminated": false,
      "placement": 0
    }
  ],
  "turn": {
    "playerId": "p_host",
    "questionId": "SIG201-003",
    "questionType": "MULTIPLE_CHOICE",
    "prompt": "…",
    "options": ["…", "…", "…", "…"],
    "deadlineEpochMillis": 1790000020000,
    "academicYear": 2,
    "semester": 1,
    "moduleId": "SIG201",
    "moduleName": "Signals and Systems",
    "chapter": "…",
    "learningOutcome": "…",
    "category": "signals",
    "difficulty": 2,
    "disabledOptions": [],
    "powerUpUsed": false,
    "answered": false,
    "round": 1,
    "turnNumber": 1,
    "tolerance": null
  },
  "resolution": null,
  "match": {
    "round": 1,
    "turnNumber": 1,
    "startedAtEpochMillis": 1790000000000,
    "aliveCount": 2,
    "playerCount": 2,
    "questionPoolSize": 140,
    "rankings": [
      { "rank": 1, "playerId": "p_host", "name": "NIGHT SHIFT", "score": 250, "hearts": 3, "correctAnswers": 2, "eliminated": false, "placement": 0 }
    ]
  },
  "winnerId": null
}
```

### Guarantees

- `turn` exists only in `QUESTION_ACTIVE`, `ANSWER_RESOLUTION` and `TURN_TRANSITION`.
- `turn` **never** contains `correctOption`, `correctValue`, `explanation`, `correctAnswerText` or any field that reveals the answer.
- `resolution` exists only in `ANSWER_RESOLUTION`, `TURN_TRANSITION` and `MATCH_FINISHED`.
- `resolution` carries the authored answer, the submitted answer, correctness, heart/score deltas, timeout/skip flags and the explanation.
- `winnerId` is non-null only when the match has finished.
- Tokens and `activeSessionId` never appear in a snapshot.
- `serverTime` lets a client compute `offset = serverTime - Date.now()`; derive the countdown from `turn.deadlineEpochMillis`, not from a local start time.
- Null fields may be present or omitted depending on serializer settings; treat absent and `null` the same.

---

## 7. Phases and timers

| Phase | Duration | Transition |
| --- | --- | --- |
| `LOBBY` | indefinite | Host starts → `COUNTDOWN` |
| `COUNTDOWN` | 2.2 s | First question → `QUESTION_ACTIVE` |
| `QUESTION_ACTIVE` | room clock: 10/15/20/30/45 s | Answer or timeout → `ANSWER_RESOLUTION` |
| `ANSWER_RESOLUTION` | 3.2 s | Elimination check → `MATCH_FINISHED`, else `TURN_TRANSITION` |
| `TURN_TRANSITION` | 1.1 s | Next alive player → `QUESTION_ACTIVE` |
| `MATCH_FINISHED` | indefinite | Rematch → `LOBBY`, or host close → `CLOSED` |
| `CLOSED` | terminal | Room is removed |

The durations are server properties (`nullaccess.*-millis`) and may be overridden at startup. Client-side animation may differ; the server deadline is the only truth.

### Turn order and rounds

- Turn order is **join order**.
- Eliminated players are skipped.
- A round is one full pass through the seating order. The round counter advances when the turn pointer wraps to an earlier seat.
- A question is removed from the pool after use unless `allowRepeats` is true. If the pool empties, the server reshuffles or ends the match; the snapshot's `match.questionPoolSize` reports the remaining pool.

### Resolution rules

- Correct: `scoreDelta = 100 + 5 × remainingWholeSeconds (capped at turnSeconds) + 10 × currentStreak`. Awards one 50:50 charge, capped at 3.
- Wrong: `heartDelta = -1`, streak reset, wrong count incremented.
- Timeout: same as wrong, but flagged `timedOut`.
- Host skip of a disconnected operator: no heart loss, flagged `skipped`.
- Reaching zero hearts eliminates the player and records a placement.
- The match ends when one player remains; that player wins, and placements are assigned from the bottom up.

---

## 8. Errors

`ERROR` shape:

```json
{ "type": "ERROR", "code": "NOT_YOUR_TURN", "message": "It is not your turn." }
```

| Code | Meaning |
| --- | --- |
| `BAD_MESSAGE` | Frame is not valid JSON or has no type |
| `PROTOCOL_VERSION` | Client/server protocol mismatch |
| `NOT_AUTHENTICATED` | Command before `HELLO` |
| `MISSING_SESSION` | `HELLO` without a token |
| `SESSION_LOCKED` | Socket already authenticated as another token |
| `INVALID_SESSION` | Unknown token |
| `SESSION_EXPIRED` | Reconnect grace elapsed |
| `SESSION_IN_USE` | Another live socket owns the player |
| `UNKNOWN_TYPE` | Unrecognised command |
| `RATE_LIMITED` | Too many frames from this socket |
| `HOST_ONLY` | Host-only command |
| `NOT_IN_LOBBY` | Command requires the lobby |
| `HOST_ALWAYS_READY` | Host tried to unready |
| `PLAYERS_NOT_READY` | Start blocked by an unready guest |
| `NOT_ENOUGH_PLAYERS` | Fewer than two connected players |
| `NO_QUESTIONS` | Filter matches no questions |
| `ROOM_FULL` | Six seats taken |
| `NAME_TAKEN` | Display name already used (case-insensitive) |
| `INVALID_NAME` | Name fails sanitisation or length |
| `INVALID_CONFIG` | Rule set rejected |
| `MATCH_RUNNING` | Join/leave/config blocked during a match |
| `NO_ACTIVE_QUESTION` | Answer with no live turn |
| `NOT_YOUR_TURN` | Another player owns the turn |
| `STALE_QUESTION` | Answer targets a previous question |
| `DUPLICATE_ANSWER` | Answer or request id already used |
| `INVALID_ANSWER` | Option out of range or value not a number |
| `POWERUPS_DISABLED` | Room has 50:50 off |
| `NO_POWERUPS` | No charges left |
| `POWERUP_USED` | 50:50 already spent this turn |
| `POWERUP_UNAVAILABLE` | 50:50 on a numeric turn |
| `SKIP_NOT_ALLOWED` | Target is connected or it is not their turn |
| `SKIP_DISABLED` | Room forbids host skip |
| `CODE_EXHAUSTED` | No free room code |
| `SERVER_FULL` | Room cap reached |
| `NOT_FOUND` | Unknown room |
| `INTERNAL` | Unexpected server error |

A rejected command does not close the socket. Malformed JSON is answered with `BAD_MESSAGE` and the connection stays usable.

---

## 9. Reconnect and lifecycle

- On socket close, the player becomes `connected: false` and the server reserves the seat for **60 seconds**.
- The same token reconnecting inside the window restores the seat and clears the deadline.
- Reconnecting with a different session id while the old socket is still live returns `SESSION_IN_USE`.
- Expired lobby guests are removed by the sweep; expired players in a running match are treated as disconnected and can be skipped by the host where allowed.
- The host leaving the lobby closes the room. Leaving during a match is rejected (`MATCH_RUNNING`).
- Idle rooms are swept after 45 minutes.
- Rematch keeps the same room and tokens; it resets hearts to the configured maximum, clears score, streak, elimination and winner, makes the host ready and unreadies guests.

---

## 10. Rate limits

| Scope | Limit |
| --- | --- |
| Room creation per client IP | 12 per minute |
| Joins per client IP | 24 per minute |
| WebSocket frames per session | 120 per 10 seconds |

Limits are in-memory and per process; this is a single-host LAN game, not a distributed service.

---

## 11. Versioning

`protocolVersion` is 1. A breaking change to the envelope, phase names, command set or snapshot shape must bump it on both sides. Additive snapshot fields are allowed without a bump; clients must ignore fields they do not know.
