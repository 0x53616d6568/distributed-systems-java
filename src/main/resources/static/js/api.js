/* ============================================================
   NULL//ACCESS — HTTP client
   Only room creation/joining and read-only system endpoints.
   Everything authoritative flows over the WebSocket.
   ============================================================ */

export class ApiError extends Error {
  constructor(code, message, status) {
    super(message || 'Request failed.');
    this.name = 'ApiError';
    this.code = code || 'REQUEST_FAILED';
    this.status = status || 0;
  }
}

async function request(path, { method = 'GET', body, token, timeout = 12000 } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers['X-Session-Token'] = token;

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeout);

  let response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      cache: 'no-store',
      signal: controller.signal
    });
  } catch (error) {
    clearTimeout(timer);
    if (error && error.name === 'AbortError') {
      throw new ApiError('TIMEOUT', 'The host server did not answer in time.', 0);
    }
    throw new ApiError('NETWORK', 'Cannot reach the host server. Check you are on the same LAN.', 0);
  }
  clearTimeout(timer);

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }

  if (!response.ok) {
    const code = data?.error?.code || `HTTP_${response.status}`;
    const message = data?.error?.message || defaultMessage(response.status);
    throw new ApiError(code, message, response.status);
  }
  return data;
}

function defaultMessage(status) {
  if (status === 404) return 'Room not found. Check the code and try again.';
  if (status === 409) return 'That room cannot accept you right now.';
  if (status === 429) return 'Too many attempts. Wait a moment and retry.';
  if (status >= 500) return 'The host server hit an error.';
  return `Request failed (${status}).`;
}

export const api = {
  health: () => request('/api/health'),
  curriculum: () => request('/api/curriculum'),
  lanInfo: () => request('/api/lan-info'),

  createRoom: (hostName, config) =>
    request('/api/rooms', { method: 'POST', body: { hostName, config } }),

  joinRoom: (roomCode, name) =>
    request(`/api/rooms/${encodeURIComponent(roomCode)}/join`, {
      method: 'POST',
      body: { name }
    }),

  room: (roomCode) => request(`/api/rooms/${encodeURIComponent(roomCode)}`),

  startRoom: (roomCode, token) =>
    request(`/api/rooms/${encodeURIComponent(roomCode)}/start`, { method: 'POST', token }),

  rematch: (roomCode, token) =>
    request(`/api/rooms/${encodeURIComponent(roomCode)}/rematch`, { method: 'POST', token }),

  closeRoom: (roomCode, token) =>
    request(`/api/rooms/${encodeURIComponent(roomCode)}`, { method: 'DELETE', token })
};
