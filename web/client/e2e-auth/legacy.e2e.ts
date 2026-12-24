// Networks made before accounts, on a server with sign-in on (issues #1349, #2972), in real browsers.
import { expect, test, type Page } from '@playwright/test';

import { beforeAccounts } from '../playwright.auth.config';

/** Screenshots go to UB_AUTH_SHOTS. */
async function shot(page: Page, file: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${file}.png` });
  }
}

const name = (page: Page, value: string) => page.getByRole('heading', { level: 1, name: value });
const renameButton = (page: Page) => page.getByRole('button', { name: /^Rename network/ });

test('only the browser that made a network renames it, and it can undo that', async ({ page, browser, request }) => {
  // made while there were no accounts, so its maker's browser keeps an owner token
  const made = await request.post(`${beforeAccounts}/api/networks`, { data: { name: 'Garden' } });
  expect(made.ok()).toBe(true);
  const { id, ownerToken } = (await made.json()) as { id: string; ownerToken: string };
  await page.addInitScript(([key, token]) => localStorage.setItem(key, token), [`unbbayes.owner.${id}`, ownerToken]);
  await page.goto(`/?network=${id}`);

  // somebody else with the link, signed in
  const other = await browser.newContext();
  const visitor = await other.newPage();
  await visitor.goto(`/?network=${id}`);
  await visitor.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await visitor.getByRole('button', { name: 'Continue with Test University' }).click();
  await visitor.getByRole('link', { name: 'Continue as Bruno Lima' }).click();
  await expect(visitor.getByRole('button', { name: 'Account: Bruno Lima' })).toBeVisible();

  await renameButton(page).click();
  await page.getByRole('textbox', { name: 'Network name' }).fill('Orchard');
  await page.keyboard.press('Enter');
  // the visitor sees what the server accepted, not what the maker's browser shows ahead of the answer
  await expect(name(visitor, 'Orchard')).toBeVisible();
  await page.getByRole('button', { name: 'Undo', exact: true }).click();
  await expect(name(visitor, 'Garden')).toBeVisible();
  await page.getByRole('button', { name: 'Redo', exact: true }).click();
  await expect(name(visitor, 'Orchard')).toBeVisible();

  // the visitor is offered no rename, by the title or by F2, but edits the network
  await expect(renameButton(visitor)).toHaveCount(0);
  await visitor.keyboard.press('F2');
  await expect(visitor.getByRole('textbox', { name: 'Network name' })).toHaveCount(0);
  await visitor.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await other.close();
});

test('a network from before accounts keeps its link unless its maker ticks it (#3448)', async ({ page, browser, request }) => {
  const made = await request.post(`${beforeAccounts}/api/networks`, { data: { name: 'Class example' } });
  const { id, ownerToken } = (await made.json()) as { id: string; ownerToken: string };
  await page.goto('/');
  await page.evaluate(([key, token]) => localStorage.setItem(key, token), [`unbbayes.owner.${id}`, ownerToken]);
  // and one made as a guest
  const net = 'net\n{\n}\nnode A\n{\n states = ("a" "b");\n position = (50 50);\n}\npotential (A)\n{\n data = (0.5 0.5);\n}\n';
  await page.locator('input[type=file]').setInputFiles({ name: 'Mine.net', mimeType: 'text/plain', buffer: Buffer.from(net) });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await page.goto(`/?network=${id}`);
  await expect(name(page, 'Class example')).toBeVisible();
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();

  const dialog = page.getByRole('dialog', { name: 'Keep the networks you made here?' });
  const box = dialog.getByRole('checkbox', { name: /Class example/ });
  await expect(dialog.getByRole('listitem').first()).toContainText('open by link · open now');
  await expect(box).not.toBeChecked();
  await shot(page, '33-keep-open-by-link');
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.setViewportSize({ width: 375, height: 700 });
  await dialog.getByRole('button', { name: 'Keep 1 network' }).scrollIntoViewIfNeeded();
  await shot(page, '34-keep-open-by-link-phone-dark');
  await page.setViewportSize({ width: 1280, height: 800 });
  await dialog.getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(page.getByText("Kept 1 network. It's in My networks.")).toBeVisible();

  // somebody else still opens and edits it by its link
  const other = await browser.newContext();
  const visitor = await other.newPage();
  await visitor.goto(`/?network=${id}`);
  await visitor.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);

  // until its maker does tick it
  await page.goto('/');
  await page.getByRole('button', { name: 'Keep…' }).click();
  await box.check();
  await dialog.getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(dialog).toHaveCount(0);
  await visitor.goto(`/?network=${id}`);
  await expect(visitor.getByRole('alert')).toContainText("isn't available to this browser");
  await other.close();
});
