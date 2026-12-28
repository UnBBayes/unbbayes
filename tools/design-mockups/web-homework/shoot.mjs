// Mockups for docs/design/web-homework.md (never shipped): the real web client in headless Chromium, with the new parts added on top.
//
//   1. Build the web server's jar (web/README.md) and install the client's packages, with Playwright's Chromium.
//   2. java -jar unbbayes-web-server.jar --server.address=127.0.0.1 --server.port=18977 --unbbayes.web.limits.create-per-minute=1000
//   3. node tools/design-mockups/web-homework/shoot.mjs [part of a picture's name]
//
// It writes docs/assets/design/web-homework/{light,dark}/. The networks and their numbers come from the server; the account, the names and
// the dates are invented here. Other places: SITE, CLIENT (a web/client with its packages) and OUT.
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import { mkdirSync, readFileSync } from 'node:fs';
const W = fileURLToPath(new URL('../../../', import.meta.url));
const { chromium } = createRequire((process.env.CLIENT ?? `${W}web/client`) + '/package.json')('@playwright/test');
const OUT = process.env.OUT ?? `${W}docs/assets/design/web-homework/`, site = process.env.SITE ?? 'http://127.0.0.1:18977', only = process.argv[2] ?? '';
const words = JSON.parse(readFileSync(new URL('./words.json', import.meta.url))), CSS = readFileSync(new URL('./mock.css', import.meta.url), 'utf8');
/** The words of a language; a place in braces gets its value, by the name it has in that language. */
const say = (lang) => (key, v = {}) => words[key][lang === 'pt' ? 1 : 0].replace(/\{([^}]+)\}/g, (m, k) => v[k] ?? m);

const limits = { networks: 3, nodes: 50, compileCells: 1e6, importBytes: 262144 }, providers = [{ id: 'google', name: 'Google' }, { id: 'github', name: 'GitHub' }];
const guest = { signedIn: false, providers, guest: { networksUsed: 0, keptDays: 7, limits, signedInLimits: { networks: 200, nodes: 1000, compileCells: 1e7, importBytes: 5242880 } } };
const lima = { signedIn: true, id: 'a1', displayName: 'Prof. Lima', provider: 'google', identities: [{ provider: 'google', linkedAt: '2026-12-20T10:00:00Z' }], providers };
const post = async (p, b) => { const r = await fetch(site + p, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(b) }); if (!r.ok) throw new Error(`${p} ${r.status} ${(await r.text()).slice(0, 200)}`); return r.json(); };

/** The network of the homework, from the repository's example; the student's copy has one node more and an observation. */
async function network(name, student) {
  const f = new FormData(); f.append('file', new Blob([readFileSync(`${W}examples/bn/xml-bif/WetGrass.xml`)]), 'WetGrass.xml');
  const { id } = await (await fetch(`${site}/api/networks/import`, { method: 'POST', body: f })).json(), act = (a, args) => post(`/api/v1/networks/${id}/actions/${a}`, args);
  await act('rename_network', { name });
  for (const [n, x, y] of [['Cloudy', 420, 200], ['Sprinkler', 200, 400], ['Rain', 640, 400], ['Wet', 420, 600]]) await act('move_node', { name: n, x, y });
  if (student) {
    await act('add_node', { name: 'Season', states: ['Dry', 'Rainy'] }); await act('move_node', { name: 'Season', x: 420, y: 20 });
    await act('set_cpt', { node: 'Season', probabilities: [0.6, 0.4] }); await act('add_edge', { from: 'Season', to: 'Cloudy' });
    await act('set_cpt', { node: 'Cloudy', probabilities: [[0.3, 0.7], [0.8, 0.2]] }); await act('set_evidence', { evidence: { Wet: 'Yes' } });
  }
  return id;
}
const NET = { en: 'Wet grass', pt: 'Grama molhada' }, TASK = { en: 'Add the season as a cause of Cloudy and set its tables. Then observe that the grass is wet: how likely is rain now?', pt: 'Acrescente a estação do ano como causa de Cloudy e preencha as tabelas. Depois observe que a grama está molhada: qual é agora a probabilidade de chuva?' };
const ids = {}; for (const l of ['en', 'pt']) ids[l] = { teacher: await network(NET[l], false), student: await network(NET[l], true) };
const V = { teacher: 'Prof. Lima', professor: 'Prof. Lima', network: NET.en, rede: NET.pt, date: '29 Jan 2027', data: '29 de jan. de 2027', time: '14:20', hora: '14:20', student: 'Carla', aluno: 'Carla', title: 'Wet grass and the season', 'título': 'A grama molhada e a estação' };
const at = (en, pt) => ({ ...V, date: en, data: pt });

const icon = (d) => `<svg class="ub-icon" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
const info = icon('<circle cx="12" cy="12" r="10"/><path d="M12 16v-4M12 8h.01"/>');
const eye = icon('<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>');
const btn = (t, primary, extra = '') => `<button type="button" class="ub-button${primary ? ' primary' : ''}" ${extra}>${t}</button>`;
const x = '<button type="button" class="ub-icon-button">✕</button>';
const strip = (t, buttons = []) => `<aside class="guest-banner hw-strip">${info}<p>${t}</p>${buttons.map((b) => btn(...b)).join('')}</aside>`;
const dialog = (title, body, buttons, cls = '') => `<div class="ub-dialog-backdrop"><div class="ub-dialog hw-dialog ${cls}" role="dialog"><div class="hw-head"><h2>${title}</h2>${x}</div>${body}<div class="ub-dialog-buttons">${buttons.map((b) => btn(...b)).join('')}</div></div></div>`;
const sees = (t) => `<button type="button" class="hw-chip hw-sees" aria-label="${t('work.chip', V)}">${eye}<span>${t('work.chip', V)}</span></button>`;
const field = (label, inner) => `<label class="hw-field"><span>${label}</span>${inner}</label>`;

const browser = await chromium.launch();
async function open(theme, { account, lang = 'en', width = 1280, height = 800, path = '/', view }) {
  const c = await browser.newContext({ viewport: { width, height }, deviceScaleFactor: 2, locale: lang === 'pt' ? 'pt-BR' : 'en-US', colorScheme: theme }), p = await c.newPage();
  await p.addInitScript(() => sessionStorage.setItem('unbbayes.guest-banner', '1'));
  await p.route('**/api/info', async (r) => { const j = await (await r.fetch()).json(); await r.fulfill({ json: { ...j, version: '1.4.0', signIn: true, deleteAllowed: true } }); });
  await p.route('**/api/account', (r) => r.fulfill({ json: account }));
  await p.route('**/api/networks?*', (r) => r.fulfill({ json: { networks: [] } }));
  await p.routeWebSocket(/\/ws\//, (ws) => { const s = ws.connectToServer(); ws.onMessage((m) => s.send(m)); s.onMessage((m) => { try { const j = JSON.parse(m); if (j.type === 'ready' && view) { j.shared = { role: view, member: true }; m = JSON.stringify(j); } } catch { /* not ours */ } ws.send(m); }); });
  await p.goto(site + path); await p.addStyleTag({ content: CSS });
  return { c, p, t: say(lang), lang };
}
const add = (p, html, to = '.editor, .home-page') => p.evaluate(([s, to]) => { const t = document.createElement('template'); t.innerHTML = s.trim(); document.querySelector(to).append(t.content.firstElementChild); }, [html, to]);

/** The editor with a strip under its bar, a panel at the right and chips or buttons in the bar; the whole network in view. */
async function editor(theme, o) {
  const s = await open(theme, { ...o, path: `/?network=${ids[o.lang ?? 'en'][o.net]}` }), { p } = s, parts = o.parts(s.t);
  await p.waitForSelector('.belief-value'); await p.waitForTimeout(700);
  await p.evaluate(({ strips, panel, chips, bar, hint }) => {
    const h = (q) => { const t = document.createElement('template'); t.innerHTML = q.trim(); return [...t.content.children]; };
    const ed = document.querySelector('.editor'), top = ed.querySelector('.ub-topbar'), title = top.querySelector('.ub-title-button') ?? top.querySelector('.ub-title');
    document.querySelectorAll('.guest-banner:not(.hw-strip), .shared-strip').forEach((e) => e.remove());
    if (strips) top.after(...h(strips));
    if (hint) { // only for looking: no copy, export or share
      ed.querySelector('.evidence-hint').textContent = hint;
      [...ed.querySelectorAll('button')].filter((b) => /^(Export|Save evidence)/.test(b.textContent.trim()) || b.matches('.share-open')).forEach((b) => { b.disabled = true; b.style.opacity = 0.45; });
    }
    if (chips) { let beside = top.querySelector('.view-only-chip') ?? title; while (beside.parentElement !== top) beside = beside.parentElement; beside.after(...h(chips)); }
    if (bar) { const share = top.querySelector('.share-open'); if (share) share.replaceWith(...h(bar)); else top.append(...h(bar)); }
    if (panel) ed.querySelector('.editor-body').append(...h(panel));
  }, parts);
  if (p.viewportSize().width < 500) await p.locator('.evidence-tabs .ub-icon-button').evaluate((b) => b.click()).catch(() => {});
  await p.waitForTimeout(300); await p.locator('.ub-rail button').last().click(); await p.waitForTimeout(300); await p.locator('.ub-rail button').last().click(); await p.mouse.move(700, 5); await p.waitForTimeout(500);
  await p.evaluate(() => {
    const v = document.querySelector('.react-flow__viewport'), f = document.querySelector('.react-flow').getBoundingClientRect(), [, x, y, z] = v.style.transform.match(/translate\(([-\d.]+)px, ([-\d.]+)px\) scale\(([\d.]+)/).map(Number);
    const r = [...document.querySelectorAll('.react-flow__node')].map((n) => n.getBoundingClientRect()), l = Math.min(...r.map((b) => b.left)), t = Math.min(...r.map((b) => b.top)), w = Math.max(...r.map((b) => b.right)) - l, h = Math.max(...r.map((b) => b.bottom)) - t;
    const k = Math.min((f.width * 0.9) / w, (f.height * 0.84) / h, 1.15 / z), to = (o, start, size, full) => (full - size * k) / 2 - (start - o) * k;
    v.style.transform = `translate(${to(f.left + x, l, w, f.width)}px, ${to(f.top + y, t, h, f.height)}px) scale(${z * k})`; document.querySelector('.react-flow__minimap')?.remove();
  });
  if (parts.dialog) await add(p, parts.dialog);
  return s;
}
/** A page without a canvas: the bar of the start page and a main part of its own. */
async function page(theme, o) {
  const s = await open(theme, o), { p } = s; await p.waitForSelector('main'); await p.waitForTimeout(500);
  await p.evaluate((h) => { document.querySelector('main').outerHTML = h; }, o.main(s.t, s.lang)); return s;
}
const task = (l) => `<p class="hw-task">${TASK[l]}</p>`;
const start = (t, l) => `<main class="hw-page"><p class="hw-hint">${t('start.from', V)}</p><h1>${V[l === 'pt' ? 'título' : 'title']}</h1>${task(l)}<p>${t('start.sees', V)}</p><p>${t('start.age')}</p>${field(t('start.name', V), '<input type="text" value="Carla">')}${btn(t('start.start'), 1)}<p class="hw-hint">${t('start.browser')}</p></main>`;
const work = (t, l) => `<aside class="node-panel hw-panel"><div class="panel-head"><span class="panel-title">${t('work.what')}</span><span class="ub-spacer"></span>${x}</div><p><b>${V[l === 'pt' ? 'título' : 'title']}</b></p><p>${TASK[l]}</p></aside>`;
const ask = (t, cls) => dialog(t('done.title', V), `<p>${t('done.still', V)}</p><fieldset><legend>${t('done.show', V)}</legend>${['done.without', 'done.with', 'done.no'].map((k) => `<label><input type="radio" name="show">${t(k)}</label>`).join('')}</fieldset><p class="hw-hint">${t('done.typed')} ${t('done.any')}</p>`, [[t('done.back')], [t('done.go'), 1]], cls);
const people = [['Ana', 'd', '28 Jan, 18:05', '28 de jan., 18:05', '28 Jan, 18:02', '28 de jan., 18:02', 5], ['Bruno', 'w', '', '', '28 Jan, 20:41', '28 de jan., 20:41', 5], ['Carla', 's', '27 Jan, 14:20', '27 de jan., 14:20', '28 Jan, 09:12', '28 de jan., 09:12', 5], ['Davi', 'n', '', '', '', '', 4], ['Elisa', 'd', '26 Jan, 16:33', '26 de jan., 16:33', '26 Jan, 16:30', '26 de jan., 16:30', 6], ['Fábio', 'w', '', '', '25 Jan, 11:08', '25 de jan., 11:08', 4], ['Gabi', 'd', '25 Jan, 10:57', '25 de jan., 10:57', '25 Jan, 10:51', '25 de jan., 10:51', 5]];
const list = (t, l) => { const pt = l === 'pt', n = { ...V, n: 38, m: 21 };
  const row = ([who, s, de, dp, ce, cp, k]) => `<tr><td>${who}</td><td>${s === 'n' ? t('list.untouched') : s === 'w' ? t('list.working') : `<span class="hw-done">${t(s === 'd' ? 'list.done' : 'list.since', { date: de.split(', ')[0], time: de.split(', ')[1], data: dp.split(', ')[0], hora: dp.split(', ')[1] })}</span>`}</td><td>${pt ? cp : ce}</td><td class="num">${k}</td><td>${btn(t('list.look'))}</td></tr>`;
  return `<main class="hw-listpage"><div class="hw-top"><div><h1>${V[pt ? 'título' : 'title']}</h1><p class="hw-hint">${t('list.sum', n)}</p></div>${btn(t('list.copy'))}${btn('⋯')}</div><div class="hw-tools"><div role="group">${btn(t('list.all'), 1)}${btn(t('list.alldone'))}${btn(t('list.not'))}</div><label><input type="checkbox">${t('list.hide')}</label><input type="search" placeholder="${t('list.search')}"></div>
  <table class="hw-table"><thead><tr><th>${t('list.name')}</th><th>${t('list.state')}</th><th>${t('list.last')}</th><th class="num">${t('list.nodes')}</th><th></th></tr></thead><tbody>${people.map(row).join('')}</tbody></table><p class="hw-hint">${t('list.note')}</p></main>`; };
const when = { who: 'The student who works on the copy', class: 'The other students, while a copy is shown', teacher: 'The teacher, who looks at a copy' };
const board = (t) => { const s = { ...V, date2: '28 Feb 2027' }, all = [
  [when.who, [strip(t('work.strip', V), [[t('work.done'), 1]]), strip(t('work.isdone', { ...V, date: '27 Jan' }), [[t('work.change')]]), strip(t('own.asked', V), [[t('own.answer'), 1]]), strip(t('own.shown', V), [[t('own.stop')]]), strip(t('work.guestend', s), [[t('work.export')], [t('work.keep')]]), strip(t('work.untied', s), [[t('work.export')], [t('work.keep')]])]],
  [when.class, [strip(t('class.strip', V), [[t('class.look'), 1]]), strip(t('class.stripname', V), [[t('class.look'), 1]])]],
  [when.teacher, [strip(t('look.may', V), [[t('look.show'), 1]]), strip(t('look.hasnt', V), [[t('look.ask', V)]]), strip(t('look.asked', V)), strip(t('look.no', V)), strip(t('look.nowname', V), [[t('look.stop'), 1]])]]];
  return `<main class="hw-board">${all.map(([a, b]) => `<p>${a}</p>${b.map((q) => `<div class="hw-box">${q}</div>`).join('<div style="height:6px"></div>')}`).join('')}</main>`; };
const phone = { width: 375, height: 812 };

const scenes = {
  '01-give': (h) => editor(h, { account: lima, net: 'teacher', parts: (t) => ({ dialog: dialog(t('give.title', V), `<p>${t('give.intro')} ${t('give.age')}</p><div class="hw-two">${field(t('give.name'), `<input type="text" value="${V.title}">`)}${field(t('give.ends'), '<input type="text" value="29 Jan 2027">')}</div>${field(t('give.text'), `<textarea>${TASK.en}</textarea>`)}${field(t('give.you'), '<input type="text" value="Prof. Lima">')}`, [['Cancel'], [t('give.make'), 1]]) }) }),
  '02-start': (h) => page(h, { account: guest, height: 640, main: start }),
  '03-copy': (h) => editor(h, { account: guest, net: 'student', parts: (t) => ({ chips: sees(t), strips: strip(t('work.strip', V), [[t('work.done'), 1]]), panel: work(t, 'en') }) }),
  '04-done': (h) => editor(h, { account: guest, net: 'student', parts: (t) => ({ chips: sees(t), strips: strip(t('work.strip', V), [[t('work.done'), 1]]), panel: work(t, 'en'), dialog: ask(t) }) }),
  '05-list': (h) => page(h, { account: lima, height: 640, main: list }),
  '06-look': (h) => editor(h, { account: lima, net: 'student', view: 'viewer', parts: (t) => ({ chips: '<span class="hw-chip">Carla</span>', strips: strip(t('look.now'), [[t('look.stop'), 1]]), bar: `${btn(t('look.all'))}${btn('‹', 0, 'aria-label="Previous"')}<span>${t('look.of', { i: 3, n: 38 })}</span>${btn('›', 0, 'aria-label="Next"')}`, hint: t('class.hint') }) }),
  '07-class': (h) => editor(h, { account: guest, net: 'student', view: 'viewer', parts: (t) => ({ strips: strip(`${t('class.strip', V)} ${t('class.view')}`, [[t('class.back'), 1]]), hint: t('class.hint') }) }),
  '08-phone-start': (h) => page(h, { account: guest, lang: 'pt', ...phone, main: start }),
  '09-phone-copy': (h) => editor(h, { account: guest, lang: 'pt', net: 'student', ...phone, parts: (t) => ({ chips: sees(t), strips: strip(t('work.strip', V), [[t('work.what')], [t('work.done'), 1]]) }) }),
  '11-strips': (h) => page(h, { account: guest, width: 1100, height: 800, main: board }),
  '10-phone-list': (h) => page(h, { account: lima, lang: 'pt', ...phone, main: list }),
};
for (const t of ['light', 'dark']) mkdirSync(`${OUT}${t}`, { recursive: true });
const jobs = Object.entries(scenes).filter(([k]) => k.includes(only)).flatMap(([k, f]) => ['light', 'dark'].map((h) => async () => {
  try { const { c, p } = await f(h); await p.waitForTimeout(200); await p.screenshot({ path: `${OUT}${h}/${k}.png` }); await c.close(); console.log('ok', h, k); } catch (e) { console.log('FAILED', h, k, e.message.slice(0, 300)); }
}));
// three at a time: this Mac is shared
await Promise.all([0, 1, 2].map(async () => { while (jobs.length) await jobs.shift()(); }));
await browser.close();
