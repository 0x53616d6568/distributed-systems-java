/* ============================================================
   Answer resolution view
   ============================================================ */

import { $, clear, heartRow, setText } from '../dom.js';

const LETTERS = ['A', 'B', 'C', 'D', 'E', 'F'];

export function renderResolution(snapshot, { selfId }) {
  const resolution = snapshot.resolution;
  if (!resolution) return;

  const verdict = $('#verdict');
  const tag = $('#rVerdict');
  const sub = $('#rVerdictSub');
  verdict.className = 'verdict';

  if (resolution.skipped) {
    verdict.classList.add('is-neutral');
    tag.textContent = 'SEAT SKIPPED';
    sub.textContent = 'The operator was absent. No heart was taken.';
  } else if (resolution.timedOut) {
    verdict.classList.add('is-bad');
    tag.textContent = 'TIME EXPIRED';
    sub.textContent = 'The clock ran out. One heart lost.';
  } else if (resolution.correct) {
    verdict.classList.add('is-good');
    tag.textContent = 'ACCESS GRANTED';
    sub.textContent = `Correct. +${resolution.scoreDelta} points banked.`;
  } else {
    verdict.classList.add('is-bad');
    tag.textContent = 'BREACH DETECTED';
    sub.textContent = 'Wrong answer. One heart lost.';
  }

  setText($('#rPlayer'), resolution.playerName || 'OPERATOR');

  const delta = $('#rDelta');
  delta.className = 'delta';
  if (resolution.scoreDelta > 0) {
    delta.textContent = `+${resolution.scoreDelta}`;
  } else if (resolution.heartDelta < 0) {
    delta.textContent = `${resolution.heartDelta} ♥`;
    delta.classList.add('is-negative');
  } else {
    delta.textContent = '—';
  }

  setText($('#rQuestion'), snapshot.turn?.prompt || '—');

  let answerText = resolution.correctAnswerText || '—';
  if (resolution.correctOption !== null && resolution.correctOption !== undefined
      && Array.isArray(resolution.options) && resolution.options[resolution.correctOption]) {
    const letter = LETTERS[resolution.correctOption] || String(resolution.correctOption + 1);
    answerText = `${letter} · ${resolution.options[resolution.correctOption]}`;
  }
  setText($('#rAnswer'), answerText);

  setText($('#rExplanation'), resolution.explanation || 'No explanation was recorded for this item.');

  const meta = [];
  if (resolution.moduleName) meta.push(resolution.moduleName);
  if (resolution.chapter) meta.push(resolution.chapter);
  if (resolution.learningOutcome) meta.push(resolution.learningOutcome);
  if (resolution.questionType === 'NUMERIC' && resolution.tolerance !== null
      && resolution.tolerance !== undefined) {
    meta.push(`tolerance ±${resolution.tolerance}`);
  }
  if (!resolution.correct && !resolution.timedOut && !resolution.skipped) {
    if (resolution.submittedOption !== null && resolution.submittedOption !== undefined
        && Array.isArray(resolution.options)) {
      const letter = LETTERS[resolution.submittedOption] || String(resolution.submittedOption + 1);
      meta.push(`submitted ${letter} · ${resolution.options[resolution.submittedOption] ?? '—'}`);
    } else if (resolution.submittedValue !== null && resolution.submittedValue !== undefined) {
      meta.push(`submitted ${resolution.submittedValue}`);
    }
  }
  setText($('#rMeta'), meta.join(' · '));

  /* ---------- standings ---------- */
  const rail = $('#rRail');
  clear(rail);
  const rankings = snapshot.match?.rankings || [];
  rankings.forEach((entry) => {
    const row = document.createElement('div');
    row.className = 'rcard';
    if (entry.playerId === selfId) row.classList.add('is-you');
    if (entry.eliminated) row.classList.add('is-eliminated');

    const rank = document.createElement('span');
    rank.className = 'rcard__rank';
    rank.textContent = String(entry.rank);

    const body = document.createElement('div');
    body.className = 'rcard__body';
    const name = document.createElement('span');
    name.className = 'rcard__name';
    name.textContent = entry.name;
    const hearts = document.createElement('div');
    hearts.className = 'rcard__hearts';
    heartRow(hearts, entry.hearts, snapshot.config?.startingHearts ?? entry.hearts);
    body.appendChild(name);
    body.appendChild(hearts);

    const score = document.createElement('span');
    score.className = 'rcard__score';
    score.textContent = String(entry.score ?? 0);

    row.appendChild(rank);
    row.appendChild(body);
    row.appendChild(score);
    rail.appendChild(row);
  });

  const next = $('#rNext');
  if (snapshot.winnerId) {
    next.textContent = 'TRIAL ENDING — FINAL STANDINGS INCOMING';
    return;
  }
  const alive = (snapshot.players || []).filter((p) => !p.eliminated);
  const index = alive.findIndex((p) => p.id === resolution.playerId);
  const nextPlayer = alive.length > 1 ? alive[(index + 1) % alive.length] : null;
  next.textContent = nextPlayer
    ? `NEXT OPERATOR · ${nextPlayer.name}`
    : 'NEXT OPERATOR IN LINE…';
}
