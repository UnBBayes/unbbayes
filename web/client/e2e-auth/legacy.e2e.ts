// Networks made before accounts, on a server with sign-in on (issues #1349, #2972), in real browsers.
import { readFileSync } from 'node:fs';

import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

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
  await expect(visitor.getByRole('contentinfo')).toContainText('0 nodes'); // until then a double-click does nothing
  await visitor.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await other.close();
});

/** A network of one node, made while there were no accounts. */
async function made(request: APIRequestContext, title: string): Promise<{ id: string; ownerToken: string }> {
  const network = (await (await request.post(`${beforeAccounts}/api/networks`, { data: { name: title } })).json()) as { id: string; ownerToken: string };
  const added = await request.post(`${beforeAccounts}/api/v1/networks/${network.id}/actions/add_node`, { data: { name: 'Rain', states: ['yes', 'no'] } });
  expect(added.ok()).toBe(true);
  return network;
}

async function signIn(page: Page, button: string, person: string) {
  await page.getByRole('button', { name: button }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

test('its maker claims a network from before accounts, and its link closes for everyone else', async ({ page, browser, request }) => {
  const { id, ownerToken } = await made(request, 'Garden');
  await page.goto('/');
  await page.evaluate(([key, token]) => localStorage.setItem(key, token), [`unbbayes.owner.${id}`, ownerToken]);
  await page.goto(`/?network=${id}`);
  const banner = page.getByRole('complementary', { name: 'Made before accounts' });
  await expect(banner).toContainText('This network was made before accounts. Anyone with its link can open and edit it until ');
  await shot(page, '40-legacy-guest-key');
  await signIn(page, 'Sign in to claim it', 'Ana Souza');
  const keep = page.getByRole('dialog', { name: 'Keep the networks you made here?' });
  await keep.getByRole('button', { name: 'Not now' }).click();

  const other = await browser.newContext();
  const visitor = await other.newPage();
  await visitor.goto(`/?network=${id}`);
  await expect(visitor.getByRole('button', { name: 'Sign in to save a copy' })).toBeVisible();
  await shot(visitor, '41-legacy-guest-link');

  await banner.getByRole('button', { name: 'Claim it' }).click();
  const ask = page.getByRole('alertdialog');
  await expect(ask).toContainText('Claim "Garden"?');
  await expect(ask.getByRole('button', { name: 'Cancel' })).toBeFocused();
  await shot(page, '42-legacy-ask');
  await ask.getByRole('button', { name: 'Claim it' }).click();
  await expect(page.getByText('"Garden" is yours now. Only you can open it.')).toBeVisible();
  await expect(banner).toHaveCount(0);
  await shot(page, '43-legacy-claimed');
  await expect(visitor.getByRole('alert').filter({ hasText: "This network isn't available to this browser." })).toBeVisible();
  // the editor goes on without loading the page again, now as the owner: without the key, which is spent
  await renameButton(page).click();
  await page.getByRole('textbox', { name: 'Network name' }).fill('Orchard');
  await page.keyboard.press('Enter');
  await expect(name(page, 'Orchard')).toBeVisible();
  await page.reload();
  await expect(name(page, 'Orchard')).toBeVisible();
  await expect(banner).toHaveCount(0);
  await other.close();
});

test('a network with continuous nodes, which .net cannot hold, is copied too', async ({ page, request }) => {
  const file = { name: 'CN.xml', mimeType: 'application/xml', buffer: readFileSync(new URL('../../../examples/bn/xml-bif/CN.xml', import.meta.url)) };
  const imported = await request.post(`${beforeAccounts}/api/networks/import`, { multipart: { file } });
  expect(imported.ok()).toBe(true);
  const { id } = (await imported.json()) as { id: string };
  await page.goto(`/?network=${id}`);
  await expect(page.locator('.react-flow__node')).toHaveCount(4);
  await signIn(page, 'Sign in to save a copy', 'Ana Souza');
  await page.getByRole('button', { name: 'Save a copy to my account' }).click();
  await expect(page.getByText("This is your copy, without the evidence. The original hasn't changed.")).toBeVisible();
  expect(page.url()).not.toContain(id);
  await expect(page.locator('.react-flow__node')).toHaveCount(4);
});

test('somebody with only the link saves a copy, in Portuguese, in the dark and on a phone', async ({ browser, request }) => {
  const title = 'Jardim: "a/b"'; // no file could have this name
  const { id } = await made(request, title);
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR' });
  const page = await context.newPage();
  await page.goto(`/?network=${id}`);
  const banner = page.getByRole('complementary', { name: 'De antes das contas' });
  await expect(banner).toBeVisible();
  await shot(page, '44-legacy-dark-pt');
  await page.setViewportSize({ width: 375, height: 700 });
  const button = (await banner.getByRole('button').boundingBox())!;
  expect(button.x + button.width).toBeLessThanOrEqual(375); // the top bar is wider than a phone, the banner is not
  await shot(page, '45-legacy-phone');
  await page.setViewportSize({ width: 1280, height: 800 });
  await banner.getByRole('button', { name: 'Entrar para salvar uma cópia' }).click();
  await page.getByRole('button', { name: 'Continuar com Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Bruno Lima' }).click();
  await banner.getByRole('button', { name: 'Salvar uma cópia na minha conta' }).click();
  await expect(page.getByText('Esta é a sua cópia, sem as evidências. A original não mudou.')).toBeVisible();
  expect(page.url()).not.toContain(id);
  await expect(name(page, title)).toBeVisible();
  await expect(page.locator('.react-flow__node')).toHaveCount(1);
  await expect(banner).toHaveCount(0);
  await shot(page, '46-legacy-copy');
  await context.close();
});

test('a network from before accounts keeps its link unless its maker ticks it (#3448)', async ({ page, browser, request }) => {
  const made = await request.post(`${beforeAccounts}/api/networks`, { data: { name: 'Class example' } });
  expect(made.ok()).toBe(true);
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
  await expect(visitor.getByRole('contentinfo')).toContainText('0 nodes'); // until then a double-click does nothing
  await visitor.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await expect(page.locator('.react-flow__node')).toHaveCount(1);

  // until its maker does tick it
  await page.goto('/');
  await page.getByRole('button', { name: 'Keep…' }).click();
  await box.check();
  await dialog.getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(dialog).toHaveCount(0);
  await visitor.goto(`/?network=${id}`);
  await expect(visitor.getByRole('alert').filter({ hasText: "This network isn't available to this browser." })).toBeVisible();
  await other.close();
});
