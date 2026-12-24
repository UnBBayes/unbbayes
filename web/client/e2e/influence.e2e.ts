// An influence diagram in the browser (#959): the oil wildcatter's expected utilities as the
// desktop computes them.
import { expect, test } from '@playwright/test';
import { desktop, openFile } from './helpers';

test('the oil wildcatter shows the desktop expected utilities', async ({ page }) => {
  await openFile(page, 'oil-wildcatter.net');
  const want = desktop['oil-wildcatter.net'][0].posteriors;
  // Test: test 22.5, no test 20 (the desktop's decision marginals are expected utilities)
  for (const decision of ['Test']) {
    const card = page.getByTestId(`node-${decision}`);
    for (const eu of want[decision]) {
      await expect(card).toContainText(eu.toFixed(1).replace(/\.0$/, ''));
    }
  }
});

test('once a decision is made, the other option shows a dash and says why (#3521)', async ({ page }) => {
  await openFile(page, 'oil-wildcatter.net');
  const card = page.getByTestId('node-Test');
  const row = (state: string) => card.locator('.belief-bar').filter({ has: page.locator('.belief-state', { hasText: new RegExp(`^${state}$`) }) });
  const [first, second] = await card.locator('.belief-state').allTextContents();
  await expect(row(second).locator('.belief-value')).toHaveText(/\d/);
  await row(first).getByRole('button').click();
  const why = `Not chosen: you decided Test = ${first}.`;
  await expect(row(second).locator('.belief-value')).toHaveText('–');
  await expect(row(second)).toHaveAttribute('title', why);
  await expect(row(first).locator('.belief-value')).toHaveText(/\d/);
  const panel = page.getByRole('complementary', { name: 'Evidence and nodes' });
  await expect(panel.getByRole('button', { name: `Observe Test = ${second}. ${why}` })).toContainText('–');
  // and back
  await row(first).getByRole('button').click();
  await expect(row(second).locator('.belief-value')).toHaveText(/\d/);
});

test('a result of the test, entered before the test is decided, leaves the test without a best option (#3528)', async ({ page }) => {
  await openFile(page, 'oil-wildcatter.net');
  const card = page.getByTestId('node-Test');
  await expect(card.locator('.belief-bar.best')).toHaveCount(1);
  await page.getByTestId('node-Seismic').locator('.belief-bar').first().getByRole('button').click();
  await expect(card.locator('.belief-bar.best')).toHaveCount(0);
  await expect(card.locator('.belief-value').first()).toHaveText(/\d/);
  await expect(card.locator('.belief-track')).toHaveCount(0);
  // the sentence is on the status line, and in a narrow window on lines of its own above it
  const note = page.getByText(/^No best option for Test: the evidence on Seismic depends on this decision\./);
  const connection = page.locator('.ub-statusbar .ub-connection');
  for (const [width, own] of [[1280, false], [1100, true], [375, true]] as const) {
    await page.setViewportSize({ width, height: 720 });
    await expect(note).toBeVisible();
    const [text, line] = [(await note.boundingBox())!, (await connection.boundingBox())!];
    expect(text.y + text.height <= line.y).toBe(own);
    expect(await note.evaluate((p) => p.scrollWidth <= p.clientWidth && p.getBoundingClientRect().right <= innerWidth)).toBe(true);
  }
});
