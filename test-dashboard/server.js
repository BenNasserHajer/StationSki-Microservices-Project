// Serveur du tableau de bord de tests : exécute les scénarios sur la Gateway
// et envoie les résultats en direct à la page web (Server-Sent Events).
// Aucune dépendance npm : uniquement Node.js.
const http = require('http');
const fs = require('fs');
const path = require('path');
const { suites, GW, EUREKA } = require('./suites');

const PORT = +process.env.PORT || 8090;
const DOCKER_SOCK = process.env.DOCKER_SOCKET || '/var/run/docker.sock';
const ALLOWED_CONTAINERS = ['skier-microservice', 'skier-microservice-2', 'registration-microservice', 'payment-microservice', 'mysql'];
const HISTORY_FILE = process.env.HISTORY_FILE || '/tmp/test-history.json';

let history = [];
try { history = JSON.parse(fs.readFileSync(HISTORY_FILE, 'utf8')); } catch (e) { history = []; }
let current = null;                // exécution en cours ou dernière exécution
const clients = new Set();         // navigateurs connectés (SSE)
let schedule = { minutes: +process.env.AUTO_RUN_MINUTES || 0, nextRun: null, timer: null };

const sleep = ms => new Promise(r => setTimeout(r, ms));
const send = (event, data) => {
  const msg = `event: ${event}\ndata: ${JSON.stringify(data)}\n\n`;
  for (const c of clients) c.write(msg);
};

// ---------- Docker (facultatif : arrêter / démarrer un conteneur) ----------
function docker(method, apiPath) {
  return new Promise(resolve => {
    const req = http.request({ socketPath: DOCKER_SOCK, path: apiPath, method, timeout: 30000 }, res => {
      let body = '';
      res.on('data', d => (body += d));
      res.on('end', () => resolve({ ok: res.statusCode < 300 || res.statusCode === 304, status: res.statusCode, body }));
    });
    req.on('error', e => resolve({ ok: false, status: 0, body: e.code || String(e) }));
    req.on('timeout', () => { req.destroy(); });
    req.end();
  });
}
const dockerAvailable = async () => (await docker('GET', '/_ping')).ok;

// ---------- Utilitaires de test ----------
function render(value, vars) {
  if (typeof value === 'string') {
    const whole = value.match(/^\{\{(\w+):int\}\}$/);
    if (whole) return Number(vars[whole[1]]);
    return value.replace(/\{\{(\w+)\}\}/g, (_, k) => (vars[k] !== undefined ? vars[k] : ''));
  }
  if (Array.isArray(value)) return value.map(v => render(v, vars));
  if (value && typeof value === 'object') return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, render(v, vars)]));
  return value;
}

async function http_(step, ctx) {
  const url = step.url || GW + render(step.path, ctx.vars);
  const headers = { Accept: 'application/json' };
  if (step.body !== undefined) headers['Content-Type'] = 'application/json';
  if (ctx.vars.token && !step.url) headers.Authorization = 'Bearer ' + ctx.vars.token;
  const body = step.body !== undefined ? JSON.stringify(render(step.body, ctx.vars)) : undefined;
  const started = Date.now();
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 30000);
  try {
    const res = await fetch(url, { method: step.method, headers, body, signal: ctrl.signal });
    const text = await res.text();
    let json = null;
    try { json = JSON.parse(text); } catch (e) { /* pas du JSON */ }
    return { url, code: res.status, ms: Date.now() - started, text, json, requestBody: body };
  } catch (e) {
    return { url, code: 0, ms: Date.now() - started, text: '', json: null, requestBody: body, error: e.name === 'AbortError' ? 'délai dépassé (30 s)' : (e.cause && e.cause.code) || e.message };
  } finally { clearTimeout(timer); }
}

async function eurekaApps(ctx) {
  if (!ctx.eureka) {
    try {
      const r = await fetch(EUREKA + '/eureka/apps', { headers: { Accept: 'application/json' } });
      const j = await r.json();
      const apps = j.applications.application || [];
      ctx.eureka = Object.fromEntries(apps.map(a => [a.name.toUpperCase(), [].concat(a.instance).filter(Boolean)]));
    } catch (e) { ctx.eureka = { error: e.message }; }
  }
  return ctx.eureka;
}

const snippet = s => (s || '').length > 700 ? s.slice(0, 700) + ' …' : (s || '');

async function runStep(step, ctx) {
  const base = { name: step.name, explain: step.explain || '', method: step.method || '', status: 'pass' };
  const started = Date.now();
  const finish = (r) => ({ ...base, ms: Date.now() - started, ...r });
  const fail = (msg, extra = {}) => finish({ status: step.optional ? 'warn' : 'fail', detail: msg, ...extra });

  if (step.needs && step.needs.some(k => !ctx.vars[k])) return finish({ status: 'skip', detail: 'Ignoré : une étape précédente a échoué (donnée manquante : ' + step.needs.filter(k => !ctx.vars[k]).join(', ') + ')' });

  if (step.eureka) {
    const apps = await eurekaApps(ctx);
    if (apps.error) return fail('Eureka injoignable : ' + apps.error);
    const inst = apps[step.eureka] || [];
    const up = inst.filter(i => i.status === 'UP').length;
    return up >= step.minUp ? finish({ detail: `${up} instance(s) UP : ` + inst.map(i => i.hostName + ':' + (i.port && i.port.$)).join(', ') }) : fail(inst.length ? `${up} instance UP sur ${inst.length}` : 'service absent de l\'annuaire');
  }

  if (step.balance) {
    const set = [...new Set(ctx.instances)];
    if (!ctx.instances.length) return finish({ status: 'skip', detail: 'Aucune réponse à analyser' });
    return set.length >= 2 ? finish({ detail: 'Instances vues : ' + set.join(' et ') }) : finish({ status: 'warn', detail: 'Une seule instance a répondu (' + set.join(', ') + '). Lance le profil lb pour la 2e instance.' });
  }

  if (step.docker) {
    if (step.docker === 'ping') return (await dockerAvailable()) ? finish({ detail: 'Docker accessible' }) : fail('Docker inaccessible : le socket n\'est pas monté dans le conteneur test-dashboard.');
    const out = [];
    for (const name of step.containers) {
      if (!ALLOWED_CONTAINERS.includes(name)) { out.push(name + ' : refusé'); continue; }
      const r = await docker('POST', `/containers/${name}/${step.docker}${step.docker === 'stop' ? '?t=5' : ''}`);
      out.push(`${name} : ${r.ok ? (step.docker === 'stop' ? 'arrêté' : 'démarré') : r.status === 404 ? 'inexistant (ignoré)' : 'erreur ' + (r.body || r.status)}`);
    }
    return finish({ detail: out.join(' · ') });
  }

  const tries = (step.retries || 0) + 1;
  let last;
  for (let i = 1; i <= tries; i++) {
    last = await http_(step, ctx);
    const okCode = step.expect.includes(last.code);
    const okText = !step.contains || last.text.toLowerCase().includes(step.contains);
    if (okCode && okText) break;
    if (i < tries) { ctx.onProgress && ctx.onProgress(`${step.name} : tentative ${i}/${tries} (code ${last.code || last.error})`); await sleep(step.delayMs || 1000); }
  }
  const info = { code: last.code, url: last.url.replace(GW, ''), request: last.requestBody || '', response: snippet(last.text) };
  if (last.error) return fail('Pas de réponse : ' + last.error, info);
  if (!step.expect.includes(last.code)) return fail(`Code ${last.code} reçu, attendu ${step.expect.join(' ou ')}`, info);
  if (step.contains && !last.text.toLowerCase().includes(step.contains)) return fail(`Le message ne contient pas « ${step.contains} »`, info);
  if (step.json) {
    for (const [k, v] of Object.entries(step.json)) {
      const got = last.json ? last.json[k] : undefined;
      if (String(got) !== String(v)) return fail(`Champ « ${k} » = ${got}, attendu ${v}`, info);
    }
  }
  if (step.capture) {
    for (const [v, key] of Object.entries(step.capture)) {
      const val = last.json && last.json[key];
      if (val === undefined || val === null) return fail(`Champ « ${key} » absent de la réponse`, info);
      ctx.vars[v] = val;
    }
  }
  if (step.collectInstance && last.json) ctx.instances.push(`${last.json.instance}`);
  return finish({ detail: step.collectInstance && last.json ? 'Instance : ' + last.json.instance + ' (port ' + last.json.port + ')' : '', ...info });
}

async function runSuites(ids, trigger) {
  const chosen = suites.filter(s => ids.includes(s.id));
  const d = new Date(); d.setDate(d.getDate() + 14);
  const p = n => String(n).padStart(2, '0');
  const days = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
  const now = new Date(); const past = new Date(); past.setDate(past.getDate() - 1);
  const ymd = x => `${x.getFullYear()}-${p(x.getMonth() + 1)}-${p(x.getDate())}`;
  const ctx = { vars: { slotDay: ymd(d), slotDow: days[d.getDay()], pastDay: ymd(past), tag: `${p(now.getHours())}h${p(now.getMinutes())}m${p(now.getSeconds())}`, nonexistent: 999999 }, instances: [] };
  const run = { id: Date.now(), trigger, startedAt: new Date().toISOString(), status: 'running', suites: chosen.map(s => ({ id: s.id, title: s.title, description: s.description, steps: [] })), counts: {} };
  current = run;
  send('run-start', run);
  ctx.onProgress = msg => send('progress', { msg });
  const t0 = Date.now();
  for (const s of chosen) {
    const sr = run.suites.find(x => x.id === s.id);
    for (let i = 0; i < s.steps.length; i++) {
      send('step-start', { suite: s.id, index: i, name: s.steps[i].name });
      let r;
      try { r = await runStep(s.steps[i], ctx); } catch (e) { r = { name: s.steps[i].name, status: 'fail', detail: 'Erreur interne : ' + e.message, ms: 0 }; }
      sr.steps.push(r);
      send('step', { suite: s.id, index: i, step: r });
    }
  }
  run.durationMs = Date.now() - t0;
  run.endedAt = new Date().toISOString();
  run.status = 'done';
  for (const s of run.suites) for (const st of s.steps) run.counts[st.status] = (run.counts[st.status] || 0) + 1;
  run.counts.total = run.suites.reduce((n, s) => n + s.steps.length, 0);
  history.unshift({ id: run.id, trigger, startedAt: run.startedAt, durationMs: run.durationMs, counts: run.counts, suites: run.suites });
  history = history.slice(0, 20);
  try { fs.writeFileSync(HISTORY_FILE, JSON.stringify(history)); } catch (e) { /* pas grave */ }
  send('run-end', run);
}

// ---------- Automatisation ----------
function setSchedule(minutes) {
  if (schedule.timer) clearInterval(schedule.timer);
  schedule.timer = null; schedule.minutes = minutes; schedule.nextRun = null;
  if (minutes > 0) {
    const tick = () => { schedule.nextRun = new Date(Date.now() + minutes * 60000).toISOString(); send('schedule', publicSchedule()); };
    schedule.timer = setInterval(async () => {
      if (!(current && current.status === 'running')) await runSuites(suites.filter(s => s.auto).map(s => s.id), 'automatique');
      tick();
    }, minutes * 60000);
    tick();
  }
  send('schedule', publicSchedule());
}
const publicSchedule = () => ({ minutes: schedule.minutes, nextRun: schedule.nextRun });

// ---------- Serveur HTTP ----------
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml' };
const readBody = req => new Promise(r => { let b = ''; req.on('data', d => (b += d)); req.on('end', () => { try { r(JSON.parse(b || '{}')); } catch (e) { r({}); } }); });
const json = (res, code, obj) => { res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8' }); res.end(JSON.stringify(obj)); };

http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  try {
    if (url.pathname === '/api/ping') return json(res, 200, { ok: true });
    if (url.pathname === '/api/suites') return json(res, 200, suites.map(s => ({ id: s.id, title: s.title, description: s.description, auto: s.auto, destructive: !!s.destructive, steps: s.steps.map(x => x.name) })));
    if (url.pathname === '/api/state') return json(res, 200, { current, schedule: publicSchedule(), docker: await dockerAvailable(), history: history.map(({ suites: _s, ...h }) => h), gateway: GW });
    if (url.pathname === '/api/history') return json(res, 200, history);
    if (url.pathname === '/api/events') {
      res.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache', Connection: 'keep-alive' });
      res.write('retry: 3000\n\n');
      clients.add(res);
      const ping = setInterval(() => res.write(': ping\n\n'), 15000);
      req.on('close', () => { clearInterval(ping); clients.delete(res); });
      return;
    }
    if (url.pathname === '/api/run' && req.method === 'POST') {
      if (current && current.status === 'running') return json(res, 409, { error: 'Un test est déjà en cours' });
      const b = await readBody(req);
      const ids = b.suites === 'all' || !b.suites ? suites.filter(s => s.auto).map(s => s.id) : [].concat(b.suites);
      runSuites(ids, 'manuel').catch(e => console.error(e));
      return json(res, 202, { started: ids });
    }
    if (url.pathname === '/api/schedule' && req.method === 'POST') { const b = await readBody(req); setSchedule(Math.max(0, +b.minutes || 0)); return json(res, 200, publicSchedule()); }
    if (url.pathname === '/api/docker' && req.method === 'POST') {
      const b = await readBody(req);
      if (!ALLOWED_CONTAINERS.includes(b.container) || !['start', 'stop'].includes(b.action)) return json(res, 400, { error: 'Conteneur ou action non autorisé' });
      const r = await docker('POST', `/containers/${b.container}/${b.action}${b.action === 'stop' ? '?t=5' : ''}`);
      return json(res, r.ok ? 200 : 500, { ok: r.ok, status: r.status, detail: r.body });
    }
    // fichiers statiques
    let file = path.join(__dirname, 'public', url.pathname === '/' ? 'index.html' : path.normalize(url.pathname).replace(/^(\.\.[/\\])+/, ''));
    if (!file.startsWith(path.join(__dirname, 'public')) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404); return res.end('Introuvable'); }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream' });
    fs.createReadStream(file).pipe(res);
  } catch (e) { json(res, 500, { error: e.message }); }
}).listen(PORT, () => {
  console.log(`Tableau de bord des tests : http://localhost:${PORT}  (Gateway : ${GW})`);
  if (schedule.minutes > 0) setSchedule(schedule.minutes);
});
