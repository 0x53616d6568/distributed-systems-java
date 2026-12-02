/* ============================================================
   NULL//ACCESS — WebSocket transport
   One connection per browser session. Reconnects inside the
   server's 60 second grace window; a stale close can never
   clobber a newer session.
   ============================================================ */

const PROTOCOL_VERSION = 1;
const RETRY_DELAYS = [700, 1200, 2000, 3000, 4500, 6500, 8000];
const HEARTBEAT_MS = 15000;
const HEARTBEAT_TIMEOUT_MS = 42000;

let socket = null;
let token = null;
let generation = 0;
let retryTimer = null;
let attempt = 0;
let heartbeatTimer = null;
let lastHeard = 0;
let intentional = false;
let blocked = false;
let handlers = {
  onMessage: () => {},
  onStatus: () => {},
  onOpen: () => {}
};

export function initSocket(next) {
  handlers = { ...handlers, ...next };
}

export function isOpen() {
  return Boolean(socket && socket.readyState === WebSocket.OPEN);
}

export function connect(sessionToken) {
  if (!sessionToken) return;
  if (token === sessionToken && socket
      && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
    return;
  }
  token = sessionToken;
  intentional = false;
  blocked = false;
  attempt = 0;
  open();
}

function open() {
  clearRetry();
  closeSocket();
  if (!token) return;

  const gen = ++generation;
  const scheme = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  const url = `${scheme}//${window.location.host}/ws`;

  handlers.onStatus('connecting', { attempt });

  let ws;
  try {
    ws = new WebSocket(url);
  } catch {
    scheduleRetry();
    return;
  }
  socket = ws;

  ws.onopen = () => {
    if (gen !== generation) return;
    attempt = 0;
    lastHeard = Date.now();
    try {
      ws.send(JSON.stringify({ type: 'HELLO', protocolVersion: PROTOCOL_VERSION, token }));
    } catch {
      ws.close();
      return;
    }
    startHeartbeat(ws, gen);
    handlers.onStatus('open', { attempt });
    handlers.onOpen();
  };

  ws.onmessage = (event) => {
    if (gen !== generation) return;
    lastHeard = Date.now();
    let message;
    try {
      message = JSON.parse(event.data);
    } catch {
      return;
    }
    if (!message || typeof message !== 'object') return;
    if (message.type === 'PONG') return;
    handlers.onMessage(message);
  };

  ws.onerror = () => {
    /* close follows; handled there */
  };

  ws.onclose = () => {
    if (gen !== generation) return;
    stopHeartbeat();
    socket = null;
    if (intentional) {
      handlers.onStatus('closed', {});
      return;
    }
    if (blocked) {
      handlers.onStatus('lost', { blocked: true });
      return;
    }
    handlers.onStatus('lost', { attempt });
    scheduleRetry();
  };
}

function scheduleRetry() {
  if (intentional || blocked || !token) return;
  clearRetry();
  const delay = RETRY_DELAYS[Math.min(attempt, RETRY_DELAYS.length - 1)];
  attempt += 1;
  retryTimer = setTimeout(() => {
    retryTimer = null;
    open();
  }, delay);
}

function clearRetry() {
  if (retryTimer) {
    clearTimeout(retryTimer);
    retryTimer = null;
  }
}

function closeSocket() {
  stopHeartbeat();
  if (!socket) return;
  const old = socket;
  socket = null;
  old.onopen = null;
  old.onmessage = null;
  old.onerror = null;
  old.onclose = null;
  try {
    old.close();
  } catch {
    /* already closing */
  }
}

function startHeartbeat(ws, gen) {
  stopHeartbeat();
  heartbeatTimer = setInterval(() => {
    if (gen !== generation) return;
    if (ws.readyState !== WebSocket.OPEN) return;
    if (Date.now() - lastHeard > HEARTBEAT_TIMEOUT_MS) {
      try {
        ws.close();
      } catch {
        /* ignore */
      }
      return;
    }
    try {
      ws.send(JSON.stringify({ type: 'PING' }));
    } catch {
      /* close handler will recover */
    }
  }, HEARTBEAT_MS);
}

function stopHeartbeat() {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer);
    heartbeatTimer = null;
  }
}

export function send(payload) {
  if (!isOpen()) return false;
  try {
    socket.send(JSON.stringify(payload));
    return true;
  } catch {
    return false;
  }
}

/** Stop reconnecting; used when the server says the session is invalid. */
export function halt() {
  blocked = true;
  clearRetry();
  closeSocket();
}

/** Fully close and forget the connection. */
export function disconnect() {
  intentional = true;
  blocked = false;
  token = null;
  attempt = 0;
  clearRetry();
  closeSocket();
  handlers.onStatus('closed', {});
}

/** Allow the user to retry after a SESSION_IN_USE block. */
export function retry() {
  if (!token) return;
  blocked = false;
  intentional = false;
  attempt = 0;
  open();
}
