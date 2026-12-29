// Screenshots for the tutorial "Build, organise and share in the browser" (docs/tutorials/web-build.md and its
// Portuguese twin), in one language per run, like web-evidence.shots.ts. UB_SHOTS_OUT redirects the pictures.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const assets = process.env.UB_SHOTS_OUT ?? resolve(import.meta.dirname, '../../../docs/assets');
const out = resolve(assets, pt ? 'tutorials/web-build-pt' : 'tutorials/web-build');
const asiaNet = resolve(import.meta.dirname, '../../../examples/bn/net/asia.net');

async function shot(page: Page, name: string) {
  mkdirSync(out, { recursive: true });
  await page.waitForTimeout(700);
  await page.screenshot({ path: resolve(out, `${name}.png`) });
}

async function waitForEditor(page: Page) {
  await expect(page.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
}

async function openExample(page: Page, id: 'asia' | 'sprinkler' | 'oil' | 'alarm') {
  await page.goto('/');
  await page.getByRole('button', { name: m.example(id).title, exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
}

const inspector = (page: Page) => page.locator('aside.node-panel');

test.setTimeout(90_000);
test('screenshots of the tutorial "Build, organise and share"', async ({ page, context }) => {
  // 1. An influence diagram: the oil wildcatter
  await openExample(page, 'oil');
  await shot(page, '1-oil');
  await page.getByTestId('node-Drill').locator('.belief-title').click();
  await expect(inspector(page)).toBeVisible();
  await shot(page, '1-decision');
  await page.keyboard.press('Escape');

  // 2. Folders, colour, align, explanation: on the chest clinic
  await openExample(page, 'asia');
  await page.getByTestId('node-L').locator('.belief-title').click();
  const panel = inspector(page);
  await panel.getByLabel(m.folderLabel).fill('Patient / Lungs');
  await panel.getByRole('button', { name: m.folderMove }).click();
  await page.getByTestId('node-B').locator('.belief-title').click();
  await panel.getByLabel(m.folderLabel).fill('Patient / Lungs');
  await panel.getByRole('button', { name: m.folderMove }).click();
  await shot(page, '2-folder');
  await panel.getByLabel(m.colourLabel).fill('#cc3366');
  await shot(page, '2-colour');
  await panel.getByLabel(m.explanationToggle).check();
  await panel.getByLabel(m.explanationText).fill(pt ? 'Câncer de pulmão provável' : 'Lung cancer is likely');
  await shot(page, '2-explanation');
  await page.keyboard.press('Escape');
  await page.locator('.react-flow__pane').click({ position: { x: 700, y: 20 } });
  await page.keyboard.press('ControlOrMeta+a');
  await page.getByRole('button', { name: m.arrangeMenu, exact: true }).click();
  await shot(page, '2-arrange');
  await page.keyboard.press('Escape');

  // 3. Copy and paste
  await page.getByTestId('node-S').click();
  await page.keyboard.press('ControlOrMeta+c');
  await page.keyboard.press('ControlOrMeta+v');
  await expect(page.getByTestId('node-S_copy')).toBeVisible();
  await shot(page, '3-paste');

  // 4. Files: the Export menu, and an import
  await page.getByRole('button', { name: m.exportMenu }).click();
  await shot(page, '4-export');
  await page.keyboard.press('Escape');
  await page.goto('/');
  await page.locator('input[type=file]').first().setInputFiles(asiaNet);
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await shot(page, '4-imported');
  // the gallery's models, one of ours opened, and an address of the web
  await page.goto('/');
  await page.getByRole('button', { name: m.gallery.open }).click();
  const gallery = page.getByRole('dialog');
  await expect(gallery.getByRole('link', { name: m.gallery.source })).toHaveCount(11);
  await expect(gallery.getByText(m.gallery.chip['not-stated'], { exact: true })).toHaveCount(4);
  await shot(page, '4-gallery');
  await gallery.getByRole('button', { name: /^Asia \(chest clinic\)/ }).click();
  await expect(gallery.getByText(m.gallery.comesWithUs)).toBeVisible();
  await gallery.getByRole('button', { name: m.gallery.openModel }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);

  // 5. A large network: Alarm, with evidence
  await openExample(page, 'alarm');
  await shot(page, '5-alarm');
  await page.getByLabel(m.observe('HRBP', 'High')).first().click();
  await shot(page, '5-alarm-evidence');

  // 6. Two tabs see the same network
  await openExample(page, 'sprinkler');
  const url = page.url();
  const other = await context.newPage();
  await other.goto(url);
  await expect(other.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
  await page.getByLabel(m.observe('Wet', 'yes')).first().click();
  await expect(other.getByText(/0[.,]6471/).first()).toBeVisible();
  await other.setViewportSize({ width: 1600, height: 950 });
  mkdirSync(out, { recursive: true });
  await other.screenshot({ path: resolve(out, '6-second-tab.png') });

  // 1. again: a decision that is made (#3521). No picture: the step only quotes the numbers
  await openExample(page, 'oil');
  const values = (node: string) => page.getByTestId(`node-${node}`).locator('.belief-value');
  await expect(values('Test')).toHaveText([/^22[.,]5$/, '20']);
  await page.getByTestId('node-Test').locator('.belief-bar').first().getByRole('button').click();
  await expect(values('Test')).toHaveText([/^22[.,]5$/, '–']);
  await expect(values('Drill').first()).toHaveText('10');

  // 10. On a phone (#3645), last: it changes the window
  await page.setViewportSize({ width: 375, height: 812 });
  await openExample(page, 'asia');
  await expect(page.locator('.evidence-panel')).toHaveCount(0); // closed at first on a phone (#3658)
  await page.getByRole('banner').getByRole('button', { name: pt ? 'Mais' : 'More' }).click();
  await expect(page.getByRole('menu')).toBeVisible();
  await shot(page, '10-phone');
});
