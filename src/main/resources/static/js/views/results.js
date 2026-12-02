/* ============================================================
   Final standings view
   ============================================================ */

import { $, clear, cloneTemplate, heartRow, setText } from '../dom.js';

export function renderResults(snapshot, { selfId, isHost }) {
  const rankings = snapshot.match?.rankings || [];
  const winner = rankings.find((r) => r.playerId === snapshot.winnerId) || null;

  const nameEl = $('#resWinner');
  nameEl.textContent = winner ? winner.name : 'NO OPERATOR';
  nameEl.classList.toggle('is-empty', !winner);

  const sub = $('#resWinnerSub');
  if (!winner) {
    sub.textContent = 'The trial closed without a surviving operator.';
  } else if ((snapshot.match?.aliveCount ?? 0) <= 1) {
    sub.textContent = `Last operator standing · ${winner.correctAnswers} correct · ${winner.score} points`;
  } else {
    sub.textContent = `Highest score when the pool closed · ${winner.correctAnswers} correct · ${winner.score} points`;
  }

  const stats = $('#resStats');
  clear(stats);
  const entries = [
    ['ROUNDS', snapshot.match?.round ?? '—'],
    ['TURNS', snapshot.match?.turnNumber ?? '—'],
    ['OPERATORS', snapshot.match?.playerCount ?? '—'],
    ['QUESTION POOL', snapshot.match?.questionPoolSize ?? '—']
  ];
  entries.forEach(([label, value]) => {
    const block = document.createElement('div');
    const key = document.createElement('span');
    key.textContent = label;
    const val = document.createElement('b');
    val.textContent = String(value);
    block.appendChild(key);
    block.appendChild(val);
    stats.appendChild(block);
  });

  const body = $('#resRanks');
  clear(body);
  rankings.forEach((entry) => {
    const row = cloneTemplate('tplRank');
    if (entry.playerId === snapshot.winnerId) row.classList.add('is-winner');
    if (entry.playerId === selfId) row.classList.add('is-you');

    setText($('.rank-table__pos', row), String(entry.rank));
    setText($('.rank-table__name', row), entry.name);
    setText($('.rank-table__score', row), String(entry.score ?? 0));
    heartRow($('.rank-table__hearts', row), entry.hearts, snapshot.config?.startingHearts ?? entry.hearts);
    setText($('.rank-table__correct', row), String(entry.correctAnswers ?? 0));

    const status = $('.rank-table__status', row);
    if (entry.playerId === snapshot.winnerId) {
      status.textContent = 'ACCESS GRANTED';
      status.classList.add('is-win');
    } else if (entry.eliminated) {
      status.textContent = 'CUT FROM TRIAL';
      status.classList.add('is-out');
    } else {
      status.textContent = 'STANDING';
    }
    body.appendChild(row);
  });

  $('#btnRematch').hidden = !isHost;
  $('#resWait').hidden = isHost;
}
