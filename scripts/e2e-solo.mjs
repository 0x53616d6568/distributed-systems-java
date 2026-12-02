// Solo-mode end-to-end: host plays alone through a full session.
// Usage: node scripts/e2e-solo.mjs [questionsDir]
import { readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { randomUUID } from 'node:crypto';

const BASE = process.env.BASE_URL ?? 'http://127.0.0.1:8080';
const WS_URL = BASE.replace(/^http/, 'ws') + '/ws';
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const BANK_DIR = process.argv[2] ?? join(REPO_ROOT, 'src/main/resources/questions');

let checks = 0;
const failures = [];
function check(condition, label, detail) {
  checks++;
  if (!condition) {
    failures.push(`${label}${detail === undefined ? '' : ` :: ${JSON.stringify(detail)}`}`);
    console.log(`  FAIL ${label}${detail === undefined ? '' : ` :: ${JSON.stringify(detail)}`}`);
  } else {
    console.log(`  ok   ${label}`);
  }
}

// The only place the correct answers live: the authored bank.
const bank = new Map();
for (const year of [1, 2, 3]) {
  for (const q of JSON.parse(readFileSync(join(BANK_DIR, `year-${year}.json`), 'utf8'))) {
    bank.set(q.id, q);
  }
}
function correctOptionFor(turn) {
  const authored = bank.get(turn.questionId);
  if (!authored) throw new Error(`question ${turn.questionId} missing from bank`);
  if (turn.questionType === 'NUMERIC') return null;
  const text = authored.options[authored.correctOption];
  const served = turn.options.findIndex((o) => o === text);
  if (served < 0) throw new Error(`served options for ${turn.questionId} do not contain authored answer ${JSON.stringify(text)}`);
  return served;
}

function wrongOptionFor(turn, disabled = []) {
  const correct = correctOptionFor(turn);
  for (let i = 0; i < turn.options.length; i++) {
    if (i !== correct && !disabled.includes(i)) return i;
  }
  throw new Error(`no wrong option available on ${turn.questionId}`);
}

function answerPayload(turn, kind) {
  if (turn.questionType === 'NUMERIC') {
    const authored = bank.get(turn.questionId);
    if (kind === 'correct') return { value: authored.correctValue };
    return { value: authored.correctValue + 1_000_000 };
  }
  const option = kind === 'correct'
    ? correctOptionFor(turn)
    : wrongOptionFor(turn, turn.disabledOptions ?? []);
  return { option };
}

async function http(method, path, body, headers = {}) {
  const res = await fetch(BASE + path, {
    method,
    headers: { 'content-type': 'application/json', ...headers },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  const text = await res.text();
  let json;
  try { json = JSON.parse(text); } catch { json = { raw: text }; }
  return { status: res.status, json };
}

class Client {
  constructor(name, token, playerId) {
    this.name = name;
    this.token = token;
    this.playerId = playerId;
    this.buffer = [];
    this.waiters = [];
    this.recent = [];
  }

  async connect() {
    this.ws = new WebSocket(WS_URL);
    this.ws.addEventListener('message', (event) => {
      const text = typeof event.data === 'string' ? event.data : Buffer.from(event.data).toString('utf8');
      this.onMessage(JSON.parse(text));
    });
    await new Promise((resolve, reject) => {
      this.ws.addEventListener('open', resolve, { once: true });
      this.ws.addEventListener('error', () => reject(new Error(`${this.name} socket error`)), { once: true });
    });
    this.send({ type: 'HELLO', protocolVersion: 1, token: this.token });
    return this.waitFor('SESSION_OK', () => true, 10000);
  }

  onMessage(message) {
    this.recent.push(message.type + (message.phase ? `:${message.phase}` : '') + (message.code ? `:${message.code}` : ''));
    if (this.recent.length > 60) this.recent.shift();
    for (let i = 0; i < this.waiters.length; i++) {
      const waiter = this.waiters[i];
      if (message.type === waiter.type && waiter.predicate(message)) {
        this.waiters.splice(i, 1);
        clearTimeout(waiter.timer);
        waiter.resolve(message);
        return;
      }
    }
    this.buffer.push(message);
  }

  waitFor(type, predicate = () => true, timeoutMs = 20000) {
    const index = this.buffer.findIndex((m) => m.type === type && predicate(m));
    if (index >= 0) return Promise.resolve(this.buffer.splice(index, 1)[0]);
    return new Promise((resolve, reject) => {
      const waiter = { type, predicate, resolve };
      waiter.timer = setTimeout(() => {
        const at = this.waiters.indexOf(waiter);
        if (at >= 0) this.waiters.splice(at, 1);
        reject(new Error(`${this.name}: timeout waiting for ${type}; recent=[${this.recent.slice(-12).join(', ')}]`));
      }, timeoutMs);
      this.waiters.push(waiter);
    });
  }

  waitPhase(phase, predicate = () => true, timeoutMs = 20000) {
    return this.waitFor('STATE', (m) => m.phase === phase && predicate(m), timeoutMs);
  }

  send(message) {
    this.ws.send(JSON.stringify(message));
  }

  close() {
    try { this.ws.close(); } catch { /* already closed */ }
  }
}

async function main() {
  console.log(`SOLO E2E against ${BASE} using bank at ${BANK_DIR}`);

  const health = await http('GET', '/api/health');
  check(health.status === 200 && health.json.questions === 140, 'health reports 140 questions', health.json.questions);

  const created = await http('POST', '/api/rooms', {
    hostName: 'SOLO OPERATOR',
    config: {
      startingHearts: 1, turnSeconds: 20, years: [1, 2, 3], semesters: [1, 2],
      modules: [], difficultyMin: 1, difficultyMax: 4, allowRepeats: false,
      powerUpsEnabled: true, spectateEliminated: true, hostCanSkip: true, solo: true
    }
  });
  check(created.status === 201, 'solo room created', created.status);
  const code = created.json.room.code;

  const host = new Client('SOLO OPERATOR', created.json.token, created.json.playerId);
  const hello = await host.connect();
  check(hello.room.code === code, 'SESSION_OK echoes the room code', hello.room.code);
  check(hello.room.config?.solo === true, 'SESSION_OK snapshot carries solo=true', hello.room.config?.solo);
  check(hello.room.players.length === 1, 'solo session holds one player', hello.room.players.length);
  check(hello.room.phase === 'LOBBY', 'solo session starts in the lobby', hello.room.phase);

  host.send({ type: 'START' });
  await host.waitPhase('COUNTDOWN', () => true, 10000);
  check(true, 'solo start entered countdown');

  let state = await host.waitPhase('QUESTION_ACTIVE', () => true, 20000);
  check(state.turn.playerId === host.playerId, 'solo turn belongs to the host', state.turn.playerId);
  check(state.turn.round === 1 && state.turn.turnNumber === 1, 'solo first turn is round 1 / turn 1', [state.turn.round, state.turn.turnNumber]);

  // Correct answer: the solo session must continue to the next turn (not finish after one resolution).
  const firstTurn = state.turn;
  const correctOption = correctOptionFor(firstTurn);
  check(correctOption !== null, 'solo first question is multiple choice', firstTurn.questionType);
  host.send({ type: 'ANSWER', questionId: firstTurn.questionId, answer: answerPayload(firstTurn, 'correct'), clientRequestId: randomUUID() });
  state = await host.waitPhase('ANSWER_RESOLUTION', (m) => m.resolution && m.resolution.questionId === firstTurn.questionId, 20000);
  check(state.resolution.correct === true, 'solo correct answer resolved', state.resolution.correct);
  check(state.resolution.heartDelta === 0, 'solo correct answer cost no heart', state.resolution.heartDelta);
  const next = await host.waitPhase('QUESTION_ACTIVE', () => true, 20000);
  check(next.turn.turnNumber === 2, 'solo moved to turn 2 after a correct answer', next.turn.turnNumber);
  check(next.turn.round === 2, 'solo moved to round 2 after a correct answer', next.turn.round);

  // Wrong answer burns the final heart and ends the solo session with the survivor winning.
  const turn = next.turn;
  host.send({ type: 'ANSWER', questionId: turn.questionId, answer: answerPayload(turn, 'wrong'), clientRequestId: randomUUID() });
  const finished = await host.waitPhase('MATCH_FINISHED', () => true, 25000);
  check(finished.winnerId === host.playerId, 'solo survivor wins after hearts run out', finished.winnerId);
  check(finished.match.rankings.length === 1, 'solo rankings list the single operator', finished.match.rankings.length);

  host.close();

  console.log(`\n${checks - failures.length}/${checks} checks passed`);
  if (failures.length > 0) {
    console.log('\nFailures:');
    for (const failure of failures) console.log(` - ${failure}`);
    process.exitCode = 1;
  } else {
    console.log('SOLO E2E PASSED');
  }
}

main().catch((error) => {
  console.error('SOLO E2E CRASHED:', error);
  process.exitCode = 1;
});
