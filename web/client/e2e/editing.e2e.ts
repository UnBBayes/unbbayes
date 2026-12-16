// Building and editing a network in the browser (#959): nodes, arcs, a table, undo and redo,
// copy and paste, and export.
import { expect, test, type Page } from '@playwright/test';
import { Beliefs, openFile, sentOps, waitForEditor } from './helpers';

/** Drags from one node's bottom handle to another's top handle, as a person adds an arc. */
async function connect(page: Page, from: string, to: string) {
  const source = page.getByTestId(`node-${from}`).locator('.react-flow__handle.source');
  const target = page.getByTestId(`node-${to}`).locator('.react-flow__handle.target');
  const a = (await source.boundingBox())!;
  const b = (await target.boundingBox())!;
  await page.mouse.move(a.x + a.width / 2, a.y + a.height / 2);
  await page.mouse.down();
  await page.mouse.move(b.x + b.width / 2, b.y + b.height / 2, { steps: 12 });
  await page.mouse.up();
}

// A new network has no nodes, which is how every network starts: the editor says nothing about beliefs that
// cannot be computed yet (#1881). The server does answer the beliefs request with that error, so the check waits
// for the answer before it looks for an alert.
test('a new empty network shows no alert about beliefs', async ({ page }) => {
  const answers: string[] = [];
  page.on('websocket', (ws) => ws.on('framereceived', ({ payload }) => answers.push(typeof payload === 'string' ? payload : payload.toString())));
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await expect(page.getByText('0 nodes · 0 arcs')).toBeVisible();
  await expect.poll(() => answers.some((a) => a.includes('beliefs')), { message: 'the server answered the beliefs request' }).toBe(true);
  await page.waitForTimeout(500);
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.getByText(/Beliefs could not be computed/)).toHaveCount(0);

  // placing the first node leaves the canvas without an alert too
  await page.getByRole('button', { name: /^Chance node/ }).click();
  await page.locator('.react-flow__pane').click({ position: { x: 300, y: 150 } });
  await expect(page.getByTestId('node-Node1')).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('build a two-node network, fill a table, undo and redo', async ({ page }) => {
  const ops = sentOps(page);
  const beliefs = new Beliefs(page);
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);

  // the rail's chance tool, then a click on the canvas, places a node and opens its inspector
  const pane = page.locator('.react-flow__pane');
  const chance = page.getByRole('button', { name: /^Chance node/ });
  await chance.click();
  await pane.click({ position: { x: 300, y: 150 } });
  await expect(page.getByTestId('node-Node1')).toBeVisible();
  await chance.click();
  await pane.click({ position: { x: 300, y: 450 } });
  await expect(page.getByTestId('node-Node2')).toBeVisible();

  await connect(page, 'Node1', 'Node2');
  await expect.poll(() => ops.filter((o) => o.action === 'add_edge').length).toBe(1);
  await expect(page.locator('.react-flow__edge')).toHaveCount(1);

  // Node2's table: P(state1 | Node1 = state1) = 0.9
  await page.getByTestId('node-Node2').locator('.belief-title').click();
  const panel = page.getByRole('complementary', { name: 'Node Node2' });
  const first = panel.locator('input.cpt-cell').first();
  await first.fill('0.9');
  await panel.locator('input.cpt-cell').nth(await panel.locator('input.cpt-cell').count() / 2).fill('0.1');
  await panel.getByRole('button', { name: 'Apply table' }).click();
  await expect.poll(() => ops.filter((o) => o.action === 'set_cpt').length).toBe(1);
  await expect.poll(() => beliefs.count()).toBeGreaterThan(0);

  // undo the table, then the arc; redo the arc
  const undo = page.getByRole('button', { name: 'Undo', exact: true });
  const redo = page.getByRole('button', { name: 'Redo', exact: true });
  await undo.click();
  await expect.poll(() => ops.filter((o) => o.action === 'set_cpt').length).toBe(2);
  await undo.click();
  await expect(page.locator('.react-flow__edge')).toHaveCount(0);
  await redo.click();
  await expect(page.locator('.react-flow__edge')).toHaveCount(1);
  // and from the keyboard, with the focus on the canvas
  await page.getByTestId('node-Node1').locator('.belief-title').click();
  await page.keyboard.press('Control+z');
  await expect(page.locator('.react-flow__edge')).toHaveCount(0);
});

test('copy and paste keeps the arcs between the copied nodes', async ({ page, context }) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  await openFile(page, 'asia.net');
  // room for the whole network beside the inspector
  await page.getByRole('button', { name: 'Hide the evidence panel' }).first().click();
  await page.getByTestId('node-S').locator('.belief-title').click();
  await page.getByTestId('node-L').locator('.belief-title').click({ modifiers: ['Control'] });
  await page.keyboard.press('Control+c');
  await page.keyboard.press('Control+v');
  await expect(page.getByTestId('node-S_copy')).toBeVisible();
  await expect(page.getByTestId('node-L_copy')).toBeVisible();
  await expect(page.locator('.react-flow__edge')).toHaveCount(9);
});

test('export the network as .net and as an image', async ({ page }) => {
  await openFile(page, 'asia.net');
  for (const [item, pattern] of [
    ['Export .net', /\.net$/],
    ['Export image (.svg)', /\.svg$/],
    ['Export image (.png)', /\.png$/],
  ] as const) {
    await page.getByRole('button', { name: /^Export/ }).click();
    const [download] = await Promise.all([page.waitForEvent('download'), page.getByRole('menuitem', { name: item, exact: true }).click()]);
    expect(download.suggestedFilename()).toMatch(pattern);
    const path = await download.path();
    expect(path).toBeTruthy();
  }
});
