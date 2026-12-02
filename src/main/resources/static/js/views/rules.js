/* ============================================================
   Host rules form — shared by room creation and lobby editing.
   ============================================================ */

import { $, $$, clear, cloneTemplate } from '../dom.js';

const VALID_SECONDS = [10, 15, 20, 30, 45];

export function defaultDraft() {
  return {
    startingHearts: 3,
    turnSeconds: 20,
    years: [1, 2, 3],
    semesters: [1, 2],
    modules: [],
    difficultyMin: 1,
    difficultyMax: 4,
    allowRepeats: false,
    powerUpsEnabled: true,
    spectateEliminated: true,
    hostCanSkip: true,
    solo: false
  };
}

export function normalizeDraft(raw) {
  const base = defaultDraft();
  if (!raw) return base;
  const hearts = Number(raw.startingHearts);
  const seconds = Number(raw.turnSeconds);
  const min = Number(raw.difficultyMin);
  const max = Number(raw.difficultyMax);
  return {
    startingHearts: Number.isFinite(hearts) ? Math.min(5, Math.max(1, Math.round(hearts))) : base.startingHearts,
    turnSeconds: VALID_SECONDS.includes(seconds) ? seconds : base.turnSeconds,
    years: Array.isArray(raw.years) && raw.years.length
      ? [...new Set(raw.years.map(Number).filter((y) => y >= 1 && y <= 3))].sort()
      : [...base.years],
    semesters: Array.isArray(raw.semesters) && raw.semesters.length
      ? [...new Set(raw.semesters.map(Number).filter((s) => s >= 1 && s <= 2))].sort()
      : [...base.semesters],
    modules: Array.isArray(raw.modules) ? [...new Set(raw.modules.map(String))] : [],
    difficultyMin: Number.isFinite(min) ? Math.min(4, Math.max(1, Math.round(min))) : base.difficultyMin,
    difficultyMax: Number.isFinite(max) ? Math.min(4, Math.max(1, Math.round(max))) : base.difficultyMax,
    allowRepeats: Boolean(raw.allowRepeats),
    powerUpsEnabled: raw.powerUpsEnabled !== false,
    spectateEliminated: raw.spectateEliminated !== false,
    hostCanSkip: raw.hostCanSkip !== false,
    solo: Boolean(raw.solo)
  };
}

export function validateDraft(draft) {
  if (!draft.years.length) return 'Select at least one academic year.';
  if (!draft.semesters.length) return 'Select at least one semester.';
  if (draft.difficultyMin > draft.difficultyMax) return 'Difficulty minimum cannot exceed the maximum.';
  if (!VALID_SECONDS.includes(draft.turnSeconds)) return 'Choose a valid turn clock.';
  return null;
}

/**
 * Mounts the rules form into `root` and returns a controller.
 * @param {HTMLElement} root
 * @param {{curriculum: object|null, draft: object, onChange?: (draft: object) => void}} options
 */
export function mountRules(root, { curriculum, draft, onChange }) {
  if (!root) return null;
  const initial = normalizeDraft(draft);
  clear(root);
  const node = cloneTemplate('tplRules');
  root.appendChild(node);

  const heartsSeg = $('[data-seg="hearts"]', node);
  const secondsSeg = $('[data-seg="seconds"]', node);
  const diffMin = $('#ruleDiffMin', node);
  const diffMax = $('#ruleDiffMax', node);
  const diffMinOut = $('#ruleDiffMinOut', node);
  const diffMaxOut = $('#ruleDiffMaxOut', node);
  const poolNote = $('#rulesPool', node);
  const modulesBox = $('[data-modules]', node);
  const yearsBox = $('[data-group="years"]', node);
  const semestersBox = $('[data-group="semesters"]', node);

  const modules = Array.isArray(curriculum?.modules) ? curriculum.modules : [];

  /* ---------- module picker ---------- */
  const groups = new Map();
  for (const module of modules) {
    const key = `YEAR ${module.year} · SEMESTER ${module.semester}`;
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(module);
  }
  for (const [label, entries] of groups) {
    const heading = document.createElement('div');
    heading.className = 'modules__group';
    heading.textContent = label;
    modulesBox.appendChild(heading);

    entries
      .slice()
      .sort((a, b) => a.name.localeCompare(b.name))
      .forEach((module) => {
        const wrapper = document.createElement('label');
        wrapper.className = 'chip-check';
        const input = document.createElement('input');
        input.type = 'checkbox';
        input.value = module.id;
        const span = document.createElement('span');
        span.appendChild(document.createTextNode(module.name));
        const count = document.createElement('span');
        count.className = 'mod-count';
        count.textContent = String(module.questionCount ?? 0);
        span.appendChild(count);
        wrapper.appendChild(input);
        wrapper.appendChild(span);
        modulesBox.appendChild(wrapper);
      });
  }

  /* ---------- apply draft to controls ---------- */
  function apply(value) {
    const d = normalizeDraft(value);
    $$('button', heartsSeg).forEach((b) => {
      b.classList.toggle('is-on', Number(b.dataset.value) === d.startingHearts);
      b.setAttribute('aria-pressed', String(Number(b.dataset.value) === d.startingHearts));
    });
    $$('button', secondsSeg).forEach((b) => {
      b.classList.toggle('is-on', Number(b.dataset.value) === d.turnSeconds);
      b.setAttribute('aria-pressed', String(Number(b.dataset.value) === d.turnSeconds));
    });
    $$('input', yearsBox).forEach((i) => {
      i.checked = d.years.includes(Number(i.value));
    });
    $$('input', semestersBox).forEach((i) => {
      i.checked = d.semesters.includes(Number(i.value));
    });
    $$('input', modulesBox).forEach((i) => {
      i.checked = d.modules.includes(i.value);
    });
    diffMin.value = String(d.difficultyMin);
    diffMax.value = String(d.difficultyMax);
    diffMinOut.textContent = String(d.difficultyMin);
    diffMaxOut.textContent = String(d.difficultyMax);
    $('[data-toggle="powerUpsEnabled"]', node).checked = d.powerUpsEnabled;
    $('[data-toggle="allowRepeats"]', node).checked = d.allowRepeats;
    $('[data-toggle="solo"]', node).checked = d.solo;
    updatePool();
  }

  /* ---------- read controls ---------- */
  function read() {
    return {
      startingHearts: Number($('button.is-on', heartsSeg)?.dataset.value || initial.startingHearts),
      turnSeconds: Number($('button.is-on', secondsSeg)?.dataset.value || initial.turnSeconds),
      years: $$('input', yearsBox).filter((i) => i.checked).map((i) => Number(i.value)),
      semesters: $$('input', semestersBox).filter((i) => i.checked).map((i) => Number(i.value)),
      modules: $$('input', modulesBox).filter((i) => i.checked).map((i) => i.value),
      difficultyMin: Number(diffMin.value),
      difficultyMax: Number(diffMax.value),
      allowRepeats: $('[data-toggle="allowRepeats"]', node).checked,
      powerUpsEnabled: $('[data-toggle="powerUpsEnabled"]', node).checked,
      spectateEliminated: true,
      hostCanSkip: true,
      solo: $('[data-toggle="solo"]', node).checked
    };
  }

  function updatePool() {
    const d = read();
    const selected = d.modules.length
      ? modules.filter((m) => d.modules.includes(m.id))
      : modules;
    const matching = selected.filter(
      (m) => d.years.includes(m.year) && d.semesters.includes(m.semester)
    );
    const total = matching.reduce((sum, m) => sum + (m.questionCount || 0), 0);
    const scope = d.modules.length
      ? `${d.modules.length} module${d.modules.length === 1 ? '' : 's'} selected`
      : 'all modules';
    poolNote.textContent = total === 0
      ? `No questions match this filter. Widen the years, semesters or modules.`
      : `${scope} · ${total} question${total === 1 ? '' : 's'} in the selected years/semesters. Difficulty ${d.difficultyMin}–${d.difficultyMax} narrows the pool; the server confirms the exact count.`;
  }

  function changed() {
    updatePool();
    if (onChange) onChange(read());
  }

  /* ---------- listeners ---------- */
  heartsSeg.addEventListener('click', (event) => {
    const button = event.target.closest('button[data-value]');
    if (!button) return;
    $$('button', heartsSeg).forEach((b) => {
      b.classList.toggle('is-on', b === button);
      b.setAttribute('aria-pressed', String(b === button));
    });
    changed();
  });

  secondsSeg.addEventListener('click', (event) => {
    const button = event.target.closest('button[data-value]');
    if (!button) return;
    $$('button', secondsSeg).forEach((b) => {
      b.classList.toggle('is-on', b === button);
      b.setAttribute('aria-pressed', String(b === button));
    });
    changed();
  });

  yearsBox.addEventListener('change', changed);
  semestersBox.addEventListener('change', changed);
  modulesBox.addEventListener('change', changed);

  diffMin.addEventListener('input', () => {
    if (Number(diffMin.value) > Number(diffMax.value)) diffMax.value = diffMin.value;
    diffMinOut.textContent = diffMin.value;
    diffMaxOut.textContent = diffMax.value;
    changed();
  });
  diffMax.addEventListener('input', () => {
    if (Number(diffMax.value) < Number(diffMin.value)) diffMin.value = diffMax.value;
    diffMinOut.textContent = diffMin.value;
    diffMaxOut.textContent = diffMax.value;
    changed();
  });

  $('[data-modules-all]', node).addEventListener('click', () => {
    $$('input', modulesBox).forEach((i) => { i.checked = true; });
    changed();
  });
  $('[data-modules-none]', node).addEventListener('click', () => {
    $$('input', modulesBox).forEach((i) => { i.checked = false; });
    changed();
  });

  node.addEventListener('change', (event) => {
    if (event.target.matches('[data-toggle]')) changed();
  });

  apply(initial);
  updatePool();

  return {
    node,
    getDraft: read,
    setDraft: apply,
    refresh: () => apply(read())
  };
}
