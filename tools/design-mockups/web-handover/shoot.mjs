// Mockups for docs/design/web-sign-in-ux.md, "Handing shared networks over" (never shipped): the real web client in headless Chromium,
// with the new parts put into its own dialog, strip and list.
//
//   1. Build the web server's jar (web/README.md) and install the client's packages, with Playwright's Chromium.
//   2. java -jar unbbayes-web-server.jar --server.address=127.0.0.1 --server.port=18977 --unbbayes.web.limits.create-per-minute=1000
//   3. node tools/design-mockups/web-handover/shoot.mjs [part of a picture's name]
//
// It writes docs/assets/design/web-handover/{light,dark}/. The network and its numbers come from the server; the account and the people are
// invented here, and the words are read from the design page's tables, so that a picture can't say something else than the page.
// Other places: SITE, CLIENT (a web/client with its packages) and OUT.
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import { mkdirSync, readFileSync } from 'node:fs';
const W = fileURLToPath(new URL('../../../', import.meta.url));
const { chromium } = createRequire((process.env.CLIENT ?? `${W}web/client`) + '/package.json')('@playwright/test');
const OUT = process.env.OUT ?? `${W}docs/assets/design/web-handover/`, site = process.env.SITE ?? 'http://127.0.0.1:18977', only = process.argv[2] ?? '';
const CSS = readFileSync(new URL('./mock.css', import.meta.url), 'utf8');

// the rows "| When | `English` | `Português` |" of the section, by their English text
const section = readFileSync(`${W}docs/design/web-sign-in-ux.md`, 'utf8').split('### Handing shared networks over')[1].split('\n### ')[0];
const rows = section.split('\n').filter((l) => l.startsWith('| ')).map((l) => l.split(' | ')).filter((c) => c.length === 3).map((c) => c.slice(1).map((s) => [...s.matchAll(/`([^`]+)`/g)].map((m) => m[1])));
/** The words that begin so in English, in a language, with the values put in; [brackets] of buttons fall away. */
const say = (lang) => (start, ...values) => {
  for (const fits of [(s) => s === start, (s) => s.startsWith(start)]) for (const [en, pt] of rows) {
    const i = en.findIndex((s) => fits(s.replace(/^\[|\]$/g, '')));
    if (i >= 0) return (lang === 'pt' ? pt : en)[i].replace(/^\[|\]$/g, '').replace(/\{[^}]+\}/g, () => values.shift());
  }
  throw new Error(`not on the page: ${start}`);
};

const providers = [{ id: 'google', name: 'Google' }, { id: 'github', name: 'GitHub' }];
const account = (displayName) => ({ signedIn: true, id: 'a1', displayName, provider: 'google', identities: [{ provider: 'google', linkedAt: '2026-12-02T10:00:00Z' }], providers });
const f = new FormData(); f.append('file', new Blob([readFileSync(`${W}examples/bn/xml-bif/WetGrass.xml`)]), 'WetGrass.xml');
const { id: net } = await (await fetch(`${site}/api/networks/import`, { method: 'POST', body: f })).json();
for (const [action, args] of [['rename_network', { name: 'Wet grass' }], ...[['Cloudy', 420, 60], ['Sprinkler', 200, 260], ['Rain', 640, 260], ['Wet', 420, 460]].map(([name, x, y]) => ['move_node', { name, x, y }])]) {
  const r = await fetch(`${site}/api/v1/networks/${net}/actions/${action}`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(args) });
  if (!r.ok) throw new Error(`${action} ${r.status}`);
}
const ago = (h) => new Date(Date.now() - h * 3600e3).toISOString();

const browser = await chromium.launch();
async function open(theme, { who, lang = 'en', width = 1280, height = 800, path, mine = [] }) {
  const c = await browser.newContext({ viewport: { width, height }, deviceScaleFactor: 2, locale: lang === 'pt' ? 'pt-BR' : 'en-US', colorScheme: theme }), p = await c.newPage();
  await p.addInitScript(() => { sessionStorage.setItem('unbbayes.guest-banner', '1'); localStorage.setItem('unbbayes.cookie-bar', '1'); });
  await p.route('**/api/info', async (r) => { const j = await (await r.fetch()).json(); await r.fulfill({ json: { ...j, version: '1.4.0', signIn: true, deleteAllowed: true, deleteRetentionDays: 7 } }); });
  await p.route('**/api/account', (r) => r.fulfill({ json: account(who) }));
  await p.route('**/api/account/deletion', (r) => r.fulfill({ json: { networks: 5, shared: ['x'], deletedBefore: false } }));
  await p.route('**/api/networks?*', (r) => r.fulfill({ json: /scope=shared/.test(r.request().url()) ? [] : mine }));
  await p.goto(site + path); await p.addStyleTag({ content: CSS });
  return { c, p, t: say(lang) };
}

/** The dialog. choices: for each shared network its name, the entry chosen (-1: none) and the reason below it. */
async function dialog(theme, { lang = 'en', name, choices, typed, kept, focus = 0, ...o }) {
  const s = await open(theme, { who: name, lang, path: '/account', ...o }), { p, t } = s;
  await p.getByRole('button', { name: lang === 'pt' ? 'Excluir conta…' : 'Delete account…' }).click();
  await p.waitForSelector('.delete-account form');
  if (typed) await p.fill('.delete-account input', typed);
  const waiting = choices.filter((c) => c.pick < 0).length, given = choices.filter((c) => c.pick >= 0 && c.pick < c.people.length).length, gone = kept + 1 + choices.length - given;
  const html = `<fieldset class="ho-rows"><legend>${t('The networks you shared')}</legend><p>${t('Give each one')}</p>${choices.map((c, i) => `<div class="ho-row"><label for="s${i}">${c.net}</label><select id="s${i}"><option>${t('Choose…')}</option>${c.people.map((q) => `<option>${t('Give to {name} ({Provider})', ...q)}</option>`).join('')}<option>${t('Delete for everybody')}</option></select>${c.why ? `<p class="account-invalid">${t(c.why, c.people[0][0])}</p>` : ''}</div>`).join('')}<div class="ho-row"><span class="ho-name">${lang === 'pt' ? 'Incêndio' : 'Fire alarm'}</span><span class="ho-gone">${t('Will be deleted for everybody')}</span></div></fieldset>
    <p>${t('Nobody who joined {name}', lang === 'pt' ? 'Incêndio' : 'Fire alarm')} <a href="#">${t('Go to My networks')}</a></p>
    ${waiting ? `<p><strong>${waiting === 1 ? t('1 network still') : t('{k} networks still', waiting)}</strong></p>` : `<p><strong>${t('This deletes your account and {n}', gone)}</strong> ${given === 1 ? t('1 network goes') : t('{m} networks go', given)} ${t('Your API tokens and the share')}</p>`}
    <p>${t('To keep a copy')} <button type="button" class="ub-button">${t('Download my data')}</button></p>`;
  await p.evaluate(({ html, picks, focus, data, button, below }) => {
    const d = document.querySelector('.delete-account'), lead = d.querySelector('[id$=-lead]'); d.classList.add('ho'); lead.innerHTML = html;
    d.querySelectorAll('select').forEach((s, i) => { s.selectedIndex = picks[i] + 1; });
    if (picks.some((i) => i < 0)) d.querySelector('button.danger').setAttribute('aria-disabled', 'true');
    d.querySelector('[id$=-when]').textContent = below;
    const own = document.querySelector('[aria-labelledby=account-delete]'), more = document.createElement('section');
    more.innerHTML = `<h2>${data}</h2><button type="button" class="ub-button">${button}</button>`; own.before(more);
    if (focus >= 0) d.querySelectorAll('select')[focus].focus(); else d.querySelector('input').focus();
  }, { html, picks: choices.map((c) => c.pick), focus, data: lang === 'pt' ? 'Seus dados' : 'Your data', button: t('Download my data'), below: t('Your name and the IDs', 7) });
  return s;
}
const ana = ['Ana', 'GitHub'], marcos = ['Marcos', 'Google'];
const en = { name: 'Rita Lopes', kept: 1 }, two = (a, b, why) => [{ net: 'Wet grass', people: [ana, marcos], pick: a, why }, { net: 'Chest clinic', people: [marcos], pick: b }];

const scenes = {
  '01-choose': (h) => dialog(h, { ...en, choices: two(0, -1), focus: 1 }),
  '02-ready': (h) => dialog(h, { ...en, choices: two(0, 1), typed: 'Rita Lopes', focus: -1 }),
  '03-phone': (h) => dialog(h, { ...en, lang: 'pt', width: 375, height: 860, choices: [{ net: 'Grama molhada', people: [ana, marcos], pick: 0 }, { net: 'Clínica torácica', people: [marcos], pick: -1 }], focus: 1 }),
  '04-refused': (h) => dialog(h, { ...en, choices: two(-1, 1, '{name} has no room'), typed: 'Rita Lopes', focus: 0 }),
  '05-new-owner': async (h) => {
    const s = await open(h, { who: 'Ana', path: `/?network=${net}` }), { p, t } = s;
    await p.waitForSelector('.belief-value'); await p.waitForTimeout(700);
    await p.evaluate(({ text, share }) => {
      document.querySelectorAll('.guest-banner, .shared-strip').forEach((e) => e.remove());
      const q = document.createElement('template');
      q.innerHTML = `<aside class="guest-banner ho-strip"><svg class="ub-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><path d="M12 16v-4M12 8h.01"/></svg><p>${text}</p><button type="button" class="ub-button">${share}</button><button type="button" class="ub-icon-button">✕</button></aside>`;
      document.querySelector('.editor .ub-topbar').after(q.content);
    }, { text: t('This network is yours now'), share: t('Share') });
    return s;
  },
  '06-my-networks': async (h) => {
    const row = (id, name, hours, version) => ({ id, name, version, lastChange: ago(hours), created: ago(900) });
    const s = await open(h, { who: 'Ana', path: '/', height: 760, mine: [row('n1', 'Wet grass', 76, 14), row('n2', 'Lab 3', 2, 31), row('n3', 'Student', 50, 8)] }), { p, t } = s;
    await p.waitForSelector('[data-network=n1]');
    await p.evaluate((mark) => { const li = document.querySelector('[data-network=n1]'), d = li.querySelector('.home-row-detail'); d.textContent = `${mark} · ${d.textContent}`; li.parentElement.prepend(li); }, t('Given to you'));
    await p.evaluate(() => document.querySelector('[data-network=n1]').closest('section')?.scrollIntoView({ block: 'center' }));
    return s;
  },
};
for (const t of ['light', 'dark']) mkdirSync(`${OUT}${t}`, { recursive: true });
let failed = 0;
for (const [k, scene] of Object.entries(scenes).filter(([k]) => k.includes(only))) for (const h of ['light', 'dark']) {
  try { const { c, p } = await scene(h); await p.waitForTimeout(200); await p.screenshot({ path: `${OUT}${h}/${k}.png` }); await c.close(); console.log('ok', h, k); } catch (e) { failed = 1; console.log('FAILED', h, k, e.message.slice(0, 400)); }
}
await browser.close();
process.exitCode = failed;
