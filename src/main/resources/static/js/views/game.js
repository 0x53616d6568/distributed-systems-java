/* ============================================================
   Question view — the active turn
   ============================================================ */

import {
  $, $$, clear, cloneTemplate, difficultyPips, heartRow, setText
} from '../dom.js';

const LETTERS = ['A', 'B', 'C', 'D', 'E', 'F'];
const TYPE_LABELS = {
  MULTIPLE_CHOICE: 'MULTIPLE CHOICE',
  TRUE_FALSE: 'TRUE / FALSE',
  NUMERIC: 'NUMERIC ENTRY'
};

let mountedKey = null;

export function renderQuestion(snapshot, { selfId, isHost, selectedOption, answeredQuestionId, connection }) {
  const turn = snapshot.turn;
  if (!turn) return;

  const self = snapshot.players.find((p) => p.id === selfId);
  const turnPlayer = snapshot.players.find((p) => p.id === turn.playerId);
  const isMyTurn = turn.playerId === selfId;
  const answered = Boolean(turn.answered) || answeredQuestionId === turn.questionId;

  /* ---------- header ---------- */
  setText($('#qRound'), `ROUND ${turn.round}`);
  setText($('#qTurn'), `TURN ${turn.turnNumber}`);
  setText($('#qModule'), turn.moduleName || turn.moduleId || 'MODULE');
  setText($('#qChapter'), turn.chapter || 'GENERAL');
  setText($('#qType'), TYPE_LABELS[turn.questionType] || String(turn.questionType || '').replace(/_/g, ' '));
  difficultyPips($('#qDifficulty'), turn.difficulty || 1);

  /* ---------- prompt ---------- */
  const prompt = $('#qPrompt');
  if (prompt.dataset.questionId !== turn.questionId) {
    prompt.dataset.questionId = turn.questionId;
    prompt.textContent = turn.prompt || '';
  }

  /* ---------- status ---------- */
  const status = $('#qStatus');
  status.className = 'question-card__status';
  if (isMyTurn && answered) {
    status.textContent = 'ANSWER LOCKED — AWAITING RESOLUTION';
    status.classList.add('is-live');
  } else if (isMyTurn) {
    status.textContent = 'YOUR TURN — LOCK IN BEFORE THE CLOCK RUNS OUT';
    status.classList.add('is-live');
  } else if (turnPlayer && !turnPlayer.connected) {
    status.textContent = `${turnPlayer.name} IS OFFLINE — RECONNECTING`;
    status.classList.add('is-bad');
  } else if (turnPlayer) {
    status.textContent = `${turnPlayer.name} IS ANSWERING`;
  }

  /* ---------- options ---------- */
  const answers = $('#qAnswers');
  const numeric = $('#qNumeric');
  const numericInput = $('#qNumericInput');
  const numericHelp = $('#qNumericHelp');
  const isNumeric = turn.questionType === 'NUMERIC';
  const disabled = new Set(turn.disabledOptions || []);
  const key = [
    turn.questionId,
    turn.questionType,
    turn.answered ? '1' : '0',
    [...disabled].sort((a, b) => a - b).join(','),
    isMyTurn ? '1' : '0',
    selectedOption ?? ''
  ].join('|');

  answers.hidden = isNumeric;
  numeric.hidden = !isNumeric;

  if (isNumeric) {
    numericInput.disabled = !isMyTurn || answered;
    numericInput.setAttribute('aria-label', 'Numeric answer');
    numericHelp.textContent = answered
      ? 'Answer submitted. Waiting for the server.'
      : isMyTurn
        ? 'Decimal point or comma both work. Submit with Enter.'
        : 'Only the active operator can answer this question.';
    if (key !== mountedKey) {
      if (isMyTurn && !answered) {
        numericInput.value = '';
        setTimeout(() => numericInput.focus({ preventScroll: true }), 30);
      } else if (!isMyTurn) {
        numericInput.value = '';
      }
    }
  } else {
    if (key !== mountedKey) {
      clear(answers);
      answers.dataset.type = turn.questionType;
      (turn.options || []).forEach((text, index) => {
        const option = cloneTemplate('tplOption');
        option.dataset.index = String(index);
        setText($('.option__key', option), LETTERS[index] || String(index + 1));
        setText($('.option__text', option), text);
        if (disabled.has(index)) {
          option.classList.add('is-dim');
          option.disabled = true;
        }
        if (selectedOption === index) option.classList.add('is-selected');
        if (!isMyTurn || answered) option.disabled = true;
        answers.appendChild(option);
      });
    } else {
      /* Only refresh selection/disabled state without rebuilding. */
      $$('.option', answers).forEach((option) => {
        const index = Number(option.dataset.index);
        option.classList.toggle('is-selected', selectedOption === index);
        const isDisabled = disabled.has(index) || !isMyTurn || answered;
        option.disabled = isDisabled;
        option.classList.toggle('is-dim', disabled.has(index));
      });
    }
  }
  mountedKey = key;

  /* ---------- power-up ---------- */
  const power = $('#qPowerup');
  const powerCount = $('#qPowerupCount');
  const powerText = $('.powerup__text', power);
  const powerUpsOn = snapshot.config?.powerUpsEnabled !== false;
  power.hidden = isNumeric || !powerUpsOn;
  const available = self?.powerUps ?? 0;
  setText(powerCount, `×${available}`);
  if (turn.powerUpUsed) {
    powerText.textContent = '50:50 SPENT THIS TURN';
    power.disabled = true;
  } else if (!isMyTurn) {
    powerText.textContent = '50:50 — ONLY ON YOUR TURN';
    power.disabled = true;
  } else if (answered) {
    powerText.textContent = '50:50 — ANSWER ALREADY LOCKED';
    power.disabled = true;
  } else if (available <= 0) {
    powerText.textContent = 'NO 50:50 CHARGES LEFT';
    power.disabled = true;
  } else {
    powerText.textContent = 'BURN TWO WRONG OPTIONS';
    power.disabled = false;
  }

  /* ---------- host skip ---------- */
  const skip = $('#qHostSkip');
  const canSkip = isHost
    && snapshot.config?.hostCanSkip !== false
    && turnPlayer
    && !turnPlayer.connected
    && !answered;
  skip.hidden = !canSkip;

  /* ---------- rail ---------- */
  const rail = $('#qRail');
  clear(rail);
  (snapshot.players || []).forEach((player) => {
    const row = cloneTemplate('tplRailCard');
    if (player.id === turn.playerId) row.classList.add('is-turn');
    if (player.eliminated) row.classList.add('is-eliminated');
    if (player.id === selfId) row.classList.add('is-you');
    setText($('.rcard__name', row), player.name);
    setText($('.rcard__score', row), String(player.score ?? 0));
    heartRow($('.rcard__hearts', row), player.hearts, player.maxHearts);
    rail.appendChild(row);
  });

  setText($('#qRailYou'), self ? `YOU · ${self.name}` : '');
  setText($('#qHearts'), String(self?.hearts ?? 0));
  setText($('#qScore'), String(self?.score ?? 0));
  setText($('#qStreak'), String(self?.streak ?? 0));
  $('#qHearts').classList.toggle('is-low', (self?.hearts ?? 0) <= 1);

  if (connection !== 'open') {
    status.textContent = 'LINK LOST — WAITING FOR THE HOST SERVER';
    status.className = 'question-card__status is-bad';
  }
}

export function resetQuestionView() {
  mountedKey = null;
  const answers = $('#qAnswers');
  if (answers) {
    clear(answers);
    answers.removeAttribute('data-type');
  }
  const prompt = $('#qPrompt');
  if (prompt) {
    prompt.textContent = '—';
    delete prompt.dataset.questionId;
  }
  const input = $('#qNumericInput');
  if (input) input.value = '';
}

export function updateClock(remainingMs, totalMs) {
  const bar = $('#qTimerBar');
  const text = $('#qTimerText');
  const clock = $('#qClock .clock');
  const secondsLeft = Math.max(0, Math.ceil(remainingMs / 1000));
  if (text) text.textContent = String(secondsLeft);
  if (bar) {
    const ratio = totalMs > 0 ? Math.min(1, Math.max(0, remainingMs / totalMs)) : 0;
    bar.style.width = `${(ratio * 100).toFixed(2)}%`;
  }
  if (clock) clock.classList.toggle('is-critical', remainingMs <= 5000 && remainingMs > 0);
}
