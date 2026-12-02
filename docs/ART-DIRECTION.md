# NULL//ACCESS — Art Direction

**One-line brief:** a grimy underground game-show control room, lit by a single tungsten bulb, where a university knowledge trial is run like a hostile broadcast.

The look is CSS-only. There are no photographs, no generated background plates and no runtime image requests. Every texture is a gradient, a repeating pattern, an inline SVG noise filter or a canvas dust field.

---

## 1. Pillars

1. **Near-black, not flat black.** Depth comes from layered charcoals, stains and a weak tungsten wash. Pure `#000` is reserved for vignette edges and shadow cores.
2. **One signature accent.** Amber is the only “brand” colour. Green and red are functional states, not decoration.
3. **Readable under pressure.** The question and its options are the brightest, calmest surfaces on the screen. Atmosphere never competes with the clock.
4. **Industrial, not sci-fi.** Pipes, conduit, stained concrete, a hanging bulb, a beige CRT. No neon holograms, no glassmorphism, no blue-purple gradients.
5. **Analogue broadcast.** Scanlines, grain, a drifting scan bar, flicker, a typewriter voice. The UI should feel transmitted, not rendered.
6. **Restraint in motion.** Atmosphere moves slowly and subtly; gameplay feedback is short, decisive and optional under reduced motion.

---

## 2. Palette

Defined once in [`theme.css`](../src/main/resources/static/css/theme.css) as custom properties.

### Structure

| Token | Hex | Use |
| --- | --- | --- |
| `--ink` | `#05060a` | Page background, deepest shadow |
| `--ink-2` | `#07090d` | Secondary background |
| `--coal` | `#0b0d12` | World base |
| `--steel` | `#11141a` | Structural panels |
| `--steel-2` | `#171b23` | Raised structure |
| `--panel` | `#0d1015` | Card surface |
| `--panel-2` | `#13171e` | Card header / inset |
| `--panel-3` | `#1a1f28` | Hover / selected surface |

### Text

| Token | Hex | Use |
| --- | --- | --- |
| `--bone` | `#e9e4d6` | Primary text |
| `--bone-soft` | `#cfc9b9` | Secondary text |
| `--mute` | `#8f8b7c` | Labels, metadata |
| `--mute-2` | `#635f55` | Disabled text |
| `--mute-3` | `#3c3931` | Hairlines, inert marks |

### Accent

| Token | Hex | Use |
| --- | --- | --- |
| `--amber` | `#f0b429` | Signature accent, primary action, live state |
| `--amber-hot` | `#ffd166` | Hover, focus ring, bulb core |
| `--amber-deep` | `#a8781a` | Pressed / dim accent |
| `--amber-dark` | `#4a3408` | Accent shadow, rules |
| `--amber-glow` | `rgba(240,180,41,.38)` | Glow, timer |
| `--amber-wash` | `rgba(240,180,41,.07)` | Tinted panel |

### Outcome

| Token | Hex | Use |
| --- | --- | --- |
| `--good` | `#6fe08d` | Correct, ready, connected |
| `--good-deep` | `#1c6b38` | Correct shadow |
| `--bad` | `#ef4b3c` | Wrong, damage, danger |
| `--bad-hot` | `#ff7a6b` | Error emphasis |
| `--bad-deep` | `#7a1d16` | Wrong shadow |

**Ratio discipline:** dark structure ≈ 80%, bone text ≈ 12%, amber ≈ 6%, outcome colours ≈ 2%. If a screen is more than a tenth amber, it is shouting.

---

## 3. Typography

| Role | Family | Weights | Notes |
| --- | --- | --- | --- |
| Display | **Barlow Condensed** | 500 / 600 / 700 | Uppercase, tight leading, the logo, headings, scores |
| Interface / body | **IBM Plex Mono** | 400 / 500 / 600 | Labels, prompts, options, metadata |
| Diegetic | **Special Elite** | 400 | Stamps, notes, the “field manual” voice |

- All fonts are **self-hosted** (29 WOFF2 files, `assets/fonts/fonts.css`) with `font-display: swap`. No Google Fonts, no CDN.
- Display text is uppercase with slight positive tracking; body text is sentence case with `letter-spacing: .01em`.
- The brand is written `NULL//ACCESS`; the slash is always amber.
- Numbers use tabular figures where alignment matters (scores, clock, ranks).
- Minimum body size is 15px; small labels are 11–12px uppercase with generous tracking, never used for the question itself.
- Line length for prompts is capped by the card width (roughly 60–75 characters at desktop).

Type is the primary hierarchy tool: size and weight first, colour second. Do not use colour alone to rank information.

---

## 4. The world layer

The fixed `.world` sits behind the app and is built from stacked, pointer-transparent layers:

| Layer | Technique | Intent |
| --- | --- | --- |
| `.world__wall` | Repeating 2px/118px vertical rules, 96px horizontal joints, weak top radial | Stained concrete / panel wall |
| `.world__stains` | Four radial gradients, multiply blend | Damp patches, rust bloom |
| `.world__cord` / `.world__bulb` | 2px cord, radial bulb, layered box-shadows | The single practical light |
| `.world__cone` | Conic gradient + radial mask + 2px blur | Cone of tungsten light |
| `.world__floor` | Two repeating grids in perspective, masked | Receding tiled floor |
| `.pipe--a/b/c` | Linear-gradient cylinders | Conduit and pipes |
| `.world__crt` | Bordered radial green panel, slight rotation | Dead monitor in the corner |
| `.world__grain` | Inline SVG `feTurbulence`, overlay, 5.5% opacity | Film grain |
| `.world__scan` | 3px scanlines + 220% drifting bar | CRT transmission |
| `.world__vignette` | Radial + vertical gradients | Focus the centre, crush the edges |
| `.world__dust` | Canvas particles | Airborne dust in the light |

**Rules**

- Atmosphere opacity stays low (grain ≤ 6%, scanlines ≤ 50%, dust ≤ 55%). If text contrast drops, reduce the effect, not the text.
- Nothing in the world layer may capture pointer events.
- The bulb is the only warm light source; do not add a second competing glow.
- The floor grid must fade before it reaches the content.
- No parallax that reacts to scroll; the scene is fixed.

---

## 5. Surfaces and components

### Panels

- Near-black fill, 1px `--line` border, an inset top highlight (`rgba(255,255,255,.03)`) and a deep soft shadow.
- Corner “notches” (`--notch: 14px`) via clip-path or pseudo-elements for a cut-metal feel.
- Header strips use `--panel-2` with a thin amber rule only when the panel is live.
- No rounded-corner cards; radii stay at 0–2px except pills and hearts.

### Buttons

- Primary: amber fill, ink text, uppercase mono, slight letter-spacing; hover lifts to `--amber-hot`; pressed translates 1px down.
- Secondary: transparent fill, `--line-strong` border, bone text; hover border turns amber.
- Destructive: red border/text, red wash on hover.
- Disabled: mute text, reduced border, no glow, `cursor: not-allowed`.
- Minimum target: 44px (`min-width`/`min-height`), including icon buttons.
- Focus: 2px `--amber-hot` outline with 3px offset, always visible on keyboard.

### Option cards

- Four (or two) full-width rows, each with a letter key (`A`–`F`), the answer text and a state edge.
- Default: panel fill, hairline border.
- Hover: border amber, slight amber wash.
- Selected: amber left edge and amber letter chip.
- Correct: green edge, green wash, a check mark.
- Wrong: red edge, red wash, a cross.
- Dimmed by 50:50: reduced opacity, strikethrough or a “BURNED” tag, disabled.
- The letter chip is a square, not a circle.

### Hearts

- A row of small geometric hearts, filled amber-red; lost hearts become hollow `--mute-3`.
- Low state (≤1) adds a slow critical pulse and a red tint.
- Never rely on animation alone: the numeric count is always rendered.

### Timer

- A horizontal bar plus a large condensed seconds readout.
- Normal: amber. Critical (≤5s): red pulse. Empty: mute.
- The bar is driven by the server deadline, not a local countdown animation.
- Keep the bar and the numeric seconds; colour is redundant reinforcement.

### Rail / scoreboard

- One card per player: name, score, hearts, turn indicator, “YOU” tag, eliminated state.
- Active player: amber left edge and a subtle glow.
- Eliminated: desaturated, reduced opacity, “OUT” stamp.
- Rank is a condensed numeral, not a medal icon.

### Toasts and dialogs

- Toasts: dark panel, 2px state edge, mono uppercase, 3–5s, stacked top-right on desktop and bottom on mobile.
- Dialogs: centred panel over a 70% ink scrim, 1px border, title in display caps, actions right-aligned.
- Never use a browser `alert()` for game feedback.

---

## 6. Motion

| Moment | Motion | Duration |
| --- | --- | --- |
| Screen change | Fade + 8px rise | ~240ms |
| Question card mount | Slight scale from 0.985 + fade | ~180ms |
| Option select | 1px press, edge flash | 120ms |
| Correct | Green flash + small shake | 220ms |
| Wrong | Red flash + larger shake | 280ms |
| Heart loss | Heart break / fade | 320ms |
| Countdown digit | Slam-in scale | 420ms per digit |
| Toast | Slide + fade | 220ms in / 180ms out |
| Winner | Rise + amber wash | 600ms |
| Bulb / logo | Slow irregular flicker | 7–9s loop |
| Grain | 3-step jitter | 0.9s loop |
| Scan bar | Vertical drift | 9s loop |

**Rules**

- Gameplay feedback is ≤ 300ms; atmosphere loops are slow and low-contrast.
- No flashing above 3 Hz; flicker is a luminance wobble, not a strobe.
- `prefers-reduced-motion: reduce` disables loops, shakes, flicker and non-essential transitions. The game remains fully playable.
- Never animate layout properties in a hot path; transform and opacity only.
- Motion must not be the only signal: pair it with text, an icon or a colour change.

---

## 7. Layout and responsiveness

- Max content width 1360px, centred, with fluid gutters.
- Desktop question screen: question card + player rail.
- Below ~900px the rail moves under the card; below ~640px everything stacks and buttons go full-width.
- Countdown and results are single-column, vertically centred.
- Use `dvh` for full-height screens so mobile browser chrome does not clip actions.
- Safe areas: respect `env(safe-area-inset-*)` on phones (notches, home bars).
- The question prompt never truncates; the card grows and the page scrolls.
- Long player names ellipsize in the rail but remain readable in the roster and results.
- Test at 360×640, 768×1024, 1366×768 and 1920×1080.

---

## 8. Accessibility

- **Contrast:** body text on panel ≥ 7:1; large display ≥ 4.5:1. Amber on ink is high-contrast; amber on bone is forbidden.
- **Focus:** visible 2px amber-hot ring with offset on every interactive element; a skip link is the first tab stop.
- **Keyboard:** `1`–`6` options, `T`/`F` true/false, `H` 50:50, `Enter` numeric submit, `Esc` closes dialogs.
- **Semantics:** real `button` elements, labelled inputs, `role="status"`/`aria-live` for connection and resolution, `aria-pressed` on toggles, `aria-hidden` on decorative world layers.
- **Not colour-only:** correctness is labelled (“CORRECT” / “WRONG”), not just green/red; hearts have a numeric count; the timer has seconds.
- **Reduced motion:** honoured globally; dust and flicker stop.
- **Text scaling:** the layout survives 200% zoom; no fixed-height text containers.
- **Sound:** off by default until the first user gesture (autoplay policy); the mute control is persistent and visible.

---

## 9. Voice and copy

- Terse, technical, slightly menacing. “LOCK IN”, “TURN 4”, “ANSWER LOCKED — AWAITING RESOLUTION”.
- Never insult the player. Failure copy is factual: “WRONG — ONE HEART LOST”.
- Teaching copy is calm and complete: the explanation is the reward after the reveal.
- Buttons are verbs: `CREATE ROOM`, `JOIN`, `MARK READY`, `START TRIAL`, `CLOSE ROOM`.
- Avoid exclamation marks, emoji and meme language in the interface.
- The game is `NULL//ACCESS`, never “Null Access” in display type.

---

## 10. Do / Don't

**Do**

- Keep the question card the brightest, calmest surface.
- Use amber for one thing at a time: the live action.
- Let black do the work; add texture, not brightness.
- Pair every state colour with a word or icon.
- Test on a projector and a phone before the event.
- Keep motion short during play and slow in the background.

**Don't**

- Don't add a second accent (no cyan, purple or neon green as brand).
- Don't use glassmorphism, blur cards or soft pastel gradients.
- Don't put grain or scanlines above text at full strength.
- Don't round every corner; the set is cut metal, not a SaaS dashboard.
- Don't use red for non-danger decoration.
- Don't rely on hover on touch devices.
- Don't animate the timer locally; the server deadline is the truth.
- Don't ship a background image that the CSS atmosphere already provides.

---

## 11. CSS map

| File | Responsibility |
| --- | --- |
| `css/theme.css` | Tokens, reset, typography, world layer, utilities |
| `css/layout.css` | App shell, HUD, stage, grids, rail |
| `css/components.css` | Buttons, panels, options, hearts, chips, toasts, dialogs, forms |
| `css/screens.css` | Title, create/join, lobby, countdown, question, results |
| `css/animations.css` | Keyframes, state animations, reduced-motion overrides |

Change tokens in `theme.css`, not individual components. A new colour or radius should enter the system once and be referenced by name.
