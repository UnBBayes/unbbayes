// The start page's lists with sign-in on (issue #1349), in real browsers.
import { expect, test, type Locator, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

async function signIn(page: Page, person: string) {
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

/** A call of the page's own, so that it has the page's cookies and CSRF token. */
async function call<T>(page: Page, method: string, path: string, body?: unknown): Promise<T> {
  return page.evaluate(
    async ([m, p, b]) => {
      const response = await fetch(p!, { method: m!, headers: { 'Content-Type': 'application/json' }, ...(b ? { body: b } : {}) });
      if (!response.ok) {
        throw new Error(`${m} ${p} answered ${response.status}: ${await response.text()}`);
      }
      return response.status === 204 ? null : response.json();
    },
    [method, path, body === undefined ? null : JSON.stringify(body)],
  ) as Promise<T>;
}

const row = (page: Page, name: string) => page.locator('.home-rows li').filter({ hasText: name });

test('the account finds, shares, deletes and restores its networks, and somebody else finds what was shared', async ({ page, browser }) => {
  await signIn(page, 'Ana Souza');
  // the database keeps the networks of the other tests
  const [harvest, frost] = ['Harvest', 'Frost'].map((n) => `${n} ${Date.now()}`);
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name: harvest });
  await call(page, 'POST', '/api/networks', { name: frost });
  const { token } = await call<{ token: string }>(page, 'POST', `/api/networks/${id}/share-links`, { role: 'viewer' });

  const other = await browser.newContext();
  const bruno = await other.newPage();
  await signIn(bruno, 'Bruno Lima');
  await bruno.goto(`/n/${id}#s=${token}`);
  await bruno.getByRole('complementary', { name: 'Shared with you' }).getByRole('button', { name: 'Join' }).click();
  await expect(bruno.getByText('Added to Shared with me.')).toBeVisible();
  await bruno.getByRole('button', { name: 'Account: Bruno Lima' }).click();
  await bruno.getByRole('menuitem', { name: 'Shared with me' }).click();
  await expect(bruno.getByRole('tab', { name: /^Shared with me \(\d+\)$/ })).toHaveAttribute('aria-selected', 'true');
  await expect(row(bruno, harvest)).toContainText('Ana Souza (Test University) · edited');
  await expect(row(bruno, harvest)).toContainText('Can view');
  await shot(bruno, '71-shared-with-me');

  await page.getByRole('button', { name: 'Account: Ana Souza' }).click();
  await page.getByRole('menuitem', { name: 'My networks' }).click();
  await expect(row(page, harvest)).toBeVisible();
  await page.getByRole('button', { name: `Share: ${harvest}` }).click();
  await expect(page.getByRole('dialog', { name: `Share "${harvest}"` })).toContainText('Bruno Lima (Test University)');
  await page.keyboard.press('Escape');
  await expect(page.getByRole('button', { name: `Share: ${harvest}` })).toBeFocused();

  await page.getByRole('button', { name: `Delete: ${harvest}` }).click();
  const ask = page.getByRole('alertdialog');
  await expect(ask).toContainText("You can restore it for 7 days. The people you shared it with can't open it any more.");
  await shot(page, '72-delete-shared');
  await ask.getByRole('button', { name: 'Delete' }).click();
  await expect(page.getByRole('button', { name: `Restore: ${harvest}` })).toBeFocused();
  // still there after loading the page again, unlike before
  await page.reload();
  await expect(row(page, harvest)).toContainText(/deleted .*, gone on /);
  await shot(page, '70-my-networks');
  await bruno.reload();
  await expect(row(bruno, harvest)).toHaveCount(0);
  await page.getByRole('button', { name: `Restore: ${harvest}` }).click();
  await expect(row(page, harvest).getByRole('link')).toBeFocused();
  await bruno.reload();
  await expect(row(bruno, harvest)).toHaveCount(1);

  await page.getByRole('searchbox', { name: 'Search my networks' }).fill(frost.toLowerCase());
  await expect(page.locator('.home-rows li')).toHaveCount(1);
  await row(page, frost).getByRole('link').click();
  await expect(page.getByRole('heading', { level: 1, name: new RegExp(frost) })).toBeVisible();
  await other.close();
});

test('a list cleared on a shared computer leaves the network whose key is only there', async ({ page }) => {
  await page.goto('/');
  await page.evaluate(() => {
    localStorage.setItem('unbbayes.owner.lab', 'key');
    const at = (day: number) => new Date(Date.UTC(2026, 10, day)).toISOString();
    localStorage.setItem('unbbayes.recent', JSON.stringify([...Array.from({ length: 30 }, (_, i) => ({ id: `n${i}`, name: `Opened ${i}`, openedAt: at(30 - i) })), { id: 'lab', name: 'Lab model', openedAt: at(1) }]));
  });
  // one more is opened: the oldest goes, but not the one from before accounts
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  const id = new URL(page.url()).searchParams.get('network')!;
  // the editor notes it only once the server has said whose it is and who is signed in
  await expect.poll(() => page.evaluate(() => localStorage.getItem('unbbayes.recent'))).toContain(id);
  await page.goto('/');
  await expect(row(page, 'Lab model')).toContainText('made before accounts');
  const opened = page.getByRole('region', { name: 'Opened in this browser' });
  await expect(opened.getByRole('listitem')).toHaveCount(29);
  await opened.getByRole('button', { name: 'Clear list…' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Clear' }).click();
  await expect(opened).toHaveCount(0);
  await page.reload();
  await expect(row(page, 'Lab model')).toBeVisible();
  await expect(opened).toHaveCount(0);
});

for (const who of ['a guest', 'Ana Souza']) {
  test(`Browse the gallery leads ${who} from their networks to an example, by keyboard too (#4042)`, async ({ page }) => {
    await page.setViewportSize({ width: 1024, height: 768 });
    if (who === 'a guest') {
      await page.goto('/');
      await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
    } else {
      await signIn(page, who);
    }
    await call(page, 'POST', '/api/networks', { name: 'Harvest' });
    await page.goto('/');
    await expect(row(page, 'Harvest').first()).toBeVisible();
    await expect(page.getByRole('tab').first()).toHaveAttribute('aria-selected', 'true');
    await shot(page, `75-home-${who === 'a guest' ? 'guest' : 'signed-in'}`);
    const card = page.locator('.home-cards').getByRole('button', { name: 'Browse the gallery' });
    await page.getByRole('button', { name: 'Open a file…' }).focus();
    await page.keyboard.press('Tab');
    await expect(card).toBeFocused();
    await page.keyboard.press('Enter');
    const gallery = page.getByRole('tab', { name: 'Gallery (4)' });
    await expect(gallery).toBeFocused();
    await expect(gallery).toBeInViewport();
    await expect(gallery).toHaveAttribute('aria-selected', 'true');
    await shot(page, `76-gallery-${who === 'a guest' ? 'guest' : 'signed-in'}`);
    await page.reload(); // the address keeps it
    await expect(gallery).toHaveAttribute('aria-selected', 'true');
    await page.getByRole('button', { name: 'Chest clinic (Asia)' }).click();
    await expect(page.locator('.react-flow__node')).toHaveCount(8);
  });
}

test('the lists in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR', viewport: { width: 375, height: 800 } });
  const page = await context.newPage();
  await page.goto('/');
  // somebody new finds the examples
  await expect(page.getByRole('tab', { name: 'Galeria (4)' })).toHaveAttribute('aria-selected', 'true');
  // the gallery is on the first line, also with the longest names (#4042)
  for (const name of ['Uma', 'Duas', 'Três']) {
    await call(page, 'POST', '/api/networks', { name });
  }
  await page.goto('/#home-networks');
  await page.reload();
  const first = page.getByRole('tab', { name: 'As redes deste navegador (3)' });
  await expect(first).toBeInViewport();
  await shot(page, '74-guest-tabs-phone-dark-pt');
  const top = async (tab: Locator) => (await tab.boundingBox())!.y;
  const gallery = page.getByRole('tab', { name: /^Galeria/ });
  expect(await top(gallery)).toBe(await top(first));
  // on a small phone the tabs are below the first screen, so the card scrolls to them
  await page.setViewportSize({ width: 375, height: 560 });
  await page.goto('/');
  await expect(first).toHaveAttribute('aria-selected', 'true');
  await expect(gallery).not.toBeInViewport();
  // click() would scroll to the card first, and nearly to the tabs
  await page.locator('.home-cards').getByRole('button', { name: 'Ver a galeria' }).dispatchEvent('click');
  await expect(gallery).toBeFocused();
  await expect(gallery).toBeInViewport({ ratio: 1 });
  await page.setViewportSize({ width: 375, height: 800 });
  await gallery.evaluate((tab) => (tab.textContent = 'Galeria (10)')); // as many as there will be
  expect(await top(gallery)).toBe(await top(first));
  await page.getByRole('banner').getByRole('button', { name: 'Entrar' }).click();
  await page.getByRole('button', { name: 'Continuar com Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('button', { name: 'Conta: Ana Souza' })).toBeVisible();
  await call(page, 'POST', '/api/networks', { name: 'Uma rede com um nome bem comprido para uma tela tão estreita' });
  await page.goto('/#home-networks');
  await page.reload();
  await expect(row(page, 'Uma rede com um nome').first()).toBeInViewport();
  await expect(page.getByRole('tab', { name: 'Galeria (4)' })).toBeInViewport();
  expect(await page.evaluate(() => scrollY)).toBeGreaterThan(200); // down to the lists
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  await shot(page, '73-lists-phone-dark-pt');
  await context.close();
});
