// Pausa web: dibujo de Loomy, su ropa, los fondos, los sobres y las cartas (Canvas 2D).
'use strict';

// ---------- Colores (enteros 0xAARRGGBB) ----------
const R_ = c => (c >>> 16) & 255, G_ = c => (c >>> 8) & 255, B_ = c => c & 255, A_ = c => (c >>> 24) & 255;
const argbI = (a, r, g, b) => ((a & 255) * 16777216) + ((r & 255) << 16) + ((g & 255) << 8) + (b & 255);
const css = (c, alphaMul = 1) => `rgba(${R_(c)},${G_(c)},${B_(c)},${(A_(c) / 255 * alphaMul).toFixed(3)})`;
const withA = (c, a) => argbI(Math.round(a), R_(c), G_(c), B_(c));
const withAf = (c, f) => argbI(Math.round(255 * Math.max(0, Math.min(1, f))), R_(c), G_(c), B_(c));
function blend(a, b, t) {
  return argbI(255, R_(a) * (1 - t) + R_(b) * t, G_(a) * (1 - t) + G_(b) * t, B_(a) * (1 - t) + B_(b) * t);
}
function mixKeepA(a, b, t) { return withA(blend(a, b, t), A_(a)); }
const WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;
const TAU = Math.PI * 2;
const frac = x => x - Math.floor(x);
const rad = d => d * Math.PI / 180;

// ---------- Ayudas de trazado ----------
function ovalPath(c, l, t, r, b) { c.beginPath(); c.ellipse((l + r) / 2, (t + b) / 2, Math.abs(r - l) / 2, Math.abs(b - t) / 2, 0, 0, TAU); }
function rrPath(c, l, t, r, b, rx, ry = rx, newPath = true) {
  rx = Math.min(rx, (r - l) / 2); ry = Math.min(ry, (b - t) / 2);
  if (newPath) c.beginPath();
  c.moveTo(l + rx, t); c.lineTo(r - rx, t);
  c.ellipse(r - rx, t + ry, rx, ry, 0, -Math.PI / 2, 0);
  c.lineTo(r, b - ry); c.ellipse(r - rx, b - ry, rx, ry, 0, 0, Math.PI / 2);
  c.lineTo(l + rx, b); c.ellipse(l + rx, b - ry, rx, ry, 0, Math.PI / 2, Math.PI);
  c.lineTo(l, t + ry); c.ellipse(l + rx, t + ry, rx, ry, 0, Math.PI, Math.PI * 1.5);
  c.closePath();
}
function arcPath(c, l, t, r, b, start, sweep, useCenter) {
  const cx = (l + r) / 2, cy = (t + b) / 2;
  c.beginPath();
  if (useCenter) c.moveTo(cx, cy);
  c.ellipse(cx, cy, (r - l) / 2, (b - t) / 2, 0, rad(start), rad(start + sweep), sweep < 0);
  if (useCenter) c.closePath();
}
function rotateAt(c, deg, x, y) { c.translate(x, y); c.rotate(rad(deg)); c.translate(-x, -y); }
function lin(c, x0, y0, x1, y1, cols, stops) {
  const g = c.createLinearGradient(x0, y0, x1, y1);
  cols.forEach((col, i) => g.addColorStop(stops ? stops[i] : (cols.length === 1 ? 0 : i / (cols.length - 1)), typeof col === 'number' ? css(col) : col));
  return g;
}
function radial(c, cx, cy, r, cols, stops) {
  const g = c.createRadialGradient(cx, cy, 0, cx, cy, Math.max(r, 0.001));
  cols.forEach((col, i) => g.addColorStop(stops ? stops[i] : i / (cols.length - 1), typeof col === 'number' ? css(col) : col));
  return g;
}
function sweep(c, cx, cy, cols) {
  if (!c.createConicGradient) return lin(c, cx - 100, cy - 100, cx + 100, cy + 100, cols);
  const g = c.createConicGradient(0, cx, cy);
  cols.forEach((col, i) => g.addColorStop(i / (cols.length - 1), typeof col === 'number' ? css(col) : col));
  return g;
}
/** Degradado en espejo (TileMode.MIRROR). */
function mirrorLin(c, x0, y0, x1, y1, cols, reps = 3) {
  const dx = x1 - x0, dy = y1 - y0, n = reps * 2 + 1;
  const g = c.createLinearGradient(x0 - dx * reps, y0 - dy * reps, x1 + dx * reps, y1 + dy * reps);
  for (let k = 0; k < n; k++) {
    const seq = ((k - reps) % 2 === 0) ? cols : cols.slice().reverse();
    seq.forEach((col, i) => g.addColorStop(Math.min(1, (k + i / (seq.length - 1)) / n), css(col)));
  }
  return g;
}
function fillWith(c, style) { c.fillStyle = typeof style === 'number' ? css(style) : style; }
function strokeWith(c, col, w) {
  c.strokeStyle = typeof col === 'number' ? css(col) : col; c.lineWidth = w; c.lineCap = 'round'; c.lineJoin = 'round';
}
function line(c, x1, y1, x2, y2) { c.beginPath(); c.moveTo(x1, y1); c.lineTo(x2, y2); c.stroke(); }
function circle(c, x, y, r) { c.beginPath(); c.arc(x, y, Math.max(r, 0), 0, TAU); }
function sparkPath(c, x, y, r) {
  c.beginPath(); c.moveTo(x, y - r); c.quadraticCurveTo(x, y, x + r, y); c.quadraticCurveTo(x, y, x, y + r);
  c.quadraticCurveTo(x, y, x - r, y); c.quadraticCurveTo(x, y, x, y - r); c.closePath();
}
function starPath(c, x, y, r) {
  c.beginPath();
  for (let i = 0; i < 10; i++) {
    const rr = i % 2 === 0 ? r : r * 0.45, a = rad(i * 36 - 90);
    const px = x + rr * Math.cos(a), py = y + rr * Math.sin(a);
    i === 0 ? c.moveTo(px, py) : c.lineTo(px, py);
  }
  c.closePath();
}
const FONT = '-apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", Roboto, system-ui, sans-serif';
/** Texto centrado con espaciado entre letras (em). */
function text(c, s, x, y, size, col, bold = true, spacing = 0, shadow = false) {
  c.save();
  c.font = `${bold ? 700 : 400} ${size}px ${FONT}`;
  c.fillStyle = typeof col === 'number' ? css(col) : col;
  c.textBaseline = 'alphabetic';
  if (shadow) { c.shadowColor = 'rgba(0,0,0,.35)'; c.shadowBlur = size * 0.15; c.shadowOffsetY = size * 0.06; }
  if (!spacing) { c.textAlign = 'center'; c.fillText(s, x, y); c.restore(); return; }
  const chars = [...s], sp = spacing * size;
  const widths = chars.map(ch => c.measureText(ch).width);
  const total = widths.reduce((a, b) => a + b, 0) + sp * (chars.length - 1);
  let cx = x - total / 2;
  c.textAlign = 'left';
  chars.forEach((ch, i) => { c.fillText(ch, cx, y); cx += widths[i] + sp; });
  c.restore();
}

// ---------- Pintura de la mascota ----------
function skinColor(skin, pos, t) {
  const cs = skin.colors;
  if (cs.length === 1) return cs[0];
  if (!skin.animated) {
    const f = Math.max(0, Math.min(1, pos)) * (cs.length - 1);
    const i = Math.min(Math.floor(f), cs.length - 2);
    return blend(cs[i], cs[i + 1], f - i);
  }
  let f = ((pos + t) % 1 + 1) % 1 * cs.length;
  const i = Math.min(Math.floor(f), cs.length - 1);
  f -= i;
  return blend(cs[i], cs[(i + 1) % cs.length], f);
}
function samples(skin, t, n = 5, span = 1, tint = x => x) {
  return Array.from({ length: n }, (_, i) => tint(skinColor(skin, i / (n - 1) * span, t)));
}

const MOODS = [
  { id: 0, key: 'SICK', label: 'Se encuentra mal', verb: 'se encuentra mal', phrase: 'Se han acabado las aperturas. Necesita un descanso.' },
  { id: 1, key: 'SAD', label: 'Triste', verb: 'está triste', phrase: 'Estáis gastando casi todas las aperturas de hoy.' },
  { id: 2, key: 'CALM', label: 'En calma', verb: 'está en calma', phrase: 'Todo bien, pero ojo con las aperturas.' },
  { id: 3, key: 'HAPPY', label: 'Feliz', verb: 'está feliz', phrase: '¡Vais muy bien hoy!' },
  { id: 4, key: 'RADIANT', label: 'Radiante', verb: 'brilla de alegría', phrase: 'Le encanta que estés presente.' },
];
const SICK = 0, SAD = 1, CALM = 2, HAPPY = 3, RADIANT = 4;

/** Dibuja a Loomy en el cuadrado (0,0)-(w,h). bob 0..1 respiración, t 0..1 fase de pinturas animadas. */
function drawPet(c, w, h, mood, look, bob = 0.5, blink = false, t = 0) {
  const s = Math.min(w, h);
  c.save();
  c.translate((w - s) / 2, (h - s) / 2);
  const droop = mood === SICK ? 0.07 : mood === SAD ? 0.035 : 0;
  const energy = mood === SICK ? 0.25 : mood === SAD ? 0.5 : mood === RADIANT ? 1.4 : 1;
  const lift = (bob - 0.5) * 0.035 * s * energy;
  const tint = col => mood === SICK ? blend(col, 0xFFA3AD9F, 0.6) : mood === SAD ? blend(col, 0xFF8E9AAF, 0.3) : col;
  const multi = look.body.colors.length > 1;
  const body = tint(skinColor(look.body, 0.5, t));

  // Sombra
  fillWith(c, argbI(50, 0, 0, 0));
  const sw = 0.26 * s * (1 - lift / s * 2);
  ovalPath(c, 0.5 * s - sw, 0.885 * s, 0.5 * s + sw, 0.94 * s); c.fill();

  c.save();
  c.translate(0, -lift);
  const top = (0.24 + droop) * s, bottom = 0.87 * s, cy = (top + bottom) / 2;
  const light = blend(body, WHITE, 0.32), shade = blend(body, BLACK, 0.16), deep = blend(body, BLACK, 0.32);
  const bodyRect = [0.14 * s, top, 0.86 * s, bottom];
  const bodyShape = () => rrPath(c, ...bodyRect, 0.36 * s, 0.33 * s);
  const earTilt = mood === SICK ? 38 : mood === SAD ? 30 : mood === RADIANT ? 8 : 16;

  Outfit.back(c, s, look.outfit, top, cy, bottom, t);

  // Colita
  fillWith(c, radial(c, 0.86 * s, cy + 0.12 * s, 0.07 * s, [light, shade]));
  circle(c, 0.86 * s, cy + 0.12 * s, 0.062 * s); c.fill();

  // Orejitas
  for (const side of [-1, 1]) {
    const ex0 = 0.5 * s + side * 0.2 * s, ey0 = top + 0.06 * s;
    c.save(); rotateAt(c, side * earTilt, ex0, ey0);
    fillWith(c, shade); ovalPath(c, ex0 - 0.065 * s, ey0 - 0.13 * s, ex0 + 0.065 * s, ey0 + 0.04 * s); c.fill();
    fillWith(c, blend(body, 0xFFF4A6B8, 0.55)); ovalPath(c, ex0 - 0.035 * s, ey0 - 0.1 * s, ex0 + 0.035 * s, ey0 + 0.01 * s); c.fill();
    c.restore();
  }

  // Pies
  fillWith(c, shade);
  ovalPath(c, 0.27 * s, 0.82 * s, 0.43 * s, 0.9 * s); c.fill();
  ovalPath(c, 0.57 * s, 0.82 * s, 0.73 * s, 0.9 * s); c.fill();
  fillWith(c, blend(body, WHITE, 0.45));
  for (const fx of [0.35, 0.65]) for (let k = -1; k <= 1; k++) { circle(c, (fx + k * 0.025) * s, 0.873 * s, 0.009 * s); c.fill(); }

  // Cuerpo
  if (multi) {
    fillWith(c, lin(c, 0.14 * s, top, 0.86 * s, bottom, samples(look.body, t, 6, look.body.animated ? 0.6 : 1, tint)));
    bodyShape(); c.fill();
    fillWith(c, lin(c, 0, top, 0, bottom, [argbI(40, 255, 255, 255), argbI(55, 0, 0, 0)]));
  } else {
    fillWith(c, lin(c, 0.25 * s, top, 0.7 * s, bottom, [light, shade]));
  }
  bodyShape(); c.fill();
  fillWith(c, radial(c, 0.4 * s, top + 0.12 * s, 0.3 * s, [argbI(70, 255, 255, 255), argbI(0, 255, 255, 255)]));
  bodyShape(); c.fill();

  // Barriguita
  fillWith(c, lin(c, 0, cy, 0, bottom, [blend(body, WHITE, 0.55), blend(body, WHITE, 0.3)]));
  ovalPath(c, 0.29 * s, cy + 0.01 * s, 0.71 * s, bottom - 0.015 * s); c.fill();

  Outfit.body(c, s, look.outfit, bodyShape, top, cy, bottom, t);

  // Motitas
  fillWith(c, withA(deep, 90));
  circle(c, 0.6 * s, top + 0.07 * s, 0.016 * s); c.fill();
  circle(c, 0.66 * s, top + 0.1 * s, 0.011 * s); c.fill();
  circle(c, 0.555 * s, top + 0.105 * s, 0.009 * s); c.fill();

  // Bracitos
  for (const side of [-1, 1]) {
    const ax = 0.5 * s + side * 0.33 * s, ay = cy + 0.1 * s;
    c.save(); rotateAt(c, side * (mood === RADIANT ? -35 : 20), ax, ay);
    fillWith(c, Outfit.sleeve(look.outfit) ?? shade);
    ovalPath(c, ax - 0.04 * s, ay - 0.07 * s, ax + 0.04 * s, ay + 0.05 * s); c.fill();
    c.restore();
  }

  // Contorno
  strokeWith(c, withA(deep, 110), 0.012 * s); bodyShape(); c.stroke();

  // Brillo
  fillWith(c, argbI(110, 255, 255, 255)); ovalPath(c, 0.24 * s, top + 0.05 * s, 0.38 * s, top + 0.11 * s); c.fill();
  fillWith(c, argbI(140, 255, 255, 255)); circle(c, 0.41 * s, top + 0.075 * s, 0.012 * s); c.fill();

  const eyeY = cy - 0.02 * s + (mood === SAD ? 0.015 * s : 0);
  const ex = [0.38 * s, 0.62 * s];
  const mouthY = cy + 0.09 * s;
  const eye = skinColor(look.eyes, 0.5, t);
  const eyeMulti = look.eyes.colors.length > 1;
  const stroke = 0.02 * s;
  const dark = 0xFF15171B;
  const ln = eyeMulti ? blend(eye, dark, 0.55) : eye;

  if (mood === RADIANT || mood === HAPPY) {
    fillWith(c, argbI(mood === RADIANT ? 110 : 70, 244, 130, 150));
    ovalPath(c, 0.22 * s, eyeY + 0.045 * s, 0.32 * s, eyeY + 0.09 * s); c.fill();
    ovalPath(c, 0.68 * s, eyeY + 0.045 * s, 0.78 * s, eyeY + 0.09 * s); c.fill();
  }

  const closed = blink && mood !== RADIANT && mood !== SICK;
  for (const x of ex) {
    if (mood === RADIANT) {
      strokeWith(c, ln, stroke);
      c.beginPath(); c.moveTo(x - 0.045 * s, eyeY + 0.012 * s); c.quadraticCurveTo(x, eyeY - 0.05 * s, x + 0.045 * s, eyeY + 0.012 * s); c.stroke();
    } else if (mood === SICK) {
      fillWith(c, ln); arcPath(c, x - 0.04 * s, eyeY - 0.03 * s, x + 0.04 * s, eyeY + 0.04 * s, 0, 180, true); c.fill();
      strokeWith(c, blend(body, BLACK, 0.45), 0.016 * s); line(c, x - 0.05 * s, eyeY + 0.005 * s, x + 0.05 * s, eyeY + 0.005 * s);
    } else if (closed) {
      strokeWith(c, ln, stroke); line(c, x - 0.04 * s, eyeY, x + 0.04 * s, eyeY);
    } else {
      const r = mood === SAD ? 0.044 * s : 0.05 * s;
      const o = [x - r, eyeY - r * 1.2, x + r, eyeY + r * 1.2];
      fillWith(c, eyeMulti ? lin(c, o[0], o[1], o[2], o[3], samples(look.eyes, t + x / s * 0.3, 4))
        : lin(c, 0, o[1], 0, o[3], [blend(eye, WHITE, 0.25), blend(eye, BLACK, 0.35)]));
      ovalPath(c, ...o); c.fill();
      fillWith(c, eyeMulti ? argbI(235, 18, 18, 24) : blend(eye, BLACK, 0.7));
      ovalPath(c, x - r * 0.5, eyeY - r * 0.55, x + r * 0.5, eyeY + r * 0.65); c.fill();
      fillWith(c, WHITE); circle(c, x + r * 0.3, eyeY - r * 0.45, r * 0.34); c.fill();
      fillWith(c, argbI(200, 255, 255, 255)); circle(c, x - r * 0.35, eyeY + r * 0.5, r * 0.15); c.fill();
    }
  }

  if (mood === SAD) {
    strokeWith(c, blend(body, BLACK, 0.5), 0.016 * s);
    line(c, 0.32 * s, eyeY - 0.06 * s, 0.42 * s, eyeY - 0.085 * s);
    line(c, 0.68 * s, eyeY - 0.06 * s, 0.58 * s, eyeY - 0.085 * s);
  }

  // Boca
  if (mood === RADIANT) {
    fillWith(c, blend(eye, 0xFFE0607A, 0.35)); arcPath(c, 0.43 * s, mouthY - 0.05 * s, 0.57 * s, mouthY + 0.06 * s, 0, 180, true); c.fill();
  } else if (mood === HAPPY) {
    strokeWith(c, ln, stroke); arcPath(c, 0.44 * s, mouthY - 0.05 * s, 0.56 * s, mouthY + 0.03 * s, 20, 140, false); c.stroke();
  } else if (mood === CALM) {
    strokeWith(c, ln, stroke); line(c, 0.465 * s, mouthY, 0.535 * s, mouthY);
  } else if (mood === SAD) {
    strokeWith(c, ln, stroke); arcPath(c, 0.44 * s, mouthY, 0.56 * s, mouthY + 0.07 * s, 200, 140, false); c.stroke();
    fillWith(c, 0xFF8FC5F5);
    const tx = 0.355 * s, ty = eyeY + 0.085 * s;
    circle(c, tx, ty, 0.018 * s); c.fill();
    c.beginPath(); c.moveTo(tx - 0.017 * s, ty - 0.005 * s); c.lineTo(tx, ty - 0.04 * s); c.lineTo(tx + 0.017 * s, ty - 0.005 * s); c.closePath(); c.fill();
  } else {
    strokeWith(c, ln, 0.016 * s);
    c.beginPath(); c.moveTo(0.44 * s, mouthY); c.quadraticCurveTo(0.47 * s, mouthY - 0.025 * s, 0.5 * s, mouthY);
    c.quadraticCurveTo(0.53 * s, mouthY + 0.025 * s, 0.56 * s, mouthY); c.stroke();
    c.save(); rotateAt(c, -30, 0.7 * s, top + 0.07 * s);
    fillWith(c, 0xFFF2D7B6); rrPath(c, 0.62 * s, top + 0.045 * s, 0.78 * s, top + 0.095 * s, 0.02 * s); c.fill();
    fillWith(c, 0xFFD9B48F); c.fillRect(0.68 * s, top + 0.045 * s, 0.04 * s, 0.05 * s);
    c.restore();
    fillWith(c, 0xFF8FC5F5); circle(c, 0.2 * s, top + 0.12 * s, 0.016 * s); c.fill();
  }

  Outfit.head(c, s, look.outfit, top, cy, eyeY, ex, t);
  drawAccessory(c, s, look.acc, top, cy, eyeY, ex, dark, t);
  c.restore();

  if (mood === RADIANT) {
    fillWith(c, 0xFFF2D06B);
    sparkPath(c, 0.12 * s, 0.3 * s, 0.035 * s); c.fill();
    sparkPath(c, 0.88 * s, 0.22 * s, 0.045 * s); c.fill();
    sparkPath(c, 0.83 * s, 0.5 * s, 0.025 * s); c.fill();
  }
  c.restore();
}

function drawAccessory(c, s, acc, top, cy, eyeY, ex, dark, t) {
  switch (acc) {
    case 'halo_fuego': {
      const cx = 0.5 * s, hy = top - 0.07 * s;
      strokeWith(c, argbI(200, 255, 170, 60), 0.014 * s); ovalPath(c, cx - 0.2 * s, hy - 0.04 * s, cx + 0.2 * s, hy + 0.04 * s); c.stroke();
      for (let i = 0; i < 9; i++) {
        const a = i / 9 * TAU;
        const fx = cx + Math.cos(a) * 0.2 * s, fy = hy + Math.sin(a) * 0.04 * s;
        const h = (0.06 + 0.03 * Math.sin(t * TAU * 6 + i * 1.3)) * s, w = 0.03 * s;
        fillWith(c, lin(c, 0, fy - h, 0, fy, [0xFFFFF1A6, 0xFFFF5A1F]));
        c.beginPath(); c.moveTo(fx - w, fy); c.quadraticCurveTo(fx - w, fy - h * 0.5, fx, fy - h); c.quadraticCurveTo(fx + w, fy - h * 0.5, fx + w, fy); c.closePath(); c.fill();
      }
      break;
    }
    case 'brote': {
      strokeWith(c, 0xFF4CAF7D, 0.018 * s); line(c, 0.5 * s, top + 0.01 * s, 0.5 * s, top - 0.07 * s);
      fillWith(c, 0xFF6FCF97);
      c.save(); rotateAt(c, -35, 0.5 * s, top - 0.07 * s); ovalPath(c, 0.41 * s, top - 0.1 * s, 0.5 * s, top - 0.05 * s); c.fill(); c.restore();
      c.save(); rotateAt(c, 35, 0.5 * s, top - 0.07 * s); ovalPath(c, 0.5 * s, top - 0.1 * s, 0.59 * s, top - 0.05 * s); c.fill(); c.restore();
      break;
    }
    case 'gorro':
      fillWith(c, 0xFFF08A7E); arcPath(c, 0.24 * s, top - 0.1 * s, 0.76 * s, top + 0.26 * s, 180, 180, true); c.fill();
      fillWith(c, 0xFFD8705F); rrPath(c, 0.22 * s, top + 0.04 * s, 0.78 * s, top + 0.1 * s, 0.03 * s); c.fill();
      fillWith(c, WHITE); circle(c, 0.5 * s, top - 0.11 * s, 0.045 * s); c.fill();
      break;
    case 'gafas':
      fillWith(c, argbI(60, 255, 255, 255)); for (const x of ex) { circle(c, x, eyeY, 0.075 * s); c.fill(); }
      strokeWith(c, dark, 0.014 * s); for (const x of ex) { circle(c, x, eyeY, 0.075 * s); c.stroke(); }
      line(c, ex[0] + 0.075 * s, eyeY, ex[1] - 0.075 * s, eyeY);
      break;
    case 'bufanda':
      fillWith(c, 0xFFF08A7E); rrPath(c, 0.17 * s, 0.7 * s, 0.83 * s, 0.77 * s, 0.035 * s); c.fill();
      fillWith(c, 0xFFD8705F); rrPath(c, 0.6 * s, 0.73 * s, 0.68 * s, 0.86 * s, 0.02 * s); c.fill();
      break;
    case 'lazo': {
      const bx = 0.68 * s, by = top + 0.05 * s;
      fillWith(c, 0xFFF4A6C0);
      c.beginPath(); c.moveTo(bx, by); c.lineTo(bx - 0.08 * s, by - 0.05 * s); c.lineTo(bx - 0.08 * s, by + 0.05 * s); c.closePath(); c.fill();
      c.beginPath(); c.moveTo(bx, by); c.lineTo(bx + 0.08 * s, by - 0.05 * s); c.lineTo(bx + 0.08 * s, by + 0.05 * s); c.closePath(); c.fill();
      fillWith(c, 0xFFE27FA0); circle(c, bx, by, 0.022 * s); c.fill();
      break;
    }
    case 'flor': {
      const fx = 0.7 * s, fy = top + 0.02 * s;
      fillWith(c, WHITE);
      for (let i = 0; i < 5; i++) { const a = rad(i * 72 - 90); circle(c, fx + 0.04 * s * Math.cos(a), fy + 0.04 * s * Math.sin(a), 0.032 * s); c.fill(); }
      fillWith(c, 0xFFF2D06B); circle(c, fx, fy, 0.025 * s); c.fill();
      break;
    }
    case 'auriculares':
      strokeWith(c, 0xFF2A2E36, 0.03 * s); arcPath(c, 0.13 * s, top - 0.06 * s, 0.87 * s, top + 0.5 * s, 195, 150, false); c.stroke();
      fillWith(c, 0xFF2A2E36);
      rrPath(c, 0.08 * s, cy - 0.11 * s, 0.18 * s, cy + 0.02 * s, 0.04 * s); c.fill();
      rrPath(c, 0.82 * s, cy - 0.11 * s, 0.92 * s, cy + 0.02 * s, 0.04 * s); c.fill();
      fillWith(c, 0xFF9BE7C4);
      circle(c, 0.13 * s, cy - 0.045 * s, 0.015 * s); c.fill(); circle(c, 0.87 * s, cy - 0.045 * s, 0.015 * s); c.fill();
      break;
    case 'aureola':
      strokeWith(c, argbI(70, 255, 236, 150), 0.022 * s); ovalPath(c, 0.3 * s, top - 0.13 * s, 0.7 * s, top - 0.04 * s); c.stroke();
      strokeWith(c, 0xFFF7DE7A, 0.014 * s); ovalPath(c, 0.3 * s, top - 0.13 * s, 0.7 * s, top - 0.04 * s); c.stroke();
      break;
    case 'antenas':
      strokeWith(c, 0xFF2A2E36, 0.014 * s);
      c.beginPath(); c.moveTo(0.42 * s, top + 0.02 * s); c.quadraticCurveTo(0.38 * s, top - 0.06 * s, 0.32 * s, top - 0.11 * s); c.stroke();
      c.beginPath(); c.moveTo(0.58 * s, top + 0.02 * s); c.quadraticCurveTo(0.62 * s, top - 0.06 * s, 0.68 * s, top - 0.11 * s); c.stroke();
      fillWith(c, 0xFFF08A7E);
      circle(c, 0.32 * s, top - 0.115 * s, 0.028 * s); c.fill(); circle(c, 0.68 * s, top - 0.115 * s, 0.028 * s); c.fill();
      fillWith(c, argbI(160, 255, 255, 255));
      circle(c, 0.312 * s, top - 0.125 * s, 0.009 * s); c.fill(); circle(c, 0.672 * s, top - 0.125 * s, 0.009 * s); c.fill();
      break;
    case 'copa':
      fillWith(c, 0xFF1E2128);
      rrPath(c, 0.25 * s, top, 0.75 * s, top + 0.05 * s, 0.025 * s); c.fill();
      rrPath(c, 0.33 * s, top - 0.17 * s, 0.67 * s, top + 0.02 * s, 0.02 * s); c.fill();
      fillWith(c, 0xFFF08A7E); c.fillRect(0.33 * s, top - 0.04 * s, 0.34 * s, 0.035 * s);
      fillWith(c, argbI(40, 255, 255, 255)); c.fillRect(0.36 * s, top - 0.16 * s, 0.04 * s, 0.11 * s);
      break;
    case 'estrella': {
      const sx = 0.7 * s, sy = top + 0.03 * s, r = 0.055 * s;
      fillWith(c, 0xFFF2D06B); starPath(c, sx, sy, r); c.fill();
      fillWith(c, argbI(150, 255, 255, 255)); circle(c, sx - r * 0.2, sy - r * 0.15, r * 0.15); c.fill();
      break;
    }
    case 'pajarita': {
      const bx = 0.5 * s, by = 0.72 * s;
      fillWith(c, 0xFF7A4BD1);
      c.beginPath(); c.moveTo(bx, by); c.lineTo(bx - 0.09 * s, by - 0.045 * s); c.lineTo(bx - 0.09 * s, by + 0.045 * s); c.closePath(); c.fill();
      c.beginPath(); c.moveTo(bx, by); c.lineTo(bx + 0.09 * s, by - 0.045 * s); c.lineTo(bx + 0.09 * s, by + 0.045 * s); c.closePath(); c.fill();
      fillWith(c, 0xFF5E36AE); rrPath(c, bx - 0.022 * s, by - 0.025 * s, bx + 0.022 * s, by + 0.025 * s, 0.01 * s); c.fill();
      break;
    }
    case 'cuernitos':
      fillWith(c, 0xFFF3E3C7);
      for (const side of [-1, 1]) {
        const hx = 0.5 * s + side * 0.14 * s;
        c.beginPath(); c.moveTo(hx - 0.04 * s, top + 0.05 * s);
        c.quadraticCurveTo(hx - 0.035 * s, top - 0.03 * s, hx + side * 0.025 * s, top - 0.085 * s);
        c.quadraticCurveTo(hx + 0.035 * s, top - 0.03 * s, hx + 0.04 * s, top + 0.05 * s); c.closePath(); c.fill();
      }
      break;
    case 'corona': {
      const b = top + 0.04 * s;
      fillWith(c, 0xFFE8C66A);
      c.beginPath(); c.moveTo(0.36 * s, b); c.lineTo(0.36 * s, top - 0.06 * s); c.lineTo(0.43 * s, top - 0.01 * s);
      c.lineTo(0.5 * s, top - 0.09 * s); c.lineTo(0.57 * s, top - 0.01 * s); c.lineTo(0.64 * s, top - 0.06 * s); c.lineTo(0.64 * s, b); c.closePath(); c.fill();
      fillWith(c, 0xFFF08A7E); circle(c, 0.5 * s, top + 0.005 * s, 0.016 * s); c.fill();
      break;
    }
  }
}

// ---------- Ropa ----------
const Outfit = {
  sleeve(id) {
    return ({ pijama: 0xFF9DBEF2, chandal: 0xFF3B4A6B, futbol: 0xFFE5484D, medico: 0xFFF1F3F6, chef: 0xFFF1F3F6, bombero: 0xFF3B4048,
      pirata: 0xFF2A3550, astronauta: 0xFFE9ECF1, mago: 0xFF4B3A8F, heroe: 0xFF2F6FD6, realeza: 0xFF9E1B32, cosmico: 0xFF3A2C8F })[id] ?? null;
  },
  back(c, s, id, top, cy, bottom, t) {
    if (id === 'heroe' || id === 'realeza') {
      const col = id === 'heroe' ? 0xFFE03C3C : 0xFF7A1026;
      const wave = Math.sin(t * TAU * 3) * 0.015 * s;
      c.beginPath();
      c.moveTo(0.24 * s, cy - 0.08 * s); c.lineTo(0.76 * s, cy - 0.08 * s);
      c.quadraticCurveTo(0.9 * s, cy + 0.15 * s, 0.95 * s + wave, bottom + 0.01 * s);
      c.quadraticCurveTo(0.72 * s, bottom - 0.03 * s, 0.5 * s, bottom + 0.02 * s);
      c.quadraticCurveTo(0.28 * s, bottom - 0.03 * s, 0.05 * s - wave, bottom + 0.01 * s);
      c.quadraticCurveTo(0.1 * s, cy + 0.15 * s, 0.24 * s, cy - 0.08 * s); c.closePath();
      fillWith(c, lin(c, 0, cy, 0, bottom, [col, blend(col, BLACK, 0.35)])); c.fill();
    } else if (id === 'dragon') {
      const flap = Math.sin(t * TAU * 4) * 12;
      for (const side of [-1, 1]) {
        c.save();
        const ax = 0.5 * s + side * 0.25 * s, ay = cy - 0.04 * s;
        rotateAt(c, side * (-10 + flap), ax, ay);
        const tip = 0.5 * s + side * 0.48 * s;
        c.beginPath(); c.moveTo(ax, ay); c.lineTo(tip, top - 0.02 * s);
        c.quadraticCurveTo(0.5 * s + side * 0.42 * s, cy - 0.02 * s, 0.5 * s + side * 0.44 * s, cy + 0.06 * s);
        c.quadraticCurveTo(0.5 * s + side * 0.36 * s, cy, 0.5 * s + side * 0.34 * s, cy + 0.08 * s);
        c.quadraticCurveTo(0.5 * s + side * 0.3 * s, cy + 0.02 * s, ax, ay + 0.08 * s); c.closePath();
        fillWith(c, 0xFF5B3FB0); c.fill();
        strokeWith(c, 0xFF3E2A80, 0.012 * s);
        line(c, ax, ay, tip, top - 0.02 * s); line(c, ax, ay, 0.5 * s + side * 0.44 * s, cy + 0.06 * s);
        c.restore();
      }
    }
  },
  body(c, s, id, bodyShape, top, cy, bottom, t) {
    if (id === 'ninguna') return;
    const y0 = cy + 0.13 * s, h = bottom - y0, Y = f => y0 + h * f;
    c.save(); bodyShape(); c.clip();
    const shirtPath = (yy) => { c.beginPath(); c.moveTo(0, yy - 0.03 * s); c.quadraticCurveTo(0.5 * s, yy + 0.03 * s, s, yy - 0.03 * s); c.lineTo(s, s); c.lineTo(0, s); c.closePath(); };
    const neck = (yy) => { c.beginPath(); c.moveTo(0, yy - 0.03 * s); c.quadraticCurveTo(0.5 * s, yy + 0.03 * s, s, yy - 0.03 * s); };
    const shirt = (col, yy) => {
      fillWith(c, col); shirtPath(yy); c.fill();
      fillWith(c, lin(c, 0.2 * s, yy, 0.7 * s, bottom, [argbI(45, 255, 255, 255), argbI(60, 0, 0, 0)])); shirtPath(yy); c.fill();
    };
    const number = (txt, x, y, size, col) => {
      c.save(); c.font = `700 ${size}px ${FONT}`; c.textAlign = 'center'; c.textBaseline = 'alphabetic'; fillWith(c, col); c.fillText(txt, x, y); c.restore();
    };
    const fillStar = (x, y, r) => { starPath(c, x, y, r); c.fill(); };
    const rect = (l, tt, r, b) => c.fillRect(l, tt, r - l, b - tt);
    const dot = (x, y, r) => { circle(c, x, y, r); c.fill(); };
    switch (id) {
      case 'pijama':
        shirt(0xFF9DBEF2, y0);
        fillWith(c, argbI(210, 255, 255, 255));
        [[0.25, 0.35], [0.38, 0.7], [0.62, 0.3], [0.72, 0.68], [0.3, 0.85], [0.66, 0.92]].forEach(([x, y]) => fillStar(x * s, Y(y), 0.016 * s));
        fillWith(c, 0xFF6E92D6); for (let k = 0; k < 3; k++) dot(0.5 * s, Y(0.25 + k * 0.25), 0.01 * s);
        break;
      case 'chandal':
        shirt(0xFF3B4A6B, y0);
        fillWith(c, WHITE); rect(0.22 * s, y0, 0.25 * s, bottom); rect(0.75 * s, y0, 0.78 * s, bottom);
        strokeWith(c, 0xFFB7C0D3, 0.009 * s); line(c, 0.5 * s, y0, 0.5 * s, bottom);
        fillWith(c, 0xFFB7C0D3); rrPath(c, 0.487 * s, Y(0.1), 0.513 * s, Y(0.3), 0.007 * s); c.fill();
        strokeWith(c, 0xFF2A3550, 0.022 * s); neck(y0); c.stroke();
        break;
      case 'futbol':
        shirt(0xFFE5484D, y0);
        fillWith(c, argbI(120, 255, 255, 255)); rect(0.22 * s, y0, 0.25 * s, bottom); rect(0.75 * s, y0, 0.78 * s, bottom);
        strokeWith(c, WHITE, 0.014 * s);
        c.beginPath(); c.moveTo(0.44 * s, y0 - 0.012 * s); c.lineTo(0.5 * s, y0 + 0.035 * s); c.lineTo(0.56 * s, y0 - 0.012 * s); c.stroke();
        number('10', 0.5 * s, Y(0.66), 0.075 * s, WHITE);
        fillWith(c, 0xFF1E2A4A); rect(0, bottom - 0.045 * s, s, s);
        fillWith(c, WHITE); rect(0.2 * s, bottom - 0.045 * s, 0.23 * s, s); rect(0.77 * s, bottom - 0.045 * s, 0.8 * s, s);
        break;
      case 'basket': {
        const jersey = 0xFFF2A93B, trim = 0xFF5B3FA8;
        const tank = () => {
          c.beginPath(); c.moveTo(0.3 * s, y0 - 0.03 * s); c.lineTo(0.38 * s, y0 - 0.03 * s);
          c.quadraticCurveTo(0.5 * s, y0 + 0.06 * s, 0.62 * s, y0 - 0.03 * s); c.lineTo(0.7 * s, y0 - 0.03 * s);
          c.quadraticCurveTo(0.72 * s, y0 + 0.05 * s, 0.86 * s, y0 + 0.06 * s); c.lineTo(0.86 * s, s); c.lineTo(0.14 * s, s);
          c.lineTo(0.14 * s, y0 + 0.06 * s); c.quadraticCurveTo(0.28 * s, y0 + 0.05 * s, 0.3 * s, y0 - 0.03 * s); c.closePath();
        };
        fillWith(c, lin(c, 0, y0, 0, bottom, [jersey, blend(jersey, BLACK, 0.2)])); tank(); c.fill();
        strokeWith(c, trim, 0.016 * s); tank(); c.stroke();
        number('23', 0.5 * s, Y(0.72), 0.07 * s, trim);
        fillWith(c, trim); rect(0, bottom - 0.045 * s, s, s);
        fillWith(c, WHITE); rect(0, top + 0.035 * s, s, top + 0.075 * s);
        fillWith(c, 0xFFE5484D); rect(0, top + 0.05 * s, s, top + 0.06 * s);
        break;
      }
      case 'medico':
        shirt(0xFFF1F3F6, y0 - 0.01 * s);
        fillWith(c, 0xFF4FB3A9);
        c.beginPath(); c.moveTo(0.43 * s, y0 - 0.03 * s); c.lineTo(0.57 * s, y0 - 0.03 * s); c.lineTo(0.5 * s, Y(0.45)); c.closePath(); c.fill();
        strokeWith(c, 0xFFC3C9D2, 0.01 * s);
        line(c, 0.43 * s, y0 - 0.02 * s, 0.48 * s, bottom); line(c, 0.57 * s, y0 - 0.02 * s, 0.52 * s, bottom);
        rrPath(c, 0.6 * s, Y(0.35), 0.7 * s, Y(0.72), 0.01 * s); c.stroke();
        fillWith(c, 0xFFE5484D); rect(0.642 * s, Y(0.42), 0.658 * s, Y(0.64)); rect(0.62 * s, Y(0.49), 0.68 * s, Y(0.57));
        strokeWith(c, 0xFF3A3F48, 0.011 * s);
        c.beginPath(); c.moveTo(0.4 * s, y0 - 0.01 * s); c.quadraticCurveTo(0.36 * s, Y(0.45), 0.42 * s, Y(0.6)); c.stroke();
        c.beginPath(); c.moveTo(0.6 * s, y0 - 0.01 * s); c.quadraticCurveTo(0.57 * s, Y(0.4), 0.44 * s, Y(0.6)); c.stroke();
        fillWith(c, 0xFFC9CED6); dot(0.43 * s, Y(0.66), 0.02 * s);
        fillWith(c, 0xFF8A919C); dot(0.43 * s, Y(0.66), 0.009 * s);
        fillWith(c, 0xFF4FB3A9);
        c.beginPath(); c.moveTo(0, top - 0.05 * s); c.lineTo(s, top - 0.05 * s); c.lineTo(s, top + 0.06 * s);
        for (let x = s; x > 0; x -= 0.07 * s) c.quadraticCurveTo(x - 0.035 * s, top + 0.085 * s, x - 0.07 * s, top + 0.06 * s);
        c.closePath(); c.fill();
        break;
      case 'chef':
        shirt(0xFFF1F3F6, y0);
        fillWith(c, 0xFF2A2E36);
        for (let k = 0; k < 2; k++) for (const x of [0.43, 0.57]) dot(x * s, Y(0.4 + k * 0.3), 0.01 * s);
        fillWith(c, 0xFFE5484D);
        c.beginPath(); c.moveTo(0.41 * s, y0 - 0.02 * s); c.lineTo(0.59 * s, y0 - 0.02 * s); c.lineTo(0.5 * s, y0 + 0.045 * s); c.closePath(); c.fill();
        break;
      case 'bombero':
        shirt(0xFF3B4048, y0);
        fillWith(c, 0xFFF2D04B); rect(0, Y(0.38), s, Y(0.56));
        fillWith(c, 0xFFDDE2E8); rect(0, Y(0.45), s, Y(0.49));
        fillWith(c, 0xFFF2D04B); rect(0, bottom - 0.04 * s, s, bottom - 0.02 * s);
        strokeWith(c, 0xFF23272D, 0.01 * s); line(c, 0.5 * s, y0, 0.5 * s, bottom);
        fillWith(c, 0xFFC9CED6);
        for (const f of [0.15, 0.7]) { rrPath(c, 0.475 * s, Y(f), 0.525 * s, Y(f) + 0.025 * s, 0.005 * s); c.fill(); }
        break;
      case 'pirata':
        shirt(WHITE, y0);
        fillWith(c, 0xFF2A3550);
        for (let y = y0 + 0.012 * s; y < bottom; y += 0.04 * s) rect(0, y, s, y + 0.02 * s);
        fillWith(c, 0xFFC23A3A); rect(0, Y(0.5), s, Y(0.7));
        fillWith(c, 0xFFE8C66A); rrPath(c, 0.465 * s, Y(0.46), 0.535 * s, Y(0.74), 0.008 * s); c.fill();
        fillWith(c, 0xFFC23A3A); rrPath(c, 0.483 * s, Y(0.53), 0.517 * s, Y(0.67), 0.004 * s); c.fill();
        rect(0, top - 0.05 * s, s, top + 0.075 * s);
        fillWith(c, argbI(220, 255, 255, 255));
        for (let k = 0; k <= 6; k++) dot((0.2 + k * 0.1) * s, top + (k % 2 === 0 ? 0.02 : 0.05) * s, 0.01 * s);
        break;
      case 'astronauta':
        shirt(0xFFE9ECF1, y0 - 0.01 * s);
        fillWith(c, 0xFFC9CED6); rrPath(c, 0.42 * s, Y(0.25), 0.58 * s, Y(0.7), 0.012 * s); c.fill();
        fillWith(c, 0xFFE5484D); dot(0.46 * s, Y(0.4), 0.01 * s);
        fillWith(c, 0xFF4FB7FF); dot(0.5 * s, Y(0.4), 0.01 * s);
        fillWith(c, 0xFF6FCF97); dot(0.54 * s, Y(0.4), 0.01 * s);
        fillWith(c, 0xFF8A919C); rect(0.45 * s, Y(0.55), 0.55 * s, Y(0.6));
        fillWith(c, 0xFF2F6FD6); dot(0.31 * s, Y(0.35), 0.025 * s);
        fillWith(c, WHITE); fillStar(0.31 * s, Y(0.35), 0.014 * s);
        strokeWith(c, 0xFFB7BEC9, 0.025 * s); neck(y0 - 0.01 * s); c.stroke();
        fillWith(c, 0xFFB7BEC9); rect(0, bottom - 0.04 * s, s, bottom - 0.028 * s);
        break;
      case 'mago':
        shirt(0xFF4B3A8F, y0);
        fillWith(c, 0xFFE8C66A);
        [[0.27, 0.4], [0.66, 0.3], [0.38, 0.8], [0.72, 0.75], [0.58, 0.6]].forEach(([x, y]) => fillStar(x * s, Y(y), 0.018 * s));
        strokeWith(c, 0xFFE8C66A, 0.016 * s); line(c, 0.5 * s, y0, 0.5 * s, bottom); neck(y0); c.stroke();
        break;
      case 'heroe': {
        shirt(0xFF2F6FD6, y0);
        const ey = Y(0.38), r = 0.05 * s;
        fillWith(c, 0xFFF2D04B); dot(0.5 * s, ey, r);
        strokeWith(c, 0xFFE03C3C, 0.009 * s); circle(c, 0.5 * s, ey, r); c.stroke();
        fillWith(c, 0xFFE03C3C);
        c.beginPath(); c.moveTo(0.515 * s, ey - 0.04 * s); c.lineTo(0.475 * s, ey + 0.006 * s); c.lineTo(0.5 * s, ey + 0.006 * s);
        c.lineTo(0.48 * s, ey + 0.04 * s); c.lineTo(0.53 * s, ey - 0.012 * s); c.lineTo(0.505 * s, ey - 0.012 * s); c.closePath(); c.fill();
        fillWith(c, 0xFFF2D04B); rect(0, Y(0.7), s, Y(0.8));
        fillWith(c, 0xFFE03C3C); rect(0, Y(0.8), s, s);
        break;
      }
      case 'realeza':
        fillWith(c, lin(c, 0.2 * s, y0, 0.8 * s, bottom, [0xFFC2334D, 0xFF7A1026])); shirtPath(y0); c.fill();
        strokeWith(c, WHITE, 0.05 * s); neck(y0 + 0.012 * s); c.stroke();
        fillWith(c, WHITE); rect(0.465 * s, y0, 0.535 * s, bottom);
        fillWith(c, 0xFF15171B);
        for (let k = 0; k <= 8; k++) dot((0.18 + k * 0.08) * s, y0 + 0.018 * s - (k >= 3 && k <= 5 ? 0.012 : 0) * s, 0.007 * s);
        for (const f of [0.45, 0.65, 0.85]) dot(0.5 * s, Y(f), 0.007 * s);
        strokeWith(c, 0xFFE8C66A, 0.01 * s); arcPath(c, 0.33 * s, y0 - 0.1 * s, 0.67 * s, Y(0.55), 30, 120, false); c.stroke();
        fillWith(c, 0xFFE8C66A); dot(0.5 * s, Y(0.55), 0.025 * s);
        fillWith(c, 0xFF2F6FD6); dot(0.5 * s, Y(0.55), 0.012 * s);
        sparkle(c, 0.5 * s, Y(0.55), 0.03 * s, t, 0);
        break;
      case 'dragon':
        fillWith(c, 0xFF2E9D6B); rect(0, top - 0.05 * s, s, top + 0.08 * s);
        fillWith(c, 0xFF237A53);
        for (let k = 0; k <= 7; k++) { arcPath(c, (0.12 + k * 0.1) * s, top + 0.04 * s, (0.22 + k * 0.1) * s, top + 0.12 * s, 0, 180, true); c.fill(); }
        fillWith(c, 0xFFF2D07B); ovalPath(c, 0.33 * s, y0 - 0.02 * s, 0.67 * s, bottom + 0.02 * s); c.fill();
        strokeWith(c, 0xFFC99F45, 0.009 * s);
        for (let k = 1; k <= 3; k++) { const y = y0 + k * h / 4; arcPath(c, 0.35 * s, y - 0.025 * s, 0.65 * s, y + 0.025 * s, 20, 140, false); c.stroke(); }
        break;
      case 'cosmico': {
        const cols = [0xFF1B1464, 0xFF5B2C9F, 0xFFB14FD6, 0xFF4FB7FF, 0xFF1B1464];
        const off = t * 0.8 * s;
        fillWith(c, mirrorLin(c, off, y0, off + 0.8 * s, bottom, cols)); shirtPath(y0); c.fill();
        [[0.24, 0.4], [0.4, 0.7], [0.63, 0.3], [0.72, 0.75], [0.33, 0.9], [0.55, 0.55], [0.2, 0.7], [0.8, 0.5]].forEach(([x, y], i) => {
          const a = 0.5 + 0.5 * Math.sin(t * TAU * 3 + i * 1.7);
          fillWith(c, argbI(80 + 175 * a, 255, 255, 255));
          if (i % 3 === 0) fillStar(x * s, Y(y), 0.018 * s * (0.6 + 0.4 * a)); else dot(x * s, Y(y), 0.006 * s);
        });
        strokeWith(c, withA(0xFF9FE8FF, 200), 0.016 * s); neck(y0); c.stroke();
        break;
      }
    }
    c.restore();
  },
  head(c, s, id, top, cy, eyeY, ex, t) {
    const dot = (x, y, r) => { circle(c, x, y, r); c.fill(); };
    switch (id) {
      case 'pijama':
        fillWith(c, 0xFF9DBEF2);
        c.beginPath(); c.moveTo(0.3 * s, top + 0.05 * s); c.quadraticCurveTo(0.4 * s, top - 0.16 * s, 0.74 * s, top - 0.08 * s);
        c.quadraticCurveTo(0.84 * s, top - 0.02 * s, 0.86 * s, top + 0.1 * s); c.quadraticCurveTo(0.72 * s, top - 0.03 * s, 0.7 * s, top + 0.05 * s); c.closePath(); c.fill();
        fillWith(c, WHITE); rrPath(c, 0.27 * s, top + 0.02 * s, 0.73 * s, top + 0.07 * s, 0.025 * s); c.fill();
        dot(0.86 * s, top + 0.11 * s, 0.032 * s);
        break;
      case 'chef':
        fillWith(c, WHITE);
        dot(0.38 * s, top - 0.07 * s, 0.075 * s); dot(0.62 * s, top - 0.07 * s, 0.075 * s); dot(0.5 * s, top - 0.12 * s, 0.09 * s);
        c.fillRect(0.33 * s, top - 0.06 * s, 0.34 * s, 0.11 * s);
        strokeWith(c, 0xFFD5DAE1, 0.01 * s);
        line(c, 0.33 * s, top, 0.67 * s, top); line(c, 0.44 * s, top - 0.05 * s, 0.44 * s, top); line(c, 0.56 * s, top - 0.05 * s, 0.56 * s, top);
        break;
      case 'bombero':
        fillWith(c, 0xFFD93A2B); arcPath(c, 0.26 * s, top - 0.1 * s, 0.74 * s, top + 0.2 * s, 180, 180, true); c.fill();
        fillWith(c, 0xFFB52A1E); ovalPath(c, 0.16 * s, top + 0.02 * s, 0.84 * s, top + 0.085 * s); c.fill();
        strokeWith(c, 0xFFB52A1E, 0.012 * s); line(c, 0.5 * s, top - 0.1 * s, 0.5 * s, top + 0.02 * s);
        fillWith(c, 0xFFE8C66A);
        c.beginPath(); c.moveTo(0.5 * s, top - 0.06 * s); c.lineTo(0.55 * s, top - 0.04 * s); c.lineTo(0.54 * s, top + 0.02 * s);
        c.lineTo(0.5 * s, top + 0.04 * s); c.lineTo(0.46 * s, top + 0.02 * s); c.lineTo(0.45 * s, top - 0.04 * s); c.closePath(); c.fill();
        break;
      case 'pirata':
        fillWith(c, 0xFFC23A3A);
        c.beginPath(); c.moveTo(0.82 * s, top + 0.06 * s); c.lineTo(0.95 * s, top + 0.02 * s); c.lineTo(0.92 * s, top + 0.1 * s); c.closePath(); c.fill();
        c.beginPath(); c.moveTo(0.82 * s, top + 0.06 * s); c.lineTo(0.93 * s, top + 0.14 * s); c.lineTo(0.86 * s, top + 0.16 * s); c.closePath(); c.fill();
        dot(0.83 * s, top + 0.065 * s, 0.022 * s);
        strokeWith(c, 0xFF15171B, 0.01 * s); line(c, 0.2 * s, top + 0.1 * s, ex[0] + 0.05 * s, eyeY - 0.02 * s);
        fillWith(c, 0xFF15171B); ovalPath(c, ex[0] - 0.06 * s, eyeY - 0.055 * s, ex[0] + 0.06 * s, eyeY + 0.06 * s); c.fill();
        break;
      case 'astronauta': {
        const r = 0.36 * s, hx = 0.5 * s, hy = cy - 0.05 * s;
        fillWith(c, withA(0xFFB8E4FF, 38)); dot(hx, hy, r);
        strokeWith(c, withA(0xFFDDEFFF, 190), 0.02 * s); circle(c, hx, hy, r); c.stroke();
        strokeWith(c, argbI(170, 255, 255, 255), 0.025 * s); arcPath(c, hx - r * 0.8, hy - r * 0.8, hx + r * 0.8, hy + r * 0.8, 200, 50, false); c.stroke();
        fillWith(c, argbI(200, 255, 255, 255)); dot(hx + r * 0.55, hy - r * 0.55, 0.015 * s);
        break;
      }
      case 'mago':
        fillWith(c, 0xFF4B3A8F);
        c.beginPath(); c.moveTo(0.3 * s, top + 0.04 * s); c.lineTo(0.7 * s, top + 0.04 * s);
        c.quadraticCurveTo(0.6 * s, top - 0.1 * s, 0.66 * s, top - 0.27 * s); c.quadraticCurveTo(0.42 * s, top - 0.12 * s, 0.3 * s, top + 0.04 * s); c.closePath(); c.fill();
        fillWith(c, 0xFF3B2C75); ovalPath(c, 0.2 * s, top, 0.8 * s, top + 0.075 * s); c.fill();
        fillWith(c, 0xFFE8C66A); c.fillRect(0.33 * s, top, 0.35 * s, 0.025 * s);
        starPath(c, 0.52 * s, top - 0.1 * s, 0.035 * s); c.fill();
        fillWith(c, 0xFFF2D06B); dot(0.6 * s, top - 0.18 * s, 0.01 * s);
        break;
      case 'heroe':
        fillWith(c, 0xFFE03C3C);
        c.beginPath();
        rrPath(c, 0.25 * s, eyeY - 0.055 * s, 0.75 * s, eyeY + 0.05 * s, 0.05 * s, 0.05 * s, false);
        for (const x of ex) { c.moveTo(x + 0.058 * s, eyeY); c.ellipse(x, eyeY, 0.058 * s, 0.066 * s, 0, 0, TAU); }
        c.fill('evenodd');
        c.beginPath(); c.moveTo(0.25 * s, eyeY); c.lineTo(0.14 * s, eyeY - 0.05 * s); c.lineTo(0.16 * s, eyeY + 0.03 * s); c.closePath(); c.fill();
        break;
      case 'realeza': {
        const b = top + 0.05 * s;
        fillWith(c, lin(c, 0, top - 0.14 * s, 0, b, [0xFFFFE9A8, 0xFFD9A63A]));
        c.beginPath(); c.moveTo(0.3 * s, b); c.lineTo(0.28 * s, top - 0.08 * s); c.lineTo(0.37 * s, top - 0.02 * s);
        c.lineTo(0.43 * s, top - 0.12 * s); c.lineTo(0.5 * s, top - 0.03 * s); c.lineTo(0.57 * s, top - 0.12 * s);
        c.lineTo(0.63 * s, top - 0.02 * s); c.lineTo(0.72 * s, top - 0.08 * s); c.lineTo(0.7 * s, b); c.closePath(); c.fill();
        fillWith(c, 0xFFC23A3A); dot(0.5 * s, top + 0.015 * s, 0.02 * s);
        fillWith(c, 0xFF2F6FD6); dot(0.39 * s, top + 0.02 * s, 0.014 * s);
        fillWith(c, 0xFF2E9D6B); dot(0.61 * s, top + 0.02 * s, 0.014 * s);
        fillWith(c, WHITE);
        for (const x of [0.28, 0.43, 0.57, 0.72]) dot(x * s, top - (x === 0.28 || x === 0.72 ? 0.085 : 0.125) * s, 0.012 * s);
        sparkle(c, 0.43 * s, top - 0.12 * s, 0.04 * s, t, 0.3);
        sparkle(c, 0.72 * s, top - 0.08 * s, 0.03 * s, t, 0.7);
        break;
      }
      case 'dragon':
        fillWith(c, 0xFF2E9D6B);
        for (let k = 0; k <= 4; k++) {
          const x = (0.34 + k * 0.08) * s, hh = k === 2 ? 0.1 : (k === 1 || k === 3) ? 0.08 : 0.06;
          c.beginPath(); c.moveTo(x - 0.035 * s, top + 0.02 * s); c.lineTo(x, top - hh * s); c.lineTo(x + 0.035 * s, top + 0.02 * s); c.closePath(); c.fill();
        }
        fillWith(c, 0xFFF3E3C7);
        for (const side of [-1, 1]) {
          const hx = 0.5 * s + side * 0.2 * s;
          c.beginPath(); c.moveTo(hx - 0.03 * s, top + 0.04 * s);
          c.quadraticCurveTo(hx + side * 0.02 * s, top - 0.06 * s, hx + side * 0.09 * s, top - 0.1 * s);
          c.quadraticCurveTo(hx + side * 0.05 * s, top, hx + 0.03 * s, top + 0.05 * s); c.closePath(); c.fill();
        }
        break;
      case 'cosmico': {
        const hx = 0.5 * s, hy = top + 0.02 * s, rx = 0.34 * s, ry = 0.07 * s;
        strokeWith(c, withA(0xFF9FE8FF, 110), 0.008 * s); ovalPath(c, hx - rx, hy - ry, hx + rx, hy + ry); c.stroke();
        const a = t * TAU * 2, px = hx + Math.cos(a) * rx, py = hy + Math.sin(a) * ry;
        fillWith(c, radial(c, px - 0.01 * s, py - 0.01 * s, 0.035 * s, [0xFFFFC2E2, 0xFFB14FD6])); dot(px, py, 0.03 * s);
        strokeWith(c, withA(0xFFFFE08A, 200), 0.007 * s); ovalPath(c, px - 0.05 * s, py - 0.012 * s, px + 0.05 * s, py + 0.012 * s); c.stroke();
        break;
      }
    }
  },
};
function sparkle(c, x, y, r, t, off) {
  const a = Math.max(0, Math.sin((t * 3 + off) * TAU));
  if (a <= 0.05) return;
  fillWith(c, argbI(230 * a, 255, 255, 255)); sparkPath(c, x, y, r * a); c.fill();
}

// ---------- Fondos ----------
function seeded(seed) {
  let a = seed >>> 0;
  return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
}
function hashStr(s) { let h = 0; for (const ch of s) h = (Math.imul(31, h) + ch.charCodeAt(0)) | 0; return h; }

/** Fondo de la app en (0,0)-(w,h). t en segundos. */
function drawBackground(c, w, h, def, t) {
  const u = Math.min(w, h) / 400;
  const ink = (col, a) => css(withAf(col, a));
  const parts = def.colors.slice(1);
  const seed = hashStr(def.type);
  fillWith(c, def.colors[0]); c.fillRect(0, 0, w, h);
  const rnd = seeded(seed);
  switch (def.type) {
    case 'gradient': fillWith(c, lin(c, 0, 0, 0, h, [def.colors[0], def.colors[1] ?? def.colors[0]])); c.fillRect(0, 0, w, h); break;
    case 'aurora':
      parts.forEach((col, i) => {
        const y0 = h * (0.18 + i * 0.09);
        c.beginPath(); c.moveTo(0, y0);
        for (let x = 0; x <= w + 0.1; x += w / 40) {
          c.lineTo(x, y0 + Math.sin(x / w * TAU * 1.3 + t * 0.5 + i * 1.7) * h * 0.06 + Math.sin(x / w * 5 - t * 0.3 + i) * h * 0.02);
        }
        c.lineTo(w, 0); c.lineTo(0, 0); c.closePath();
        const a = 0.18 + 0.08 * Math.sin(t * 0.7 + i * 2);
        fillWith(c, lin(c, 0, 0, 0, y0 + h * 0.12, ['rgba(0,0,0,0)', ink(col, a), 'rgba(0,0,0,0)'])); c.fill();
      });
      break;
    case 'leaves': case 'petals':
      for (let i = 0; i < 18; i++) {
        const sp = 0.035 + rnd() * 0.04, x0 = rnd(), ph = rnd(), sz = (8 + rnd() * 10) * u;
        const col = parts[i % parts.length];
        const y = frac(ph + t * sp) * (h + 80 * u) - 40 * u;
        const x = x0 * w + Math.sin(t * 0.8 + i) * 30 * u + frac(ph + t * sp) * 60 * u;
        c.save(); rotateAt(c, (t * 40 + i * 37) % 360, x, y);
        if (def.type === 'leaves') {
          fillWith(c, ink(col, 0.55)); ovalPath(c, x - sz, y - sz * 0.45, x + sz, y + sz * 0.45); c.fill();
          strokeWith(c, ink(col, 0.8), 1.2 * u); c.lineCap = 'butt'; line(c, x - sz, y, x + sz, y);
        } else { fillWith(c, ink(col, 0.5)); ovalPath(c, x - sz * 0.6, y - sz * 0.4, x + sz * 0.6, y + sz * 0.4); c.fill(); }
        c.restore();
      }
      break;
    case 'snow':
      for (let i = 0; i < 70; i++) {
        const layer = i % 3, sp = 0.03 + layer * 0.025, x0 = rnd(), ph = rnd();
        const y = frac(ph + t * sp) * h, x = frac(x0 + Math.sin(t * 0.5 + i) * 0.01) * w;
        fillWith(c, ink(parts[0], 0.35 + layer * 0.2)); circle(c, x, y, (1.2 + layer * 1.1) * u); c.fill();
      }
      break;
    case 'rain':
      strokeWith(c, ink(parts[0], 0.35), 1.3 * u);
      for (let i = 0; i < 60; i++) {
        const sp = 0.35 + rnd() * 0.25, x0 = rnd(), ph = rnd(), len = (12 + rnd() * 14) * u;
        const y = frac(ph + t * sp) * (h + 40 * u) - 20 * u, x = x0 * w - y * 0.08;
        line(c, x, y, x - len * 0.08, y + len);
      }
      break;
    case 'stars': {
      for (let i = 0; i < 90; i++) {
        const x = rnd() * w, y = rnd() * h, ph = rnd() * 6;
        const a = 0.25 + 0.6 * (0.5 + 0.5 * Math.sin(t * (1 + i % 3) + ph));
        fillWith(c, ink(parts[i % parts.length], a)); circle(c, x, y, (0.8 + (i % 4) * 0.5) * u); c.fill();
      }
      const k = t / 7, p = frac(k);
      if (p < 0.12) {
        const r2 = seeded(Math.floor(k) + 99);
        const sx = r2() * w * 0.7 + w * 0.2, sy = r2() * h * 0.4, q = p / 0.12;
        const hx = sx - q * 220 * u, hy = sy + q * 120 * u;
        strokeWith(c, lin(c, hx + 70 * u, hy - 38 * u, hx, hy, ['rgba(0,0,0,0)', ink(parts[0], 0.9)]), 2 * u);
        line(c, hx + 70 * u, hy - 38 * u, hx, hy);
      }
      break;
    }
    case 'bubbles':
      for (let i = 0; i < 26; i++) {
        const sp = 0.03 + rnd() * 0.04, x0 = rnd(), ph = rnd(), r = (5 + rnd() * 16) * u;
        const y = h + r - frac(ph + t * sp) * (h + 2 * r), x = x0 * w + Math.sin(t * 1.2 + i) * 12 * u;
        strokeWith(c, ink(parts[0], 0.35), 1.4 * u); circle(c, x, y, r); c.stroke();
        fillWith(c, ink(parts[0], 0.08)); circle(c, x, y, r); c.fill();
        fillWith(c, ink(WHITE, 0.4)); circle(c, x - r * 0.35, y - r * 0.35, r * 0.2); c.fill();
      }
      break;
    case 'fireflies':
      for (let i = 0; i < 28; i++) {
        const cx = rnd(), cy = rnd(), ph = rnd() * 10;
        const x = cx * w + Math.sin(t * 0.4 + ph) * 40 * u, y = cy * h + Math.cos(t * 0.33 + ph * 1.3) * 30 * u;
        let a = 0.5 + 0.5 * Math.sin(t * 1.6 + ph); a *= a;
        fillWith(c, radial(c, x, y, 14 * u, [ink(parts[0], 0.45 * a), 'rgba(0,0,0,0)'])); circle(c, x, y, 14 * u); c.fill();
        fillWith(c, ink(parts[0], 0.9 * a)); circle(c, x, y, 2 * u); c.fill();
      }
      break;
    case 'circuit': drawCircuit(c, w, h, ink(parts[0], 0.16), parts[0], seed, t, u); break;
    case 'confetti':
      for (let i = 0; i < 40; i++) {
        const sp = 0.05 + rnd() * 0.05, x0 = rnd(), ph = rnd();
        const y = frac(ph + t * sp) * (h + 40 * u) - 20 * u, x = x0 * w + Math.sin(t * 2 + i) * 14 * u;
        const flip = Math.abs(Math.sin(t * 3 + i));
        c.save(); rotateAt(c, t * 90 + i * 30, x, y);
        fillWith(c, ink(parts[i % parts.length], 0.7)); c.fillRect(x - 4 * u, y - 2.5 * u * flip, 8 * u, 5 * u * flip + 0.5);
        c.restore();
      }
      break;
    case 'waves':
      for (let i = 0; i < 4; i++) {
        const y0 = h * (0.62 + i * 0.1);
        c.beginPath(); c.moveTo(0, h);
        for (let x = 0; x <= w + 10; x += w / 40) c.lineTo(x, y0 + Math.sin(x / w * TAU * (1.2 + i * 0.3) + t * (0.6 + i * 0.2) + i) * 14 * u);
        c.lineTo(w, h); c.closePath();
        fillWith(c, ink(parts[i % parts.length], 0.1 + i * 0.04)); c.fill();
      }
      break;
    case 'geo':
      for (let i = 0; i < 14; i++) {
        const sp = 0.012 + rnd() * 0.02, x0 = rnd(), ph = rnd(), r = (10 + rnd() * 20) * u;
        const y = h + r - frac(ph + t * sp) * (h + 2 * r), x = x0 * w;
        c.save(); rotateAt(c, t * 20 * (i % 2 === 0 ? 1 : -1) + i * 40, x, y);
        strokeWith(c, ink(parts[i % parts.length], 0.35), 1.5 * u); c.lineJoin = 'miter';
        if (i % 3 === 0) c.strokeRect(x - r, y - r, 2 * r, 2 * r);
        else if (i % 3 === 1) { circle(c, x, y, r); c.stroke(); }
        else { c.beginPath(); c.moveTo(x, y - r); c.lineTo(x + r * 0.87, y + r / 2); c.lineTo(x - r * 0.87, y + r / 2); c.closePath(); c.stroke(); }
        c.restore();
      }
      break;
    case 'matrix': {
      const col = 14 * u, cols = Math.floor(w / col) + 1;
      for (let i = 0; i < cols; i++) {
        const sp = 0.08 + rnd() * 0.12, ph = rnd();
        const headY = frac(ph + t * sp) * (h + 300 * u);
        for (let k = 0; k < 14; k++) {
          const y = headY - k * col;
          if (y < -col || y > h) continue;
          const a = (1 - k / 14) * (k === 0 ? 0.9 : 0.35);
          const bit = (i * 31 + k * 17 + Math.floor(t * 4)) % 3;
          fillWith(c, ink(parts[0], a));
          if (bit === 0) c.fillRect(i * col + col * 0.3, y, col * 0.4, col * 0.7);
          else { circle(c, i * col + col * 0.5, y + col * 0.35, col * 0.18); c.fill(); }
        }
      }
      break;
    }
    case 'galaxy': {
      for (let i = 0; i < 80; i++) {
        const x = rnd() * w, y = rnd() * h;
        const a = 0.2 + 0.5 * (0.5 + 0.5 * Math.sin(t * (0.8 + i % 3) + i));
        fillWith(c, ink(WHITE, a)); circle(c, x, y, (0.7 + (i % 3) * 0.5) * u); c.fill();
      }
      const cx = w * 0.5, cy = h * 0.42;
      fillWith(c, radial(c, cx, cy, 160 * u, [ink(parts[0], 0.35), 'rgba(0,0,0,0)'])); circle(c, cx, cy, 160 * u); c.fill();
      const rot = t * 0.06;
      for (let arm = 0; arm < 3; arm++) for (let k = 0; k < 90; k++) {
        const f = k / 90, ang = f * 7 + arm * 2.094 + rot, r = f * 210 * u + 6 * u;
        const jitter = Math.sin(k * 12.9898 + arm * 78.233) * 10 * u * f;
        const px = cx + Math.cos(ang) * (r + jitter), py = cy + Math.sin(ang) * (r + jitter) * 0.62;
        fillWith(c, ink(parts[(Math.floor(k / 6) + arm) % parts.length], 0.75 * (1 - f) + 0.15)); circle(c, px, py, (2.4 - f * 1.4) * u); c.fill();
      }
      fillWith(c, radial(c, cx, cy, 26 * u, [ink(0xFFFFF4D6, 0.9), 'rgba(0,0,0,0)'])); circle(c, cx, cy, 26 * u); c.fill();
      break;
    }
    case 'hearts':
      for (let i = 0; i < 18; i++) {
        const sp = 0.025 + rnd() * 0.03, x0 = rnd(), ph = rnd(), r = (6 + rnd() * 8) * u;
        const y = h + r - frac(ph + t * sp) * (h + 2 * r), x = x0 * w + Math.sin(t + i) * 16 * u;
        fillWith(c, ink(parts[i % parts.length], 0.4));
        c.beginPath(); c.moveTo(x, y + r);
        c.bezierCurveTo(x - r * 1.6, y - r * 0.1, x - r * 0.6, y - r * 1.3, x, y - r * 0.35);
        c.bezierCurveTo(x + r * 0.6, y - r * 1.3, x + r * 1.6, y - r * 0.1, x, y + r); c.closePath(); c.fill();
      }
      break;
  }
}
function drawCircuit(c, w, h, lineC, glowCol, seed, t, u) {
  const g = 28 * u, rnd = seeded(seed);
  const ri = n => Math.floor(rnd() * n);
  for (let i = 0; i < 22; i++) {
    const pts = [];
    let x = ri(Math.max(1, Math.floor(w / g))) * g, y = ri(Math.max(1, Math.floor(h / g))) * g;
    pts.push([x, y]);
    const n = 3 + ri(2);
    for (let k = 0; k < n; k++) {
      const len = (2 + ri(5)) * g;
      switch (ri(4)) { case 0: x += len; break; case 1: y += len; break; case 2: x += len * 0.5; y += len * 0.5; break; default: y -= len; }
      pts.push([x, y]);
    }
    strokeWith(c, lineC, 1.6 * u); c.lineCap = 'butt'; c.lineJoin = 'miter';
    c.beginPath(); c.moveTo(...pts[0]); pts.slice(1).forEach(p => c.lineTo(...p)); c.stroke();
    circle(c, ...pts[0], 3.5 * u); c.stroke();
    fillWith(c, lineC); circle(c, ...pts[pts.length - 1], 3.5 * u); c.fill();
    const segs = pts.slice(1).map((p, j) => [pts[j], p]);
    const total = segs.reduce((a, [p, q]) => a + Math.hypot(q[0] - p[0], q[1] - p[1]), 0);
    const speed = 0.12 + (i % 5) * 0.03;
    const p = frac(t * speed + i * 0.37) * total * 1.4;
    if (p <= total) {
      let acc = 0;
      for (const [a, b] of segs) {
        const d = Math.hypot(b[0] - a[0], b[1] - a[1]);
        if (p <= acc + d) {
          const q = (p - acc) / d, px = a[0] + (b[0] - a[0]) * q, py = a[1] + (b[1] - a[1]) * q;
          fillWith(c, radial(c, px, py, 12 * u, [css(withAf(glowCol, 0.95 * 0.5)), 'rgba(0,0,0,0)'])); circle(c, px, py, 12 * u); c.fill();
          fillWith(c, withAf(glowCol, 0.95)); circle(c, px, py, 2.6 * u); c.fill();
          break;
        }
        acc += d;
      }
    } else {
      const fade = 1 - (p - total) / (total * 0.4);
      fillWith(c, withAf(glowCol, 0.95 * Math.max(0, Math.min(1, fade)) * 0.7)); circle(c, ...pts[pts.length - 1], 4.5 * u); c.fill();
    }
  }
  for (let k = 0; k < 4; k++) {
    const cx = rnd() * w, cy = rnd() * h;
    strokeWith(c, lineC, 1.6 * u); c.lineCap = 'butt'; c.lineJoin = 'miter';
    c.strokeRect(cx - 18 * u, cy - 12 * u, 36 * u, 24 * u);
    c.lineWidth = 1.4 * u;
    for (let j = 0; j < 4; j++) {
      const px = cx - 13.5 * u + j * 9 * u;
      line(c, px, cy - 12 * u, px, cy - 18 * u); line(c, px, cy + 12 * u, px, cy + 18 * u);
    }
  }
}

// ---------- Logo ----------
function drawLogo(c, cx, cy, r, style) {
  strokeWith(c, style, r * 0.16); circle(c, cx, cy, r * 0.92); c.stroke();
  const bw = r * 0.3, bh = r * 0.82, gap = r * 0.18;
  fillWith(c, style);
  rrPath(c, cx - gap / 2 - bw, cy - bh / 2, cx - gap / 2, cy + bh / 2, r * 0.05); c.fill();
  rrPath(c, cx + gap / 2, cy - bh / 2, cx + gap / 2 + bw, cy + bh / 2, r * 0.05); c.fill();
}

// ---------- Sobres ----------
const PACK_STYLE = {
  bronce: { foil: [0xFF5A2E15, 0xFFB8733F, 0xFFF2C095, 0xFFC27C45, 0xFF6A3719, 0xFFD69361, 0xFF7A4220], logo: [0xFFFFE3C4, 0xFFF2B98A], disc: 0xFF241510, text: 0xFFFFEBD6, accent: 0xFFD69361 },
  plata: { foil: [0xFF59626F, 0xFFB9C3CF, 0xFFFFFFFF, 0xFFA9B4C2, 0xFF5E6876, 0xFFDCE3EC, 0xFF7B8594], logo: [0xFF9BE7C4, 0xFF5FCFA0], disc: 0xFF12161C, text: 0xFF232830, accent: 0xFFC9D1DB },
  oro: { foil: [0xFF7A4E0C, 0xFFDDAA3A, 0xFFFFF3BE, 0xFFE8B946, 0xFF8E5B10, 0xFFF6D677, 0xFFA16A16], logo: [0xFFFFF6D2, 0xFFFFD25E], disc: 0xFF2A1A06, text: 0xFF4A2E05, accent: 0xFFF2C04D },
  diamante: { foil: [0xFF8FE9FF, 0xFFE2D6FF, 0xFFFFFFFF, 0xFFFFC8EC, 0xFFA6D9FF, 0xFFC6FFEC, 0xFFD9C9FF], logo: [0xFF6BE3FF, 0xFFB98CFF, 0xFFFF8FD0], disc: 0xFF121528, text: 0xFF2B2F52, accent: 0xFF9FD8FF },
};

function packShape(c, w, h) {
  const seal = h * 0.075, amp = h * 0.012, teeth = 16;
  c.beginPath(); c.moveTo(0, amp);
  for (let i = 0; i < teeth; i++) { const x0 = w * i / teeth; c.lineTo(x0 + w / teeth / 2, 0); c.lineTo(x0 + w / teeth, amp); }
  c.lineTo(w, seal); c.lineTo(w * 0.975, seal + h * 0.01);
  c.quadraticCurveTo(w * 0.995, h / 2, w * 0.975, h - seal - h * 0.01);
  c.lineTo(w, h - seal); c.lineTo(w, h - amp);
  for (let i = teeth - 1; i >= 0; i--) { const x0 = w * i / teeth; c.lineTo(x0 + w / teeth / 2, h); c.lineTo(x0, h - amp); }
  c.lineTo(0, h - seal); c.lineTo(w * 0.025, h - seal - h * 0.01);
  c.quadraticCurveTo(w * 0.005, h / 2, w * 0.025, seal + h * 0.01);
  c.lineTo(0, seal); c.closePath();
}

/** Sobre completo en (0,0)-(w,h). */
function drawPackFull(c, w, h, tierId, t) {
  const st = PACK_STYLE[tierId];
  const tier = tierOf(tierId);
  const seal = h * 0.075;
  packShape(c, w, h);
  fillWith(c, lin(c, 0, 0, w * 1.1, h * 0.9, st.foil)); c.fill();
  c.save(); packShape(c, w, h); c.clip();
  if (tierId === 'diamante') {
    const cell = w / 7;
    let row = 0;
    for (let y = seal; y < h - seal; y += cell * 0.8, row++) {
      let col = 0;
      for (let x = row % 2 === 0 ? 0 : -cell / 2; x < w; x += cell, col++) {
        c.beginPath(); c.moveTo(x, y); c.lineTo(x + cell, y); c.lineTo(x + cell / 2, y + cell * 0.8); c.closePath();
        fillWith(c, (row + col) % 2 === 0 ? 'rgba(255,255,255,.14)' : 'rgba(107,91,214,.06)'); c.fill();
      }
    }
    const q = frac(t / 5) * 2;
    fillWith(c, lin(c, w * (q - 0.8), 0, w * (q + 0.2), h, ['rgba(255,255,255,0)', 'rgba(255,154,213,.33)', 'rgba(128,230,255,.33)', 'rgba(199,255,154,.33)', 'rgba(255,255,255,0)']));
    c.fillRect(0, 0, w, h);
  }
  fillWith(c, lin(c, 0, 0, w, 0, ['rgba(0,0,0,.38)', 'rgba(0,0,0,0)', 'rgba(255,255,255,.1)', 'rgba(0,0,0,0)', 'rgba(0,0,0,0)', 'rgba(0,0,0,.42)'], [0, 0.16, 0.42, 0.62, 0.85, 1]));
  c.fillRect(0, 0, w, h);
  const sh = seal / h;
  fillWith(c, lin(c, 0, 0, 0, h, ['rgba(0,0,0,0)', 'rgba(0,0,0,0)', 'rgba(0,0,0,.28)', 'rgba(0,0,0,0)', 'rgba(0,0,0,0)', 'rgba(0,0,0,.3)', 'rgba(0,0,0,0)'],
    [0, sh, sh + 0.001, sh + 0.07, 1 - sh - 0.07, 1 - sh - 0.001, 1 - sh]));
  c.fillRect(0, 0, w, h);
  const crease = (x1, y1, x2, y2) => {
    strokeWith(c, 'rgba(255,255,255,.22)', w * 0.006); line(c, x1, y1, x2, y2);
    strokeWith(c, 'rgba(0,0,0,.14)', w * 0.006); line(c, x1 + w * 0.008, y1 + w * 0.004, x2 + w * 0.008, y2 + w * 0.004);
  };
  crease(w * 0.06, h * 0.2, w * 0.18, h * 0.13);
  crease(w * 0.82, h * 0.88, w * 0.95, h * 0.8);
  crease(w * 0.05, h * 0.74, w * 0.14, h * 0.84);
  crease(w * 0.88, h * 0.16, w * 0.95, h * 0.27);
  for (const [a, b] of [[0, seal], [h - seal, h]]) {
    fillWith(c, 'rgba(0,0,0,.08)'); c.fillRect(0, a, w, b - a);
    c.lineCap = 'butt';
    for (let x = w * 0.01; x < w; x += w * 0.022) {
      c.strokeStyle = 'rgba(255,255,255,.18)'; c.lineWidth = w * 0.004; line(c, x, a + h * 0.012, x, b - h * 0.008);
      c.strokeStyle = 'rgba(0,0,0,.12)'; line(c, x + w * 0.006, a + h * 0.012, x + w * 0.006, b - h * 0.008);
    }
  }
  const p = frac(t / 3.6) * 2.4 - 0.7;
  fillWith(c, lin(c, w * p, 0, w * (p + 0.35), h * 0.35, ['rgba(255,255,255,0)', 'rgba(255,255,255,.32)', 'rgba(255,255,255,0)']));
  c.fillRect(0, 0, w, h);
  c.restore();
  // Línea para rasgar
  const tearY = seal + h * 0.05;
  strokeWith(c, withAf(st.text, 0.45), w * 0.006); c.lineCap = 'butt';
  for (let x = w * 0.06; x < w * 0.94; x += w * 0.045) line(c, x, tearY, x + w * 0.025, tearY);
  fillWith(c, 'rgba(0,0,0,.55)');
  for (const side of [0, w]) {
    const dir = side === 0 ? 1 : -1;
    c.beginPath(); c.moveTo(side, tearY - h * 0.012); c.lineTo(side + dir * w * 0.03, tearY); c.lineTo(side, tearY + h * 0.012); c.closePath(); c.fill();
  }
  text(c, 'PAUSA', w / 2, seal + h * 0.13, w * 0.07, st.text, true, 0.45);
  const cx = w / 2, cy = h * 0.47, R = w * 0.25;
  fillWith(c, 'rgba(0,0,0,.25)'); circle(c, cx, cy + R * 0.06, R * 1.12); c.fill();
  fillWith(c, lin(c, cx - R, cy - R, cx + R, cy + R, [st.foil[2], st.foil[0], st.foil[5]])); circle(c, cx, cy, R * 1.1); c.fill();
  fillWith(c, radial(c, cx, cy, R, [withAf(st.disc, 0.92), st.disc])); circle(c, cx, cy, R); c.fill();
  fillWith(c, radial(c, cx - R * 0.3, cy - R * 0.4, R * 0.8, ['rgba(255,255,255,.12)', 'rgba(255,255,255,0)'])); circle(c, cx, cy, R); c.fill();
  const logoStyle = st.logo.length > 2 ? sweep(c, cx, cy, [...st.logo, st.logo[0]]) : lin(c, 0, cy - R, 0, cy + R, st.logo);
  drawLogo(c, cx, cy, R * 0.6, logoStyle);
  text(c, 'SOBRE DE ' + tier.name, w / 2, h * 0.78, w * 0.075, st.text, true, 0.12);
  text(c, '1 CARTA · COSMÉTICO', w / 2, h * 0.835, w * 0.045, withAf(st.text, 0.75), false, 0.18);
  strokeWith(c, 'rgba(0,0,0,.35)', w * 0.006); packShape(c, w, h); c.stroke();
}

/** Sobre con la tira de arriba rasgada (tear 0..1) y volando (fly 0..1). */
function drawPack(c, w, h, tierId, t, tear = 0, fly = 0) {
  const tearY = h * 0.075 + h * 0.05;
  const cut = Math.max(0, Math.min(1, tear)) * w;
  const jagPts = [[0, tearY]];
  for (let x = 0, i = 0; x < cut; i++) {
    x = Math.min(cut, x + w * 0.03);
    jagPts.push([x, tearY + (i % 2 === 0 ? 1 : -1) * h * (0.004 + 0.004 * Math.abs(Math.sin(i * 2.3)))]);
  }
  c.save();
  c.beginPath(); c.moveTo(...jagPts[0]); jagPts.forEach(p => c.lineTo(...p));
  c.lineTo(cut, tearY); c.lineTo(w, tearY); c.lineTo(w, h); c.lineTo(0, h); c.closePath(); c.clip();
  drawPackFull(c, w, h, tierId, t);
  c.restore();
  if (tear > 0) { strokeWith(c, 'rgba(0,0,0,.35)', w * 0.008); c.lineCap = 'butt'; line(c, 0, tearY, cut, tearY); }
  if (fly < 1) {
    c.save();
    c.translate(fly * w * 0.7, -fly * h * 0.6);
    rotateAt(c, fly * 50, w / 2, tearY);
    c.save(); c.beginPath(); c.rect(cut, -h, w - cut, h + tearY + 1); c.clip(); drawPackFull(c, w, h, tierId, t); c.restore();
    if (cut > 0) {
      c.save();
      rotateAt(c, -14 * Math.min(1, tear * 2.5), cut, tearY);
      c.beginPath(); c.moveTo(0, -h); c.lineTo(cut, -h); c.lineTo(cut, tearY);
      jagPts.slice().reverse().forEach(p => c.lineTo(...p)); c.closePath(); c.clip();
      drawPackFull(c, w, h, tierId, t);
      c.restore();
    }
    c.restore();
  }
}

// ---------- Cartas ----------
const GEMS = { COMUN: 1, RARO: 2, EPICO: 3, MITICO: 4, LEGENDARIO: 5 };
const CARD_RATIO = 1.42;
const collectible = () => ITEMS.filter(i => i.price > 0);

function lookWith(look, item) {
  const l = Object.assign({}, look);
  if (item.kind === 'body') l.body = item.skin; else if (item.kind === 'eyes') l.eyes = item.skin;
  else if (item.kind === 'acc') l.acc = item.id; else if (item.kind === 'outfit') l.outfit = item.id;
  return l;
}

/** Carta de un cosmético en (0,0)-(w, w*1.42). */
function drawCard(c, w, item, look, t, bob = 0.5) {
  const h = w * CARD_RATIO, rc = item.rarity.color, r = item.rarity;
  let frame;
  if (r === RARITY.MITICO) frame = sweep(c, w / 2, h / 2, [0xFFFF5E8A, 0xFFFFC75E, 0xFF6BE3FF, 0xFFB98CFF, 0xFFFF5E8A]);
  else if (r === RARITY.LEGENDARIO) frame = lin(c, 0, 0, w, h, [0xFFFFF3BE, 0xFFD9A43A, 0xFF8E5B10, 0xFFF6D677, 0xFFB07A1C]);
  else frame = lin(c, 0, 0, w, h, [blend(rc, WHITE, 0.5), rc, blend(rc, BLACK, 0.45), blend(rc, WHITE, 0.2)]);
  c.save();
  rrPath(c, 0, 0, w, h, w * 0.08); c.clip();
  fillWith(c, frame); c.fillRect(0, 0, w, h);
  const m = w * 0.03, il = m, it_ = m, ir = w - m, ib = h - m;
  c.save();
  rrPath(c, il, it_, ir, ib, w * 0.06); c.clip();
  fillWith(c, lin(c, 0, it_, 0, ib, [0xFF1E222B, 0xFF0E1015])); c.fillRect(il, it_, ir - il, ib - it_);
  const pad = w * 0.05, L = il + pad, Rr = ir - pad, T = it_ + pad, B = ib - pad;
  // Cabecera
  c.save();
  c.font = `700 ${w * 0.085}px ${FONT}`; c.fillStyle = '#fff'; c.textAlign = 'left'; c.textBaseline = 'middle';
  const n = GEMS[r.id], gemsW = w * 0.045 * n + w * 0.01;
  let name = item.name;
  while (c.measureText(name).width > Rr - L - gemsW - w * 0.03 && name.length > 3) name = name.slice(0, -2) + '…';
  c.fillText(name, L, T + w * 0.05);
  c.restore();
  const gh = w * 0.06, g = gh * 0.75, gx0 = Rr - gemsW;
  for (let i = 0; i < n; i++) {
    const cx = gx0 + g * 0.55 + i * gemsW / n, cy = T + w * 0.05;
    fillWith(c, lin(c, 0, cy - g / 2, 0, cy + g / 2, [blend(rc, WHITE, 0.6), rc]));
    c.beginPath(); c.moveTo(cx, cy - g / 2); c.lineTo(cx + g / 2.4, cy); c.lineTo(cx, cy + g / 2); c.lineTo(cx - g / 2.4, cy); c.closePath(); c.fill();
  }
  // Pie
  const footH = w * 0.055 + w * 0.025 + w * 0.074;
  const artT = T + w * 0.1 + w * 0.035, artB = B - footH - w * 0.035;
  c.save();
  rrPath(c, L, artT, Rr, artB, w * 0.045); c.clip();
  if (item.kind === 'bg') {
    c.save(); c.translate(L, artT); drawBackground(c, Rr - L, artB - artT, item.bg, t); c.restore();
  } else {
    const aw = Rr - L, ah = artB - artT;
    fillWith(c, radial(c, L + aw / 2, artT + ah / 2, w * 1.1, [withAf(rc, 0.5), 0xFF13161C])); c.fillRect(L, artT, aw, ah);
    const ccx = L + aw / 2, ccy = artT + ah * 0.55, rr = Math.max(aw, ah);
    c.save(); rotateAt(c, t * 8, ccx, ccy);
    fillWith(c, withAf(rc, 0.08));
    for (let i = 0; i < 12; i++) {
      const a = rad(i * 30);
      c.beginPath(); c.moveTo(ccx, ccy); c.lineTo(ccx + Math.cos(a - 0.09) * rr, ccy + Math.sin(a - 0.09) * rr);
      c.lineTo(ccx + Math.cos(a + 0.09) * rr, ccy + Math.sin(a + 0.09) * rr); c.closePath(); c.fill();
    }
    c.restore();
    const ps = w * 0.62;
    c.save(); c.translate(L + (aw - ps) / 2, artT + (ah - ps) / 2);
    const base = item.kind === 'outfit' ? Object.assign({}, look, { acc: 'ninguno' }) : item.kind === 'acc' ? Object.assign({}, look, { outfit: 'ninguna' }) : look;
    drawPet(c, ps, ps, HAPPY, lookWith(base, item), bob, false, (t / 6) % 1);
    c.restore();
  }
  c.restore();
  strokeWith(c, withAf(rc, 0.6), Math.max(1, w / 176)); rrPath(c, L, artT, Rr, artB, w * 0.045); c.stroke();
  // Tipo · etiqueta
  c.save();
  c.font = `400 ${w * 0.055}px ${FONT}`; c.fillStyle = 'rgba(255,255,255,.6)'; c.textAlign = 'left'; c.textBaseline = 'alphabetic';
  c.fillText([KIND_NAMES[item.kind], item.tag].filter(Boolean).join(' · '), L, artB + w * 0.035 + w * 0.052);
  // Píldora de rareza
  c.font = `700 ${w * 0.05}px ${FONT}`;
  const label = r.label.toUpperCase();
  let lw = 0; for (const ch of label) lw += c.measureText(ch).width + w * 0.006;
  const py = B - w * 0.074, ph = w * 0.074, pw = lw + w * 0.08;
  fillWith(c, lin(c, L, 0, L + pw, 0, [blend(rc, WHITE, 0.25), rc])); rrPath(c, L, py, L + pw, py + ph, ph / 2); c.fill();
  fillWith(c, 0xFF101216);
  let x = L + w * 0.04;
  c.textBaseline = 'middle';
  for (const ch of label) { c.fillText(ch, x, py + ph / 2 + w * 0.003); x += c.measureText(ch).width + w * 0.006; }
  // Logo y número
  const all = collectible(), num = all.findIndex(i => i.id === item.id) + 1;
  c.font = `400 ${w * 0.045}px ${FONT}`; c.fillStyle = 'rgba(255,255,255,.45)'; c.textAlign = 'right';
  const numTxt = String(num).padStart(3, '0') + '/' + all.length;
  c.fillText(numTxt, Rr, py + ph / 2);
  const nw = c.measureText(numTxt).width;
  c.restore();
  drawLogo(c, Rr - nw - w * 0.02 - w * 0.035, py + ph / 2, w * 0.035, lin(c, 0, py, 0, py + ph, [0xFF9BE7C4, 0xFF5FCFA0]));
  c.restore();
  // Lámina holográfica
  if (r.order >= RARITY.EPICO.order) {
    const p = frac(t / 3) * 2.6 - 0.8;
    const cols = r === RARITY.EPICO ? ['rgba(255,255,255,0)', 'rgba(255,255,255,.18)', 'rgba(255,255,255,0)']
      : ['rgba(255,255,255,0)', 'rgba(255,154,213,.2)', 'rgba(128,230,255,.2)', 'rgba(255,245,154,.2)', 'rgba(255,255,255,0)'];
    fillWith(c, lin(c, w * p, 0, w * (p + 0.6), h * 0.6, cols)); c.fillRect(0, 0, w, h);
  }
  c.restore();
}

/** Reverso de la carta. */
function drawCardBack(c, w, accent) {
  const h = w * CARD_RATIO;
  c.save(); rrPath(c, 0, 0, w, h, w * 0.08); c.clip();
  fillWith(c, lin(c, 0, 0, w, h, [blend(accent, WHITE, 0.3), blend(accent, BLACK, 0.4)])); c.fillRect(0, 0, w, h);
  const m = w * 0.03, iw = w - 2 * m, ih = h - 2 * m;
  c.translate(m, m);
  rrPath(c, 0, 0, iw, ih, w * 0.06); c.clip();
  fillWith(c, lin(c, 0, 0, 0, ih, [0xFF1A1F33, 0xFF0D0F1A])); c.fillRect(0, 0, iw, ih);
  strokeWith(c, withAf(accent, 0.12), iw * 0.01); c.lineCap = 'butt';
  for (let x = -ih; x < iw; x += iw * 0.08) line(c, x, 0, x + ih, ih);
  const cx = iw / 2, cy = ih / 2;
  fillWith(c, 0xFF0D0E11); circle(c, cx, cy, iw * 0.26); c.fill();
  strokeWith(c, withAf(accent, 0.6), iw * 0.015); circle(c, cx, cy, iw * 0.26); c.stroke();
  drawLogo(c, cx, cy, iw * 0.16, lin(c, cx - iw * 0.16, cy - iw * 0.16, cx + iw * 0.16, cy + iw * 0.16, [0xFF9BE7C4, accent]));
  text(c, 'PAUSA', iw / 2, ih * 0.85, iw * 0.08, 'rgba(255,255,255,.7)', true, 0.4);
  c.restore();
}
