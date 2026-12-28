// Whose the edits are that a page kept when it was left (issue #3809, docs/design/web-sign-in-ux.md §12), in a real browser.
import { expect, test, type Page } from '@playwright/test';

import { beforeAccounts } from '../playwright.auth.config';

const nodes = (page: Page) => page.locator('.react-flow__node');
const banner = (page: Page) => page.getByRole('banner');
const kept = (page: Page) => page.evaluate(() => Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.')).length);
const listed = (page: Page) => page.getByText(/kept in this browser couldn/);

/** What gets through between the page and the server; the page itself keeps its connection. */
async function lineOf(page: Page) {
  const line = { toServer: true, toPage: true };
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (line.toServer) {
        server.send(message);
      }
    });
    server.onMessage((message) => {
      if (line.toPage) {
        ws.send(message);
      }
    });
  });
  return line;
}

async function signIn(page: Page, person: string) {
  await banner(page).getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

async function signOut(page: Page, person: string) {
  await page.getByRole('button', { name: `Account: ${person}` }).click();
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
  await expect(banner(page).getByRole('button', { name: 'Sign in' })).toBeVisible();
}

async function addNode(page: Page, x: number, y: number, count: number) {
  await page.locator('.react-flow__pane').dblclick({ position: { x, y } });
  await expect(nodes(page)).toHaveCount(count);
}

const version = async (page: Page, id: string) => ((await (await page.request.get(`/api/networks/${id}`)).json()) as { version: number }).version;

test("a guest's edits are made once after signing in, also the one that the server already had", async ({ page }) => {
  const line = await lineOf(page);
  await page.goto('/');
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  await expect(page.getByRole('contentinfo')).toContainText('0 nodes');
  const id = new URL(page.url()).searchParams.get('network')!;
  const before = await version(page, id);
  line.toPage = false; // the server has this one, and its answer is lost
  await addNode(page, 300, 250, 1);
  await expect.poll(() => version(page, id)).toBe(before + 1);
  line.toServer = false; // and this one never arrives
  await addNode(page, 60, 60, 2);
  await page.goto('/');
  expect(await kept(page)).toBe(1);
  line.toPage = line.toServer = true;

  await signIn(page, 'Ana Souza');
  const dialog = page.getByRole('dialog', { name: 'Keep the networks you made here?' });
  await dialog.getByRole('checkbox').check();
  await dialog.getByRole('button', { name: 'Keep 1 network' }).click();
  await expect(dialog).toHaveCount(0);
  await page.goto(`/?network=${id}`);
  await expect(nodes(page)).toHaveCount(2);
  await expect.poll(() => version(page, id)).toBe(before + 2);
  await expect.poll(() => kept(page)).toBe(0);
  await page.reload();
  await expect(nodes(page)).toHaveCount(2);
  expect(await version(page, id)).toBe(before + 2);
  await expect(listed(page)).toHaveCount(0);
});

test("one account's edits wait for it: neither a guest nor another account makes or lists them, and signing out asks nothing", async ({ page, request }) => {
  // anybody with its link may edit a network from before accounts
  const { id } = (await (await request.post(`${beforeAccounts}/api/networks`, { data: { name: 'Shared by link' } })).json()) as { id: string };
  const line = await lineOf(page);
  const asked: string[] = [];
  page.on('dialog', (dialog) => {
    asked.push(dialog.type());
    void dialog.accept();
  });
  const waitsUnseen = async () => {
    await page.goto(`/?network=${id}`);
    await expect(page.getByRole('contentinfo')).toContainText('Connected');
    await expect(page.getByRole('contentinfo')).toContainText('0 nodes');
    await expect(listed(page)).toHaveCount(0);
    expect(await kept(page)).toBe(1);
    expect(await version(page, id)).toBe(before);
  };

  await page.goto(`/?network=${id}`);
  await signIn(page, 'Ana Souza');
  await page.goto(`/?network=${id}`);
  await expect(page.getByRole('contentinfo')).toContainText('0 nodes');
  const before = await version(page, id);
  line.toServer = false;
  await addNode(page, 300, 250, 1);
  await expect(page.locator('.ub-connection')).toHaveText('Saving changes…'); // so leaving would ask now
  await signOut(page, 'Ana Souza');
  expect(asked).toEqual([]);
  line.toServer = true;

  await waitsUnseen();
  await signIn(page, 'Bruno Lima');
  await waitsUnseen();
  await signOut(page, 'Bruno Lima');
  await signIn(page, 'Ana Souza');
  await page.goto(`/?network=${id}`);
  await expect(nodes(page)).toHaveCount(1);
  await expect.poll(() => version(page, id)).toBe(before + 1);
  await expect.poll(() => kept(page)).toBe(0);
  expect(asked).toEqual([]);
});
