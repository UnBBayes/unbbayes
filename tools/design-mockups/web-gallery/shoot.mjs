// Mockups for docs/design/web-gallery.md (never shipped): the real web client in headless Chromium, with the new parts added on top.
//
//   1. Build the web server's jar (web/README.md) and install the client's packages, with Playwright's Chromium.
//   2. java -jar unbbayes-web-server.jar --server.address=127.0.0.1 --server.port=18977 --unbbayes.web.limits.create-per-minute=1000
//   3. node tools/design-mockups/web-gallery/shoot.mjs [part of a picture's name]
//
// It writes docs/assets/design/web-gallery/{light,dark}/. The networks and their numbers come from the server. The account, the role,
// the versions and the dates are answered here. Other places: SITE, CLIENT (a web/client with its packages) and OUT.
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import { readFileSync } from 'node:fs';
const W = fileURLToPath(new URL('../../../', import.meta.url));
const require = createRequire((process.env.CLIENT ?? `${W}web/client`) + '/package.json');
const { chromium } = require('@playwright/test');
const OUT = process.env.OUT ?? `${W}docs/assets/design/web-gallery/`;
const site = process.env.SITE ?? 'http://127.0.0.1:18977';
const only = process.argv[2] ?? '';

const limits = { networks: 3, nodes: 50, compileCells: 1e6, importBytes: 262144 }, inLimits = { networks: 200, nodes: 1000, compileCells: 1e7, importBytes: 5242880 };
const providers = [{ id: 'google', name: 'Google' }, { id: 'github', name: 'GitHub' }];
const guest = (used = 0) => ({ signedIn: false, providers, guest: { networksUsed: used, keptDays: 7, limits, signedInLimits: inLimits } });
const ana = { signedIn: true, id: 'a1', displayName: 'Ana Souza', provider: 'google', identities: [{ provider: 'google', linkedAt: '2026-12-20T10:00:00Z' }], providers };

// the ten models of the first version
const files = { test: null, sprinkler: 'examples/bn/xml-bif/WetGrass.xml', oil: 'examples/bn/net/oil-wildcatter.net', asia: 'examples/bn/net/asia.net', sachs: 'examples/gallery/bnlearn/sachs.net', child: 'examples/gallery/bnlearn/child.net', insurance: 'examples/gallery/bnlearn/insurance.net', alarm: 'examples/bn/net/alarm.net', hailfinder: 'examples/gallery/bnlearn/hailfinder.net', win95pts: 'examples/gallery/bnlearn/win95pts.net' };
const api = async (m, p, b) => { const r = await fetch(site + p, { method: m, headers: { 'Content-Type': 'application/json' }, body: b && JSON.stringify(b) }); if (!r.ok) throw new Error(p + ' ' + r.status + ' ' + (await r.text()).slice(0, 200)); return r.json(); };
const act = (id, a, args) => api('POST', `/api/v1/networks/${id}/actions/${a}`, args);
async function load(id) {
  // the base-rate example of #1492: 1% base rate, 80% detection, 9.6% false positives
  const path = files[id] ?? 'examples/bn/net/DiseaseTest.net';
  let text = readFileSync(W + path, 'utf8');
  if (id === 'test') text = text.replace('( 0.9 0.1 )', '( 0.8 0.2 )').replace('( 0.05 0.95 )', '( 0.096 0.904 )').replace('(400 80)', '(100 200)');
  const f = new FormData(); f.append('file', new Blob([text]), path.split('/').pop());
  const r = await (await fetch(site + '/api/networks/import', { method: 'POST', body: f })).json();
  return { id: r.id, nodes: r.data.nodes.map((n) => ({ name: n.name, x: n.x, y: n.y, parents: n.parents, type: n.type })) };
}
const M = {};
await Promise.all(Object.keys(files).map(async (k) => { M[k] = await load(k); }));
const NAMES = { en: { asia: 'Asia (chest clinic)', test: 'Medical test (base rate)' }, pt: { asia: 'Asia (clínica de tórax)', test: 'Teste médico (taxa de base)' } };
await act(M.asia.id, 'rename_network', { name: NAMES.en.asia });
await act(M.test.id, 'rename_network', { name: NAMES.en.test });
await act(M.test.id, 'set_evidence', { evidence: { Test: 'positive' } }).catch((e) => console.log('evidence', e.message));

const T = JSON.parse(readFileSync(new URL('./words.json', import.meta.url)));
const CSS = readFileSync(new URL('./mock.css', import.meta.url), 'utf8');
const browser = await chromium.launch();

async function open(theme, { account, lang = 'en', width = 1440, height = 900, path, view = null }) {
  const c = await browser.newContext({ viewport: { width, height }, deviceScaleFactor: 2, locale: lang === 'pt' ? 'pt-BR' : 'en-US', colorScheme: theme });
  const p = await c.newPage();
  await p.addInitScript(() => sessionStorage.setItem('unbbayes.guest-banner', '1'));
  await p.route('**/api/info', async (r) => { const x = await (await r.fetch()).json(); await r.fulfill({ json: { ...x, version: '1.3.0', coreVersion: '4.53.0', signIn: true, deleteAllowed: true } }); });
  await p.route('**/api/account', (r) => r.fulfill({ json: account }));
  await p.route('**/api/networks?*', (r) => r.fulfill({ json: { networks: account.guest?.networksUsed ? [{ id: 'c1', name: 'Asia (chest clinic)', version: 4, created: '2027-01-13T09:00:00Z', lastChange: '2027-01-14T10:05:00Z' }] : [] } }));
  await p.routeWebSocket(/\/ws\//, (ws) => { const s = ws.connectToServer(); ws.onMessage((m) => s.send(m)); s.onMessage((m) => { try { const j = JSON.parse(m); if (j.type === 'ready' && view) { j.shared = { role: view, member: true }; m = JSON.stringify(j); } } catch {} ws.send(m); }); });
  await p.goto(site + path);
  await p.addStyleTag({ content: CSS });
  return { c, p };
}
const icon = (d) => `<svg class="ub-icon" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
const I = { info: icon('<circle cx="12" cy="12" r="10"/><path d="M12 16v-4M12 8h.01"/>'), link: icon('<path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/>'), undo: '' };
const btn = (t, primary) => `<button type="button" class="ub-button${primary ? ' primary' : ''}">${t}</button>`;
const strip = (text, buttons, name = '') => `<aside class="guest-banner model-strip">${I.info}<p>${name && `<b>${name}</b>`}${text}</p>${buttons.map((b) => btn(b[0], b[1])).join('')}</aside>`;

/** The bars of #3034: the most likely state in the accent, the others neutral, green only for what is observed. */
const bars = (p) => p.evaluate(() => {
  for (const box of document.querySelectorAll('.belief-bars, .evidence-node')) {
    const fills = [...box.querySelectorAll(':scope .belief-fill, :scope [class*=fill]')]; if (!fills.length) continue;
    const at = fills.map((f) => f.getBoundingClientRect().width), most = Math.max(...at);
    fills.forEach((f, i) => { f.style.background = f.closest('.observed') ? 'var(--ub-evidence)' : at[i] >= most - 0.05 ? 'var(--ub-accent)' : 'var(--ub-arc)'; });
  }
});
function about(w, { copy = false, evidence, key = 'asia' }) {
  const a = w.about, m = a[key];
  return `<aside class="node-panel about-panel"><div class="panel-head"><span class="panel-title">${a.title}</span><span class="ub-spacer"></span><button class="ub-icon-button">✕</button></div>
  ${copy ? `<p>${m.copyOf} <a href="#">${a.see}</a></p>` : ''}<dl class="gallery-credit">
  <dt>${a.version}</dt><dd>${m.version}</dd><dt>${a.by}</dt><dd>${m.by}</dd><dt>${a.source}</dt><dd>${m.source}</dd><dt>${a.licence}</dt><dd>${m.licence}</dd>
  <dt>${a.start}</dt><dd>${evidence ?? a.none}</dd>${m.cite ? `<dt>${a.cite}</dt><dd>${m.cite}<br><button type="button" class="ub-button small">${a.copyCite}</button></dd>` : ''}</dl><p class="ub-hint">${a.please}</p></aside>`;
}
/** Turns the view-only editor into the page of a gallery model. */
async function modelPage(p, w, { strips, panel, key = 'asia', status, title, copy = false }) {
  await p.waitForSelector('.belief-value'); await p.waitForTimeout(700);
  await p.evaluate(({ strips, panel, w, link, info, status, title, copy }) => {
    const h = (s) => { const t = document.createElement('template'); t.innerHTML = s.trim(); return t.content.firstElementChild; };
    const ed = document.querySelector('.editor'), top = ed.querySelector('.ub-topbar');
    if (title) (top.querySelector('.ub-title-button') ?? top.querySelector('.ub-title')).textContent = title;
    if (strips) top.after(h(strips));
    const infoButton = h(`<button type="button" class="view-only-chip about-open${panel ? ' on' : ''}" aria-label="${w.about.title}">${info}<span>${w.about.chip}</span></button>`);
    const hint = ed.querySelector('.evidence-hint'); if (hint && !copy) hint.textContent = w.strip.none;
    (top.querySelector('.view-only-chip') ?? top.querySelector('.ub-title')).after(infoButton);
    const share = top.querySelector('.share-open');
    if (share && !copy) share.innerHTML = `${link}<span>${w.copyLink}</span>`;
    if (!copy) ed.querySelectorAll('.ub-rail button')[5].setAttribute('aria-disabled', 'true'); // the analyses, until #3607
    if (innerWidth < 500) { // the bar of a phone: Find, Copy link and a menu with the rest
      const find = [...top.querySelectorAll('button')].find((b) => b.querySelector('kbd') || /Find|Buscar/.test(b.textContent)), small = (b) => h(`<button type="button" class="ub-icon-button">${b.querySelector('svg').outerHTML}</button>`);
      const kept = [small(find), small(share), h('<button type="button" class="ub-icon-button phone-more">⋯</button>')];
      [...top.children].forEach((e) => { if (!e.matches('.ub-brand, .ub-logo, .view-only-chip') && !e.querySelector('.ub-logo')) e.style.display = 'none'; });
      top.append(h('<span class="ub-spacer"></span>'), ...kept);
    }
    if (panel) ed.querySelector('.editor-body').append(h(panel));
    if (status) ed.querySelector('.ub-connection').outerHTML = `<span>${status}</span>`;
  }, { strips, panel, w, link: I.link, info: I.info, status, title, copy });
  await p.waitForTimeout(400);
  if (p.viewportSize().width < 500) { await p.locator('.evidence-tabs .ub-icon-button').evaluate((b) => b.click()); await p.waitForTimeout(300); }
  await p.locator('.ub-rail button').last().click(); await p.waitForTimeout(400); await p.locator('.ub-rail button').last().click(); await p.mouse.move(700, 5); await p.waitForTimeout(500);
  // "Fit" as the page asks for it: the whole model as drawn, with a margin (today it counts the cards smaller than they are)
  await p.evaluate(() => {
    const v = document.querySelector('.react-flow__viewport'), f = document.querySelector('.react-flow').getBoundingClientRect(), [, x, y, z] = v.style.transform.match(/translate\(([-\d.]+)px, ([-\d.]+)px\) scale\(([\d.]+)/).map(Number);
    const r = [...document.querySelectorAll('.react-flow__node')].map((n) => n.getBoundingClientRect()), l = Math.min(...r.map((b) => b.left)), t = Math.min(...r.map((b) => b.top)), w = Math.max(...r.map((b) => b.right)) - l, h = Math.max(...r.map((b) => b.bottom)) - t;
    const k = Math.min((f.width * 0.92) / w, (f.height * 0.75) / h, 1), at = (o, start, size, full) => (full - size * k) / 2 - (start - o) * k;
    v.style.transform = `translate(${at(f.left + x, l, w, f.width)}px, ${at(f.top + y, t, h, f.height)}px) scale(${z * k})`;
    document.querySelector('.react-flow__minimap-mask')?.remove();
  });
  await bars(p);
}
const dialog = (title, body, buttons, cls = '') => `<div class="ub-dialog-backdrop"><div class="ub-dialog copy-dialog ${cls}" role="dialog"><div class="gallery-head"><h2>${title}</h2><button class="ub-icon-button">✕</button></div>${body}<div class="ub-dialog-buttons gallery-end">${buttons.map((b) => btn(b[0], b[1])).join('')}</div></div></div>`;
const add = (p, html) => p.evaluate((s) => { const t = document.createElement('template'); t.innerHTML = s.trim(); document.querySelector('.editor, .home-page').append(t.content.firstElementChild); }, html);

const asia = (lang, extra = {}) => ({ path: `/?network=${M.asia.id}`, lang, view: 'viewer', ...extra });
const std = (w, o = {}) => ({ strips: strip(w.strip.none + ' ' + w.strip.guest, [[w.open, 1]]), panel: about(w, {}), status: w.status, ...o });

function cards(w, who) {
  const meta = { test: [w.lgpl], sprinkler: [w.lgpl], oil: [w.lgpl], asia: [w.lgpl], sachs: [w.permitted], child: [w.permitted], insurance: [w.permitted], alarm: [w.lgpl], hailfinder: [w.permitted], win95pts: [w.permitted] };
  return Object.keys(files).map((k) => {
    const ns = M[k].nodes, xs = ns.map((n) => n.x), ys = ns.map((n) => n.y), [x0, x1, y0, y1] = [Math.min(...xs), Math.max(...xs), Math.min(...ys), Math.max(...ys)];
    const big = ns.length > 60 ? [9, 5] : ns.length > 30 ? [13, 6] : ns.length > 15 ? [17, 8] : [28, 13];
    const at = (n) => [16 + big[0] / 2 + (x1 > x0 ? ((n.x - x0) / (x1 - x0)) * (188 - big[0]) : (188 - big[0]) / 2), 10 + big[1] / 2 + (y1 > y0 ? ((n.y - y0) / (y1 - y0)) * (76 - big[1]) : (76 - big[1]) / 2)];
    const by = Object.fromEntries(ns.map((n) => [n.name, n]));
    const svg = `<svg class="home-preview" viewBox="0 0 220 96">${ns.flatMap((n) => n.parents.map((q) => { const [a, b] = [at(by[q]), at(n)]; return `<line x1="${a[0]}" y1="${a[1]}" x2="${b[0]}" y2="${b[1]}"/>`; })).join('')}${ns.map((n) => { const [x, y] = at(n); return `<rect x="${x - big[0] / 2}" y="${y - big[1] / 2}" width="${big[0]}" height="${big[1]}" rx="${big[1] / 3.5}"/>`; }).join('')}</svg>`;
    const [title, topic] = w.models[k];
    const large = who === 'guest' && ns.length > 50, mine = k === 'asia', state = mine ? (who === 'guest' ? w.browserHas : w.youHave) : '';
    return `<li class="home-example model-card">${svg}<a class="home-card-action" href="#">${title}</a><p>${w.nodes.replace('{n}', ns.length)} · ${topic}</p><p class="card-line"><span class="gallery-chip">${meta[k][0]}</span></p>${state ? `<p class="card-state">${state}</p>` : ''}<div class="card-end">${btn(large ? w.signInToCopy : mine ? w.open + '…' : w.open)}</div></li>`;
  }).join('');
}
async function gallery(p, w, who) {
  await p.waitForSelector('[role=tab]'); await p.waitForTimeout(500);
  await p.locator('[role=tab]').last().click(); await p.waitForTimeout(200);
  await p.evaluate(({ html, w }) => {
    document.querySelector('#home-list').innerHTML = `<ul class="home-examples model-cards">${html}</ul><p class="more-line">${w.more} <button type="button" class="ub-button">${w.fromUrl}</button></p>`;
    const i = document.createElement('input'); i.type = 'search'; i.placeholder = w.search; document.querySelector('.home-tabs').append(i);
  }, { html: cards(w, who), w });
  await p.mouse.move(5, 300);
  await p.evaluate((n) => { const t = document.querySelector('[role=tab]'); t.innerHTML = t.innerHTML.replace('(0)', `(${n})`); }, 1);
  await p.waitForTimeout(200);
}

const scenes = {
  '01-model': async (t) => { const w = T.en, { c, p } = await open(t, asia('en', { account: guest() })); await modelPage(p, w, std(w)); return { c, p }; },
  '02-question': async (t) => { const w = T.en, { c, p } = await open(t, { account: guest(), path: `/?network=${M.test.id}`, view: 'viewer' }); await modelPage(p, w, std(w, { panel: about(w, { key: 'test', evidence: 'Test = positive' }) })); await add(p, dialog(w.ask.title.replace('{m}', NAMES.en.test), `<p>${w.ask.own}</p><p>${w.ask.evidence}</p><p class="ub-hint">${w.ask.guest}</p>`, [[w.only], [w.open, 1]])); return { c, p }; },
  '03-shared-computer': async (t) => { const w = T.en, { c, p } = await open(t, asia('en', { account: guest(1) })); await modelPage(p, w, std(w, { strips: strip(w.strip.browser, [[w.openThat], [w.makeNew]]) })); await add(p, dialog(w.ask.title.replace('{m}', NAMES.en.asia), `<p>${w.strip.browser}</p><p class="ub-hint">${w.ask.guest}</p>`, [[w.only], [w.openThat], [w.makeNew]])); return { c, p }; },
  '04-copy-link': async (t) => { const w = T.en, { c, p } = await open(t, asia('en', { account: ana })); await modelPage(p, w, std(w, { strips: strip(w.strip.yours, [[w.openYours, 1], [w.another]]) }));
    const box = await p.locator('.share-open').boundingBox(); const l = w.link;
    await add(p, `<div class="note-beside link-note" style="top:${box.y + box.height + 8}px;right:12px"><h2>${l.title}</h2><p class="lab">${l.look}</p><div class="copy-row"><input type="text" value="https://web.unbbayes.org/g/asia@1">${btn(l.copy)}</div><p class="lab">${l.klass}</p><div class="copy-row"><input type="text" value="https://web.unbbayes.org/g/asia@1?copy=1">${btn(l.copy)}</div><p class="ub-hint">${l.stay}</p><p class="ub-hint">${l.course}</p></div>`); return { c, p }; },
  '05-state': async (t) => { const w = T.en, { c, p } = await open(t, asia('en', { account: guest() })); await modelPage(p, w, std(w)); const box = await p.locator('.belief-node').filter({ hasText: 'X' }).first().boundingBox();
    await add(p, `<div class="note-beside" style="left:${box.x + box.width + 8}px;top:${box.y}px"><p>${w.stateNote}</p>${btn(w.open, 1)}</div>`); return { c, p }; },
  '06-gallery': async (t) => { const w = T.en, { c, p } = await open(t, { account: guest(1), path: '/', height: 1290 }); await gallery(p, w, 'guest'); return { c, p }; },
  '07-copy': async (t) => { const w = T.en, { c, p } = await open(t, { account: guest(1), path: `/?network=${M.test.id}` }); await modelPage(p, w, { copy: true, strips: strip(w.strip.guestCopy, [[w.keepIt]]).replace('model-strip">', 'model-strip">').replace('</aside>', '<button class="ub-icon-button">✕</button></aside>'), panel: about(w, { copy: true, key: 'test', evidence: 'Test = positive' }) });
    await add(p, `<div class="ub-toasts"><div class="ub-toast"><span>${w.copied}</span><button class="ub-icon-button">✕</button></div></div>`); return { c, p }; },
  '08-gone': async (t) => { const w = T.en, { c, p } = await open(t, { account: ana, path: '/', height: 560 }); await p.waitForSelector('[role=tab]'); await p.evaluate(({ g }) => { document.querySelector('main').outerHTML = `<main class="link-page gone-page"><h1>${g.title}</h1><p>${g.text}</p><p>${g.yours}</p><p class="gone-buttons"><button class="ub-button primary">${g.openYours}</button><button class="ub-button">${g.browse}</button></p></main>`; }, { g: { ...w.gone, openYours: w.openYours } }); return { c, p }; },
  '09-strips': async (t) => { const w = T.en, { c, p } = await open(t, { account: guest(), path: '/', width: 1240, height: 560 }); await p.waitForSelector('[role=tab]'); const s = w.strip, d = [
      [w.who.guest, strip(s.none + ' ' + s.guest, [[w.open, 1]])], [w.who.browser, strip(s.browser, [[w.openThat], [w.makeNew]])], [w.who.browserNew, strip(s.browserNew, [[w.openThat]])],
      [w.who.large, strip(s.large, [[w.signIn, 1]])], [w.who.yours, strip(s.yours, [[w.openYours, 1], [w.another]])], [w.who.yoursNew, strip(s.yoursNew, [[w.openYours, 1]])],
      [w.who.older, strip(s.older, [[w.open, 1], [w.openOld]])], [w.who.newer, strip(s.none + ' ' + s.newer, [[w.open, 1]])]];
    await p.evaluate((h) => { document.querySelector('.home-page').innerHTML = h; }, `<div class="strip-board">${d.map(([a, b]) => `<p>${a}</p><div class="strip-box">${b}</div>`).join('')}</div>`); await p.setViewportSize({ width: 1240, height: Math.ceil(await p.evaluate(() => document.querySelector('.strip-board').getBoundingClientRect().height)) }); return { c, p }; },
  '10-phone': async (t) => { const w = T.pt, { c, p } = await open(t, asia('pt', { account: guest(), width: 375, height: 812 })); await p.evaluate(() => localStorage.setItem('x', '1')); await modelPage(p, w, std(w, { panel: null, title: NAMES.pt.asia, strips: strip(w.strip.none + ' ' + w.strip.guest, [[w.open, 1]], NAMES.pt.asia) })); return { c, p }; },
  '11-phone-question': async (t) => { const w = T.pt, { c, p } = await open(t, { account: guest(), path: `/?network=${M.test.id}`, view: 'viewer', lang: 'pt', width: 375, height: 812 }); await modelPage(p, w, std(w, { panel: null, title: NAMES.pt.test })); await add(p, dialog(w.ask.title.replace('{m}', NAMES.pt.test), `<p>${w.ask.own}</p><p>${w.ask.evidence}</p><p class="ub-hint">${w.ask.guest}</p>`, [[w.only], [w.open, 1]], 'sheet')); return { c, p }; },
  '12-phone-gallery': async (t) => { const w = T.pt, { c, p } = await open(t, { account: guest(1), path: '/', lang: 'pt', width: 375, height: 812 }); await gallery(p, w, 'guest'); await p.evaluate(() => document.querySelector('.home-tabs').scrollIntoView()); return { c, p }; },
};
const jobs = Object.entries(scenes).filter(([k]) => k.includes(only)).flatMap(([k, f]) => ['light', 'dark'].map((t) => async () => {
  try { const { c, p } = await f(t); await p.waitForTimeout(200); await p.screenshot({ path: `${OUT}${t}/${k}.png` }); await c.close(); console.log('ok', t, k); } catch (e) { console.log('FAILED', t, k, e.message.slice(0, 400)); }
}));
// four at a time: this Mac is shared
await Promise.all([0, 1, 2, 3].map(async () => { while (jobs.length) await jobs.shift()(); }));
await browser.close();
