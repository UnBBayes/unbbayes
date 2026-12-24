// The sign-in ends while a network is open, in a real browser (issue #3075, docs/design/web-sign-in-ux.md §12).
import { expect, test, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

const nodes = (page: Page) => page.locator('.react-flow__node');
const chip = (page: Page) => page.getByRole('button', { name: 'Account: Ana Souza' });

async function choose(page: Page, who = 'Ana Souza') {
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${who}` }).click();
}

test('signed out in another tab: the strip, and the unsent edits after signing in again', async ({ page, context }) => {
  // while `cut`, the server hears of no edit
  let cut = false;
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (!cut) {
        server.send(message);
      }
    });
  });
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await choose(page);
  await expect(chip(page)).toBeVisible();
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  const network = page.url();
  const pane = page.locator('.react-flow__pane');
  // the canvas is there before the network is, and takes no double-click until then
  await expect(page.getByRole('contentinfo')).toContainText('0 nodes');
  await pane.dblclick({ position: { x: 300, y: 250 } });
  await expect(nodes(page)).toHaveCount(1);
  await expect(page.getByText('Updating beliefs')).toHaveCount(0); // so the server has it
  cut = true;
  await pane.dblclick({ position: { x: 60, y: 60 } });
  await expect(nodes(page)).toHaveCount(2);
  await nodes(page).first().getByText('Node1').click(); // its title: a click on a state enters evidence
  await expect(page.locator('.node-panel :is(input, textarea, select, button)').first()).toBeEnabled();

  const other = await context.newPage();
  await other.goto('/');
  await chip(other).click();
  await other.getByRole('menuitem', { name: 'Sign out' }).click();
  await expect(other.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();

  const strip = page.getByRole('alert').filter({ hasText: "You've been signed out. 1 change is kept in this browser for 30 days." });
  await expect(strip).toBeVisible();
  await expect(chip(page)).toHaveCount(0);
  await expect(page.locator('.node-panel')).toBeVisible();
  await expect(page.locator('.node-panel :is(input, textarea, select, button):enabled')).toHaveCount(0);
  await shot(page, '30-signed-out');
  await pane.dblclick({ position: { x: 60, y: 400 } }); // read-only
  await expect(nodes(page)).toHaveCount(2);
  // the read-only rows of the Evidence panel fit in it, percentages included
  const outside = await page.locator('.evidence-row').evaluateAll((rows) =>
    rows.filter((row) => row.firstElementChild!.getBoundingClientRect().right > row.getBoundingClientRect().right + 0.5).length);
  expect(outside).toBe(0);

  // an edit to a node that somebody deleted meanwhile
  await page.evaluate(() => {
    const key = Object.keys(localStorage).find((k) => k.startsWith('unbbayes.unsent.'))!;
    const kept = JSON.parse(localStorage.getItem(key)!);
    kept.push({ at: Date.now(), op: { clientOpId: 'gone-1', action: 'move_node', args: { name: 'Rain', x: 1, y: 2 }, baseVersion: 1, touched: { 'node:Rain': [{ is: { x: 0 } }, { is: { x: 1 } }] } } });
    localStorage.setItem(key, JSON.stringify(kept));
  });
  cut = false;
  await strip.getByRole('button', { name: 'Sign in' }).click();
  await choose(page);
  await expect(chip(page)).toBeVisible();
  expect(page.url()).toBe(network);
  await expect(nodes(page)).toHaveCount(2);
  await expect(page.getByText("1 change made while you were signed out couldn't be applied.")).toBeVisible();
  await page.getByRole('button', { name: 'Show', exact: true }).click();
  await expect(page.getByText('Move Rain (Rain was deleted)')).toBeVisible();
  await shot(page, '31-dropped');
  await page.reload();
  await expect(nodes(page)).toHaveCount(2); // the server has the kept edit now
  await expect(page.getByText(/while you were signed out/)).toHaveCount(0);

  // a stranger to the network, in the dark, in Portuguese and on a phone
  const stranger = await (await page.context().browser()!.newContext({ colorScheme: 'dark', locale: 'pt-BR' })).newPage();
  await stranger.goto(network);
  await expect(stranger.getByRole('alert').filter({ hasText: 'Esta rede não está disponível neste navegador.' })).toBeVisible();
  await shot(stranger, '32-unavailable-dark-pt');
  await stranger.setViewportSize({ width: 375, height: 700 });
  await shot(stranger, '33-unavailable-phone-pt');
  await stranger.getByRole('alert').getByRole('button', { name: 'Entrar' }).click();
  await stranger.getByRole('button', { name: 'Continuar com Test University' }).click();
  await stranger.getByRole('link', { name: 'Continue as Bruno Lima' }).click();
  await expect(stranger.getByRole('alert').filter({ hasText: 'Você não tem mais acesso a esta rede.' })).toBeVisible();
  await shot(stranger, '34-no-access-phone-pt');
  await stranger.context().close();
});
