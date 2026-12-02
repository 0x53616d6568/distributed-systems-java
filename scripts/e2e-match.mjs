// End-to-end match over the real HTTP + WebSocket protocol.
// Usage: node e2e-match.mjs [questionsDir]
import { readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { randomUUID } from 'node:crypto';

const BASE = process.env.BASE_URL ?? 'http://127.0.0.1:8080';
const WS_URL = BASE.replace(/^http/, 'ws') + '/ws';
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const BANK_DIR = process.argv[2] ?? join(REPO_ROOT, 'src/main/resources/questions');

// ---------- authored bank (the only place the correct answers live) ----------
const bank = new Map();
for (const year of [1, 2, 3]) {
  for (const q of JSON.parse(readFileSync(join(BANK_DIR, `year-${year}.json`), 'utf8'))) {
    bank.set(q.id, q);
  }
}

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

async function main() {
  console.log(`E2E against ${BASE} using bank at ${BANK_DIR}`);

  const health = await http('GET', '/api/health');
  check(health.status === 200 && health.json.questions === 140, 'health reports 140 questions', health.json.questions);
  check(health.json.modules === 33, 'health reports 33 modules', health.json.modules);

  const config = {
    startingHearts: 2, turnSeconds: 10, years: [3, 1, 2], semesters: [2, 1],
    modules: [], difficultyMin: 1, difficultyMax: 4, allowRepeats: false,
    powerUpsEnabled: true, spectateEliminated: true, hostCanSkip: true
  };
  const created = await http('POST', '/api/rooms', { hostName: 'HOST UNIT', config });
  check(created.status === 201, 'room created', created.status);
  const code = created.json.room.code;
  check(/^[A-HJ-NP-Z2-9]{4}$/.test(code), 'room code is 4 safe characters', code);
  check(JSON.stringify(created.json.room.config.years) === '[1,2,3]', 'config years arrive ordered', created.json.room.config.years);
  check(JSON.stringify(created.json.room.config.semesters) === '[1,2]', 'config semesters arrive ordered', created.json.room.config.semesters);

  const guestOne = await http('POST', `/api/rooms/${code}/join`, { name: 'GUEST ONE' });
  const guestTwo = await http('POST', `/api/rooms/${code}/join`, { name: 'GUEST TWO' });
  check(guestOne.status === 200 && guestTwo.status === 200, 'two guests joined', [guestOne.status, guestTwo.status]);

  const host = new Client('HOST UNIT', created.json.token, created.json.playerId);
  const g1 = new Client('GUEST ONE', guestOne.json.token, guestOne.json.playerId);
  const g2 = new Client('GUEST TWO', guestTwo.json.token, guestTwo.json.playerId);

  const hostHello = await host.connect();
  await g1.connect();
  await g2.connect();

  check(hostHello.room.code === code, 'SESSION_OK echoes the room code', hostHello.room.code);
  check(hostHello.room.match.questionPoolSize === 140, 'session snapshot pools 140 questions', hostHello.room.match.questionPoolSize);
  check(hostHello.room.players.length === 3, 'session snapshot holds 3 players', hostHello.room.players.length);
  check(hostHello.room.phase === 'LOBBY', 'session starts in the lobby', hostHello.room.phase);
  check(!JSON.stringify(hostHello).includes(created.json.token), 'token never echoed in SESSION_OK');

  g1.send({ type: 'READY', ready: true });
  g2.send({ type: 'READY', ready: true });
  await host.waitPhase('LOBBY', (m) => m.players.filter((p) => !p.host).every((p) => p.ready), 10000);
  check(true, 'both guests reported ready');

  // A guest cannot start the match.
  g1.send({ type: 'START' });
  const hostOnly = await g1.waitFor('ERROR', (m) => m.code === 'HOST_ONLY', 10000);
  check(hostOnly.code === 'HOST_ONLY', 'guest start is refused', hostOnly.code);

  host.send({ type: 'START' });
  await host.waitPhase('COUNTDOWN', () => true, 10000);
  check(true, 'start entered countdown');

  const plan = [
    { actor: host, kind: 'correct', powerUp: true },
    { actor: g1, kind: 'wrong' },
    { actor: g2, kind: 'correct' },
    { actor: host, kind: 'correct' },
    { actor: g1, kind: 'wrong' },
    { actor: g2, kind: 'correct' },
    { actor: host, kind: 'correct' },
    { actor: g2, kind: 'wrong' },
    { actor: host, kind: 'correct' },
    { actor: g2, kind: 'timeout' }
  ];
  const expectedRounds = [1, 1, 1, 2, 2, 2, 3, 3, 4, 4];
  const seenQuestions = new Set();

  for (let i = 0; i < plan.length; i++) {
    const step = plan[i];
    const turnNumber = i + 1;
    const state = await host.waitPhase('QUESTION_ACTIVE',
      (m) => m.turn && m.turn.turnNumber === turnNumber, 30000);
    const turn = state.turn;

    check(turn.playerId === step.actor.playerId, `turn ${turnNumber} belongs to ${step.actor.name}`, turn.playerId);
    check(turn.round === expectedRounds[i], `turn ${turnNumber} is round ${expectedRounds[i]}`, turn.round);
    check(bank.has(turn.questionId), `turn ${turnNumber} served an authored question ${turn.questionId}`);
    if (i > 0) check(!seenQuestions.has(turn.questionId), `turn ${turnNumber} did not repeat a question`, turn.questionId);
    seenQuestions.add(turn.questionId);
    check(turn.deadlineEpochMillis > Date.now(), `turn ${turnNumber} has a future deadline`);

    // No answer leakage in any active turn.
    const rawTurn = JSON.stringify(turn);
    check(!rawTurn.includes('correctOption') && !rawTurn.includes('correctValue') &&
          !rawTurn.includes('explanation') && !rawTurn.includes('correctAnswerText'),
      `turn ${turnNumber} leaks no answer`);

    if (step.powerUp) {
      step.actor.send({ type: 'USE_POWERUP' });
      const powered = await host.waitPhase('QUESTION_ACTIVE',
        (m) => m.turn && m.turn.turnNumber === turnNumber && m.turn.powerUpUsed, 10000);
      check(powered.turn.disabledOptions.length === 2, '50:50 disabled exactly two options', powered.turn.disabledOptions);
      check(!powered.turn.disabledOptions.includes(correctOptionFor(powered.turn)),
        '50:50 kept the correct option alive', powered.turn.disabledOptions);
      Object.assign(turn, { disabledOptions: powered.turn.disabledOptions });
    }

    if (step.kind === 'timeout') {
      const resolution = await host.waitPhase('ANSWER_RESOLUTION',
        (m) => m.resolution && m.resolution.questionId === turn.questionId, 20000);
      check(resolution.resolution.timedOut === true, `turn ${turnNumber} timed out`, resolution.resolution);
      check(resolution.resolution.heartDelta === -1, `turn ${turnNumber} timeout cost one heart`, resolution.resolution.heartDelta);
    } else {
      // Spectator lockout: the host pokes the answer while another player is on turn.
      if (step.actor !== host && i === 1) {
        host.send({ type: 'ANSWER', questionId: turn.questionId, answer: { option: 0 }, clientRequestId: randomUUID() });
        const notYours = await host.waitFor('ERROR', (m) => m.code === 'NOT_YOUR_TURN', 10000);
        check(notYours.code === 'NOT_YOUR_TURN', 'off-turn answer is refused', notYours.code);
      }

      const answer = answerPayload(turn, step.kind);
      step.actor.send({ type: 'ANSWER', questionId: turn.questionId, answer, clientRequestId: randomUUID() });

      const resolution = await host.waitPhase('ANSWER_RESOLUTION',
        (m) => m.resolution && m.resolution.questionId === turn.questionId, 20000);
      const r = resolution.resolution;
      check(r.playerId === step.actor.playerId, `turn ${turnNumber} resolves for ${step.actor.name}`, r.playerId);
      if (step.kind === 'correct') {
        check(r.correct === true, `turn ${turnNumber} correct answer accepted`);
        check(r.scoreDelta >= 100, `turn ${turnNumber} awarded score`, r.scoreDelta);
        check(r.heartDelta === 0, `turn ${turnNumber} cost no heart`, r.heartDelta);
        check(typeof r.explanation === 'string' && r.explanation.length > 0, `turn ${turnNumber} revealed an explanation`);
      } else {
        check(r.correct === false, `turn ${turnNumber} wrong answer rejected`);
        check(r.heartDelta === -1, `turn ${turnNumber} wrong answer cost one heart`, r.heartDelta);
      }

      if (turnNumber === 1) {
        step.actor.send({ type: 'ANSWER', questionId: turn.questionId, answer, clientRequestId: randomUUID() });
        const duplicate = await host.waitFor('ERROR', (m) => m.code === 'DUPLICATE_ANSWER', 10000);
        check(duplicate.code === 'DUPLICATE_ANSWER', 'second answer on the same turn is refused', duplicate.code);
      }

      if (turnNumber === 5) {
        check(r.eliminated === true, 'guest one is eliminated on the second heart loss', r.eliminated);
        check(resolution.match.aliveCount === 2, 'two operators remain after elimination', resolution.match.aliveCount);
      }
    }
  }

  const finished = await host.waitPhase('MATCH_FINISHED', () => true, 25000);
  check(finished.winnerId === host.playerId, 'host wins last-operator-standing', finished.winnerId);
  check(finished.match.rankings.length === 3, 'rankings list all three players', finished.match.rankings.length);
  check(finished.match.rankings[0].playerId === host.playerId, 'winner is ranked first', finished.match.rankings[0]);
  check(finished.match.rankings[0].rank === 1, 'winner holds rank 1', finished.match.rankings[0].rank);
  const g1View = finished.match.rankings.find((p) => p.playerId === g1.playerId);
  const g2View = finished.match.rankings.find((p) => p.playerId === g2.playerId);
  check(g1View?.eliminated === true, 'guest one finished eliminated', g1View);
  check(g2View?.eliminated === true, 'guest two finished eliminated', g2View);
  check(finished.match.round === 4, 'match reported four rounds', finished.match.round);

  // Rematch returns everyone to the lobby with fresh hearts.
  host.send({ type: 'REMATCH' });
  const lobby = await host.waitPhase('LOBBY', () => true, 20000);
  check(lobby.winnerId === null, 'rematch cleared the winner');
  check(lobby.turn === null && lobby.resolution === null, 'rematch cleared turn and resolution');
  check(lobby.players.every((p) => p.hearts === 2 && p.maxHearts === 2), 'rematch restored every heart', lobby.players.map((p) => p.hearts));
  check(lobby.players.every((p) => !p.eliminated && p.score === 0), 'rematch cleared elimination and score');
  check(lobby.players.find((p) => p.host)?.ready === true, 'host is auto-ready for the rematch');
  check(lobby.players.filter((p) => !p.host).every((p) => p.ready === false), 'guests must re-ready for the rematch');

  // Close the room over REST and prove it is gone.
  const closed = await http('DELETE', `/api/rooms/${code}`, undefined, { 'X-Session-Token': created.json.token });
  check(closed.status === 200 && closed.json.closed === true, 'host closed the room', closed.status);
  const gone = await http('GET', `/api/rooms/${code}`);
  check(gone.status === 404, 'closed room is no longer served', gone.status);

  host.close(); g1.close(); g2.close();

  console.log(`\n${checks - failures.length}/${checks} checks passed`);
  if (failures.length > 0) {
    console.log('\nFailures:');
    for (const failure of failures) console.log(` - ${failure}`);
    process.exitCode = 1;
  } else {
    console.log('E2E MATCH PASSED');
  }
}

main().catch((error) => {
  console.error('E2E MATCH CRASHED:', error);
  process.exitCode = 1;
});
