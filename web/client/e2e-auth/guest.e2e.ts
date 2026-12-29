// A guest in a real browser (issue #1348, docs/design/web-sign-in-ux.md §3 and §4), with screenshots in UB_AUTH_SHOTS.
import { expect, test, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

const nodes = (page: Page) => page.locator('.react-flow__node');
async function add(page: Page, x: number, y: number) {
  // the canvas is there before the network is, and takes no double-click until then
  await expect(page.getByRole('contentinfo')).toContainText(/\d nodes?/);
  await page.locator('.react-flow__pane').dblclick({ position: { x, y } });
}

/** A network of `n` nodes with no arcs, as a file. */
function file(n: number) {
  const names = Array.from({ length: n }, (_, i) => `N${i}`);
  const net =
    'net\n{\n}\n' +
    names.map((id, i) => `node ${id}\n{\n states = ("a" "b");\n position = (${(i % 10) * 160} ${Math.floor(i / 10) * 140});\n}\n`).join('') +
    names.map((id) => `potential (${id})\n{\n data = (0.5 0.5);\n}\n`).join('');
  return { name: 'made.net', mimeType: 'text/plain', buffer: Buffer.from(net) };
}

test('a guest keeps a network, meets the limits, and deletes one to make room', async ({ page, context }) => {
  await page.goto('/');
  const banner = page.getByRole('complementary', { name: 'Guest' });
  await expect(banner).toContainText('kept for 7 days after your last edit');
  expect((await context.cookies()).some((c) => c.name === '__Host-ubb_guest')).toBe(false);
  await shot(page, '20-guest-home');

  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  expect((await context.cookies()).find((c) => c.name === '__Host-ubb_guest')).toMatchObject({ httpOnly: true, secure: true, sameSite: 'Lax' });
  await expect(banner).toBeVisible();
  await add(page, 300, 300);
  await expect(nodes(page)).toHaveCount(1);
  await shot(page, '21-guest-editor');
  await page.reload(); // the cookie opens it again
  await expect(nodes(page)).toHaveCount(1);

  // 50 nodes fit and one more does not: the dialog says why, and the network stays as it was
  await page.goto('/');
  await page.locator('input[type=file]').setInputFiles(file(50));
  await expect(nodes(page)).toHaveCount(50);
  await add(page, 5, 5);
  const dialog = page.getByRole('dialog');
  await expect(dialog).toContainText('Guest networks can have up to 50 nodes. Sign in to build up to 1000.');
  await expect(nodes(page)).toHaveCount(50);
  await shot(page, '22-guest-nodes');
  await dialog.getByRole('button', { name: 'Not now' }).click();

  await page.goto('/');
  await page.locator('input[type=file]').setInputFiles({ name: 'big.net', mimeType: 'text/plain', buffer: Buffer.alloc(300 * 1024, 'x') });
  await expect(dialog).toContainText('Guests can import files up to 256 KB.');
  await dialog.getByRole('button', { name: 'Not now' }).click();

  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  await page.goto('/');
  await expect(banner).toContainText('3 of 3 networks used.');
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(dialog).toContainText('Guests can keep 3 networks at a time.');
  await shot(page, '23-guest-networks');
  await dialog.getByRole('link', { name: 'Open my networks' }).click();
  await expect(dialog).toHaveCount(0);
  await expect(page.getByRole('tab', { name: "This browser's networks (3)" })).toBeInViewport();
  await page.getByRole('button', { name: /^Delete.*:/ }).first().click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click();
  await expect(banner).toContainText('2 of 3 networks used.');
});

test('a guest signs in from the editor and keeps the network', async ({ page }) => {
  await page.goto('/');
  await page.locator('input[type=file]').setInputFiles(file(2));
  await expect(nodes(page)).toHaveCount(2);
  const network = page.url();
  await page.goto('/');
  await page.getByRole('button', { name: 'New network' }).click(); // unnamed and empty
  await expect(page).toHaveURL(/\?network=/);
  const empty = page.url();
  await page.goto(network);
  await page.getByRole('complementary', { name: 'Guest' }).getByRole('button', { name: 'Sign in to keep them' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();

  const dialog = page.getByRole('dialog', { name: 'Keep the networks you made here?' });
  await expect(dialog.getByRole('checkbox')).toHaveCount(2);
  await expect(dialog.getByRole('checkbox', { checked: true })).toHaveCount(1);
  // the window says who signed in, and no message lies over it (#4039)
  await expect(dialog.locator('h2 + p')).toHaveText('Signed in as Ana Souza.');
  await expect(page.locator('.ub-toasts')).toHaveText('');
  await shot(page, '27-keep');
  await page.setViewportSize({ width: 1024, height: 700 });
  await expect(dialog.locator('h2 + p')).toBeInViewport({ ratio: 1 });
  await expect(dialog.getByRole('button', { name: 'Keep 1 network' })).toBeInViewport({ ratio: 1 });
  await shot(page, '27b-keep-1024');
  await page.setViewportSize({ width: 1280, height: 800 });
  await dialog.getByRole('button', { name: 'Not now' }).click();
  await expect(page.getByText('This network is from before you signed in.')).toBeVisible();
  await shot(page, '28-keep-strip');
  // with the keyboard, and the server failing once: the focus stays in the dialog
  await page.route('**/claim', (route) => route.fulfill({ status: 503, json: { code: 'storage_error', message: 'no' } }), { times: 1 });
  await page.getByRole('button', { name: 'Keep…' }).click();
  const go = dialog.getByRole('button', { name: 'Keep 1 network' });
  await expect(go).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(dialog.getByRole('alert')).toContainText('Kept 0 of 1.');
  await expect(go).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);

  await page.getByRole('button', { name: 'Keep…' }).click();
  await go.click();
  await expect(nodes(page)).toHaveCount(2); // it opens, without another click
  await expect(page.getByText("Kept 1 network. It's in My networks.")).toBeVisible(); // it came along to the new page (#4039)
  expect(page.url()).toBe(network);
  await add(page, 5, 5);
  await expect(nodes(page)).toHaveCount(3);

  await page.goto('/');
  await expect(page.getByText('1 network from before you signed in.')).toBeVisible();
  await expect(page.locator('.home-rows li').filter({ has: page.locator(`a[href="${new URL(network).search}"]`) }).getByTitle(/^2 edits · /)).toBeVisible();
  await shot(page, '29-kept-home');

  // the other one too: both are in My networks, also after loading the page again
  await page.getByRole('button', { name: 'Keep…' }).click();
  await dialog.getByRole('checkbox').check();
  await go.click();
  await expect(page.getByText('1 network from before you signed in.')).toHaveCount(0);
  await page.reload();
  await expect(page.getByRole('tab', { name: /^My networks/ })).toHaveAttribute('aria-selected', 'true');
  for (const url of [network, empty]) {
    await expect(page.locator(`.home-rows a[href="${new URL(url).search}"]`)).toBeVisible();
  }
});

test('a guest in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR' });
  const page = await context.newPage();
  await page.goto('/');
  await expect(page.getByRole('complementary', { name: 'Visitante' })).toContainText('como visitante');
  await shot(page, '24-guest-home-dark-pt');
  await page.locator('input[type=file]').setInputFiles(file(51));
  await expect(page.getByRole('dialog')).toContainText('Redes de visitantes podem ter até 50 nós.');
  await shot(page, '25-guest-nodes-dark-pt');
  await page.getByRole('dialog').getByRole('button', { name: 'Agora não' }).click();
  await page.locator('input[type=file]').setInputFiles(file(3));
  await expect(nodes(page)).toHaveCount(3);
  await page.setViewportSize({ width: 375, height: 700 });
  await expect(page.getByRole('complementary', { name: 'Visitante' })).toBeVisible();
  await shot(page, '26-guest-editor-phone-pt');
  await context.close();
});
