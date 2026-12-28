// The site footer, the cookie bar and what the site stores, in a real browser (issue #3558, docs/design/web-sign-in-ux.md
// §11 and §11a), with screenshots in UB_AUTH_SHOTS.
import { expect, test, type Browser, type BrowserContext, type Page } from '@playwright/test';
import { readFileSync } from 'node:fs';

import { beforeAccounts, privacyNotice, termsOfUse } from '../playwright.auth.config';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

const bar = (page: Page) => page.getByRole('region', { name: 'Cookies' });
const footer = (page: Page) => page.getByRole('contentinfo', { name: /About this site|Sobre este site/ });

/**
 * Lets the page read a changed /api/info. The server is asked once, before: a page asks several times, and a request passed
 * on to the server could still be on its way when the test ends.
 */
async function answerInfo(page: Page, change: (info: Record<string, unknown>) => Record<string, unknown>) {
  const json = change((await (await page.request.get('/api/info')).json()) as Record<string, unknown>);
  await page.route('/api/info', (route) => route.fulfill({ json }));
}

/** Tabs through the whole page: whatever has the focus must be inside the window and not under the bar. Returns the stops. */
async function tabThrough(page: Page) {
  const stops: string[] = [];
  for (let i = 0; i < 80; i++) {
    await page.keyboard.press('Tab');
    const at = await page.evaluate(() => {
      const el = document.activeElement as HTMLElement;
      const box = el.getBoundingClientRect();
      const over = document.querySelector('.cookie-bar')!;
      return {
        name: el === document.body ? '' : (el.textContent || el.getAttribute('aria-label') || el.tagName).trim(),
        covered: !over.contains(el) && box.bottom > over.getBoundingClientRect().top + 1,
      };
    });
    if (at.name === '') {
      break;
    }
    expect(at.covered, `${at.name} is under the bar`).toBe(false);
    stops.push(at.name);
  }
  return stops;
}

test('the cookie bar on a first visit, and the footer', async ({ page }) => {
  const outside: string[] = [];
  page.on('request', (r) => new URL(r.url()).hostname !== 'localhost' && outside.push(r.url()));
  await page.setViewportSize({ width: 1280, height: 560 }); // so that the page is longer than the window
  await page.goto('/');
  await expect(bar(page)).toBeVisible();
  await expect(bar(page).getByRole('link', { name: 'Privacy notice' })).toHaveAttribute('href', privacyNotice);
  await shot(page, '70-cookies-home');
  // The page grows when the server has answered about the networks. In the middle of the tabbing that would push a link that
  // has the focus already under the bar (#4133).
  await expect(page.getByRole('tab', { name: /networks \(\d+\)/ })).toBeVisible();
  const stops = await tabThrough(page);
  expect(stops.slice(0, 2)).toEqual([expect.stringContaining('Privacy notice'), 'OK']);
  expect(stops.at(-1)).toContain('User guide');
  await expect(footer(page)).toBeInViewport();
  await shot(page, '71-footer');

  const scrolled = await page.evaluate(() => scrollY);
  expect(scrolled).toBeGreaterThan(0);
  await bar(page).getByRole('button', { name: 'OK' }).click();
  await expect(bar(page)).toHaveCount(0);
  await page.keyboard.press('Tab');
  expect(await page.evaluate(() => document.activeElement?.closest('header') !== null)).toBe(true);
  await page.reload();
  await expect(footer(page)).toBeVisible();
  await expect(bar(page)).toHaveCount(0);
  await footer(page).getByRole('button', { name: 'Cookies' }).click();
  await expect(bar(page)).toBeFocused();
  expect(outside).toEqual([]);
  await page.emulateMedia({ media: 'print' });
  await expect(bar(page)).toBeHidden();
  expect(await page.evaluate(() => getComputedStyle(document.body).paddingBottom)).toBe('0px');
});

test('in the editor the bar is below the status line, and Help has the links', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  await expect(page.locator('.ub-statusbar')).toContainText(/0 nodes/);
  await expect(bar(page)).toBeVisible();
  const above = async () => {
    const status = (await page.locator('.ub-statusbar').boundingBox())!;
    const box = (await bar(page).boundingBox())!;
    expect(Math.abs(status.y + status.height - box.y)).toBeLessThanOrEqual(1);
    expect(box.y + box.height).toBeCloseTo(page.viewportSize()!.height, 0);
  };
  await above();
  await expect(footer(page)).toHaveCount(0);
  await shot(page, '72-cookies-editor');
  // the edits that were dropped stand with the notices, above the toast, and both above the bar
  const toasts = async () => {
    const [dropped, other] = await page.evaluate(() => {
      const made = [['.ub-notices', 'ub-toast problem dropped-edits'], ['.ub-toasts', 'ub-toast']].map(([region, name]) => {
        const box = document.querySelector(region!)!.appendChild(document.createElement('div'));
        box.className = name!;
        box.innerHTML = '<span>Text</span><button class="ub-button">Show</button>';
        return box;
      });
      const boxes = made.map((box) => box.getBoundingClientRect()).map(({ top, bottom }) => ({ top, bottom }));
      made.forEach((box) => box.remove());
      return boxes;
    });
    expect(other!.bottom).toBeLessThanOrEqual((await bar(page).boundingBox())!.y);
    expect(dropped!.bottom).toBeLessThanOrEqual(other!.top);
  };
  await toasts();
  await page.setViewportSize({ width: 375, height: 700 });
  await expect(above).toPass();
  await toasts();
  await shot(page, '73-cookies-editor-phone');
  await page.setViewportSize({ width: 1280, height: 800 });
  await bar(page).getByRole('button', { name: 'OK' }).click();
  await expect.poll(async () => (await page.locator('.editor').boundingBox())!.height).toBe(800);

  await page.getByRole('button', { name: 'Help' }).click();
  await expect(page.getByRole('menuitem')).toHaveText(['User guide', /Keyboard shortcuts/, 'Privacy', 'Cookies', 'Terms of use', 'Licence', 'Source']);
  await expect(page.getByRole('menuitem', { name: 'Privacy' })).toHaveAttribute('href', privacyNotice);
  await shot(page, '74-help');
  await page.getByRole('menuitem', { name: 'Cookies' }).click();
  await expect(bar(page)).toBeFocused();
});

test('in Portuguese, dark, on a phone, with the longest text', async ({ browser }) => {
  const context = await browser.newContext({ locale: 'pt-BR', colorScheme: 'dark', viewport: { width: 375, height: 700 } });
  const page = await context.newPage();
  // as on a server that counts page views; the count itself goes nowhere
  await page.route('https://count.example/**', (route) => route.abort());
  await answerInfo(page, (info) => ({ ...info, analytics: 'https://count.example/count' }));
  await page.goto('/');
  await expect(bar(page)).toContainText(/O UnBBayes usa só os cookies .* Sem anúncios\. As visitas às páginas são contadas sem cookies\./);
  expect((await bar(page).boundingBox())!.height, 'a third of the window at most').toBeLessThanOrEqual(700 / 3);
  await shot(page, '75-cookies-pt-dark-phone');
  await page.evaluate(() => scrollTo(0, document.documentElement.scrollHeight));
  // at its end the page shows the whole footer above the bar
  await expect
    .poll(async () => {
      const box = (await footer(page).boundingBox())!;
      return (await bar(page).boundingBox())!.y - (box.y + box.height);
    })
    // a page scrolls by whole pixels, so its end can be a fraction of one short
    .toBeGreaterThan(-0.5);
  await expect(footer(page)).toContainText('Código-fonte');
  // nothing wider than the phone
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(375);
  await shot(page, '76-footer-pt-dark-phone');
  const middles = await footer(page).locator('li').evaluateAll((all) => [...new Set(all.map((li) => li.getBoundingClientRect()).map((b) => Math.round(b.top + b.height / 2)))]);
  expect(middles.length).toBeGreaterThan(1);
  expect(Math.min(...middles.slice(1).map((y, i) => y - middles[i]!)), 'rows far enough apart to touch').toBeGreaterThanOrEqual(24);
  await context.close();
});

test('without a notice, or with sign-in off, there is no bar and no footer', async ({ page }) => {
  await page.goto(beforeAccounts);
  await expect(page.locator('.home-status')).toContainText('UnBBayes Web');
  await expect(bar(page).or(footer(page))).toHaveCount(0);

  await answerInfo(page, ({ privacyNotice: set, ...info }) => {
    expect(set).toBe(privacyNotice);
    return info;
  });
  await page.goto('/');
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
  await expect(page.locator('.home-status')).toContainText('UnBBayes Web');
  await expect(bar(page).or(footer(page))).toHaveCount(0);
});

/** The names under one heading of docs/privacy-inventory-web.yaml, as patterns: a name may end in `*`. */
function inventory(section: 'cookies' | 'storage') {
  const file = readFileSync(new URL('../../../docs/privacy-inventory-web.yaml', import.meta.url), 'utf8');
  const part = new RegExp(`^${section}:\\n((?:[ #].*\\n)+)`, 'm').exec(file)![1]!;
  const names = [...part.matchAll(/^ {2}- (?:name|key): "?([^"\n]+?)"?$/gm)].map((m) => m[1]!);
  expect(names.length).toBeGreaterThan(4);
  return (name: string) => names.some((n) => (n.endsWith('*') ? name.startsWith(n.slice(0, -1)) : name === n));
}

/** What the browser holds now, each checked against the inventory. */
async function stored(page: Page, context: BrowserContext) {
  const cookies = (await context.cookies()).map((c) => c.name).sort();
  const storage = (await page.evaluate(() => [...Object.keys(localStorage), ...Object.keys(sessionStorage)])).sort();
  const cookieIsListed = inventory('cookies');
  const keyIsListed = inventory('storage');
  expect(cookies.filter((name) => !cookieIsListed(name)), 'cookies missing in docs/privacy-inventory-web.yaml').toEqual([]);
  expect(storage.filter((key) => !keyIsListed(key)), 'keys missing in docs/privacy-inventory-web.yaml').toEqual([]);
  return { cookies, storage };
}

/** Makes a network and changes the settings that the browser remembers. */
async function use(page: Page, start: string) {
  await page.goto(start);
  await page.getByRole('button', { name: 'Asia', exact: false }).first().click();
  await expect(page.locator('.react-flow__node')).toHaveCount(8);
  await page.getByRole('button', { name: 'Compact' }).click();
  await page.getByRole('button', { name: /dark theme|light theme|Theme/i }).first().click();
}

test('the browser stores only what the privacy inventory lists, with sign-in off and on', async ({ browser }) => {
  const visit = async (run: (page: Page, context: BrowserContext) => Promise<void>, b: Browser = browser) => {
    const context = await b.newContext();
    await run(await context.newPage(), context);
    await context.close();
  };
  await visit(async (page, context) => {
    await use(page, beforeAccounts);
    const { cookies, storage } = await stored(page, context);
    expect(cookies, 'no cookie of ours with sign-in off').toEqual([]);
    expect(storage).toEqual(expect.arrayContaining(['unbbayes.author', 'unbbayes.nodeView', 'unbbayes.recent', 'unbbayes.theme']));
    expect(storage).not.toContain('unbbayes.cookie-bar');
  });
  await visit(async (page, context) => {
    await page.goto('/');
    await bar(page).getByRole('button', { name: 'OK' }).click();
    await use(page, '/');
    const guest = await stored(page, context);
    expect(guest.cookies).toEqual(['__Host-XSRF-TOKEN', '__Host-ubb_guest']);
    expect(guest.storage).toContain('unbbayes.cookie-bar');

    await page.goto('/');
    await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
    await page.getByRole('button', { name: 'Continue with Test University' }).click();
    await page.getByRole('link', { name: 'Continue as Bruno Lima' }).click();
    await expect(page.getByRole('button', { name: 'Account: Bruno Lima' })).toBeVisible();
    // the provider of this test is on localhost too, and a cookie of its own would show here
    expect((await stored(page, context)).cookies).toContain('__Host-ubb_session');
  });
});

for (const [locale, open, line, name] of [
  ['en-US', 'Sign in', 'By signing in, you accept the Terms of use', 'Terms of use'],
  ['pt-BR', 'Entrar', 'Ao entrar, você aceita os Termos de uso', 'Termos de uso'],
]) {
  test(`the sign-in dialog and the footer name the terms of use (#3863, ${locale})`, async ({ browser }) => {
    const context = await browser.newContext({ locale, viewport: { width: 375, height: 812 } });
    const page = await context.newPage();
    await page.goto('/');
    await expect(footer(page).getByRole('link', { name })).toHaveAttribute('href', termsOfUse);
    await page.getByRole('banner').getByRole('button', { name: open }).click();
    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText(line);
    await expect(dialog.getByRole('link', { name })).toHaveAttribute('href', termsOfUse);
    await shot(page, `72-sign-in-terms-${locale}`);
    await context.close();
  });
}

for (const [locale, name, line] of [
  ['en-US', 'Guest', 'By using this site, you accept the Terms of use'],
  ['pt-BR', 'Visitante', 'Ao usar este site, você aceita os Termos de uso'],
]) {
  for (const width of [1400, 375]) {
    test(`a guest reads that using the site accepts the terms (#3863, ${locale}, ${width} px)`, async ({ browser }) => {
      const context = await browser.newContext({ locale, viewport: { width, height: 812 } });
      const page = await context.newPage();
      const banner = page.getByRole('complementary', { name, exact: true });
      const link = banner.locator(`a[href="${termsOfUse}"]`);
      const file = `${locale}-${width}`;
      await page.goto('/');
      await expect(banner).toContainText(line);
      await expect(link).toBeVisible();
      // a line of its own: it starts where the text above it does
      const left = (selector: string) => banner.locator(selector).evaluate((e) => Math.round(e.getBoundingClientRect().left));
      expect(await left('.guest-terms')).toBe(await left('p'));
      await shot(page, `73-guest-terms-${file}`);
      const id = await page.evaluate(async () => {
        const made = await fetch('/api/networks', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{"name":"Rain"}' });
        return (await made.json()).id;
      });
      await page.goto(`/?network=${id}`);
      await expect(banner).toContainText(line);
      await expect(link).toBeVisible();
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
      await shot(page, `74-guest-terms-editor-${file}`);
      await context.close();
    });
  }
}
