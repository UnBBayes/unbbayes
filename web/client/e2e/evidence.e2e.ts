// Evidence in the browser gives the desktop's numbers (#959): hard, ruled-out and soft findings.
import { expect, test } from '@playwright/test';
import { Beliefs, desktop, openFile } from './helpers';

const asia = desktop['asia.net'];

test('opening Asia shows the desktop priors', async ({ page }) => {
  const beliefs = new Beliefs(page);
  await openFile(page, 'asia.net');
  await beliefs.toMatch(asia[0].posteriors);
  await expect(page.getByTestId('node-D')).toContainText('43.6%');
});

test('observe, rule out and clear evidence', async ({ page }) => {
  const beliefs = new Beliefs(page);
  await openFile(page, 'asia.net');
  await beliefs.toMatch(asia[0].posteriors);

  await page.getByLabel('Observe X = yes').first().click();
  await beliefs.toMatch(asia[1].posteriors);

  await page.getByLabel('Observe D = yes').first().click({ modifiers: ['Alt'] });
  await beliefs.toMatch(asia[2].posteriors);

  await page.getByRole('button', { name: 'Clear evidence' }).first().click();
  await beliefs.toMatch(asia[0].posteriors);
});

test('soft evidence from the dialog', async ({ page }) => {
  const beliefs = new Beliefs(page);
  await openFile(page, 'asia.net');
  await beliefs.toMatch(asia[0].posteriors);

  await page.keyboard.press('Control+k');
  await page.getByRole('combobox', { name: 'Command palette' }).fill('S soft');
  await page.getByRole('option', { name: /Soft evidence/ }).first().click();
  const dialog = page.getByRole('dialog', { name: 'Soft evidence: S' });
  await dialog.getByLabel('Weight of S = yes').fill('0.8');
  await dialog.getByLabel('Weight of S = no').fill('0.2');
  await dialog.getByRole('button', { name: 'Apply', exact: true }).click();
  await beliefs.toMatch(asia[3].posteriors);
});
