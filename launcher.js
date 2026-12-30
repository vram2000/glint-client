const fs = require('fs');
const path = require('path');
const net = require('net');
const { execFile } = require('child_process');
const { Client, Authenticator } = require('minecraft-launcher-core');

const UA = 'GlintLauncher/1.0';
const MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
let manifestCache = null;

async function getManifest() {
  if (manifestCache) return manifestCache;
  const r = await fetch(MANIFEST, { headers: { 'User-Agent': UA } });
  if (!r.ok) throw new Error('Не удалось получить список версий');
  manifestCache = await r.json();
  return manifestCache;
}

async function getVersions(snapshots) {
  try {
    const m = await getManifest();
    return m.versions
      .filter((v) => v.type === 'release' || (snapshots && v.type === 'snapshot'))
      .map((v) => ({ id: v.id, type: v.type }));
  } catch (e) {
    // нет интернета - хотя бы две основные версии
    return [{ id: '1.21.11', type: 'release' }, { id: '1.16.5', type: 'release' }];
  }
}

async function getVersionJson(id) {
  const m = await getManifest();
  const entry = m.versions.find((v) => v.id === id);
  if (!entry) throw new Error('Версия ' + id + ' не найдена');
  const r = await fetch(entry.url, { headers: { 'User-Agent': UA } });
  if (!r.ok) throw new Error('Не удалось получить данные версии ' + id);
  return r.json();
}

async function download(url, dest) {
  const r = await fetch(url, { headers: { 'User-Agent': UA } });
  if (!r.ok) throw new Error('Не удалось скачать файл (' + r.status + ')');
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.writeFileSync(dest, Buffer.from(await r.arrayBuffer()));
}

// ---------- Java ----------
function javaMajor(javaExe) {
  return new Promise((resolve) => {
    execFile(javaExe, ['-version'], { timeout: 8000 }, (err, stdout, stderr) => {
      const t = String(stderr || stdout || '');
      const m = /version "(\d+)(?:\.(\d+))?/.exec(t);
      if (!m) return resolve(0);
      resolve(m[1] === '1' ? Number(m[2]) : Number(m[1]));
    });
  });
}

async function findJava(required, component, manual) {
  const cands = [];
  if (manual) cands.push(manual);
  const mcRuntime = path.join(process.env.APPDATA || '', '.minecraft', 'runtime');
  if (component) cands.push(path.join(mcRuntime, component, 'windows-x64', component, 'bin', 'javaw.exe'));
  try {
    for (const d of fs.readdirSync(mcRuntime)) {
      cands.push(path.join(mcRuntime, d, 'windows-x64', d, 'bin', 'javaw.exe'));
    }
  } catch (e) { /* нет папки */ }
  for (const base of [process.env['ProgramFiles'], process.env['ProgramFiles(x86)']]) {
    if (!base) continue;
    for (const vendor of ['Java', 'Eclipse Adoptium', 'Microsoft', 'Zulu', 'BellSoft', 'Amazon Corretto']) {
      try {
        const dir = path.join(base, vendor);
        for (const d of fs.readdirSync(dir)) cands.push(path.join(dir, d, 'bin', 'javaw.exe'));
      } catch (e) { /* нет */ }
    }
  }
  cands.push('javaw');

  for (const c of cands) {
    const isName = c === 'javaw';
    if (!isName && !fs.existsSync(c)) continue;
    const javaExe = isName ? 'java' : path.join(path.dirname(c), 'java.exe');
    const major = await javaMajor(fs.existsSync(javaExe) || isName ? javaExe : c);
    if (major >= required) return c;
  }
  return null;
}

// ---------- какие моды лежат в лаунчере ----------
// Любой .jar в папке resources. Версию игры берём из имени (crystalaura-1.21.4-1.0.0.jar);
// если версии в имени нет (crystalaura.jar, s1nskyaura-1.0.0.jar) - считаем, что это 1.21.11.
const MCV = /^(1\.(1[6-9]|2\d)(\.\d+)?|2[6-9]\.\d+(\.\d+)?)$/;

function jarVersion(name) {
  const all = name.match(/\d+\.\d+(?:\.\d+)?/g) || [];
  for (const v of all) if (MCV.test(v)) return v;
  return '1.21.11';
}

function cacheDir() {
  return path.join(process.env.APPDATA || '', '.minecraft', 'glint', '_cache');
}

function modVersions(resourcesDir) {
  const map = {};
  for (const dir of [resourcesDir, cacheDir()]) {   // свежие моды из кэша перекрывают вшитые
    try {
      for (const f of fs.readdirSync(dir)) {
        if (!/\.jar$/i.test(f) || /sources|-dev/i.test(f)) continue;
        map[jarVersion(f)] = path.join(dir, f);
      }
    } catch (e) { /* нет папки */ }
  }
  return map;
}

// ---------- автообновление (GitHub Releases) ----------
function updateRepo() {
  try {
    const j = JSON.parse(fs.readFileSync(path.join(__dirname, 'update.json'), 'utf8'));
    return j.repo && /^[\w.-]+\/[\w.-]+$/.test(j.repo) ? j.repo : null;
  } catch (e) {
    return null;
  }
}

async function latestRelease() {
  const repo = updateRepo();
  if (!repo) return null;
  const r = await fetch('https://api.github.com/repos/' + repo + '/releases/latest', {
    headers: { 'User-Agent': UA, Accept: 'application/vnd.github+json' }
  });
  if (!r.ok) return null;
  return r.json();
}

/** Скачивает свежий мод из последнего релиза (если вышла новая версия). Ошибки не критичны. */
async function updateModsFromRelease(emit) {
  try {
    const rel = await latestRelease();
    if (!rel) return;
    const dir = cacheDir();
    fs.mkdirSync(dir, { recursive: true });
    const stamp = path.join(dir, 'mods.json');
    let cur = {};
    try { cur = JSON.parse(fs.readFileSync(stamp, 'utf8')); } catch (e) { /* первый раз */ }
    if (cur.tag === rel.tag_name) return;
    const jars = (rel.assets || []).filter((a) => /\.jar$/i.test(a.name) && !/sources|-dev/i.test(a.name));
    if (!jars.length) return;
    emit('game:status', { text: 'Обновление мода (' + rel.tag_name + ')…' });
    for (const a of jars) await download(a.browser_download_url, path.join(dir, a.name));
    fs.writeFileSync(stamp, JSON.stringify({ tag: rel.tag_name }));
  } catch (e) { /* нет сети или нет релиза - работаем с тем, что есть */ }
}

function manualJars(gameDir) {
  try {
    return fs.readdirSync(path.join(gameDir, 'mods')).some((f) => /\.jar$/i.test(f));
  } catch (e) {
    return false;
  }
}

// версии, у которых есть мод: вшитый в лаунчер или положенный вручную в папку mods
function modBadges(resourcesDir) {
  const set = new Set(Object.keys(modVersions(resourcesDir)));
  const base = path.join(process.env.APPDATA || '', '.minecraft', 'glint');
  try {
    for (const v of fs.readdirSync(base)) {
      if (manualJars(path.join(base, v))) set.add(v);
    }
  } catch (e) { /* нет папки */ }
  return [...set];
}

// ---------- Fabric + мод ----------
async function prepareFabric(root, mc, vjson, emit) {
  emit('game:status', { text: 'Подготовка Fabric…' });
  const loadersRes = await fetch('https://meta.fabricmc.net/v2/versions/loader/' + mc, { headers: { 'User-Agent': UA } });
  if (!loadersRes.ok) throw new Error('Fabric не поддерживает версию ' + mc);
  const loaders = await loadersRes.json();
  if (!loaders.length) throw new Error('Fabric не поддерживает версию ' + mc);
  const pick = loaders.find((l) => l.loader && l.loader.stable) || loaders[0];
  const lv = pick.loader.version;
  const id = 'fabric-loader-' + lv + '-' + mc;

  const dir = path.join(root, 'versions', id);
  const file = path.join(dir, id + '.json');
  if (!fs.existsSync(file)) {
    const pr = await fetch('https://meta.fabricmc.net/v2/versions/loader/' + mc + '/' + lv + '/profile/json', { headers: { 'User-Agent': UA } });
    if (!pr.ok) throw new Error('Не удалось получить профиль Fabric');
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(file, JSON.stringify(await pr.json()));
  }

  // jar ванильной версии нужен и в папке Fabric
  const vdir = path.join(root, 'versions', mc);
  const vjar = path.join(vdir, mc + '.jar');
  const vjsonFile = path.join(vdir, mc + '.json');
  fs.mkdirSync(vdir, { recursive: true });
  if (!fs.existsSync(vjsonFile)) fs.writeFileSync(vjsonFile, JSON.stringify(vjson));
  if (!fs.existsSync(vjar)) {
    emit('game:status', { text: 'Скачивание клиента ' + mc + '…' });
    await download(vjson.downloads.client.url, vjar);
  }
  const fjar = path.join(dir, id + '.jar');
  if (!fs.existsSync(fjar)) fs.copyFileSync(vjar, fjar);
  return id;
}

async function installMods(gameDir, mc, resourcesDir, modFile, emit) {
  const mods = path.join(gameDir, 'mods');
  fs.mkdirSync(mods, { recursive: true });

  // Fabric API с Modrinth
  const hasApi = fs.readdirSync(mods).some((f) => /^fabric-api/i.test(f));
  if (!hasApi) {
    emit('game:status', { text: 'Скачивание Fabric API…' });
    const q = 'https://api.modrinth.com/v2/project/fabric-api/version?game_versions=' +
      encodeURIComponent('["' + mc + '"]') + '&loaders=' + encodeURIComponent('["fabric"]');
    const r = await fetch(q, { headers: { 'User-Agent': UA } });
    if (!r.ok) throw new Error('Не удалось получить Fabric API');
    const list = await r.json();
    if (!list.length) throw new Error('Для ' + mc + ' нет Fabric API');
    const f = list[0].files.find((x) => x.primary) || list[0].files[0];
    await download(f.url, path.join(mods, f.filename));
  }

  // наш мод (всегда свежая версия из лаунчера)
  if (modFile) {
    for (const f of fs.readdirSync(mods)) {
      if (/^crystalaura/i.test(f)) fs.unlinkSync(path.join(mods, f));
    }
    fs.copyFileSync(modFile, path.join(mods, 'crystalaura.jar'));
  }
}

// ---------- Прокси (SOCKS) ----------
function proxyArgs(p) {
  if (!p || !p.enabled || !p.host || !p.port) return [];
  const a = ['-Djava.net.useSystemProxies=false', '-DsocksProxyHost=' + p.host, '-DsocksProxyPort=' + p.port];
  if (p.user) a.push('-Djava.net.socks.username=' + p.user);
  if (p.pass) a.push('-Djava.net.socks.password=' + p.pass);
  return a;
}

function testProxy(host, port) {
  return new Promise((resolve) => {
    if (!host || !port) return resolve({ ok: false, error: 'Укажи адрес и порт' });
    const t0 = Date.now();
    const s = net.connect({ host, port, timeout: 5000 });
    s.on('connect', () => { s.destroy(); resolve({ ok: true, ms: Date.now() - t0 }); });
    s.on('timeout', () => { s.destroy(); resolve({ ok: false, error: 'Нет ответа' }); });
    s.on('error', (e) => resolve({ ok: false, error: e.code || 'Ошибка' }));
  });
}

// ---------- Запуск ----------
async function launch(s, versionId, emit, resourcesDir) {
  const acc = s.accounts[s.active] || s.accounts[0];
  if (!acc || !/^[A-Za-z0-9_]{3,16}$/.test(acc.nick)) throw new Error('Выбери аккаунт с ником 3-16 символов (буквы, цифры, _)');

  const root = path.join(process.env.APPDATA || process.cwd(), '.minecraft');
  const gameDir = path.join(root, 'glint', versionId);
  fs.mkdirSync(gameDir, { recursive: true });

  emit('game:status', { text: 'Проверка версии…' });
  const vjson = await getVersionJson(versionId);

  const required = (vjson.javaVersion && vjson.javaVersion.majorVersion) || 8;
  const component = vjson.javaVersion && vjson.javaVersion.component;
  emit('game:status', { text: 'Поиск Java ' + required + '…' });
  const java = await findJava(required, component, s.javaPath);
  if (!java) {
    throw new Error('Не найдена Java ' + required + '+. Установи её (adoptium.net) или укажи путь в Настройках.');
  }

  let custom;
  const modFile = modVersions(resourcesDir)[versionId];
  const hasManual = manualJars(gameDir);
  if (s.useMod && (modFile || hasManual)) {
    emit('game:status', { text: modFile ? 'Мод Crystal Aura найден' : 'Найдены моды в папке игры' });
    custom = await prepareFabric(root, versionId, vjson, emit);
    await installMods(gameDir, versionId, resourcesDir, modFile, emit);
  } else if (s.useMod) {
    emit('game:status', { text: 'Мод для ' + versionId + ' не найден, запуск без мода' });
  }

  const opts = {
    authorization: Authenticator.getAuth(acc.nick),
    root,
    version: Object.assign({ number: versionId, type: vjson.type === 'release' ? 'release' : 'snapshot' }, custom ? { custom } : {}),
    memory: { max: Math.max(1, Number(s.ram) || 4) + 'G', min: '1G' },
    javaPath: java,
    overrides: { gameDirectory: gameDir },
    customArgs: proxyArgs(s.proxy)
  };

  const l = new Client();
  l.on('progress', (e) => {
    if (e && e.total) emit('game:progress', { percent: Math.min(100, (e.task / e.total) * 100), label: 'Загрузка (' + e.type + ')' });
  });
  l.on('download-status', (e) => {
    if (e && e.total) emit('game:progress', { percent: Math.min(100, (e.current / e.total) * 100), label: 'Скачивание ' + (e.type || '') });
  });
  let hidden = false;
  const goIngame = () => {
    if (hidden) return;
    hidden = true;
    emit('game:state', { state: 'ingame' });
  };
  l.on('debug', (m) => emit('game:log', String(m)));
  l.on('data', (m) => {
    const t = String(m);
    emit('game:log', t);
    // игра дозагрузилась - окно Minecraft уже открыто
    if (/Sound engine started|OpenAL initialized|Backend library|Created: \d+x\d+/.test(t)) goIngame();
  });
  l.on('close', (code) => emit('game:state', { state: 'closed', code }));

  emit('game:status', { text: 'Запуск Minecraft ' + versionId + '…' });
  const proc = await l.launch(opts);
  if (!proc) throw new Error('Не удалось запустить игру. Проверь Java и интернет.');
  setTimeout(goIngame, 45000); // запасной вариант, если в логе нет нужной строки
  return proc;
}

module.exports = { getVersions, launch, testProxy, modVersions, modBadges, latestRelease, cacheDir };
