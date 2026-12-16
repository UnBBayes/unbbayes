// Screenshots for the tutorial "Ask more of your network" (docs/tutorials/web-evidence.md and its
// Portuguese twin), in one language per run: `npm run docs-shots` and `UB_DOCS_LOCALE=pt npm run docs-shots`.
// Labels come from src/i18n.ts, so the steps are the same in both languages and fail loudly when the
// interface changes. UB_SHOTS_OUT redirects the pictures (for rehearsals against a jar that is not the release).
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const assets = process.env.UB_SHOTS_OUT ?? resolve(import.meta.dirname, '../../../docs/assets');
const out = resolve(assets, pt ? 'tutorials/web-evidence-pt' : 'tutorials/web-evidence');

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

test.setTimeout(60_000);
test('screenshots of the tutorial "Ask more of your network"', async ({ page }) => {
  // 1. Undo and redo, and the dark theme
  await openExample(page, 'sprinkler');
  await page.locator('.react-flow__edge').first().click({ force: true });
  await page.keyboard.press('Delete');
  await expect(page.locator('.react-flow__edge')).toHaveCount(3);
  await shot(page, '1-arc-deleted');
  await page.getByRole('button', { name: m.undo, exact: true }).click();
  await expect(page.locator('.react-flow__edge')).toHaveCount(4);
  await shot(page, '1-undone');
  await page.getByRole('button', { name: m.switchToDark }).click();
  await shot(page, '1-dark');
  await page.getByRole('button', { name: m.switchToLight }).click();

  // 2. Find and the shortcuts list
  await page.getByRole('button', { name: new RegExp(`^${m.paletteOpen}`) }).click();
  await page.getByRole('combobox', { name: m.paletteLabel }).fill('Rain');
  await shot(page, '2-find');
  await page.keyboard.press('Escape');
  await page.keyboard.press('?');
  await expect(page.getByRole('dialog')).toBeVisible();
  await shot(page, '2-shortcuts');
  await page.keyboard.press('Escape');
  // 3. Soft evidence, then Jeffrey's rule
  await page.getByRole('button', { name: m.softEvidenceFor('Rain') }).first().click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  const weights = dialog.getByRole('textbox');
  await weights.nth(0).fill('3');
  await weights.nth(1).fill('1');
  await shot(page, '3-soft');
  await dialog.getByRole('button', { name: m.applyEvidence, exact: true }).click();
  await expect(dialog).toBeHidden();
  await shot(page, '3-soft-applied');
  await page.getByRole('button', { name: m.clearEvidence, exact: true }).first().click();
  await page.getByRole('button', { name: m.softEvidenceFor('Rain') }).first().click();
  await dialog.getByRole('radio', { name: m.softModeJeffrey }).check();
  await shot(page, '3-jeffrey');
  await page.keyboard.press('Escape');

  // 4. Conditional likelihood, from Find
  await page.getByRole('button', { name: new RegExp(`^${m.paletteOpen}`) }).click();
  await page.getByRole('combobox', { name: m.paletteLabel }).fill('Wet');
  await page.getByRole('option', { name: new RegExp(m.conditionalOpen.replace('…', '')) }).first().click();
  await expect(dialog).toBeVisible();
  await shot(page, '4-conditional');
  await page.keyboard.press('Escape');

  // 5. Evidence files and scenarios
  await page.getByLabel(m.observe('Wet', 'yes')).first().click();
  const download = page.waitForEvent('download');
  await page.getByRole('button', { name: m.evidenceSave }).click();
  await (await download).saveAs(test.info().outputPath('evidence.evi'));
  await shot(page, '5-evidence-saved');
  const csv = test.info().outputPath('scenarios.csv');
  writeFileSync(csv, 'Rain,Sprinkler\nyes,no\nno,yes\nyes,yes\n');
  await page.getByRole('button', { name: m.showAnalysis }).click();
  await page.getByRole('tab', { name: m.scenariosTab }).click();
  await page.locator('input[type=file]').last().setInputFiles(csv);
  await page.getByRole('button', { name: m.scenariosRun }).click();
  await shot(page, '5-scenarios');

  // 6. Analysis: impact, independence, check, junction tree
  const panel = page.locator('aside').filter({ has: page.getByRole('tab', { name: m.impactTab }) });
  await page.getByRole('tab', { name: m.impactTab }).click();
  await panel.getByRole('combobox').first().selectOption('Rain');
  await panel.getByRole('button', { name: m.impactRun }).click();
  await expect(panel.getByRole('button', { name: m.impactRun })).toBeEnabled();
  await shot(page, '6-impact');
  await page.getByRole('tab', { name: m.separationTab }).click();
  await panel.getByLabel(m.separationRoleOf('Sprinkler', 'x')).check();
  await panel.getByLabel(m.separationRoleOf('Rain', 'y')).check();
  await panel.getByLabel(m.separationRoleOf('Cloudy', 'z')).check();
  await panel.getByRole('button', { name: m.separationRun }).click();
  await shot(page, '6-independence');
  await page.getByRole('tab', { name: m.checkTab }).click();
  await page.getByRole('button', { name: m.checkRun }).click();
  await shot(page, '6-check');
  await page.getByRole('tab', { name: m.treeTab }).click();
  await page.getByRole('button', { name: m.treeRun }).click();
  await shot(page, '6-tree');

  // 7. Evaluate network, on the chest clinic
  await openExample(page, 'asia');
  await page.getByRole('button', { name: m.showAnalysis }).click();
  await page.getByRole('tab', { name: m.evaluationTab }).click();
  const ev = page.locator('aside').filter({ has: page.getByRole('tab', { name: m.evaluationTab }) });
  await ev.getByRole('combobox').first().selectOption('L');
  await ev.getByLabel(m.evaluationEvidenceOf('X')).check();
  await ev.getByLabel(m.evaluationEvidenceOf('S')).check();
  await ev.getByLabel(m.evaluationMethod).selectOption('exact');
  await ev.getByRole('button', { name: m.evaluationRun, exact: true }).click();
  await shot(page, '7-evaluation');
});
