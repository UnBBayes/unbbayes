// Every card is on screen, with a free edge around the network, when it opens and after Fit (#3638).
// The real cards are measured in the browser: their size is what the fit once got wrong.
import { expect, test, type Page } from '@playwright/test';
import { openFile, waitForEditor } from './helpers';

const WIN95PTS = '../../gallery/bnlearn/win95pts.net'; // 76 nodes, side by side about 10,000 px wide

/** The free space between the outermost cards and the canvas: the smallest of the four sides, in pixels. */
const margin = (page: Page) =>
  page.evaluate(() => {
    const canvas = document.querySelector('.react-flow')!.getBoundingClientRect();
    const cards = [...document.querySelectorAll('.react-flow__node')].map((card) => card.getBoundingClientRect());
    return Math.min(...cards.flatMap((c) => [c.left - canvas.left, c.top - canvas.top, canvas.right - c.right, canvas.bottom - c.bottom]));
  });

/** At least 5% of the canvas's width; the fit asks for 7%. */
async function fits(page: Page) {
  const width = (await page.locator('.react-flow').boundingBox())!.width;
  await expect.poll(() => margin(page)).toBeGreaterThan(width * 0.05);
}

/** Drags the empty canvas, so that the network is no longer where the fit put it. */
async function drag(page: Page) {
  const canvas = (await page.locator('.react-flow').boundingBox())!;
  const x = canvas.x + canvas.width / 2;
  await page.mouse.move(x, canvas.y + 60);
  await page.mouse.down();
  await page.mouse.move(x, canvas.y + 700, { steps: 5 });
  await page.mouse.up();
  await expect.poll(() => margin(page)).toBeLessThan(0);
}

const fit = (page: Page) => page.getByRole('button', { name: 'Fit the network on screen' }).click();

for (const [file, count] of [['asia.net', 8], [WIN95PTS, 76]] as const) {
  test(`${file.split('/').pop()} is all on screen at 1440 px, when it opens and after Fit`, async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await openFile(page, file);
    await expect(page.locator('.react-flow__node')).toHaveCount(count);
    await fits(page);
    await drag(page);
    await fit(page);
    await fits(page);
  });

  test(`${file.split('/').pop()} is all on screen on a phone, when it opens, when its evidence panel closes and after Fit`, async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await openFile(page, file);
    await expect(page.locator('.react-flow__node')).toHaveCount(count);
    await fits(page);
    await page.getByRole('button', { name: 'Show the evidence panel' }).first().click();
    await page.getByRole('button', { name: 'Hide the evidence panel' }).first().click();
    await fits(page);
    await drag(page);
    await fit(page);
    await fits(page);
  });
}

test('beside the node panel, Fit uses the canvas that is left', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await openFile(page, 'asia.net');
  await fits(page);
  await page.getByTestId('node-S').locator('.belief-title').click();
  await expect(page.locator('.node-panel')).toBeVisible();
  await fit(page);
  await fits(page);
});

test('hiding the evidence panel leaves a canvas alone that somebody moved', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await openFile(page, 'asia.net');
  await fits(page);
  await drag(page);
  const view = () => page.locator('.react-flow__viewport').getAttribute('style');
  const before = await view();
  await page.getByRole('button', { name: 'Hide the evidence panel' }).first().click();
  await expect(page.locator('.evidence-panel')).toHaveCount(0);
  await page.waitForTimeout(300); // nothing must happen
  expect(await view()).toBe(before);
});

test('the first node of an empty network stays where it was double-clicked, at the same zoom (#3783)', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  const view = () => page.locator('.react-flow__viewport').evaluate((el) => (el as HTMLElement).style.transform);
  await page.waitForTimeout(500); // the view stands still
  const before = await view();
  const pane = page.locator('.react-flow__pane');
  const box = (await pane.boundingBox())!;
  const at = { x: box.width / 4, y: box.height / 4 };
  await pane.dblclick({ position: at });
  const node = page.locator('.react-flow__node');
  await expect(node).toHaveCount(1);
  await page.waitForTimeout(500); // a fit would have run by now
  expect(await view()).toBe(before);
  const card = (await node.boundingBox())!;
  expect(Math.abs(card.x + card.width / 2 - box.x - at.x)).toBeLessThan(card.width);
  expect(Math.abs(card.y + card.height / 2 - box.y - at.y)).toBeLessThan(card.height);
});

test('nodes pasted into an empty network are brought on screen (#3783)', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await page.waitForTimeout(1000); // the opening is over: a paste right away could still be caught by its fits
  await page.evaluate(() => {
    const nodes = Array.from({ length: 12 }, (_, i) => ({ name: `N${i}`, states: ['yes', 'no'], x: (i % 4) * 900, y: Math.floor(i / 4) * 700 }));
    const data = new DataTransfer();
    data.setData('text/plain', JSON.stringify({ kind: 'unbbayes/nodes', nodes, edges: [] }));
    window.dispatchEvent(new ClipboardEvent('paste', { clipboardData: data }));
  });
  await expect(page.locator('.react-flow__node')).toHaveCount(12);
  await fits(page);
});
