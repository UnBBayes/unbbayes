// Opening a share link and joining (issue #1349, docs/design/web-sign-in-ux.md §8), with real accounts, cookies and sockets.
import { expect, test, type Browser, type Page } from '@playwright/test';

/** Screenshots go to UB_AUTH_SHOTS. */
async function shot(page: Page, file: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${file}.png` });
  }
}

const strip = (page: Page) => page.getByRole('complementary', { name: 'Shared with you' });
const title = (page: Page, value: string) => page.getByRole('heading', { level: 1, name: value });

async function choose(page: Page, person: string) {
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

async function signIn(page: Page, person: string) {
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await choose(page, person);
}

async function signOut(page: Page, person: string) {
  await page.getByRole('button', { name: `Account: ${person}` }).click();
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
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

/** Ana, signed in, with a private network of one node. */
async function owner(browser: Browser, name: string) {
  const context = await browser.newContext();
  const page = await context.newPage();
  await signIn(page, 'Ana Souza');
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name });
  await call(page, 'POST', `/api/v1/networks/${id}/actions/add_node`, { name: 'Rain', states: ['yes', 'no'] });
  const link = async (role: string) => {
    const made = await call<{ id: string; token: string }>(page, 'POST', `/api/networks/${id}/share-links`, { role });
    return { id: made.id, path: `/n/${id}#s=${made.token}` };
  };
  return { page, id, link, close: () => context.close() };
}

test('a visitor opens a share link, signs in, joins, and keeps the network when the link is revoked', async ({ page, browser }) => {
  const ana = await owner(browser, 'Orchard');
  const link = await ana.link('editor');
  await page.goto(link.path);
  await expect(title(page, 'Orchard')).toBeVisible();
  // the token is neither in the address nor one step back
  expect(page.url()).toMatch(new RegExp(`/\\?network=${ana.id}$`));
  await page.goBack();
  expect(page.url()).toBe('about:blank');
  await page.goForward();
  await expect(strip(page)).toHaveText(/Someone shared this network with you\. You can edit it without signing in\./);
  await expect(strip(page)).not.toContainText('Ana');
  await shot(page, '50-shared-visitor');
  // clear of the card, which the opening zoom puts in the middle of the canvas
  await page.locator('.react-flow__pane').dblclick({ position: { x: 60, y: 500 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(2);

  await strip(page).getByRole('button', { name: 'Sign in' }).click();
  await choose(page, 'Bruno Lima');
  await expect(strip(page)).toHaveText(
    /Ana Souza \(Test University\) shared this network\. You can edit it\. Join to find it in Shared with me\. Ana Souza will see your name and that you sign in with Test University\./,
  );
  await shot(page, '51-shared-join');
  // opening a link never joins by itself
  expect(await call<object[]>(ana.page, 'GET', `/api/networks/${ana.id}/members`)).toEqual([]);
  await strip(page).getByRole('button', { name: 'Join' }).click();
  await expect(page.getByText('Added to Shared with me.')).toBeVisible();
  await expect(strip(page)).toHaveCount(0);
  await shot(page, '52-shared-joined');
  expect(await call<object[]>(ana.page, 'GET', `/api/networks/${ana.id}/members`)).toMatchObject([{ displayName: 'Bruno Lima', role: 'editor' }]);

  await call(ana.page, 'DELETE', `/api/networks/${ana.id}/share-links/${link.id}`);
  await page.reload();
  await expect(title(page, 'Orchard')).toBeVisible();
  await expect(strip(page)).toHaveCount(0);

  // joined, so its name does not stay in this browser
  await signOut(page, 'Bruno Lima');
  await expect(page.getByRole('heading', { name: 'UnBBayes', level: 1 })).toBeVisible();
  await expect(page.getByText('Orchard')).toHaveCount(0);
  await ana.close();
});

test('someone who may only view reads everything, tries a state, and opens a copy to change', async ({ page, browser }) => {
  const ana = await owner(browser, 'Orchard');
  const { path } = await ana.link('viewer');
  const version = async () => (await call<{ version: number }>(ana.page, 'GET', `/api/networks/${ana.id}`)).version;
  const asMade = await version();
  await page.goto(path);
  const chip = page.getByRole('button', { name: 'View only' });
  const note = page.getByRole('dialog', { name: 'View only' });
  await expect(chip).toHaveAccessibleDescription('You can view this network, not change it. To try evidence, open a copy.');
  const node = page.getByTestId('node-Rain');
  // the strip pushes the canvas down when it comes, and hover waits until the state holds still: a forced click does not
  await expect(strip(page)).toBeVisible();
  await node.getByRole('button', { name: /^yes/ }).hover();
  // forced: Playwright would wait for aria-disabled to go away, and a person clicks
  await node.getByRole('button', { name: /^yes/ }).click({ force: true });
  await expect(note).toBeVisible();
  const [beside, at] = [(await node.boundingBox())!, (await note.boundingBox())!];
  expect(at.x >= beside.x + beside.width || at.x + at.width <= beside.x || at.y >= beside.y + beside.height).toBe(true);
  await shot(page, '55-view-only-state');
  await page.keyboard.press('Escape');
  await expect(note).toHaveCount(0);
  await expect(node.getByRole('button', { name: /^yes/ })).toBeFocused();

  // nothing changes by mouse or keyboard, neither here nor for the owner
  const before = (await node.boundingBox())!;
  await page.mouse.move(before.x + 40, before.y + 12);
  await page.mouse.down();
  await page.mouse.move(before.x + 160, before.y + 90, { steps: 5 });
  await page.mouse.up();
  await node.locator('.belief-title').click();
  await expect(page.getByRole('complementary', { name: /Rain/ })).toContainText('You can view this network, not change it.');
  await shot(page, '56-view-only-panel');
  const place = () => page.locator('.react-flow__node').evaluate((e) => (e as HTMLElement).style.transform);
  const there = await place();
  await page.keyboard.press('Shift+ArrowDown');
  await page.waitForTimeout(800); // longer than a move with the keys waits for the next press
  expect(await place()).toBe(there);
  await page.keyboard.press('Delete');
  await page.locator('.react-flow__pane').dblclick({ position: { x: 60, y: 60 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  expect(await version()).toBe(asMade);

  await chip.focus();
  await page.keyboard.press('Enter');
  await expect(note.getByRole('button', { name: 'Open a copy' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByText("This is your copy, without the evidence. The original hasn't changed.")).toBeVisible();
  await expect(title(page, 'Orchard')).toBeVisible();
  await expect(chip).toHaveCount(0);
  expect(page.url()).not.toContain(ana.id);
  await page.getByTestId('node-Rain').getByRole('button', { name: /yes/ }).click();
  await expect(page.getByTestId('node-Rain')).toHaveClass(/observed/);
  await shot(page, '57-view-only-copy');
  await ana.close();
});

test('a member hears that the role changed while the network is open', async ({ page, browser }) => {
  const ana = await owner(browser, 'Orchard');
  const { path } = await ana.link('viewer');
  await signIn(page, 'Bruno Lima');
  await page.goto(path);
  await strip(page).getByRole('button', { name: 'Join' }).click();
  await expect(strip(page)).toHaveCount(0);
  const chip = page.getByRole('button', { name: 'View only' });
  await expect(chip).toBeVisible();
  const [member] = await call<{ id: string }[]>(ana.page, 'GET', `/api/networks/${ana.id}/members`);
  await call(ana.page, 'PATCH', `/api/networks/${ana.id}/members/${member.id}`, { role: 'editor' });
  await expect(page.getByText('You can now edit this network.')).toBeVisible();
  await expect(chip).toHaveCount(0);
  await page.getByTestId('node-Rain').getByRole('button', { name: /yes/ }).click();
  await expect(page.getByTestId('node-Rain')).toHaveClass(/observed/);
  await call(ana.page, 'PATCH', `/api/networks/${ana.id}/members/${member.id}`, { role: 'viewer' });
  await expect(page.getByText('You can now only view this network.')).toBeVisible();
  await expect(chip).toBeVisible();
  await shot(page, '58-role-changed');
  await ana.close();
});

test('the owner shares a network with a link, changes a role, and keeps somebody out', async ({ page, browser }) => {
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write']);
  await signIn(page, 'Ana Souza');
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name: 'Orchard' });
  await call(page, 'POST', `/api/v1/networks/${id}/actions/add_node`, { name: 'Rain', states: ['yes', 'no'] });
  await page.goto(`/?network=${id}`);
  await page.getByRole('button', { name: 'Share' }).click();
  const dialog = page.getByRole('dialog', { name: 'Share "Orchard"' });
  await expect(dialog.getByRole('button', { name: 'New link' })).toBeFocused();
  await shot(page, '60-share-empty');
  await dialog.getByRole('combobox', { name: 'What the link allows' }).selectOption('Can edit');
  await dialog.getByRole('combobox', { name: 'ends' }).selectOption('30 days');
  await dialog.getByRole('button', { name: 'New link' }).click();
  await expect(dialog.getByRole('button', { name: 'Copy' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(dialog.getByText('Link copied. Anyone with it can edit the network.')).toBeVisible();
  const link = await page.evaluate(() => navigator.clipboard.readText());

  // Bruno opens exactly what was copied
  const other = await browser.newContext();
  const bruno = await other.newPage();
  await signIn(bruno, 'Bruno Lima');
  await bruno.goto(link);
  await strip(bruno).getByRole('button', { name: 'Join' }).click();
  await expect(strip(bruno)).toHaveCount(0);
  await bruno.getByRole('button', { name: 'Share' }).click();
  await expect(bruno.getByRole('dialog', { name: 'Share' })).toHaveText('Only the owner can share this network. Ask Ana Souza.');
  await shot(bruno, '61-share-not-owner');

  // opened again, the dialog has Bruno, and the link without its address
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Share' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(dialog.getByRole('button', { name: 'Copy' })).toHaveCount(0);
  await expect(dialog).toContainText('Lost a link? Revoke it and make a new one.');
  const role = dialog.getByRole('combobox', { name: /Bruno Lima \(Test University\) · joined/ });
  await role.selectOption('Can view');
  await expect(dialog).toContainText('Bruno Lima can edit again with an edit link that still works. Revoke it first.');
  await shot(page, '62-share-people');

  await dialog.getByRole('button', { name: 'Revoke' }).click();
  await shot(page, '63-share-revoke');
  await page.getByRole('alertdialog').getByRole('button', { name: 'Revoke' }).click();
  await expect(dialog.getByRole('heading', { name: 'Links' })).toBeFocused();
  await expect(dialog).not.toContainText('can edit again');
  // until now the edit link he opened let him go on editing, as the dialog said
  await expect(bruno.getByText('You can now only view this network.')).toBeVisible();
  await dialog.getByRole('button', { name: 'Remove' }).click();
  const ask = page.getByRole('alertdialog');
  await expect(ask).toContainText("Remove Bruno Lima? Bruno Lima can't open this network any more.");
  // where the focus is as soon as the question is gone: a key pressed then must not go to the page behind (#3713)
  const focused = page.evaluate(
    () =>
      new Promise<string | null>((resolve) => {
        new MutationObserver((_, observer) => {
          if (!document.querySelector('[role=alertdialog]')) {
            observer.disconnect();
            resolve(document.activeElement!.textContent);
          }
        }).observe(document.body, { childList: true, subtree: true });
      }),
  );
  await ask.getByRole('button', { name: 'Remove' }).click();
  expect(await focused).toBe('People');
  await expect(dialog.getByRole('heading', { name: 'People' })).toBeFocused();
  await expect(dialog).not.toContainText('Bruno Lima');
  await expect(bruno.getByText('You no longer have access to this network.')).toBeVisible();
  // Tab goes round inside the dialog
  for (let i = 0; i < 8; i++) {
    await page.keyboard.press('Tab');
    expect(await dialog.evaluate((d) => d.contains(document.activeElement))).toBe(true);
  }
  await other.close();
});

test('a guest who presses Share signs in, keeps the network, and is back at Share', async ({ page }) => {
  const net = 'net\n{\n}\nnode A\n{\n states = ("a" "b");\n position = (50 50);\n}\npotential (A)\n{\n data = (0.5 0.5);\n}\n';
  await page.goto('/');
  await page.locator('input[type=file]').setInputFiles({ name: 'Picnic.net', mimeType: 'text/plain', buffer: Buffer.from(net) });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  const name = `Picnic ${Date.now()}`;
  await call(page, 'PATCH', `/api/networks/${new URL(page.url()).searchParams.get('network')}`, { name });
  await expect(title(page, name)).toBeVisible();
  const address = page.url();
  await page.getByRole('button', { name: 'Share' }).click();
  await expect(page.getByRole('dialog', { name: 'Sign in to UnBBayes' })).toContainText('Sign in to share this network with links and roles.');
  await shot(page, '64-share-guest');
  await choose(page, 'Ana Souza');
  await page.getByRole('dialog', { name: 'Keep the networks you made here?' }).getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(page.getByRole('dialog', { name: `Share "${name}"` })).toBeVisible();
  expect(page.url()).toBe(address);
  // once: not again with the next visit
  await page.reload();
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await expect(page.getByRole('button', { name: 'Share' })).toBeVisible();
  await expect(page.getByRole('dialog')).toHaveCount(0);
});

test('the Share dialog in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR', viewport: { width: 375, height: 700 } });
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  const page = await context.newPage();
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Entrar' }).click();
  await page.getByRole('button', { name: 'Continuar com Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('button', { name: 'Conta: Ana Souza' })).toBeVisible();
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name: 'Pomar' });
  await page.goto(`/?network=${id}`);
  await page.getByRole('button', { name: 'Compartilhar' }).click();
  const dialog = page.getByRole('dialog', { name: 'Compartilhar "Pomar"' });
  await dialog.getByRole('button', { name: 'Novo link' }).click();
  await expect(dialog.getByText('Copie este link agora. Você não o verá de novo.')).toBeVisible();
  expect(await dialog.evaluate((d) => d.scrollWidth <= d.clientWidth)).toBe(true);
  await shot(page, '65-share-phone-dark-pt');
  // the answer is in the window and covers no button (#4039)
  await dialog.getByRole('button', { name: 'Copiar' }).click();
  const said = dialog.getByText(/^Link copiado/);
  await expect(said).toBeInViewport({ ratio: 1 });
  await expect(page.locator('.ub-toasts')).toHaveText('');
  const box = (await said.boundingBox())!;
  for (const button of await dialog.getByRole('button').all()) {
    const other = (await button.boundingBox())!;
    const apart = other.y + other.height <= box.y || box.y + box.height <= other.y || other.x + other.width <= box.x || box.x + box.width <= other.x;
    expect(apart, await button.innerText()).toBe(true);
  }
  await shot(page, '66-share-copied-phone-dark-pt');
  await context.close();
});

test('a private network opened by a link leaves the start page when the sign-in ends', async ({ page, browser }) => {
  const ana = await owner(browser, 'Salaries');
  const { path } = await ana.link('viewer');
  await signIn(page, 'Bruno Lima');
  await page.goto(path);
  await expect(strip(page)).toContainText('You can view it.');
  await page.goto('/');
  await expect(page.getByRole('link', { name: /Salaries/ })).toBeVisible();
  await signOut(page, 'Bruno Lima');
  await expect(page.getByText('Salaries')).toHaveCount(0);
  expect(await page.evaluate(() => JSON.stringify(localStorage))).not.toContain('Salaries');

  // nor does another account find it, when the first sign-in just ran out
  await signIn(page, 'Bruno Lima');
  await page.goto(path);
  await expect(strip(page)).toBeVisible();
  await page.context().clearCookies();
  await signIn(page, 'Ana Souza');
  expect(await page.evaluate(() => localStorage.getItem('unbbayes.recent') ?? '')).not.toContain('Salaries');
  await ana.close();
});

test("a guest's network leaves the start page once it is kept", async ({ page }) => {
  const diary = `Diary ${Date.now()}`; // Ana has those of earlier runs too
  const net = 'net\n{\n}\nnode A\n{\n states = ("a" "b");\n position = (50 50);\n}\npotential (A)\n{\n data = (0.5 0.5);\n}\n';
  await page.goto('/');
  await page.locator('input[type=file]').setInputFiles({ name: 'Diary.net', mimeType: 'text/plain', buffer: Buffer.from(net) });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await call(page, 'PATCH', `/api/networks/${new URL(page.url()).searchParams.get('network')}`, { name: diary });
  await expect(title(page, diary)).toBeVisible();
  await expect.poll(() => page.evaluate(() => localStorage.getItem('unbbayes.recent'))).toContain(diary);
  await signIn(page, 'Ana Souza');
  await page.getByRole('dialog', { name: 'Keep the networks you made here?' }).getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(page.getByText("Kept 1 network. It's in My networks.")).toBeVisible();
  const row = page.getByRole('link', { name: diary });
  await expect(row).toBeVisible();
  await row.click(); // opening one's own does not note it either
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await signOut(page, 'Ana Souza');
  await expect(page.getByText(diary)).toHaveCount(0);
  expect(await page.evaluate(() => localStorage.getItem('unbbayes.recent') ?? '')).not.toContain(diary);
});

test('a revoked link has a page of its own, in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const ana = await owner(browser, 'Orchard');
  const link = await ana.link('viewer');
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR', viewport: { width: 375, height: 700 } });
  const page = await context.newPage();
  await page.goto(link.path);
  const shared = page.getByRole('complementary', { name: 'Compartilhada com você' });
  await expect(shared).toContainText('Você pode vê-la sem entrar em uma conta.');
  const button = (await shared.getByRole('button').boundingBox())!;
  expect(button.x + button.width).toBeLessThanOrEqual(375);
  await shot(page, '53-shared-phone-dark-pt');
  const [brand, only] = [(await page.locator('.ub-brand').boundingBox())!, (await page.getByRole('button', { name: 'Só leitura' }).boundingBox())!];
  expect(only.x).toBeGreaterThanOrEqual(brand.x + brand.width);
  await page.getByRole('button', { name: 'Só leitura' }).click();
  const why = page.getByRole('dialog', { name: 'Só leitura' });
  await expect(why.getByRole('button', { name: 'Abrir uma cópia' })).toBeInViewport({ ratio: 1 });
  await shot(page, '59-view-only-phone-dark-pt');
  await page.keyboard.press('Escape');

  await call(ana.page, 'DELETE', `/api/networks/${ana.id}/share-links/${link.id}`);
  await expect(page.getByRole('alert').filter({ hasText: 'Você não tem mais acesso a esta rede.' })).toBeVisible();
  await page.goto('/');
  await page.goto(link.path);
  await expect(page.getByRole('heading', { name: 'Este link não funciona' })).toBeVisible();
  await expect(page.locator('.react-flow')).toHaveCount(0);
  await shot(page, '54-link-broken-phone-dark-pt');
  await page.getByRole('link', { name: 'Ir para a página inicial' }).click();
  await expect(page).toHaveURL('/');
  await context.close();
  await ana.close();
});
