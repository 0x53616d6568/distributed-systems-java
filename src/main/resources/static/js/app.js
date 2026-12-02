/* ============================================================
   NULL//ACCESS — application orchestration
   Routes server snapshots to screens, owns the local timer,
   and never derives authoritative state from the browser.
   ============================================================ */

import {
  $, $$, setText, copyText, uuid, isTypingTarget
} from './dom.js';
import {
  state, set, notify, subscribe, saveSession, clearSession, setMuted,
  isHost, self, serverNow
} from './store.js';
import { api, ApiError } from './api.js';
import * as socket from './socket.js';
import { initAudio, setAudioEnabled, play } from './audio.js';
import { initFx, shake, flash } from './fx.js';
import { mountRules, defaultDraft, normalizeDraft, validateDraft } from './views/rules.js';
import { renderLobby } from './views/lobby.js';
import { renderQuestion, resetQuestionView, updateClock } from './views/game.js';
import { renderResolution } from './views/resolution.js';
import { renderResults } from './views/results.js';

const NAME_KEY = 'nullaccess.name.v1';
const PROTOCOL = 1;

let rulesController = null;
let clockRaf = 0;
let lastTickSecond = null;
let lastTurnId = null;
let countdownTimer = 0;
let graceTimer = 0;
let graceEndsAt = 0;
let sessionInUseRetries = 0;
let toastCount = 0;

/* ============================================================
   Boot
   ============================================================ */

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', boot, { once: true });
} else {
  boot();
}

function boot() {
  initFx($('#dust'));
  bindGlobal();
  bindDialogs();
  bindForms();
  bindActions();
  bindKeyboard();
  startHudClock();

  socket.initSocket({
    onMessage: handleMessage,
    onStatus: handleStatus
  });

  subscribe(render);
  render();

  applyMuted(state.muted, false);

  const params = new URLSearchParams(window.location.search);
  const invited = params.get('room');
  if (invited && /^[A-Za-z2-9]{4}$/.test(invited.trim())) {
    openJoin(invited.trim().toUpperCase());
  }

  loadSystem();

  if (state.session) {
    resumeSession(true);
  }

  document.addEventListener('visibilitychange', () => {
    if (!document.hidden && state.session && !socket.isOpen()
        && state.connection !== 'connecting' && !state.resumeBlocked) {
      socket.retry();
    }
  });

  window.addEventListener('beforeunload', () => {
    /* The server holds the seat for the reconnect grace period. */
  });
}

async function loadSystem() {
  const results = await Promise.allSettled([
    api.health(),
    api.curriculum(),
    api.lanInfo()
  ]);
  if (results[0].status === 'fulfilled') state.health = results[0].value;
  if (results[1].status === 'fulfilled') state.curriculum = results[1].value;
  if (results[2].status === 'fulfilled') state.lan = results[2].value;
  notify();
}

/* ============================================================
   Socket events
   ============================================================ */

function handleStatus(status, meta = {}) {
  if (status === 'open') {
    state.connection = 'open';
    state.resumeBlocked = false;
    sessionInUseRetries = 0;
    hideReconnect();
    stopGrace();
    notify();
    return;
  }
  if (status === 'connecting') {
    state.connection = 'connecting';
    if (state.session && state.snapshot) showReconnect('RE-ESTABLISHING LINK…');
    notify();
    return;
  }
  if (status === 'lost') {
    state.connection = 'lost';
    if (state.session) {
      if (meta.blocked) {
        showReconnect('SESSION OPEN IN ANOTHER WINDOW');
      } else {
        startGrace();
      }
    }
    notify();
    return;
  }
  state.connection = 'closed';
  hideReconnect();
  stopGrace();
  notify();
}

function handleMessage(message) {
  switch (message.type) {
    case 'SESSION_OK': {
      const room = message.room;
      if (!room) return;
      if (state.session && state.session.roomCode !== room.code) {
        saveSession({ ...state.session, roomCode: room.code });
      }
      applySnapshot(room);
      break;
    }
    case 'STATE':
      applySnapshot(message);
      break;
    case 'ERROR':
      handleServerError(message);
      break;
    default:
      break;
  }
}

function handleServerError(message) {
  const code = message.code || 'ERROR';
  const text = message.message || 'The server rejected that command.';

  if (code === 'INVALID_SESSION' || code === 'SESSION_EXPIRED' || code === 'MISSING_SESSION') {
    socket.halt();
    clearSession();
    showScreen('title');
    hideReconnect();
    toast(text, 'error');
    play('error');
    return;
  }

  if (code === 'SESSION_IN_USE') {
    sessionInUseRetries += 1;
    if (sessionInUseRetries <= 3) {
      socket.halt();
      showReconnect('SESSION HELD ELSEWHERE — RETRYING…');
      toast('This session is open in another window. Retrying…', 'error');
      window.setTimeout(() => {
        if (state.session && !state.resumeBlocked) socket.retry();
      }, 2500);
    } else {
      state.resumeBlocked = true;
      socket.halt();
      showReconnect('SESSION OPEN IN ANOTHER WINDOW');
      toast('Close the other window, then press RESUME SESSION.', 'error');
      notify();
    }
    return;
  }

  if (code === 'DUPLICATE_ANSWER') {
    setText($('#qStatus'), 'ANSWER ALREADY LOCKED');
    return;
  }

  if (code === 'STALE_QUESTION' || code === 'NO_ACTIVE_QUESTION') {
    toast('That question is no longer active.', 'error');
    return;
  }

  if (state.pendingConfig) {
    state.pendingConfig = false;
    restoreHostButton();
    const errorEl = $('#hostError');
    errorEl.textContent = text;
    errorEl.hidden = false;
    toast(text, 'error');
    return;
  }

  toast(text, 'error');
  play('error');
}

/* ============================================================
   Snapshot application
   ============================================================ */

function applySnapshot(snapshot) {
  if (!snapshot) return;

  if (snapshot.phase === 'CLOSED') {
    handleRoomClosed();
    return;
  }

  const previous = state.snapshot;
  const previousPhase = previous?.phase || null;
  const previousTurnId = previous?.turn?.questionId || null;

  state.offset = Number(snapshot.serverTime || Date.now()) - Date.now();
  state.snapshot = snapshot;

  if (snapshot.code && state.session && state.session.roomCode !== snapshot.code) {
    state.session.roomCode = snapshot.code;
  }

  if (snapshot.turn && snapshot.turn.questionId !== previousTurnId) {
    state.selectedOption = null;
    lastTickSecond = null;
    lastTurnId = null;
  }

  if (state.pendingConfig && state.hostMode === 'edit' && snapshot.phase === 'LOBBY') {
    state.pendingConfig = false;
    restoreHostButton();
    state.hostMode = 'create';
    showScreen('lobby');
    toast('Match rules updated.', 'good');
    play('ready');
  }

  if (snapshot.phase !== 'LOBBY' && state.hostMode === 'edit') {
    state.hostMode = 'create';
    restoreHostButton();
  }

  detectLobbyChanges(previous, snapshot);

  if (previousPhase !== snapshot.phase) {
    onPhaseChange(previousPhase, snapshot);
  }

  notify();
}

function onPhaseChange(previousPhase, snapshot) {
  switch (snapshot.phase) {
    case 'COUNTDOWN':
      startCountdown();
      resetQuestionView();
      play('start');
      break;
    case 'QUESTION_ACTIVE':
      stopCountdown();
      play('go');
      break;
    case 'ANSWER_RESOLUTION':
      stopClock();
      if (snapshot.resolution) {
        playResolution(snapshot.resolution);
      }
      break;
    case 'MATCH_FINISHED':
      stopClock();
      stopCountdown();
      if (snapshot.winnerId && snapshot.winnerId === state.session?.playerId) {
        play('win');
        flash('good');
      } else {
        play('lose');
      }
      break;
    case 'LOBBY':
      if (previousPhase && previousPhase !== 'LOBBY') {
        resetQuestionView();
        toast('Lobby reset. Ready up for the next trial.', 'good');
      }
      break;
    default:
      break;
  }
}

function playResolution(resolution) {
  if (resolution.skipped) return;
  if (resolution.correct) {
    play('correct');
    flash('good');
    return;
  }
  play('wrong');
  flash('bad');
  shake(resolution.eliminated ? 'lg' : 'sm');
  if (resolution.eliminated) {
    window.setTimeout(() => play('eliminate'), 220);
  }
}

function detectLobbyChanges(previous, snapshot) {
  if (!previous || previous.code !== snapshot.code) return;
  if (snapshot.phase !== 'LOBBY' || previous.phase !== 'LOBBY') return;

  const before = new Map((previous.players || []).map((p) => [p.id, p]));
  const after = new Map((snapshot.players || []).map((p) => [p.id, p]));

  for (const [id, player] of after) {
    if (!before.has(id) && id !== state.session?.playerId) {
      toast(`${player.name} linked to the room.`, 'good');
      play('join');
    }
  }
  for (const [id, player] of before) {
    if (!after.has(id)) {
      toast(`${player.name} left the room.`);
      play('unready');
    }
  }
}

function handleRoomClosed() {
  if (!state.session) return;
  socket.disconnect();
  clearSession();
  stopClock();
  stopCountdown();
  hideReconnect();
  showScreen('title');
  toast('The host closed the room.', 'error');
  play('lose');
}

/* ============================================================
   Rendering
   ============================================================ */

function render() {
  updateHud();
  updateTitle();

  if (!state.session) {
    if (!['title', 'host', 'join'].includes(state.screen)) showScreen('title');
    return;
  }

  const snapshot = state.snapshot;
  if (!snapshot) {
    if (state.screen !== 'title') showScreen('title');
    return;
  }

  if (state.hostMode === 'edit' && state.screen === 'host' && snapshot.phase === 'LOBBY') {
    return;
  }

  const target = screenForPhase(snapshot.phase);
  if (!target) return;
  if (state.screen !== target) showScreen(target);

  const context = {
    selfId: state.session.playerId,
    isHost: snapshot.hostId === state.session.playerId,
    connection: state.connection,
    lanUrl: state.lan?.primaryUrl || window.location.origin
  };

  switch (target) {
    case 'lobby':
      renderLobby(snapshot, context);
      break;
    case 'question':
      renderQuestion(snapshot, {
        ...context,
        selectedOption: state.selectedOption,
        answeredQuestionId: state.answeredQuestionId
      });
      startClock();
      break;
    case 'resolution':
      stopClock();
      renderResolution(snapshot, context);
      break;
    case 'results':
      stopClock();
      renderResults(snapshot, context);
      break;
    case 'countdown':
      setText($('#countdownCode'), snapshot.code || '----');
      break;
    default:
      break;
  }
}

function screenForPhase(phase) {
  switch (phase) {
    case 'LOBBY': return 'lobby';
    case 'COUNTDOWN': return 'countdown';
    case 'QUESTION_ACTIVE': return 'question';
    case 'ANSWER_RESOLUTION':
    case 'TURN_TRANSITION': return 'resolution';
    case 'MATCH_FINISHED': return 'results';
    default: return null;
  }
}

function showScreen(name) {
  if (state.screen === name) return;
  state.screen = name;
  $$('.screen').forEach((screen) => {
    screen.classList.toggle('is-active', screen.dataset.screen === name);
  });
  if (name !== 'question') stopClock();
  if (name !== 'countdown') stopCountdown();
  const stage = $('#stage');
  if (stage) {
    try {
      stage.focus({ preventScroll: true });
    } catch {
      stage.focus();
    }
  }
}

function updateHud() {
  const snapshot = state.snapshot;
  const room = $('#hudRoom');
  room.hidden = !snapshot;
  if (snapshot) setText($('#hudRoomCode'), snapshot.code);

  const connection = $('#hudConn');
  const map = {
    idle: 'STANDBY',
    connecting: 'LINKING',
    open: 'ONLINE',
    lost: 'NO LINK',
    closed: 'OFFLINE'
  };
  connection.dataset.state = state.connection;
  setText($('#hudConnText'), map[state.connection] || 'STANDBY');
  setText($('#statusProtocol'), String(state.health?.protocolVersion ?? PROTOCOL));
}

function updateTitle() {
  setText($('#titleQuestions'), state.health?.questions ?? '—');
  setText($('#titleModules'), state.health?.modules ?? '—');

  const resume = $('#btnResume');
  const showResume = Boolean(state.session) && !state.snapshot;
  resume.hidden = !showResume;
  if (showResume) {
    if (state.resumeBlocked) {
      $('.btn__label', resume).textContent = 'SESSION IN USE';
      setText($('#resumeHint'), 'Close the other window, then retry');
    } else {
      $('.btn__label', resume).textContent = 'RESUME SESSION';
      setText($('#resumeHint'), `Reconnect to room ${state.session.roomCode || '----'}`);
    }
  }
}

/* ============================================================
   Local clock (display only; the server owns the deadline)
   ============================================================ */

function startClock() {
  if (clockRaf) return;
  const step = () => {
    if (state.screen !== 'question' || !state.snapshot?.turn) {
      stopClock();
      return;
    }
    const turn = state.snapshot.turn;
    if (turn.questionId !== lastTurnId) {
      lastTurnId = turn.questionId;
      lastTickSecond = null;
    }
    const total = (state.snapshot.config?.turnSeconds || 20) * 1000;
    const remaining = turn.deadlineEpochMillis - serverNow();
    updateClock(remaining, total);

    const secondsLeft = Math.ceil(remaining / 1000);
    if (secondsLeft !== lastTickSecond) {
      lastTickSecond = secondsLeft;
      if (secondsLeft <= 5 && secondsLeft > 0) {
        play(secondsLeft <= 3 ? 'urgent' : 'tick');
      }
    }
    clockRaf = requestAnimationFrame(step);
  };
  clockRaf = requestAnimationFrame(step);
}

function stopClock() {
  if (clockRaf) {
    cancelAnimationFrame(clockRaf);
    clockRaf = 0;
  }
}

function startCountdown() {
  stopCountdown();
  let number = 3;
  setText($('#countdownNumber'), String(number));
  setText($('#countdownCode'), state.snapshot?.code || '----');
  play('countdown');
  countdownTimer = window.setInterval(() => {
    number -= 1;
    if (number > 0) {
      setText($('#countdownNumber'), String(number));
      play('countdown');
    } else {
      setText($('#countdownNumber'), 'GO');
      play('go');
      stopCountdown();
    }
  }, 733);
}

function stopCountdown() {
  if (countdownTimer) {
    clearInterval(countdownTimer);
    countdownTimer = 0;
  }
}

/* ============================================================
   Reconnect banner and grace window
   ============================================================ */

function showReconnect(detail) {
  const banner = $('#reconnectBanner');
  banner.hidden = false;
  setText($('#reconnectDetail'), detail || '');
}

function hideReconnect() {
  $('#reconnectBanner').hidden = true;
}

function startGrace() {
  stopGrace();
  graceEndsAt = Date.now() + 60000;
  showReconnect('60s GRACE REMAINING');
  graceTimer = window.setInterval(() => {
    const left = Math.max(0, graceEndsAt - Date.now());
    if (left <= 0) {
      showReconnect('GRACE EXPIRED — RETRYING');
      stopGrace();
      return;
    }
    showReconnect(`${Math.ceil(left / 1000)}s GRACE REMAINING`);
  }, 1000);
}

function stopGrace() {
  if (graceTimer) {
    clearInterval(graceTimer);
    graceTimer = 0;
  }
}

/* ============================================================
   Session flow
   ============================================================ */

function resumeSession(silent) {
  if (!state.session) return;
  state.resumeBlocked = false;
  sessionInUseRetries = 0;
  if (!silent) toast('Restoring session…');
  socket.connect(state.session.token);
}

function handleSessionGrant(data, label) {
  if (!data || !data.room || !data.token) {
    toast('The host returned an incomplete session.', 'error');
    return;
  }
  const player = (data.room.players || []).find((p) => p.id === data.playerId);
  saveSession({
    token: data.token,
    roomCode: data.room.code,
    playerId: data.playerId,
    name: player?.name || ''
  });
  rememberName(player?.name || '');
  state.resumeBlocked = false;
  sessionInUseRetries = 0;
  applySnapshot(data.room);
  socket.connect(data.token);
  toast(`${label} · ROOM ${data.room.code} — ACCESS GRANTED`, 'good');
  play('join');
}

function abandonSession(message) {
  socket.disconnect();
  clearSession();
  stopClock();
  stopCountdown();
  hideReconnect();
  showScreen('title');
  if (message) toast(message);
}

function leaveLobby() {
  if (!state.session) return;
  const host = isHost();
  socket.send({ type: 'LEAVE' });
  window.setTimeout(() => {
    abandonSession(host ? 'Room closed.' : 'You left the room.');
  }, 220);
}

async function closeRoom() {
  if (!state.session) return;
  const ok = await confirmDialog(
    'CLOSE THE ROOM?',
    'Every operator will be disconnected and the room code will be released.',
    'CLOSE ROOM'
  );
  if (!ok) return;
  try {
    await api.closeRoom(state.session.roomCode, state.session.token);
  } catch (error) {
    /* The socket path may still close it; try LEAVE as a fallback. */
    socket.send({ type: 'LEAVE' });
  }
  window.setTimeout(() => abandonSession('Room closed.'), 220);
}

/* ============================================================
   Actions
   ============================================================ */

function bindActions() {
  const answers = $('#qAnswers');
  answers.addEventListener('click', (event) => {
    const button = event.target.closest('.option');
    if (!button || button.disabled) return;
    const index = Number(button.dataset.index);
    if (!Number.isFinite(index)) return;
    state.selectedOption = index;
    play('select');
    submitAnswer({ option: index });
  });

  $('#qPowerup').addEventListener('click', () => {
    if ($('#qPowerup').disabled) return;
    play('powerup');
    socket.send({ type: 'USE_POWERUP' });
  });

  $('#qHostSkip').addEventListener('click', () => {
    socket.send({ type: 'SKIP' });
  });

  $('#btnReady').addEventListener('click', () => {
    const me = self();
    if (!me) return;
    const next = !me.ready;
    play(next ? 'ready' : 'unready');
    socket.send({ type: 'READY', ready: next });
  });

  $('#btnStart').addEventListener('click', () => {
    if ($('#btnStart').disabled) return;
    play('start');
    socket.send({ type: 'START' });
  });

  $('#btnEditRules').addEventListener('click', () => openHost('edit'));
  $('#btnCloseRoom').addEventListener('click', closeRoom);
  $('#btnLeave').addEventListener('click', leaveLobby);

  $('#btnRematch').addEventListener('click', () => {
    play('start');
    socket.send({ type: 'REMATCH' });
  });
  $('#btnResultsLeave').addEventListener('click', () => abandonSession('Session closed.'));

  $('#btnCopyCode').addEventListener('click', async () => {
    const code = state.snapshot?.code;
    if (!code) return;
    try {
      await copyText(code);
      toast(`Room code ${code} copied.`, 'good');
    } catch {
      toast('Could not copy. Read the code aloud instead.', 'error');
    }
  });

  $('#btnInvite').addEventListener('click', async () => {
    const code = state.snapshot?.code;
    if (!code) return;
    const base = (state.lan?.primaryUrl || window.location.origin).replace(/\/$/, '');
    const url = `${base}/?room=${encodeURIComponent(code)}`;
    try {
      await copyText(url);
      toast('Invite link copied.', 'good');
    } catch {
      toast('Could not copy the link.', 'error');
    }
  });

  $('#btnResume').addEventListener('click', () => {
    if (state.resumeBlocked) {
      toast('Close the other window first, then retry.', 'error');
      return;
    }
    resumeSession(false);
  });

  $('#btnMute').addEventListener('click', () => {
    applyMuted(!state.muted, true);
  });

  document.addEventListener('pointerdown', unlockAudio, { once: true });
  document.addEventListener('keydown', unlockAudio, { once: true });
}

function unlockAudio() {
  initAudio();
  setAudioEnabled(!state.muted);
}

function applyMuted(muted, persist) {
  if (persist) setMuted(muted);
  else state.muted = Boolean(muted);
  const button = $('#btnMute');
  button.textContent = state.muted ? 'SOUND OFF' : 'SOUND ON';
  button.setAttribute('aria-pressed', String(!state.muted));
  setAudioEnabled(!state.muted);
  if (!state.muted) play('ui');
}

function submitAnswer(answer) {
  const turn = state.snapshot?.turn;
  if (!turn) return;
  if (state.answeredQuestionId === turn.questionId) return;
  if (!socket.isOpen()) {
    toast('No link to the host. Reconnecting…', 'error');
    return;
  }
  const sent = socket.send({
    type: 'ANSWER',
    questionId: turn.questionId,
    answer,
    clientRequestId: uuid()
  });
  if (!sent) {
    toast('Answer not sent. Check the connection.', 'error');
    return;
  }
  state.answeredQuestionId = turn.questionId;
  notify();
}

/* ============================================================
   Forms
   ============================================================ */

function bindForms() {
  $('#hostForm').addEventListener('submit', onHostSubmit);
  $('#joinForm').addEventListener('submit', onJoinSubmit);

  const codeInput = $('#joinCode');
  codeInput.addEventListener('input', () => {
    codeInput.value = codeInput.value.toUpperCase().replace(/[^A-Z2-9]/g, '').slice(0, 4);
  });
  codeInput.addEventListener('paste', (event) => {
    const text = event.clipboardData?.getData('text') || '';
    const match = text.match(/[?&]room=([A-Za-z2-9]{4})/);
    if (match) {
      event.preventDefault();
      codeInput.value = match[1].toUpperCase();
    }
  });

  $('#qNumeric').addEventListener('submit', (event) => {
    event.preventDefault();
    const input = $('#qNumericInput');
    const raw = input.value.trim().replace(',', '.');
    if (!raw || !Number.isFinite(Number(raw))) {
      setText($('#qNumericHelp'), 'Enter a valid number before submitting.');
      input.focus();
      play('error');
      return;
    }
    play('select');
    submitAnswer({ value: raw });
  });
}

async function onHostSubmit(event) {
  event.preventDefault();
  const errorEl = $('#hostError');
  errorEl.hidden = true;

  const draft = rulesController ? rulesController.getDraft() : defaultDraft();
  const draftError = validateDraft(draft);
  if (draftError) {
    showFormError(errorEl, draftError);
    return;
  }

  if (state.hostMode === 'edit') {
    if (!socket.isOpen()) {
      showFormError(errorEl, 'No link to the host server. Reconnecting…');
      return;
    }
    state.pendingConfig = true;
    socket.send({ type: 'CONFIG_UPDATE', config: draft });
    const button = $('#btnHostCreate');
    button.disabled = true;
    button.textContent = 'SAVING…';
    return;
  }

  const name = $('#hostName').value.trim();
  const nameError = validateName(name);
  if (nameError) {
    showFormError(errorEl, nameError);
    $('#hostName').focus();
    return;
  }

  const button = $('#btnHostCreate');
  setBusy(button, true, 'OPENING…');
  try {
    const data = await api.createRoom(name, draft);
    rememberName(name);
    handleSessionGrant(data, 'HOST');
  } catch (error) {
    const message = error instanceof ApiError ? error.message : 'Could not open the room.';
    showFormError(errorEl, message);
    toast(message, 'error');
    play('error');
  } finally {
    setBusy(button, false, 'OPEN ROOM');
  }
}

async function onJoinSubmit(event) {
  event.preventDefault();
  const errorEl = $('#joinError');
  errorEl.hidden = true;

  const code = $('#joinCode').value.trim().toUpperCase();
  if (!/^[A-Z2-9]{4}$/.test(code)) {
    showFormError(errorEl, 'Enter the four-character room code.');
    $('#joinCode').focus();
    return;
  }
  const name = $('#joinName').value.trim();
  const nameError = validateName(name);
  if (nameError) {
    showFormError(errorEl, nameError);
    $('#joinName').focus();
    return;
  }

  const button = $('#btnJoinSubmit');
  setBusy(button, true, 'REQUESTING…');
  try {
    const data = await api.joinRoom(code, name);
    rememberName(name);
    handleSessionGrant(data, 'OPERATOR');
  } catch (error) {
    const message = error instanceof ApiError ? error.message : 'Could not join the room.';
    showFormError(errorEl, message);
    toast(message, 'error');
    play('error');
  } finally {
    setBusy(button, false, 'REQUEST ACCESS');
  }
}

function showFormError(element, message) {
  element.textContent = message;
  element.hidden = false;
}

function setBusy(button, busy, label) {
  button.disabled = busy;
  button.textContent = label;
}

function restoreHostButton() {
  const button = $('#btnHostCreate');
  button.disabled = false;
  button.textContent = state.hostMode === 'edit' ? 'SAVE RULES' : 'OPEN ROOM';
}

/* ============================================================
   Navigation
   ============================================================ */

function bindGlobal() {
  document.addEventListener('click', (event) => {
    const nav = event.target.closest('[data-nav]');
    if (nav) {
      event.preventDefault();
      const target = nav.dataset.nav;
      if (state.screen === 'host' && state.hostMode === 'edit') {
        returnToLobby();
        return;
      }
      if (target === 'host') {
        openHost('create');
      } else if (target === 'join') {
        openJoin();
      } else {
        play('nav');
        showScreen('title');
      }
      return;
    }

    const manualOpen = event.target.closest('[data-open-manual]');
    if (manualOpen) {
      openManual();
    }
  });

  $('.hud__brand').addEventListener('click', () => {
    if (state.session) {
      toast('You are in a session. Leave the room to return to the title.', 'error');
      return;
    }
    play('nav');
    showScreen('title');
  });

  $('#btnManual').addEventListener('click', openManual);
}

function openHost(mode) {
  state.hostMode = mode;
  state.draft = mode === 'edit' && state.snapshot
    ? normalizeDraft(state.snapshot.config)
    : defaultDraft();

  const editing = mode === 'edit';
  setText($('#hostHeading'), editing ? 'EDIT RULES' : 'HOST SESSION');
  $('.screen__sub', $('[data-screen="host"]')).textContent = editing
    ? 'Changes apply to the lobby immediately. Every operator is reset to the new heart count.'
    : 'Configure the trial, then broadcast the room code.';
  $('#hostName').closest('.field').hidden = editing;
  restoreHostButton();
  $('#hostError').hidden = true;

  showScreen('host');
  rulesController = mountRules($('#hostRules'), {
    curriculum: state.curriculum,
    draft: state.draft,
    onChange: (draft) => { state.draft = draft; }
  });

  if (!editing) {
    const remembered = rememberedName();
    if (remembered && !$('#hostName').value) $('#hostName').value = remembered;
    $('#hostName').focus();
  }
  play('nav');
}

function openJoin(code) {
  showScreen('join');
  $('#joinError').hidden = true;
  if (code) $('#joinCode').value = code;
  const remembered = rememberedName();
  if (remembered && !$('#joinName').value) $('#joinName').value = remembered;
  if (code) $('#joinName').focus();
  else $('#joinCode').focus();
  play('nav');
}

function returnToLobby() {
  state.hostMode = 'create';
  state.pendingConfig = false;
  restoreHostButton();
  showScreen('lobby');
  notify();
}

/* ============================================================
   Keyboard
   ============================================================ */

function bindKeyboard() {
  document.addEventListener('keydown', (event) => {
    if (state.screen !== 'question' || !state.snapshot?.turn) return;
    if (isTypingTarget(event.target)) return;
    const turn = state.snapshot.turn;

    if (event.key === 'h' || event.key === 'H') {
      const power = $('#qPowerup');
      if (!power.disabled && !power.hidden) {
        event.preventDefault();
        power.click();
      }
      return;
    }

    if (/^[1-6]$/.test(event.key)) {
      const index = Number(event.key) - 1;
      const option = $(`.option[data-index="${index}"]`, $('#qAnswers'));
      if (option && !option.disabled) {
        event.preventDefault();
        option.click();
      }
      return;
    }

    if (turn.questionType === 'TRUE_FALSE') {
      const key = event.key.toLowerCase();
      if (key === 't' || key === 'f') {
        const index = key === 't' ? 0 : 1;
        const option = $(`.option[data-index="${index}"]`, $('#qAnswers'));
        if (option && !option.disabled) {
          event.preventDefault();
          option.click();
        }
      }
    }
  });
}

/* ============================================================
   Dialogs
   ============================================================ */

function bindDialogs() {
  const manual = $('#manualDialog');
  $$('[data-close-manual]').forEach((button) => {
    button.addEventListener('click', () => manual.close());
  });
  manual.addEventListener('click', (event) => {
    if (event.target === manual) manual.close();
  });
}

function openManual() {
  play('ui');
  const dialog = $('#manualDialog');
  if (!dialog.open) dialog.showModal();
}

function confirmDialog(title, body, confirmLabel) {
  return new Promise((resolve) => {
    const dialog = $('#confirmDialog');
    setText($('#confirmTitle'), title);
    setText($('#confirmBody'), body);
    setText($('#confirmYes'), confirmLabel || 'CONFIRM');
    dialog.returnValue = '';
    const onClose = () => {
      dialog.removeEventListener('close', onClose);
      resolve(dialog.returnValue === 'yes');
    };
    dialog.addEventListener('close', onClose);
    dialog.showModal();
  });
}

/* ============================================================
   Toasts and helpers
   ============================================================ */

function toast(message, kind = 'info') {
  const box = $('#toasts');
  if (!box) return;
  while (box.children.length >= 4) box.removeChild(box.firstElementChild);

  const node = document.createElement('div');
  node.className = 'toast';
  if (kind === 'error') node.classList.add('toast--error');
  if (kind === 'good') node.classList.add('toast--good');

  const icon = document.createElement('span');
  icon.className = 'toast__icon';
  icon.setAttribute('aria-hidden', 'true');
  icon.textContent = kind === 'error' ? '!' : kind === 'good' ? '✓' : '·';

  const text = document.createElement('span');
  text.textContent = message;

  node.appendChild(icon);
  node.appendChild(text);
  box.appendChild(node);
  toastCount += 1;

  window.setTimeout(() => {
    node.classList.add('is-leaving');
    window.setTimeout(() => node.remove(), 240);
  }, 4200);
}

function startHudClock() {
  const tick = () => {
    const now = new Date();
    setText($('#statusClock'), now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }));
  };
  tick();
  window.setInterval(tick, 15000);
}

function validateName(name) {
  const clean = String(name || '').trim();
  if (clean.length < 2) return 'Callsign must be at least 2 characters.';
  if (clean.length > 20) return 'Callsign must be at most 20 characters.';
  try {
    if (!/^[\p{L}\p{N}][\p{L}\p{N} ._'\-]{1,19}$/u.test(clean)) {
      return 'Use letters, numbers, spaces, dots, underscores or hyphens.';
    }
  } catch {
    if (!/^[A-Za-z0-9][A-Za-z0-9 ._'\-]{1,19}$/.test(clean)) {
      return 'Use letters, numbers, spaces, dots, underscores or hyphens.';
    }
  }
  return null;
}

function rememberName(name) {
  if (!name) return;
  try {
    localStorage.setItem(NAME_KEY, name);
  } catch {
    /* ignore */
  }
}

function rememberedName() {
  try {
    return localStorage.getItem(NAME_KEY) || '';
  } catch {
    return '';
  }
}
