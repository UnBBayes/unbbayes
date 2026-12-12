// Screenshots and GIF frames for the Web 1.0 news post (UnBBayes/unbbayes.github.io PR #6, #1297).
// Run with UB_NEWS_SCHEME=light|dark UB_NEWS_OUT=<dir> and UB_E2E_JAR on the release jar:
//   npx playwright test -c playwright.docs.config.ts news
// then make the post's PNGs and the 1200-px, 128-colour GIF from <dir>/<scheme> with Pillow (crop the
// start page).
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const m = messagesFor('en');
const scheme = (process.env.UB_NEWS_SCHEME ?? 'light') as 'light' | 'dark';
const out = resolve(process.env.UB_NEWS_OUT!, scheme);
test.use({ colorScheme: scheme, viewport: { width: 1700, height: 1000 } });

let frame = 0;
async function shot(page: Page, name: string) {
  mkdirSync(out, { recursive: true });
  await page.waitForTimeout(800);
  await page.screenshot({ path: resolve(out, `${name}.png`) });
}
/** A frame of the demo GIF, numbered in order. */
async function fit(page: Page) {
  await page.getByRole('button', { name: m.fitView }).first().click();
  await page.waitForTimeout(600);
}
/** Clicks empty canvas, which closes the inspector. */
async function deselect(page: Page) {
  await page.mouse.click(...(await emptySpot(page)));
  await page.waitForTimeout(300);
}
async function gif(page: Page) {
  mkdirSync(resolve(out, 'gif'), { recursive: true });
  await page.waitForTimeout(800);
  await page.screenshot({ path: resolve(out, 'gif', `${String(frame++).padStart(2, '0')}.png`) });
}

/** A point on the canvas, in page coordinates, at least 120 px from every card and clear of the minimap. */
async function emptySpot(page: Page): Promise<[number, number]> {
  const pane = (await page.locator('.react-flow__pane').boundingBox())!;
  const boxes: { x: number; y: number; width: number; height: number }[] = [];
  for (const c of await page.locator('.react-flow__node, .react-flow__minimap').all()) boxes.push((await c.boundingBox())!);
  // a new card takes about 260 x 120 below and right of the click; keep 30 px around it
  const clear = (x: number, y: number) =>
    boxes.every((b) => x + 290 < b.x || x - 30 > b.x + b.width || y + 150 < b.y || y - 30 > b.y + b.height);
  for (let y = pane.y + pane.height - 180; y > pane.y + 80; y -= 20)
    for (let x = pane.x + pane.width - 320; x > pane.x + 40; x -= 20) if (clear(x, y)) return [x, y];
  throw new Error('no empty spot on the canvas');
}

test('news shots', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: m.examplesHeading })).toBeVisible();
  await shot(page, 'start');
  await gif(page);

  await page.getByRole('button', { name: m.example('asia').title, exact: true }).click();
  await page.waitForURL(/\?network=/);
  await expect(page.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
  await fit(page);
  await gif(page);

  await page.getByLabel(m.observe('X', 'yes')).first().click();
  await gif(page);
  await page.getByLabel(m.observe('S', 'yes')).first().click();
  await shot(page, 'hero');
  await gif(page);

  // build a node: place it, name it, make it a parent of L
  const cards = page.locator('.react-flow__node');
  const before = await cards.count();
  await page.getByRole('button', { name: m.toolChance }).click();
  // in the gap between A and S at the top: a parent of L
  const boxA = (await page.getByTestId('node-A').boundingBox())!;
  const boxS = (await page.getByTestId('node-S').boundingBox())!;
  // the click is the new card's centre
  await page.mouse.click((boxA.x + boxA.width + boxS.x) / 2, boxA.y + boxA.height / 2 - 20);
  await expect(cards).toHaveCount(before + 1);
  await gif(page);
  await cards.nth(before).locator('.belief-title').click();
  const panel = page.locator('aside.node-panel');
  await panel.getByLabel(m.nameLabel, { exact: true }).fill('Pollution');
  await panel.getByRole('button', { name: m.saveDetails, exact: true }).click();
  await expect(page.getByTestId('node-Pollution')).toBeVisible();
  await gif(page);
  await deselect(page);
  const edges = page.locator('.react-flow__edge');
  const n = await edges.count();
  const a = (await page.getByTestId('node-Pollution').locator('.react-flow__handle.source').boundingBox())!;
  const b = (await page.getByTestId('node-L').locator('.react-flow__handle.target').boundingBox())!;
  await page.mouse.move(a.x + a.width / 2, a.y + a.height / 2);
  await page.mouse.down();
  await page.mouse.move(b.x + b.width / 2, b.y + b.height / 2, { steps: 20 });
  await page.mouse.up();
  await expect(edges).toHaveCount(n + 1);
  await deselect(page);
  await gif(page);

  // the inspector with E's table (E = T or L)
  await page.getByTestId('node-E').locator('.belief-title').click();
  await expect(page.locator('aside.node-panel')).toBeVisible();
  await shot(page, 'inspector');

});
