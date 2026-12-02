/* ============================================================
   NULL//ACCESS — synthesised audio
   No audio files: every cue is generated with WebAudio so the
   whole game ships as text. Initialised on the first gesture.
   ============================================================ */

let ctx = null;
let master = null;
let enabled = true;

export function initAudio() {
  if (!ctx) {
    const Ctor = window.AudioContext || window.webkitAudioContext;
    if (!Ctor) return;
    ctx = new Ctor();
    master = ctx.createGain();
    master.gain.value = 0.16;
    master.connect(ctx.destination);
  }
  if (ctx.state === 'suspended') ctx.resume().catch(() => {});
}

export function setAudioEnabled(value) {
  enabled = Boolean(value);
  if (master && ctx) {
    master.gain.setTargetAtTime(enabled ? 0.16 : 0, ctx.currentTime, 0.01);
  }
}

export function audioEnabled() {
  return enabled;
}

function ready() {
  if (!enabled) return false;
  if (!ctx) initAudio();
  if (!ctx) return false;
  if (ctx.state === 'suspended') ctx.resume().catch(() => {});
  return ctx.state !== 'closed';
}

function tone({ freq, to, type = 'sine', dur = 0.12, gain = 0.5, delay = 0, curve = 'exp' }) {
  if (!ready()) return;
  const t0 = ctx.currentTime + delay;
  const osc = ctx.createOscillator();
  const amp = ctx.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(Math.max(20, freq), t0);
  if (to) osc.frequency.exponentialRampToValueAtTime(Math.max(20, to), t0 + dur);
  amp.gain.setValueAtTime(0.0001, t0);
  amp.gain.exponentialRampToValueAtTime(Math.max(0.0002, gain), t0 + Math.min(0.02, dur / 3));
  if (curve === 'exp') amp.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
  else amp.gain.linearRampToValueAtTime(0.0001, t0 + dur);
  osc.connect(amp).connect(master);
  osc.start(t0);
  osc.stop(t0 + dur + 0.02);
}

function noise({ dur = 0.2, gain = 0.35, from = 800, to = 120, delay = 0 }) {
  if (!ready()) return;
  const t0 = ctx.currentTime + delay;
  const frames = Math.floor(ctx.sampleRate * dur);
  const buffer = ctx.createBuffer(1, frames, ctx.sampleRate);
  const data = buffer.getChannelData(0);
  for (let i = 0; i < frames; i += 1) {
    data[i] = (Math.random() * 2 - 1) * (1 - i / frames);
  }
  const source = ctx.createBufferSource();
  source.buffer = buffer;
  const filter = ctx.createBiquadFilter();
  filter.type = 'bandpass';
  filter.frequency.setValueAtTime(from, t0);
  filter.frequency.exponentialRampToValueAtTime(Math.max(40, to), t0 + dur);
  filter.Q.value = 1.1;
  const amp = ctx.createGain();
  amp.gain.setValueAtTime(gain, t0);
  amp.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
  source.connect(filter).connect(amp).connect(master);
  source.start(t0);
}

const cues = {
  ui: () => tone({ freq: 880, dur: 0.045, gain: 0.16, type: 'square' }),
  nav: () => tone({ freq: 520, to: 700, dur: 0.09, gain: 0.2, type: 'triangle' }),
  join: () => {
    tone({ freq: 523, dur: 0.1, gain: 0.3, type: 'triangle' });
    tone({ freq: 784, dur: 0.16, gain: 0.3, type: 'triangle', delay: 0.1 });
  },
  ready: () => {
    tone({ freq: 660, dur: 0.08, gain: 0.26, type: 'square' });
    tone({ freq: 990, dur: 0.14, gain: 0.24, type: 'square', delay: 0.08 });
  },
  unready: () => tone({ freq: 660, to: 420, dur: 0.14, gain: 0.2, type: 'square' }),
  start: () => {
    noise({ dur: 0.5, gain: 0.22, from: 200, to: 2400 });
    tone({ freq: 160, to: 720, dur: 0.5, gain: 0.3, type: 'sawtooth' });
  },
  tick: () => tone({ freq: 1050, dur: 0.03, gain: 0.12, type: 'square' }),
  urgent: () => tone({ freq: 1450, dur: 0.05, gain: 0.18, type: 'square' }),
  countdown: () => tone({ freq: 440, dur: 0.12, gain: 0.3, type: 'triangle' }),
  go: () => tone({ freq: 880, dur: 0.22, gain: 0.34, type: 'triangle' }),
  correct: () => {
    tone({ freq: 523, dur: 0.12, gain: 0.3, type: 'triangle' });
    tone({ freq: 659, dur: 0.12, gain: 0.3, type: 'triangle', delay: 0.1 });
    tone({ freq: 784, dur: 0.24, gain: 0.3, type: 'triangle', delay: 0.2 });
  },
  wrong: () => {
    tone({ freq: 220, to: 96, dur: 0.34, gain: 0.4, type: 'sawtooth' });
    noise({ dur: 0.28, gain: 0.3, from: 600, to: 90 });
  },
  damage: () => {
    tone({ freq: 92, to: 58, dur: 0.34, gain: 0.5, type: 'sine' });
    noise({ dur: 0.18, gain: 0.24, from: 300, to: 60 });
  },
  eliminate: () => {
    tone({ freq: 140, to: 48, dur: 0.8, gain: 0.5, type: 'sawtooth' });
    noise({ dur: 0.7, gain: 0.3, from: 900, to: 40 });
  },
  powerup: () => {
    noise({ dur: 0.32, gain: 0.26, from: 300, to: 3200 });
    tone({ freq: 420, to: 1200, dur: 0.28, gain: 0.22, type: 'triangle' });
  },
  select: () => tone({ freq: 700, dur: 0.04, gain: 0.14, type: 'square' }),
  win: () => {
    [523, 659, 784, 1046].forEach((freq, i) => {
      tone({ freq, dur: 0.3, gain: 0.32, type: 'triangle', delay: i * 0.13 });
    });
    noise({ dur: 0.6, gain: 0.16, from: 500, to: 2600, delay: 0.1 });
  },
  lose: () => {
    [392, 330, 262].forEach((freq, i) => {
      tone({ freq, dur: 0.34, gain: 0.28, type: 'triangle', delay: i * 0.16 });
    });
  },
  error: () => {
    tone({ freq: 160, dur: 0.1, gain: 0.3, type: 'square' });
    tone({ freq: 120, dur: 0.14, gain: 0.26, type: 'square', delay: 0.11 });
  },
  reconnect: () => tone({ freq: 380, to: 760, dur: 0.18, gain: 0.2, type: 'sine' })
};

export function play(name) {
  const cue = cues[name];
  if (cue) {
    try {
      cue();
    } catch {
      /* audio must never break gameplay */
    }
  }
}
