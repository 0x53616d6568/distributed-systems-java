/* ============================================================
   NULL//ACCESS — atmosphere and feedback effects
   Dust motes in the lamp cone, screen shake, impact flashes.
   All of it degrades to nothing under prefers-reduced-motion.
   ============================================================ */

const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

let canvas = null;
let ctx = null;
let motes = [];
let raf = 0;
let flashEl = null;

export function initFx(dustCanvas) {
  canvas = dustCanvas;
  if (!canvas) return;
  ctx = canvas.getContext('2d', { alpha: true });
  if (!ctx) return;
  resize();
  seed();
  window.addEventListener('resize', resize, { passive: true });
  if (!reduceMotion.matches) loop();
  reduceMotion.addEventListener?.('change', onMotionChange);
}

function onMotionChange() {
  if (reduceMotion.matches) {
    cancelAnimationFrame(raf);
    raf = 0;
    if (ctx && canvas) ctx.clearRect(0, 0, canvas.width, canvas.height);
  } else if (!raf) {
    loop();
  }
}

function resize() {
  if (!canvas) return;
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const width = canvas.clientWidth || window.innerWidth;
  const height = canvas.clientHeight || window.innerHeight;
  canvas.width = Math.round(width * dpr);
  canvas.height = Math.round(height * dpr);
  if (ctx) ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
}

function seed() {
  const width = canvas?.clientWidth || window.innerWidth;
  const height = canvas?.clientHeight || window.innerHeight;
  const count = Math.round(Math.min(90, Math.max(36, (width * height) / 24000)));
  motes = Array.from({ length: count }, () => spawn(width, height, true));
}

function spawn(width, height, anywhere) {
  return {
    x: Math.random() * width,
    y: anywhere ? Math.random() * height : height + 10,
    r: 0.4 + Math.random() * 1.7,
    vx: (Math.random() - 0.5) * 0.08,
    vy: -(0.04 + Math.random() * 0.16),
    a: 0.05 + Math.random() * 0.24,
    tw: Math.random() * Math.PI * 2,
    tws: 0.003 + Math.random() * 0.01
  };
}

function loop() {
  raf = requestAnimationFrame(loop);
  if (!ctx || !canvas) return;
  const width = canvas.clientWidth || window.innerWidth;
  const height = canvas.clientHeight || window.innerHeight;
  ctx.clearRect(0, 0, width, height);

  for (let i = 0; i < motes.length; i += 1) {
    const m = motes[i];
    m.x += m.vx;
    m.y += m.vy;
    m.tw += m.tws;
    if (m.y < -12 || m.x < -12 || m.x > width + 12) {
      motes[i] = spawn(width, height, false);
      continue;
    }
    const alpha = m.a * (0.55 + 0.45 * Math.sin(m.tw));
    ctx.beginPath();
    ctx.fillStyle = `rgba(255, 214, 130, ${alpha.toFixed(3)})`;
    ctx.arc(m.x, m.y, m.r, 0, Math.PI * 2);
    ctx.fill();
  }
}

export function shake(strength = 'sm') {
  if (reduceMotion.matches) return;
  const app = document.getElementById('app');
  if (!app) return;
  const cls = strength === 'lg' ? 'is-shaking-hard' : 'is-shaking';
  app.classList.remove('is-shaking', 'is-shaking-hard');
  // Force a reflow so the animation can restart.
  void app.offsetWidth;
  app.classList.add(cls);
  setTimeout(() => app.classList.remove(cls), strength === 'lg' ? 520 : 400);
}

export function flash(kind = 'good') {
  if (reduceMotion.matches) return;
  if (!flashEl) {
    flashEl = document.createElement('div');
    flashEl.className = 'fx-flash';
    flashEl.setAttribute('aria-hidden', 'true');
    document.body.appendChild(flashEl);
  }
  flashEl.className = 'fx-flash';
  void flashEl.offsetWidth;
  flashEl.classList.add(kind === 'bad' ? 'is-bad' : 'is-good');
  setTimeout(() => {
    if (flashEl) flashEl.className = 'fx-flash';
  }, 700);
}

export function breakHeart(node) {
  if (!node) return;
  node.classList.remove('is-empty');
  node.classList.add('is-breaking');
  setTimeout(() => {
    node.classList.remove('is-breaking');
    node.classList.add('is-empty');
  }, 620);
}

export function isReducedMotion() {
  return reduceMotion.matches;
}
