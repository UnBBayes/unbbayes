// The four flows of the web release gate (open an example, new network, open a file, evidence and beliefs) and
// two visitors on one example (#1879), run in each browser against a deployed preview (#1393). Screenshots go to
// test-results/preview/<browser>-<step>.png and are attached to the report. A browser context is a separate
// browser profile (no shared storage, cookies or tabs), so the two visitors never share a profile.
import { expect, test, type Page, type TestInfo } from '@playwright/test';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const SHOTS = 'test-results/preview';

/** The server allows 10 new networks a minute per address (create-per-minute); one run makes about 18 from one address. */
const CREATE_LIMIT = 10;
const WINDOW_MS = 60_000;
/** Kept in a file because Playwright starts a new worker process for each browser project, and a worker's memory is not shared. */
const LOG = join(tmpdir(), 'unbbayes-preview-creations.json');

function recent(now: number): number[] {
  const all: number[] = existsSync(LOG) ? JSON.parse(readFileSync(LOG, 'utf8')) : [];
  return all.filter((t) => now - t < WINDOW_MS);
}

/**
 * Reserves `count` network creations before a test makes them: waits, and says so in the log, until the last
 * minute holds room for them under the server's limit, so a project never meets a 429 partway (the red would
 * mean nothing). Keeps one slot of margin for the clock difference between here and the server.
 */
async function reserveCreations(count: number) {
  for (;;) {
    const now = Date.now();
    const created = recent(now);
    if (created.length + count <= CREATE_LIMIT - 1) {
      for (let i = 0; i < count; i++) {
        created.push(now);
      }
      writeFileSync(LOG, JSON.stringify(created));
      return;
    }
    const wait = WINDOW_MS - (now - created[0]) + 500;
    console.log(`pacing: ${created.length} networks created in the last minute, waiting ${Math.ceil(wait / 1000)} s for the server's limit of ${CREATE_LIMIT} a minute`);
    await new Promise((resolve) => setTimeout(resolve, wait));
  }
}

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
  await reserveCreations(1);
  await openAsia(page);
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '1-open-example');
});

test('new network with one node', async ({ page }, testInfo) => {
  await reserveCreations(1);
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
  await reserveCreations(1);
  await page.goto('/');
  await page.getByLabel('Open a file…').setInputFiles(EXAMPLES + 'asia.net');
  await page.waitForURL(/\?network=/);
  await connected(page);
  await expect(page.getByText('8 nodes · 8 arcs')).toBeVisible();
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '3-open-file');
});

test('evidence and beliefs', async ({ page }, testInfo) => {
  await reserveCreations(1);
  await openAsia(page);
  await page.getByLabel('Observe X = yes').first().click();
  await expect(page.getByText(/P\(evidence\) = 0\.1103/).first()).toBeVisible();
  await page.waitForTimeout(1500);
  await shot(page, testInfo, '4-evidence');
});

test('two visitors see only their own evidence and edits', async ({ browser }, testInfo) => {
  await reserveCreations(2);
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
