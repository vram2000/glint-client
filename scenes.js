// Три новогодних фона в пиксельном стиле Minecraft (рисуются кодом, 320x200, масштаб x3)
(function () {
  const W = 320, H = 200;

  const rng = (seed) => {
    let a = seed | 0;
    return () => {
      a = (a + 0x6D2B79F5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  };
  const R = (c, x, y, w, h, col) => { c.fillStyle = col; c.fillRect(Math.round(x), Math.round(y), Math.round(w), Math.round(h)); };
  const mix = (a, b, t) => {
    const pa = parseInt(a.slice(1), 16), pb = parseInt(b.slice(1), 16);
    const f = (v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0');
    const ar = pa >> 16, ag = (pa >> 8) & 255, ab = pa & 255;
    const br = pb >> 16, bg = (pb >> 8) & 255, bb = pb & 255;
    return '#' + f(ar + (br - ar) * t) + f(ag + (bg - ag) * t) + f(ab + (bb - ab) * t);
  };
  const canvas = () => { const c = document.createElement('canvas'); c.width = W; c.height = H; return c; };

  function sky(c, stops, h, band) {
    for (let y = 0; y < h; y += band) {
      const f = y / h;
      let i = 0;
      while (i < stops.length - 2 && f > stops[i + 1][0]) i++;
      const [f0, c0] = stops[i], [f1, c1] = stops[i + 1];
      const t = Math.max(0, Math.min(1, (f - f0) / (f1 - f0)));
      R(c, 0, y, W, band, mix(c0, c1, t));
    }
  }

  function hills(c, base, amp, freq, phase, col) {
    for (let x = 0; x < W; x++) {
      const y = base + Math.sin(x * freq + phase) * amp + Math.sin(x * freq * 2.3 + phase * 1.7) * amp * 0.4;
      R(c, x, y, 1, H - y, col);
    }
  }

  function spruce(c, x, base, h, dark, light, snow) {
    R(c, x - 1, base - 3, 3, 3, '#4a2f1a');
    const maxW = Math.max(5, Math.round(h * 0.5));
    for (let row = 0; row < h - 3; row++) {
      const tier = Math.floor(row / 5);
      const tiers = Math.ceil((h - 3) / 5);
      const w = Math.max(1, Math.round(maxW * (1 - tier / tiers)) - Math.floor((row % 5) * 0.4) + 1);
      const y = base - 3 - row;
      R(c, x - w, y, w * 2 + 1, 1, row % 5 < 2 ? light : dark);
      if (row % 5 === 4) R(c, x - w + 1, y, Math.max(1, w), 1, snow);
    }
    R(c, x, base - h, 1, 1, snow);
  }

  function ground(c, y0, col, spark, seed) {
    R(c, 0, y0, W, H - y0, col);
    const r = rng(seed);
    for (let i = 0; i < 380; i++) R(c, r() * W, y0 + r() * (H - y0), 1 + r() * 2, 1, spark);
  }

  function house(c, x, g, w, h, wall, roof, snow) {
    R(c, x, g - h, w, h, wall);
    for (let i = 2; i < h; i += 4) R(c, x, g - h + i, w, 1, mix(wall, '#000000', 0.2));
    const rh = Math.round(w / 2) + 2;
    for (let i = 0; i < rh; i++) R(c, x - 3 + i, g - h - i - 1, w + 6 - 2 * i, 1, roof);
    for (let i = 0; i < rh; i++) {
      R(c, x - 3 + i, g - h - i - 1, 3, 1, snow);
      R(c, x + w + 3 - i - 3, g - h - i - 1, 3, 1, snow);
    }
    R(c, x - 3, g - h - 1, w + 6, 1, snow);
    R(c, x + w - 6, g - h - rh - 3, 4, 5, '#5b4a44');           // труба
    R(c, x + w - 6, g - h - rh - 4, 4, 1, snow);
    R(c, x + Math.round(w / 2) - 2, g - 9, 5, 9, '#4a2f1a');     // дверь
    const wins = [];
    const ww = 7, wh = 7;
    [x + 4, x + w - ww - 4].forEach((wx) => {
      if (wx + ww < x + w && wx > x) {
        R(c, wx - 1, g - h + 4, ww + 2, wh + 2, '#2b1f1a');
        R(c, wx, g - h + 5, ww, wh, '#3a2a14');
        wins.push([wx, g - h + 5, ww, wh]);
      }
    });
    return { wins, chimney: [x + w - 4, g - h - rh - 4] };
  }

  const stars = (seed, n, maxY) => { const r = rng(seed); return Array.from({ length: n }, () => [Math.floor(r() * W), Math.floor(r() * maxY), r() * 6]); };

  function drawStars(c, list, t) {
    list.forEach(([x, y, ph]) => {
      const a = 0.35 + 0.65 * (Math.sin(t * 2 + ph) * 0.5 + 0.5);
      c.fillStyle = 'rgba(255,255,255,' + a.toFixed(2) + ')';
      c.fillRect(x, y, 1, 1);
      if (ph > 4.6) { c.fillStyle = 'rgba(200,220,255,' + (a * 0.5).toFixed(2) + ')'; c.fillRect(x - 1, y, 3, 1); c.fillRect(x, y - 1, 1, 3); }
    });
  }

  // ---------- 1. Снежная ночь ----------
  const night = (() => {
    const st = canvas(), c = st.getContext('2d');
    sky(c, [[0, '#05081e'], [0.5, '#16226a'], [1, '#3b4fa8']], 140, 3);
    hills(c, 124, 7, 0.022, 1, '#26357d');
    hills(c, 136, 6, 0.03, 4, '#b9cbff');
    ground(c, 152, '#e8f0ff', '#ffffff', 11);
    R(c, 0, 152, W, 1, '#c7d6ff');
    // луна
    for (let dy = -13; dy <= 13; dy++) for (let dx = -13; dx <= 13; dx++) {
      if (dx * dx + dy * dy <= 169) R(c, 250 + dx, 36 + dy, 1, 1, dx * dx + dy * dy > 150 ? '#cfdcff' : '#f1f5ff');
    }
    [[246, 30], [254, 40], [250, 46], [243, 41]].forEach(([x, y]) => R(c, x, y, 3, 2, '#c8d4f5'));
    const r = rng(5);
    for (let i = 0; i < 16; i++) {
      const y = 128 + Math.floor(r() * 50), x = Math.floor(r() * W), h = 22 + Math.floor((y - 120) * 0.6);
      const d = Math.min(1, (y - 120) / 60);
      spruce(c, x, y, h, mix('#0f3b32', '#0a5a40', d), mix('#17604a', '#1f8a5f', d), '#f3f7ff');
    }
    const sl = stars(21, 70, 100);
    return { name: 'Снежная ночь', st, dyn(ctx, t) { drawStars(ctx, sl, t); const g = 0.06 + Math.sin(t) * 0.02; ctx.fillStyle = 'rgba(200,215,255,' + g + ')'; ctx.fillRect(228, 14, 44, 44); } };
  })();

  // ---------- 2. Северное сияние ----------
  const aurora = (() => {
    const st = canvas(), c = st.getContext('2d');
    sky(c, [[0, '#040716'], [0.55, '#0f1240'], [1, '#2a2468']], 150, 3);
    // горы
    for (let x = 0; x < W; x++) {
      const y = 118 + Math.abs(Math.sin(x * 0.02 + 1)) * -34 + Math.abs(Math.sin(x * 0.05)) * -12 + 20;
      R(c, x, y, 1, 160 - y, '#0b1035');
      if (y < 118) R(c, x, y, 1, 3, '#aab9ff');
    }
    // озеро
    for (let y = 150; y < H; y += 2) R(c, 0, y, W, 2, mix('#1a2a6a', '#0b1440', (y - 150) / 50));
    const r = rng(8);
    for (let i = 0; i < 40; i++) R(c, r() * W, 152 + r() * 46, 6 + r() * 14, 1, 'rgba(140,170,255,.25)');
    // сугробы по краям + ели
    ground(c, 168, '#dfe8ff', '#ffffff', 3);
    for (let i = 0; i < 12; i++) {
      const x = i < 6 ? 6 + i * 11 : W - 6 - (i - 6) * 11;
      const base = 160 + (i % 3) * 8, h = 40 + (i % 4) * 8;
      spruce(c, x, base, h, '#06241f', '#0b3a31', '#e6eeff');
    }
    const sl = stars(33, 90, 90);
    return {
      name: 'Северное сияние', st,
      dyn(ctx, t) {
        drawStars(ctx, sl, t);
        for (let x = 0; x < W; x++) {
          const y0 = 34 + Math.sin(x * 0.035 + t * 0.6) * 14 + Math.sin(x * 0.013 - t * 0.4) * 18;
          const k = (Math.sin(x * 0.02 + t * 0.3) + 1) / 2;
          const rr = Math.round(60 + 120 * k), gg = Math.round(240 - 110 * k), bb = Math.round(170 + 70 * k);
          for (let j = 0; j < 6; j++) {
            ctx.fillStyle = 'rgba(' + rr + ',' + gg + ',' + bb + ',' + (0.24 - j * 0.037).toFixed(3) + ')';
            ctx.fillRect(x, Math.round(y0 + j * 6), 1, 6);
          }
          // отражение
          ctx.fillStyle = 'rgba(' + rr + ',' + gg + ',' + bb + ',0.06)';
          ctx.fillRect(x, 156 + Math.round((y0 % 20)), 1, 12);
        }
      }
    };
  })();

  // ---------- 3. Уютная деревня ----------
  const village = (() => {
    const st = canvas(), c = st.getContext('2d');
    sky(c, [[0, '#1a1447'], [0.55, '#6a2f94'], [0.85, '#f08a7a'], [1, '#ffc283']], 140, 3);
    for (let dy = -9; dy <= 9; dy++) for (let dx = -9; dx <= 9; dx++) if (dx * dx + dy * dy <= 81 && 128 + dy < 140) R(c, 60 + dx, 128 + dy, 1, 1, '#ffe2a8');
    hills(c, 128, 6, 0.02, 2, '#4a2d7a');
    hills(c, 138, 5, 0.03, 5, '#d9c9f5');
    ground(c, 150, '#f4ecff', '#ffffff', 17);
    R(c, 0, 150, W, 1, '#d9c9f5');
    const hs = [
      house(c, 18, 156, 44, 26, '#8a5a3a', '#a33a3a', '#ffffff'),
      house(c, 224, 158, 50, 30, '#7d5234', '#2f5aa8', '#ffffff'),
      house(c, 96, 150, 32, 20, '#9a6a44', '#8a2f6a', '#ffffff')
    ];
    // ёлка
    spruce(c, 175, 168, 78, '#0d4a36', '#177a55', '#ffffff');
    R(c, 173, 86, 5, 5, '#ffd84a'); R(c, 175, 83, 1, 11, '#ffd84a'); R(c, 171, 88, 9, 1, '#ffd84a');
    // забор
    for (let x = 0; x < W; x += 6) { R(c, x, 160, 2, 8, '#6b4a30'); R(c, x, 160, 2, 1, '#fff'); }
    R(c, 0, 163, W, 1, '#6b4a30');
    // подарки
    R(c, 160, 166, 8, 6, '#d63b3b'); R(c, 163, 166, 2, 6, '#ffd84a');
    R(c, 183, 168, 7, 5, '#3b7bd6'); R(c, 185, 168, 2, 5, '#ffffff');
    const lights = [];
    const r = rng(4);
    for (let i = 0; i < 26; i++) {
      const row = Math.floor(r() * 60) + 8;
      const half = Math.max(2, Math.round((1 - row / 70) * 30 * 0.5 + 3));
      lights.push([175 + Math.round((r() * 2 - 1) * half), 168 - 8 - row, Math.floor(r() * 4)]);
    }
    const pal = ['#ff4d5a', '#ffd84a', '#4dc3ff', '#c26bff'];
    const sl = stars(9, 30, 60);
    return {
      name: 'Уютная деревня', st,
      dyn(ctx, t) {
        drawStars(ctx, sl, t);
        hs.forEach((h, hi) => {
          h.wins.forEach(([x, y, w, hh], wi) => {
            const f = 0.85 + Math.sin(t * 6 + hi * 3 + wi) * 0.1;
            ctx.fillStyle = 'rgba(255,200,90,' + f.toFixed(2) + ')'; ctx.fillRect(x, y, w, hh);
            ctx.fillStyle = 'rgba(255,230,160,0.9)'; ctx.fillRect(x + 1, y + 1, w - 2, 2);
            ctx.fillStyle = 'rgba(255,180,70,0.12)'; ctx.fillRect(x - 3, y - 2, w + 6, hh + 10);
          });
          for (let i = 0; i < 5; i++) {
            const k = (t * 0.6 + i * 0.2 + hi * 0.13) % 1;
            ctx.fillStyle = 'rgba(230,230,255,' + (0.5 * (1 - k)).toFixed(2) + ')';
            const sz = 2 + Math.round(k * 4);
            ctx.fillRect(h.chimney[0] + Math.round(Math.sin(k * 6 + i) * 3), h.chimney[1] - Math.round(k * 30), sz, sz);
          }
        });
        lights.forEach(([x, y, ph], i) => {
          const on = Math.sin(t * 3 + i * 1.7) > -0.2;
          ctx.fillStyle = on ? pal[(ph + (Math.floor(t * 2) % 2)) % 4] : '#2a2a40';
          ctx.fillRect(x, y, 2, 2);
          if (on) { ctx.fillStyle = 'rgba(255,255,255,.35)'; ctx.fillRect(x, y, 1, 1); }
        });
        ctx.fillStyle = 'rgba(255,230,120,' + (0.35 + Math.sin(t * 4) * 0.2).toFixed(2) + ')';
        ctx.fillRect(170, 80, 11, 15);
      }
    };
  })();

  const list = [night, aurora, village];
  let cur = 0, prev = -1, fade = 1;

  window.Scenes = {
    names: list.map((s) => s.name),
    set(i, instant) { if (i === cur && !instant) return; prev = instant ? -1 : cur; cur = i; fade = instant ? 1 : 0; },
    draw(ctx, t, dt) {
      const paint = (s, a) => { ctx.globalAlpha = a; ctx.drawImage(s.st, 0, 0); s.dyn(ctx, t); ctx.globalAlpha = 1; };
      if (prev >= 0 && fade < 1) { fade = Math.min(1, fade + dt / 0.7); paint(list[prev], 1); paint(list[cur], fade); if (fade >= 1) prev = -1; }
      else paint(list[cur], 1);
    },
    thumb(i, target) {
      const c = target.getContext('2d');
      c.drawImage(list[i].st, 0, 0, W, H, 0, 0, target.width, target.height);
    }
  };
})();
