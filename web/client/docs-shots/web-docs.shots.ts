// Takes the screenshots of the web editor's user guide (docs/user-guide/web-editor.md,
// docs/pt/editor-web.md) and of the tutorial "Your first network in the browser"
// (docs/tutorials/web.md, docs/pt/tutorial-web.md), in one language per run (#1205). It drives the
// editor as a person would, with the labels taken from src/i18n.ts, so the same steps work in
// English and Portuguese and fail loudly when the interface changes.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const assets = resolve(import.meta.dirname, '../../../docs/assets');
const guide = resolve(assets, pt ? 'user-guide/web-pt' : 'user-guide/web');
const tutorial = resolve(assets, pt ? 'tutorials/web-pt' : 'tutorials/web');

/** Saves the visible page; a short pause first lets beliefs and animations settle. */
async function shot(page: Page, dir: string, name: string) {
  mkdirSync(dir, { recursive: true });
  await page.waitForTimeout(700);
  await page.screenshot({ path: resolve(dir, `${name}.png`) });
}

async function waitForEditor(page: Page) {
  await expect(page.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
}

/** Drags from one node's bottom handle to another's top handle, as a person adds an arc; one retry. */
async function connect(page: Page, from: string, to: string) {
  const edges = page.locator('.react-flow__edge');
  const before = await edges.count();
  for (let attempt = 0; attempt < 2 && (await edges.count()) === before; attempt++) {
    const a = (await page.getByTestId(`node-${from}`).locator('.react-flow__handle.source').boundingBox())!;
    const b = (await page.getByTestId(`node-${to}`).locator('.react-flow__handle.target').boundingBox())!;
    await page.mouse.move(a.x + a.width / 2, a.y + a.height / 2);
    await page.mouse.down();
    await page.mouse.move(b.x + b.width / 2, b.y + b.height / 2, { steps: 20 });
    await page.mouse.up();
    await page.waitForTimeout(500);
  }
  await expect(edges).toHaveCount(before + 1);
}

/** The inspector of the node shown, whatever its name. */
const inspector = (page: Page) => page.locator('aside.node-panel');

/** Places a chance node, then names it and makes sure its states are yes and no, in its inspector. */
async function addNode(page: Page, name: string, x: number, y: number) {
  const cards = page.locator('.react-flow__node');
  const before = await cards.count();
  await page.getByRole('button', { name: m.toolChance }).click();
  await page.locator('.react-flow__pane').click({ position: { x, y } });
  await expect(cards).toHaveCount(before + 1);
  // the new card comes last; its title opens its inspector
  await cards.nth(before).locator('.belief-title').click();
  const panel = inspector(page);
  await expect(panel).toBeVisible();
  await panel.getByLabel(m.nameLabel, { exact: true }).fill(name);
  await panel.getByRole('button', { name: m.saveDetails, exact: true }).click();
  await expect(page.getByTestId(`node-${name}`)).toBeVisible();
  await panel.getByLabel(m.stateLabel(1), { exact: true }).fill('yes');
  await panel.getByLabel(m.stateLabel(2), { exact: true }).fill('no');
  // a new node may already have yes and no; then there is nothing to apply
  const apply = panel.getByRole('button', { name: m.applyStates });
  if (await apply.isEnabled()) {
    await apply.click();
  }
  await expect(page.getByTestId(`node-${name}`)).toContainText('yes');
}

/** Opens a node's inspector and fills its table, row by row (one row per state). */
async function fillTable(page: Page, node: string, cells: number[], apply = true) {
  await page.getByTestId(`node-${node}`).locator('.belief-title').click();
  const inputs = inspector(page).locator('input.cpt-cell');
  await expect(inputs).toHaveCount(cells.length);
  for (const [i, p] of cells.entries()) {
    await inputs.nth(i).fill(String(p));
  }
  // a table that already holds these numbers (a new node's is uniform) has nothing to apply
  const button = inspector(page).getByRole('button', { name: m.applyTable });
  if (apply && (await button.isEnabled())) {
    await button.click();
  }
}

/** Renames the network from its title in the top bar; `keep` presses Enter. */
async function rename(page: Page, name: string, keep: () => Promise<void>) {
  await page.getByRole('button', { name: new RegExp(`^${m.renameNetwork}:`) }).click();
  const field = page.getByRole('textbox', { name: m.networkNameLabel });
  await field.fill(name);
  await keep();
  await field.press('Enter');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(name);
}

test('screenshots of the web editor guide and tutorial', async ({ page }) => {
  // Tutorial 1: the start page, empty
  await page.goto('/');
  await expect(page.getByRole('heading', { name: m.examplesHeading })).toBeVisible();
  await shot(page, tutorial, '1-start');

  // Tutorial 2 and the guide's editor: Asia, then evidence
  await page.getByRole('button', { name: m.example('asia').title, exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await shot(page, tutorial, '2-asia');
  await page.getByLabel(m.observe('X', 'yes')).first().click();
  await shot(page, tutorial, '3-evidence');
  await page.getByLabel(m.observe('A', 'yes')).first().click({ modifiers: ['Alt'] });
  await shot(page, guide, 'editor');

  // Guide: a tooltip (#1264), on the rail's chance node tool
  await page.getByRole('button', { name: m.toolChance }).hover();
  await expect(page.getByRole('tooltip')).toBeVisible();
  await shot(page, guide, 'tooltip');
  await page.mouse.move(800, 600);

  // Guide: soft evidence, from the evidence panel's button
  await page.getByRole('button', { name: m.softEvidenceFor('S') }).first().click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await shot(page, guide, 'soft-evidence');
  await page.keyboard.press('Escape');

  // Guide: the command palette
  await page.getByRole('button', { name: new RegExp(`^${m.paletteOpen}`) }).click();
  await page.getByRole('combobox', { name: m.paletteLabel }).fill('L');
  await shot(page, guide, 'palette');
  await page.keyboard.press('Escape');

  // Guide: the inspector of D
  await page.getByTestId('node-D').locator('.belief-title').click();
  await expect(inspector(page)).toBeVisible();
  await shot(page, guide, 'inspector');
  await page.keyboard.press('Escape');

  // Guide: evidence impact in the analysis panel
  await page.getByRole('button', { name: m.showAnalysis }).click();
  await page.getByRole('tab', { name: m.impactTab }).click();
  await shot(page, guide, 'analysis');
  await page.getByRole('button', { name: m.hideAnalysis }).first().click();

  // Guide: renaming from the title (#1262)
  await rename(page, pt ? 'Minha clínica de tórax' : 'My chest clinic', () => shot(page, guide, 'rename'));

  // Guide: an influence diagram
  await page.goto('/');
  await page.getByRole('button', { name: m.example('oil').title, exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await shot(page, guide, 'influence-diagram');

  // Tutorial 4-6: build the sprinkler network from scratch
  await page.goto('/');
  await page.getByRole('button', { name: m.newNetwork, exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await page.getByRole('button', { name: m.hideLeftPanel }).first().click();
  await addNode(page, 'Cloudy', 640, 90);
  await shot(page, tutorial, '4-first-node');
  await addNode(page, 'Sprinkler', 260, 380);
  await addNode(page, 'Rain', 1020, 380);
  await addNode(page, 'WetGrass', 640, 680);
  await connect(page, 'Cloudy', 'Sprinkler');
  await connect(page, 'Cloudy', 'Rain');
  await connect(page, 'Sprinkler', 'WetGrass');
  await connect(page, 'Rain', 'WetGrass');
  await expect(page.locator('.react-flow__edge')).toHaveCount(4);
  await page.keyboard.press('Escape');
  // auto layout puts the cards in layers, apart, before the tables are filled
  await page.getByRole('button', { name: m.autoLayout }).click();
  await shot(page, tutorial, '5-arcs');
  // P(Cloudy); P(Sprinkler | Cloudy); P(Rain | Cloudy); P(WetGrass | Sprinkler, Rain)
  await fillTable(page, 'Cloudy', [0.5, 0.5]);
  await fillTable(page, 'Sprinkler', [0.1, 0.5, 0.9, 0.5]);
  await fillTable(page, 'Rain', [0.8, 0.2, 0.2, 0.8]);
  await fillTable(page, 'WetGrass', [0.99, 0.9, 0.9, 0, 0.01, 0.1, 0.1, 1], false);
  await shot(page, tutorial, '6-table');
  await inspector(page).getByRole('button', { name: m.applyTable }).click();
  await page.keyboard.press('Escape');

  // Tutorial 7: evidence on the new network
  await page.getByLabel(m.observe('WetGrass', 'yes')).first().click();
  await shot(page, tutorial, '7-evidence');

  // Tutorial 8-9: rename, then the export menu
  await rename(page, pt ? 'Meu irrigador' : 'My sprinkler', () => shot(page, tutorial, '8-rename'));
  await page.getByRole('button', { name: m.exportMenu }).click();
  await expect(page.getByRole('menu')).toBeVisible();
  await shot(page, tutorial, '9-export');
  await page.keyboard.press('Escape');

  // Tutorial 10 and the guide's home and delete: the start page with the networks made above
  await page.goto('/');
  const mine = pt ? 'Meu irrigador' : 'My sprinkler';
  await expect(page.getByText(mine).first()).toBeVisible();
  await shot(page, guide, 'home');
  await page.getByRole('button', { name: `${m.deleteNetwork}: ${mine}` }).click();
  await expect(page.getByRole('alertdialog')).toBeVisible();
  await shot(page, tutorial, '10-delete');
  await page.getByRole('alertdialog').getByRole('button', { name: m.deleteNetwork, exact: true }).click();
  await expect(page.getByRole('button', { name: m.restoreNetwork }).first()).toBeVisible();
  await shot(page, tutorial, '11-restore');
  await shot(page, guide, 'delete');
  await page.getByRole('button', { name: m.restoreNetwork }).first().click();
  await expect(page.getByRole('button', { name: `${m.deleteNetwork}: ${mine}` })).toBeVisible();
});
