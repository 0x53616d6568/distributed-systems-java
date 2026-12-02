/* Small DOM helpers — no framework, no innerHTML for user data. */

export const $ = (selector, root = document) => root.querySelector(selector);
export const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));

export function el(tag, className, textContent) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (textContent !== undefined && textContent !== null) node.textContent = textContent;
  return node;
}

export function clear(node) {
  while (node && node.firstChild) node.removeChild(node.firstChild);
}

export function cloneTemplate(id) {
  const template = document.getElementById(id);
  if (!template) throw new Error(`Missing template #${id}`);
  return template.content.firstElementChild.cloneNode(true);
}

export function show(node, visible = true) {
  if (!node) return;
  node.hidden = !visible;
}

export function setText(node, value) {
  if (node) node.textContent = value === undefined || value === null ? '' : String(value);
}

export function setPressed(button, on) {
  if (!button) return;
  button.classList.toggle('is-on', on);
  button.setAttribute('aria-pressed', String(Boolean(on)));
}

export function initials(name) {
  const cleaned = String(name || '?').trim();
  if (!cleaned) return '?';
  const parts = cleaned.split(/[\s._-]+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
  return cleaned.slice(0, 2).toUpperCase();
}

export function formatScore(value) {
  const n = Number(value) || 0;
  return n.toLocaleString('en-GB');
}

export function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value));
}

export function seconds(ms) {
  return Math.max(0, Math.ceil(ms / 1000));
}

export function heartRow(container, hearts, maxHearts) {
  if (!container) return;
  clear(container);
  const total = Math.max(maxHearts || 0, hearts || 0, 1);
  for (let i = 0; i < total; i += 1) {
    const heart = el('span', 'heart');
    if (i >= hearts) heart.classList.add('is-empty');
    heart.setAttribute('aria-hidden', 'true');
    container.appendChild(heart);
  }
  container.setAttribute('aria-label', `${hearts} of ${total} hearts`);
}

export function difficultyPips(container, level) {
  if (!container) return;
  clear(container);
  for (let i = 1; i <= 4; i += 1) {
    const pip = el('i');
    if (i <= level) pip.classList.add('is-on');
    container.appendChild(pip);
  }
  container.setAttribute('aria-label', `Difficulty ${level} of 4`);
}

export function copyText(value) {
  if (navigator.clipboard && window.isSecureContext) {
    return navigator.clipboard.writeText(value);
  }
  return new Promise((resolve, reject) => {
    try {
      const area = document.createElement('textarea');
      area.value = value;
      area.setAttribute('readonly', '');
      area.style.position = 'fixed';
      area.style.opacity = '0';
      document.body.appendChild(area);
      area.select();
      document.execCommand('copy');
      document.body.removeChild(area);
      resolve();
    } catch (error) {
      reject(error);
    }
  });
}

export function uuid() {
  if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
  return `req_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`;
}

export function isTypingTarget(target) {
  if (!target) return false;
  const tag = target.tagName;
  return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || target.isContentEditable;
}
