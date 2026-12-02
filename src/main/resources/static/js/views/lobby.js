/* ============================================================
   Lobby view
   ============================================================ */

import { $, clear, cloneTemplate, heartRow, initials, setText } from '../dom.js';

export function renderLobby(snapshot, { selfId, isHost, connection, lanUrl }) {
  if (!snapshot) return;

  setText($('#lobbyCode'), snapshot.code || '----');
  setText($('#hudRoomCode'), snapshot.code || '----');

  const inviteBase = lanUrl || `${window.location.origin}/`;
  const inviteUrl = `${inviteBase.replace(/\/$/, '')}/?room=${encodeURIComponent(snapshot.code || '')}`;
  setText($('#lobbyUrl'), inviteUrl.replace(/^https?:\/\//, ''));

  const roster = $('#lobbyRoster');
  clear(roster);

  const players = snapshot.players || [];
  const connected = players.filter((p) => p.connected || (p.id === selfId && connection === 'open'));
  const self = players.find((p) => p.id === selfId);

  players.forEach((player) => {
    const card = cloneTemplate('tplPlayerCard');
    const online = player.connected || (player.id === selfId && connection === 'open');
    if (player.id === selfId) card.classList.add('is-you');
    if (!online) card.classList.add('is-offline');

    const avatar = $('.pcard__initial', card);
    setText(avatar, initials(player.name));

    setText($('.pcard__name', card), player.name);
    $('.pcard__tag--host', card).hidden = !player.host;
    $('.pcard__tag--you', card).hidden = player.id !== selfId;

    heartRow($('.pcard__hearts', card), player.hearts, player.maxHearts);

    const ready = $('.pcard__ready', card);
    if (!online) {
      ready.textContent = 'RECONNECTING';
      ready.classList.add('is-waiting');
    } else if (player.host) {
      ready.textContent = 'HOST';
      ready.classList.add('is-ready');
    } else if (player.ready) {
      ready.textContent = 'READY';
      ready.classList.add('is-ready');
    } else {
      ready.textContent = 'STANDBY';
    }

    roster.appendChild(card);
  });

  setText($('#lobbyCount'), `${players.length}/6`);
  const empty = $('#lobbyEmpty');
  empty.hidden = players.length > 1;
  if (players.length <= 1) {
    empty.textContent = solo
      ? 'Solo session armed. The host plays alone against the question clock.'
      : 'Waiting for a second operator to connect…';
  }

  /* ---------- identity ---------- */
  setText($('#lobbyIdentity'), self?.name || '—');
  setText($('#lobbyRole'), isHost ? 'HOST / OPERATOR' : 'OPERATOR');

  /* ---------- config summary ---------- */
  const config = snapshot.config || {};
  const solo = config.solo === true;
  const summary = $('#lobbyConfigSummary');
  clear(summary);
  const rows = [
    ['HEARTS', String(config.startingHearts ?? '—')],
    ['TURN CLOCK', `${config.turnSeconds ?? '—'}s`],
    ['YEARS', (config.years || []).length ? config.years.join(' · ') : 'ALL'],
    ['SEMESTERS', (config.semesters || []).length ? config.semesters.map((s) => `S${s}`).join(' · ') : 'ALL'],
    ['MODULES', (config.modules || []).length ? `${config.modules.length} selected` : 'ALL'],
    ['DIFFICULTY', `${config.difficultyMin ?? 1} – ${config.difficultyMax ?? 4}`],
    ['50:50', config.powerUpsEnabled ? 'ON' : 'OFF', config.powerUpsEnabled],
    ['REPEATS', config.allowRepeats ? 'ON' : 'OFF', config.allowRepeats],
    ['SOLO', solo ? 'ON' : 'OFF', solo]
  ];
  rows.forEach(([label, value, good]) => {
    const row = document.createElement('div');
    row.className = 'config-summary__row';
    const key = document.createElement('span');
    key.textContent = label;
    const val = document.createElement('b');
    val.textContent = value;
    if (good) val.classList.add('is-good');
    row.appendChild(key);
    row.appendChild(val);
    summary.appendChild(row);
  });

  /* ---------- actions ---------- */
  const btnReady = $('#btnReady');
  const selfOnline = Boolean(self) && (self.connected || connection === 'open');
  btnReady.hidden = isHost;
  btnReady.disabled = !selfOnline;
  btnReady.setAttribute('aria-pressed', String(Boolean(self?.ready)));
  btnReady.classList.toggle('btn--primary', !self?.ready);
  btnReady.textContent = self?.ready ? 'CANCEL READY' : 'MARK READY';

  const btnStart = $('#btnStart');
  btnStart.hidden = !isHost;
  const others = connected.filter((p) => !p.host);
  const everyoneReady = others.length > 0 && others.every((p) => p.ready);
  const enough = solo ? true : connected.length >= 2;
  const readyToStart = solo || everyoneReady;
  btnStart.disabled = !(enough && readyToStart);
  btnStart.textContent = !enough
    ? 'WAITING FOR OPERATORS'
    : !readyToStart
      ? 'WAITING FOR READY'
      : 'START TRIAL';

  $('#btnEditRules').hidden = !isHost;
  $('#btnCloseRoom').hidden = !isHost;
  $('#btnLeave').hidden = isHost;

  setText($('#lobbyStatusLine'),
    solo
      ? (connected.length > 0
        ? 'Solo session armed. The host plays alone against the question clock.'
        : 'Room is live. The host is the only operator.')
      : connected.length < 2
        ? 'Room is live. One more operator is required.'
        : `${connected.length} operators linked. The trial can begin when everyone is ready.`);

  setText($('#lobbyNote'), isHost
    ? (solo
      ? 'Solo session armed. The host plays alone against the question clock.'
      : 'As host you are always ready. Editing rules resets every operator to the new heart count.')
    : 'Mark ready when you are at the terminal. The host starts the trial.');
}
