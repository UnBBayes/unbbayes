// Deleting the account in a real browser (issue #3824, docs/design/web-sign-in-ux.md §9): the dialog, the tabs that were open,
// and what is left. Carla is only in this file, so that no other test loses its account.
import { expect, test, type Page } from '@playwright/test';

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

const create = async (page: Page, name: string) => (await call<{ id: string }>(page, 'POST', '/api/networks', { name })).id;
const share = async (page: Page, id: string, role: string) =>
  `/n/${id}#s=${(await call<{ token: string }>(page, 'POST', `/api/networks/${id}/share-links`, { role })).token}`;

test('a person deletes the account: its networks close, its unsent edits go, and nothing of it comes back', async ({ page, context, browser }) => {
  const ana = await (await browser.newContext()).newPage();
  await signIn(ana, 'Ana Souza');
  const others = await create(ana, "Ana's network");
  const invitation = await share(ana, others, 'editor');

  await signIn(page, 'Carla Dias');
  await page.goto('/account');
  await page.getByRole('button', { name: 'Delete account…' }).click();
  const dialog = page.getByRole('dialog', { name: 'Delete account' });
  await expect(dialog).toContainText('This deletes your account. Share links');
  await expect(dialog.getByRole('textbox')).toBeFocused();
  await shot(page, '60-delete-no-network');
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);

  const names = ['Chest clinic', 'Fire alarm', 'Sprinkler', 'Car start', 'Student', 'Weather'];
  const own: string[] = [];
  for (const name of names) {
    own.push(await create(page, name));
    await share(page, own[own.length - 1]!, 'viewer');
  }
  await call(page, 'DELETE', `/api/networks/${await create(page, 'Old one')}`);

  // a tab with one of Carla's networks, and one with Ana's, where she joined and whose last edit the server never hears
  const mine = await context.newPage();
  await mine.goto(`/?network=${own[0]}`);
  await expect(mine.getByRole('contentinfo')).toContainText('0 nodes');
  const joined = await context.newPage();
  let cut = false;
  await joined.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (!cut) {
        server.send(message);
      }
    });
  });
  await joined.goto(invitation);
  await joined.getByRole('button', { name: 'Join' }).click();
  await expect(joined.getByRole('contentinfo')).toContainText('0 nodes');
  await expect(joined.getByRole('button', { name: 'Join' })).toHaveCount(0);
  cut = true;
  await joined.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 250 } });
  await expect(joined.locator('.react-flow__node')).toHaveCount(1);

  await page.getByRole('button', { name: 'Delete account…' }).click();
  await expect(dialog).toContainText('This deletes your account and 6 networks.');
  await expect(dialog).toContainText("Networks you deleted before can't be restored any more.");
  // each shared network has a row; nobody can edit these, so there is nothing to choose
  await expect(dialog).toContainText('Will be deleted for everybody');
  await expect(dialog).toContainText('Nobody who joined the last 6 networks can edit them');
  await expect(dialog.getByRole('combobox')).toHaveCount(0);
  const confirm = dialog.getByRole('button', { name: 'Delete account' });
  await dialog.getByRole('textbox').fill('Carla');
  await page.keyboard.press('Enter');
  await expect(confirm).toHaveAttribute('aria-disabled', 'true');
  await shot(page, '61-delete-shared');
  await dialog.getByRole('textbox').fill('carla dias');
  await expect(confirm).toHaveAttribute('aria-disabled', 'false');
  await page.keyboard.press('Enter');

  // at the top, and it stays (#4039)
  const deleted = page.locator('main.home > :first-child');
  await expect(deleted).toContainText('Your account was deleted.');
  const since = Date.now();
  await expect(deleted).toContainText('Your account was deleted. Your share links and API tokens no longer work.');
  expect(new URL(page.url()).pathname).toBe('/');
  const guests = page.getByRole('complementary', { name: 'Guest' });
  await expect(guests).toHaveCount(0);
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
  await shot(page, '62-deleted');
  const size = page.viewportSize()!;
  await page.setViewportSize({ width: 1024, height: 700 });
  await expect(deleted).toBeInViewport({ ratio: 1 });
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(1024);
  await shot(page, '62b-deleted-1024');
  await page.setViewportSize(size);

  await expect(mine.getByRole('alert').filter({ hasText: 'This network was deleted.' })).toBeVisible();
  await expect(mine.getByRole('button', { name: 'Restore' })).toHaveCount(0);
  const strip = joined.getByRole('alert').filter({ hasText: "Your account was deleted, so you can't edit this network any more. 1 change wasn't saved." });
  await expect(strip).toBeVisible();
  await expect(strip.getByRole('button')).toHaveText(['Sign in']);
  await expect(joined.locator('.dropped-edits')).toHaveCount(0);
  await expect(joined.locator('.react-flow__node')).toHaveCount(0);
  await shot(joined, '63-strip');
  expect(await joined.evaluate(() => Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.')))).toEqual([]);

  // still there after 10 seconds; the line for guests comes once it is closed, and it doesn't come back
  await page.waitForTimeout(Math.max(0, since + 10_000 - Date.now()));
  await expect(deleted).toContainText('Your account was deleted.');
  await deleted.getByRole('button', { name: 'Close' }).click();
  await expect(deleted).toHaveText('');
  await expect(guests).toBeVisible();
  await page.reload();
  await expect(guests).toBeVisible();
  await expect(deleted).toHaveText('');

  // the same person at the provider is somebody new here
  await signIn(page, 'Carla Dias');
  expect(await call<unknown[]>(page, 'GET', '/api/networks?limit=50')).toEqual([]);
  // the network of somebody else is still there
  expect(await call<{ id: string }>(ana, 'GET', `/api/networks/${others}`)).toMatchObject({ id: others });
  await ana.context().close();
});

/**
 * Carla's tab in a network of Ana's, which has an edit that the server never hears of, and is offline while Carla deletes her
 * account in `page`. Returns the tab, and what brings it back online.
 */
async function offlineWhileDeleted(page: Page, ana: Page) {
  await signIn(ana, 'Ana Souza');
  const invitation = await share(ana, await create(ana, "Ana's network"), 'editor');
  await signIn(page, 'Carla Dias');
  const tab = await page.context().newPage();
  let offline = false;
  await tab.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (!offline) {
        server.send(message);
      }
    });
    const mine = !offline;
    server.onClose((code, reason) => {
      // the page doesn't hear why the server ended the connection from before
      if (!offline || !mine) {
        void ws.close({ code, reason });
      }
    });
  });
  await tab.goto(invitation);
  await tab.getByRole('button', { name: 'Join' }).click();
  await expect(tab.getByRole('button', { name: 'Join' })).toHaveCount(0);
  await expect(tab.getByRole('contentinfo')).toContainText('0 nodes');
  offline = true;
  await tab.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 250 } });
  await expect(tab.locator('.react-flow__node')).toHaveCount(1);

  await page.goto('/account');
  await page.getByRole('button', { name: 'Delete account…' }).click();
  await page.getByRole('dialog', { name: 'Delete account' }).getByRole('textbox').fill('Carla Dias');
  await page.keyboard.press('Enter');
  await expect(page.locator('main.home > :first-child')).toContainText('Your account was deleted.');
  await expect(tab.locator('.react-flow__node')).toHaveCount(1); // it has heard nothing
  await expect(tab.getByRole('alert').filter({ hasText: 'Your account was deleted' })).toHaveCount(0);
  const back = async () => {
    offline = false;
    await tab.evaluate(() => window.dispatchEvent(new Event('online')));
  };
  return { tab, back };
}

const kept = (page: Page) => page.evaluate(() => Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.')));

test('a tab that was offline while the account was deleted says so when it is back, and keeps nothing (#3848)', async ({ page, browser }) => {
  const ana = await (await browser.newContext()).newPage();
  const { tab, back } = await offlineWhileDeleted(page, ana);
  await back();
  await expect(tab.getByRole('alert').filter({ hasText: "Your account was deleted, so you can't edit this network any more. 1 change wasn't saved." })).toBeVisible();
  await expect(tab.getByText("You've been signed out.")).toHaveCount(0);
  await expect(tab.locator('.react-flow__node')).toHaveCount(0);
  expect(await kept(tab)).toEqual([]);
  await ana.context().close();
});

test('the same tab, once the person has signed in again with a new account without access (#3848)', async ({ page, browser }) => {
  const ana = await (await browser.newContext()).newPage();
  const { tab, back } = await offlineWhileDeleted(page, ana);
  await signIn(page, 'Carla Dias');
  await back();
  await expect(tab.getByRole('alert').filter({ hasText: 'You no longer have access to this network.' })).toBeVisible();
  await expect(tab.getByText('1 change may not have been saved.')).toBeVisible();
  await tab.getByRole('button', { name: 'Show', exact: true }).click();
  await expect(tab.locator('.dropped-edits li')).toHaveCount(1);
  expect(await kept(tab)).toEqual([]);
  await ana.context().close();
});

test('shared networks: one goes to somebody who can edit it, who is told, and the other is deleted (#3825)', async ({ page, browser }) => {
  const ana = await (await browser.newContext()).newPage();
  await signIn(ana, 'Ana Souza');
  await signIn(page, 'Carla Dias');
  const [kept, gone] = [await create(page, 'Sprinkler'), await create(page, 'Weather')];
  for (const id of [kept, gone]) {
    await ana.goto(await share(page, id, 'editor'));
    await ana.getByRole('button', { name: 'Join' }).click();
    await expect(ana.getByRole('button', { name: 'Join' })).toHaveCount(0);
  }
  await ana.goto(`/?network=${kept}`);
  await expect(ana.getByRole('contentinfo')).toContainText('0 nodes');

  await page.goto('/account');
  await page.getByRole('button', { name: 'Delete account…' }).click();
  const dialog = page.getByRole('dialog', { name: 'Delete account' });
  await expect(dialog.getByRole('combobox', { name: 'Sprinkler' })).toBeVisible();
  await dialog.getByRole('textbox').fill('Carla Dias');
  const confirm = dialog.getByRole('button', { name: 'Delete account' });
  await expect(confirm).toHaveAttribute('aria-disabled', 'true');
  await shot(page, '66-delete-choose');
  await dialog.getByRole('combobox', { name: 'Sprinkler' }).selectOption({ label: 'Give to Ana Souza (Test University)' });
  await dialog.getByRole('combobox', { name: 'Weather' }).selectOption({ label: 'Delete for everybody' });
  await expect(dialog).toContainText('This deletes your account and 1 network. 1 network goes to the person you chose.');
  await shot(page, '67-delete-chosen');
  await confirm.click();
  await expect(page.locator('main.home > :first-child')).toContainText('1 network went to the person you chose.');

  // Ana, who had it open, is told there and in My networks, until the line is closed
  const note = ana.getByRole('complementary', { name: 'Given to you' });
  await expect(note).toContainText('This network is yours now.');
  await shot(ana, '68-given-strip');
  await ana.goto('/');
  await expect(ana.getByRole('main')).toContainText('Given to you');
  await ana.goto(`/?network=${kept}`);
  await note.getByRole('button', { name: 'Close' }).click();
  await expect(note).toHaveCount(0);
  await ana.reload();
  await expect(ana.getByRole('contentinfo')).toContainText('0 nodes');
  await expect(note).toHaveCount(0);
  await ana.context().close();
});

test('the dialog in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR', viewport: { width: 375, height: 700 } });
  const page = await context.newPage();
  await page.goto('/account');
  await page.getByRole('main').getByRole('button', { name: 'Entrar' }).click();
  await page.getByRole('button', { name: 'Continuar com Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Carla Dias' }).click();
  await page.getByRole('button', { name: 'Excluir conta…' }).click();
  const dialog = page.getByRole('dialog', { name: 'Excluir conta' });
  await expect(dialog).toContainText('Para confirmar, digite seu nome de exibição: Carla Dias');
  const box = (await dialog.boundingBox())!;
  expect(box.x).toBeGreaterThanOrEqual(0);
  expect(box.x + box.width).toBeLessThanOrEqual(375);
  await shot(page, '64-delete-dark-pt-phone');
  await dialog.getByRole('textbox').fill('Carla Dias');
  await page.keyboard.press('Enter');
  const deleted = page.locator('main.home > :first-child');
  await expect(deleted).toContainText('Sua conta foi excluída. Seus links de compartilhamento e tokens de API não funcionam mais.');
  await expect(deleted).toBeInViewport({ ratio: 1 });
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(375);
  await shot(page, '65-deleted-dark-pt-phone');
  await context.close();
});
