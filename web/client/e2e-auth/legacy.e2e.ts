// Networks made before accounts, on a server with sign-in on (issues #1349, #2972), in real browsers.
import { expect, test, type Page } from '@playwright/test';

import { beforeAccounts } from '../playwright.auth.config';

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
