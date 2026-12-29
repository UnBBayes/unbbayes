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

test('the option chosen is not marked as the best one, on the card and in the panel (#3609)', async ({ page }) => {
  await openFile(page, 'oil-wildcatter.net');
  const card = page.getByTestId('node-Test');
  const cardRow = (state: string) => card.locator('.belief-bar').filter({ has: page.locator('.belief-state', { hasText: new RegExp(`^${state}$`) }) });
  const node = page.locator('.evidence-node').filter({ has: page.locator('.evidence-node-name', { hasText: /^Test/ }) });
  const panelRow = (state: string) => node.locator('.evidence-row').filter({ has: page.locator('.evidence-state', { hasText: new RegExp(`^${state}$`) }) });
  // both options are open: yes has 22.5 and no has 20
  const open = async () => {
    await expect(cardRow('yes')).toHaveAttribute('title', 'Expected utility of Test = yes: 22.5 (best)');
    await expect(card.locator('.best .belief-state')).toHaveText('yes');
    await expect(node.locator('.best')).toHaveText('22.5');
  };
  await open();
  for (const [chosen, other, utility] of [['no', 'yes', '20'], ['yes', 'no', '22.5']]) {
    await cardRow(chosen).getByRole('button').click();
    await expect(cardRow(other).locator('.belief-value')).toHaveText('–');
    await expect(panelRow(other).locator('.evidence-value')).toHaveText('–');
    await expect(card.locator('.best')).toHaveCount(0);
    await expect(node.locator('.best')).toHaveCount(0);
    await expect(cardRow(chosen)).toHaveAttribute('title', `Expected utility of Test = ${chosen}: ${utility}`);
    for (const [row, value] of [[cardRow(chosen), '.belief-value'], [panelRow(chosen), '.evidence-value']] as const) {
      await expect(row).toHaveClass(/\bobserved\b/);
      await expect(row.getByRole('button')).toHaveAttribute('aria-pressed', 'true');
      await expect(row.locator(value)).toHaveText(utility);
    }
    // taking the choice back brings the mark back
    await cardRow(chosen).getByRole('button').click();
    await open();
  }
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
