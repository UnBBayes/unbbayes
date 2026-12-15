// The four flows of the web release gate (open an example, new network, open a file, evidence and beliefs) and
// two visitors on one example (#1879), run in each browser against a deployed preview (#1393). Screenshots go to
// test-results/preview/<browser>-<step>.png and are attached to the report. A browser context is a separate
// browser profile (no shared storage, cookies or tabs), so the two visitors never share a profile.
import { expect, test, type Page, type TestInfo } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const SHOTS = 'test-results/preview';
/** examples/bn/net in the repository. */
const EXAMPLES = fileURLToPath(new URL('../../../examples/bn/net/', import.meta.url));

async function shot(page: Page, testInfo: TestInfo, name: string) {
  mkdirSync(SHOTS, { recursive: true });
  const path = `${SHOTS}/${testInfo.project.name}-${name}.png`;
  await page.screenshot({ path });
  await testInfo.attach(`${testInfo.project.name}-${name}`, { path, contentType: 'image/png' });
}

async function connected(page: Page) {
  await expect(page.getByRole('status').filter({ hasText: 'Connected' })).toBeVisible({ timeout: 30_000 });
}

async function openAsia(page: Page): Promise<string> {
  await page.goto('/');
  await page.getByRole('button', { name: 'Chest clinic (Asia)', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await connected(page);
  await expect(page.getByText('8 nodes · 8 arcs')).toBeVisible();
  return new URL(page.url()).searchParams.get('network')!;
}

test('open an example', async ({ page }, testInfo) => {
  await openAsia(page);
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '1-open-example');
});

test('new network with one node', async ({ page }, testInfo) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await connected(page);
  await page.getByRole('button', { name: /^Chance node/ }).click();
  await page.locator('.react-flow__pane').click({ position: { x: 300, y: 200 } });
  await expect(page.getByTestId('node-Node1')).toBeVisible();
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '2-new-network');
});

test('open a file from disk', async ({ page }, testInfo) => {
  await page.goto('/');
  await page.getByLabel('Open a file…').setInputFiles(EXAMPLES + 'asia.net');
  await page.waitForURL(/\?network=/);
  await connected(page);
  await expect(page.getByText('8 nodes · 8 arcs')).toBeVisible();
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '3-open-file');
});

test('evidence and beliefs', async ({ page }, testInfo) => {
  await openAsia(page);
  await page.getByLabel('Observe X = yes').first().click();
  await expect(page.getByText(/P\(evidence\) = 0\.1103/).first()).toBeVisible();
  await page.waitForTimeout(1500);
  await shot(page, testInfo, '4-evidence');
});

test('two visitors see only their own evidence and edits', async ({ browser }, testInfo) => {
  const a = await (await browser.newContext()).newPage();
  const b = await (await browser.newContext()).newPage();
  const idA = await openAsia(a);
  const idB = await openAsia(b);
  expect(idB, 'each visitor has a network of their own').not.toBe(idA);
  await shot(a, testInfo, '5-two-visitor-A-before');
  await shot(b, testInfo, '5-two-visitor-B-before');

  await a.getByLabel('Observe X = yes').first().click();
  await expect(a.getByText(/P\(evidence\) = /).first()).toBeVisible();
  await a.keyboard.press('F2');
  const field = a.getByRole('textbox', { name: 'Network name' });
  await field.fill("A's clinic");
  await field.press('Enter');
  await expect(a.getByRole('heading', { level: 1 })).toHaveText("A's clinic");
  await a.waitForTimeout(1000);
  await shot(a, testInfo, '5-two-visitor-A-after');

  await b.waitForTimeout(1500);
  await expect(b.getByText(/P\(evidence\) = /)).toHaveCount(0);
  await b.reload();
  await connected(b);
  await expect(b.getByText(/P\(evidence\) = /)).toHaveCount(0);
  await expect(b.getByRole('heading', { level: 1 })).not.toHaveText("A's clinic");
  await shot(b, testInfo, '5-two-visitor-B-after');

  await a.context().close();
  await b.context().close();
});
