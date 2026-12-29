// The top bar on a phone (#3645): it fits, and "⋯" has every command that has no room in it.
import { expect, test, type Page } from '@playwright/test';
import { openFile, sentOps } from './helpers';

test.use({ viewport: { width: 375, height: 812 } });

const pageWidth = (page: Page) => page.evaluate(() => document.documentElement.scrollWidth);
const more = (page: Page) => page.getByRole('banner').getByRole('button', { name: 'More' });

test('the editor is as wide as a phone, and the menu has the commands', async ({ page }) => {
  await openFile(page, 'asia.net');
  expect(await pageWidth(page)).toBe(375);
  await expect(more(page)).toBeInViewport({ ratio: 1 });

  await more(page).click();
  const menu = page.getByRole('menu');
  await expect(menu.getByRole('menuitem')).toHaveText(['Find', 'Undo', 'Redo', 'Clear evidence', 'Arrange', 'File', 'Export', 'Dark theme', 'Help']);
  await expect(menu).toBeInViewport({ ratio: 1 });
  await menu.getByRole('menuitem', { name: 'Export' }).click();
  await expect(menu.getByRole('menuitem', { name: 'Export .net', exact: true })).toHaveAttribute('href', /format=net|\.net|export/);
  await expect(menu).toBeInViewport({ ratio: 1 });
  expect(await pageWidth(page)).toBe(375);
  await menu.getByRole('menuitem', { name: 'Dark theme' }).click();
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

  // nor does a panel make the page wider
  await page.getByTestId('node-S').locator('.belief-title').click();
  const panel = page.locator('.node-panel');
  await expect(panel).toBeVisible();
  expect(await pageWidth(page)).toBe(375);
  const box = (await panel.boundingBox())!;
  expect(box.x + box.width).toBeLessThanOrEqual(375);
});

const evidence = (page: Page) => page.locator('.evidence-panel');
const showPanel = (page: Page) => page.getByRole('button', { name: 'Show the evidence panel' }).first();
const hidePanel = (page: Page) => page.getByRole('button', { name: 'Hide the evidence panel' }).first();

for (const kept of [null, 'open', 'closed'] as const) {
  test(`on a phone the network comes first: the evidence panel starts closed, with ${kept ?? 'nothing'} remembered (#3658)`, async ({ page }) => {
    // the choice is made on a wide screen, as a person would
    await page.setViewportSize({ width: 1280, height: 812 });
    await openFile(page, 'asia.net');
    await expect(evidence(page), 'a wide window starts with it open').toBeVisible();
    if (kept) {
      await hidePanel(page).click();
      await expect(evidence(page)).toHaveCount(0);
    }
    if (kept === 'open') {
      await showPanel(page).click();
      await expect(evidence(page)).toBeVisible();
    }

    // a window that only gets narrower keeps its panel; one that is loaded narrow starts without it
    await page.setViewportSize({ width: 375, height: 812 });
    await expect(evidence(page)).toHaveCount(kept === 'closed' ? 0 : 1);
    await page.reload();
    await expect(page.getByTestId('node-S')).toBeInViewport();
    await expect(evidence(page)).toHaveCount(0);
    expect((await page.locator('.react-flow').boundingBox())!.width, 'the canvas has nearly all of the window').toBeGreaterThan(300);
    expect(await pageWidth(page)).toBe(375);

    // every way to open and close it works, and none is remembered
    await showPanel(page).click();
    await expect(evidence(page)).toBeVisible();
    expect(await pageWidth(page)).toBe(375);
    await page.reload();
    await expect(page.getByTestId('node-S')).toBeInViewport();
    await expect(evidence(page), 'closed again after a reload').toHaveCount(0);
    await page.keyboard.press('ControlOrMeta+l');
    await expect(evidence(page).getByLabel('Filter nodes')).toBeFocused();
    if (kept !== 'closed') {
      await hidePanel(page).click();
      await expect(evidence(page)).toHaveCount(0);
    }

    await page.setViewportSize({ width: 1280, height: 812 });
    await page.reload();
    await expect(page.getByTestId('node-S')).toBeInViewport();
    await expect(evidence(page), 'the choice of the wide screen').toHaveCount(kept === 'closed' ? 0 : 1);
  });
}

test('the menu works with the keyboard alone', async ({ page }) => {
  const sent = sentOps(page);
  await openFile(page, 'asia.net');
  await page.getByTestId('node-S').locator('.belief-title').click();
  await page.keyboard.press('Delete');
  await expect(page.getByTestId('node-S')).toHaveCount(0);

  await more(page).focus();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('menuitem', { name: 'Find' })).toBeFocused();
  await page.keyboard.press('ArrowDown');
  await expect(page.getByRole('menuitem', { name: 'Undo' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('node-S')).toBeVisible();
  expect(sent.length).toBeGreaterThan(1);

  // a folded list opens in place, and a dialog gets the focus and gives it back
  await more(page).focus();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('menuitem', { name: 'Find' })).toBeFocused();
  await page.keyboard.press('End');
  const help = page.getByRole('menuitem', { name: 'Help' });
  await expect(help).toBeFocused();
  await expect(help).toHaveAttribute('aria-expanded', 'false');
  await page.keyboard.press('Enter');
  await expect(help).toHaveAttribute('aria-expanded', 'true');
  await page.keyboard.press('ArrowDown');
  await expect(page.getByRole('menuitem', { name: 'User guide' })).toBeFocused();
  await page.keyboard.press('ArrowDown');
  await expect(page.getByRole('menuitem', { name: 'Keyboard shortcuts' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('dialog', { name: 'Keyboard shortcuts' })).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(more(page)).toBeFocused();
});

test('on a phone held sideways, a list that opens is in sight, and Undo is in the bar', async ({ page }) => {
  await page.setViewportSize({ width: 844, height: 390 });
  await openFile(page, 'asia.net');
  await expect(page.getByRole('banner').getByRole('button', { name: 'Undo' })).toBeInViewport({ ratio: 1 });
  await more(page).click();
  for (const [list, first] of [['Export', 'Export .net'], ['Help', 'User guide']] as const) {
    await page.getByRole('menuitem', { name: list, exact: true }).click();
    await expect(page.getByRole('menuitem', { name: first, exact: true })).toBeInViewport({ ratio: 1 });
    await expect(page.getByRole('menuitem', { name: list, exact: true })).toBeInViewport({ ratio: 1 });
  }
  await expect(page.getByRole('menuitem', { name: 'Undo' })).toHaveCount(0);
});

test('a window of any width shows the whole bar', async ({ page }) => {
  await openFile(page, 'asia.net');
  for (const width of [320, 768, 1100, 1101, 1200, 1280, 1281]) {
    await page.setViewportSize({ width, height: 812 });
    await expect(more(page)).toHaveCount(width <= 1100 ? 1 : 0);
    expect(await pageWidth(page), `at ${width}`).toBe(width);
  }
});
