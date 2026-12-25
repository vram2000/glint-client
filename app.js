const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];
let S;
let versions = [];
let modVers = [];
let busy = false;
let toastTimer;

function toast(msg, kind) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'toast show ' + (kind || '');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.className = 'toast'), 4200);
}

const save = (patch) => glint.setSettings(patch).then((s) => { S = s; return s; });

// ---------- навигация ----------
function go(page) {
  const btns = $$('.nav button');
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === 'page-' + page));
  btns.forEach((b, i) => {
    const on = b.dataset.page === page;
    b.classList.toggle('on', on);
    if (on) $('.nav-ind').style.transform = 'translateY(' + i * 54 + 'px)';
  });
}

// ---------- аккаунты ----------
function curAcc() { return S.accounts[S.active] || S.accounts[0] || null; }

function renderAccounts() {
  const box = $('#acc-list');
  box.innerHTML = '';
  S.accounts.forEach((a, i) => {
    const row = document.createElement('div');
    row.className = 'acc' + (i === S.active ? ' on' : '');
    row.style.animationDelay = i * 0.05 + 's';
    const av = document.createElement('div'); av.className = 'av'; av.textContent = a.nick[0].toUpperCase();
    const nm = document.createElement('div'); nm.className = 'nm';
    const b = document.createElement('b'); b.textContent = a.nick;
    const sp = document.createElement('span'); sp.textContent = i === S.active ? 'Активный · офлайн' : 'Офлайн-аккаунт';
    nm.append(b, sp);
    row.append(av, nm);
    if (i !== S.active) {
      const sel = document.createElement('button'); sel.className = 'btn'; sel.textContent = 'Выбрать';
      sel.onclick = async () => { await save({ active: i }); renderAccounts(); updateChip(); };
      row.append(sel);
    }
    if (S.accounts.length > 1) {
      const del = document.createElement('button'); del.className = 'btn ghost'; del.textContent = 'Удалить';
      del.onclick = async () => {
        const list = S.accounts.filter((_, k) => k !== i);
        let act = S.active;
        if (i < act) act--;
        if (act >= list.length) act = 0;
        await save({ accounts: list, active: act });
        renderAccounts(); updateChip();
      };
      row.append(del);
    }
    box.append(row);
  });
}

function updateChip() {
  const a = curAcc();
  $('#chip-nick').textContent = a ? a.nick : 'Создать ник';
  $('#chip-av').textContent = a ? a.nick[0].toUpperCase() : '+';
}

// ---------- первый вход: создать ник ----------
function showNickModal() {
  $('#nick-modal').classList.add('show');
  setTimeout(() => $('#nick-input').focus(), 300);
}

function bindNickModal() {
  const ok = async () => {
    const v = $('#nick-input').value.trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(v)) return toast('Ник: 3-16 символов, буквы, цифры и _', 'err');
    await save({ accounts: [{ nick: v }], active: 0 });
    $('#nick-modal').classList.remove('show');
    renderAccounts(); updateChip();
    toast('Добро пожаловать, ' + v + '!', 'ok');
  };
  $('#nick-ok').onclick = ok;
  $('#nick-input').addEventListener('keydown', (e) => { if (e.key === 'Enter') ok(); });
}

function bindAccounts() {
  $('#acc-add').onclick = async () => {
    const v = $('#acc-input').value.trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(v)) return toast('Ник: 3-16 символов, буквы, цифры и _', 'err');
    if (S.accounts.some((a) => a.nick.toLowerCase() === v.toLowerCase())) return toast('Такой ник уже есть', 'err');
    const list = [...S.accounts, { nick: v }];
    await save({ accounts: list, active: list.length - 1 });
    $('#acc-input').value = '';
    renderAccounts(); updateChip();
    toast('Аккаунт ' + v + ' добавлен', 'ok');
  };
  $('#acc-chip').onclick = () => go('accounts');
}

// ---------- версии ----------
async function loadVersions() {
  versions = await glint.getVersions(S.snapshots);
  modVers = await glint.getMods();
  if (!versions.some((v) => v.id === S.version) && versions.length) await save({ version: versions[0].id });
  renderVersions();
}

function renderVersions() {
  $('#ver-cur').textContent = S.version;
  const list = $('#ver-list');
  list.innerHTML = '';
  versions.forEach((v) => {
    const it = document.createElement('div');
    it.className = 'ver-item' + (v.id === S.version ? ' on' : '');
    const n = document.createElement('span'); n.textContent = v.id;
    it.append(n);
    if (modVers.includes(v.id)) { const e = document.createElement('em'); e.textContent = 'мод'; it.append(e); }
    else if (v.type === 'snapshot') { const e = document.createElement('em'); e.textContent = 'снапшот'; it.append(e); }
    it.onclick = async () => { await save({ version: v.id }); renderVersions(); list.classList.remove('open'); };
    list.append(it);
  });
}

function bindVersions() {
  $('#ver-btn').onclick = (e) => { e.stopPropagation(); $('#ver-list').classList.toggle('open'); };
  document.addEventListener('click', () => $('#ver-list').classList.remove('open'));
}

// ---------- фоны ----------
function buildThumbs() {
  const box = $('#thumbs');
  Scenes.names.forEach((name, i) => {
    const d = document.createElement('div');
    d.className = 'thumb' + (i === S.background ? ' on' : '');
    const c = document.createElement('canvas'); c.width = 96; c.height = 60;
    const b = document.createElement('b'); b.textContent = name;
    d.append(c, b);
    d.onclick = async () => {
      await save({ background: i });
      Scenes.set(i);
      $$('.thumb').forEach((t, k) => t.classList.toggle('on', k === i));
    };
    box.append(d);
    setTimeout(() => Scenes.thumb(i, c), 50);
  });
}

// ---------- прокси ----------
function bindProxy() {
  const p = S.proxy;
  $('#px-on').checked = p.enabled; $('#px-host').value = p.host; $('#px-port').value = p.port;
  $('#px-user').value = p.user; $('#px-pass').value = p.pass;
  const write = () => save({ proxy: { enabled: $('#px-on').checked, host: $('#px-host').value.trim(), port: $('#px-port').value.trim(), user: $('#px-user').value, pass: $('#px-pass').value } });
  ['#px-on', '#px-host', '#px-port', '#px-user', '#px-pass'].forEach((id) => $(id).addEventListener('input', write));
  $('#px-test').onclick = async () => {
    const r = $('#px-res'); r.style.color = '#d8dcff'; r.textContent = 'Проверяю…';
    const res = await glint.testProxy($('#px-host').value.trim(), $('#px-port').value.trim());
    r.style.color = res.ok ? '#59e3a5' : '#ff7d96';
    r.textContent = res.ok ? 'Доступен (' + res.ms + ' мс)' : 'Недоступен: ' + res.error;
  };
}

// ---------- настройки ----------
function bindSettings() {
  const ram = $('#ram');
  ram.value = S.ram; $('#ram-val').textContent = S.ram + ' ГБ';
  ram.oninput = () => { $('#ram-val').textContent = ram.value + ' ГБ'; save({ ram: Number(ram.value) }); };
  $('#java').value = S.javaPath || '';
  $('#java').oninput = () => save({ javaPath: $('#java').value.trim() });
  $('#use-mod').checked = S.useMod; $('#use-mod').onchange = () => save({ useMod: $('#use-mod').checked });
  $('#close-launch').checked = S.hideInGame; $('#close-launch').onchange = () => save({ hideInGame: $('#close-launch').checked });
  $('#snaps').checked = S.snapshots;
  $('#snaps').onchange = async () => { await save({ snapshots: $('#snaps').checked }); loadVersions(); };
  $('#open-folder').onclick = () => glint.openFolder();

  glint.getModInfo().then((info) => {
    const el = $('#mod-status');
    const vs = Object.keys(info);
    if (vs.length) {
      el.style.color = '#59e3a5';
      el.textContent = 'Мод внутри лаунчера: ' + vs.join(', ') + ' - ставится в игру автоматически';
    } else {
      el.style.color = '#ff7d96';
      el.textContent = 'Мод внутри лаунчера не найден. Загрузи jar мода в репозиторий лаунчера и пересобери.';
    }
  });
}

// ---------- запуск ----------
function showProgress(text, percent) {
  $('#prog').classList.add('show');
  $('#prog-text').textContent = text;
  if (percent != null) $('#prog-fill').style.width = percent + '%';
}

function bindPlay() {
  $('#play-btn').onclick = async () => {
    if (!curAcc()) { showNickModal(); return; }
    if (busy) return;
    busy = true;
    $('#play-btn').classList.add('busy');
    $('#play-btn').firstElementChild.textContent = 'ЗАПУСК…';
    showProgress('Подготовка…', 4);
    const res = await glint.launch(S.version);
    busy = false;
    $('#play-btn').classList.remove('busy');
    $('#play-btn').firstElementChild.textContent = 'ВОЙТИ В ИГРУ';
    if (res.ok) {
      toast('Игра запущена. Удачи!', 'ok');
      setTimeout(() => $('#prog').classList.remove('show'), 2500);
    } else {
      $('#prog').classList.remove('show');
      toast(res.error, 'err');
    }
  };
  glint.on('game:progress', (d) => showProgress(d.label + ' · ' + Math.round(d.percent) + '%', d.percent));
  glint.on('game:status', (d) => showProgress(d.text));
  glint.on('settings:changed', async () => {
    S = await glint.getSettings();
    renderAccounts();
    updateChip();
  });
  glint.on('game:state', (d) => {
    if (d.state === 'closed') {
      $('#prog').classList.remove('show');
      toast(d.code ? 'Игра закрылась с ошибкой (код ' + d.code + ')' : 'Игра закрыта. С возвращением!', d.code ? 'err' : 'ok');
    }
  });
}

// ---------- снег ----------
const snow = $('#snow').getContext('2d');
const flakes = Array.from({ length: 130 }, () => ({
  x: Math.random() * 960, y: Math.random() * 600,
  s: Math.random() < 0.7 ? 2 : 4, v: 0.4 + Math.random() * 1.1, p: Math.random() * 6
}));
function drawSnow(t) {
  snow.clearRect(0, 0, 960, 600);
  flakes.forEach((f) => {
    f.y += f.v; f.x += Math.sin(t * 0.8 + f.p) * 0.35;
    if (f.y > 604) { f.y = -6; f.x = Math.random() * 960; }
    snow.fillStyle = 'rgba(255,255,255,' + (f.s === 4 ? 0.9 : 0.6) + ')';
    snow.fillRect(Math.round(f.x), Math.round(f.y), f.s, f.s);
  });
}

// ---------- главный цикл ----------
const sceneCtx = $('#scene').getContext('2d');
sceneCtx.imageSmoothingEnabled = false;
let last = performance.now();
function loop(now) {
  const dt = Math.min(0.1, (now - last) / 1000); last = now;
  const t = now / 1000;
  Scenes.draw(sceneCtx, t, dt);
  drawSnow(t);
  requestAnimationFrame(loop);
}

async function init() {
  S = await glint.getSettings();
  $('#btn-min').onclick = () => glint.minimize();
  $('#btn-close').onclick = () => glint.close();
  $$('.nav button').forEach((b) => (b.onclick = () => go(b.dataset.page)));
  buildThumbs();
  renderAccounts(); updateChip();
  bindAccounts(); bindVersions(); bindProxy(); bindSettings(); bindPlay(); bindNickModal();
  if (!curAcc()) showNickModal();
  Scenes.set(S.background, true);
  go('play');
  loadVersions();
  requestAnimationFrame(loop);
}
init();
