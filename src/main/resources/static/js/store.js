/* ============================================================
   NULL//ACCESS — client state
   A tiny observable store. Screens are pure render functions of
   this state; the server snapshot is the only source of truth.
   ============================================================ */

const SESSION_KEY = 'nullaccess.session.v1';
const MUTE_KEY = 'nullaccess.muted.v1';

function readSession() {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const value = JSON.parse(raw);
    if (!value || !value.token || !value.roomCode || !value.playerId) return null;
    return value;
  } catch {
    return null;
  }
}

function readMuted() {
  try {
    return localStorage.getItem(MUTE_KEY) === '1';
  } catch {
    return false;
  }
}

export const state = {
  screen: null,
  connection: 'idle', // idle | connecting | open | lost | closed
  session: readSession(),
  snapshot: null,
  curriculum: null,
  health: null,
  lan: null,
  offset: 0, // serverTime - Date.now()
  hostMode: 'create', // create | edit
  draft: null,
  pendingConfig: false,
  muted: readMuted(),
  resumeBlocked: false,
  lastScreenPhase: null,
  pendingQuestionId: null,
  answeredQuestionId: null,
  selectedOption: null,
  lastHeartState: new Map(),
  booted: false
};

const subscribers = new Set();

export function subscribe(fn) {
  subscribers.add(fn);
  return () => subscribers.delete(fn);
}

export function notify() {
  for (const fn of subscribers) {
    try {
      fn(state);
    } catch (error) {
      console.error('[nullaccess] render failed', error);
    }
  }
}

export function set(patch) {
  Object.assign(state, patch);
  notify();
}

export function saveSession(session) {
  state.session = session;
  try {
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  } catch {
    /* storage may be unavailable in private mode */
  }
  notify();
}

export function clearSession() {
  state.session = null;
  state.snapshot = null;
  state.offset = 0;
  state.pendingQuestionId = null;
  state.answeredQuestionId = null;
  state.selectedOption = null;
  state.lastHeartState = new Map();
  try {
    localStorage.removeItem(SESSION_KEY);
  } catch {
    /* ignore */
  }
  notify();
}

export function setMuted(muted) {
  state.muted = Boolean(muted);
  try {
    localStorage.setItem(MUTE_KEY, state.muted ? '1' : '0');
  } catch {
    /* ignore */
  }
  notify();
}

export function isHost() {
  return Boolean(state.snapshot && state.session && state.snapshot.hostId === state.session.playerId);
}

export function self() {
  if (!state.snapshot || !state.session) return null;
  return state.snapshot.players.find((p) => p.id === state.session.playerId) || null;
}

export function serverNow() {
  return Date.now() + state.offset;
}
