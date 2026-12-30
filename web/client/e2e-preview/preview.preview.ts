// The four flows of the web release gate (open an example, new network, open a file, evidence and beliefs) and
// two visitors on one example (#1879), run in each browser against a deployed preview (#1393). Screenshots go to
// test-results/preview/<browser>-<step>.png and are attached to the report. A browser context is a separate
// browser profile (no shared storage, cookies or tabs), so the two visitors never share a profile.
import { chromium, expect, test, type BrowserContext, type Page, type TestInfo } from '@playwright/test';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { COOKIE_PATHS, emptyObserved, outsideHost, problems } from './observedStorage';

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

// The store count and clean-up (#2154). A run against a server whose store other people share must not leave
// networks behind: the live copy refuses new ones at its cap, and deleting is off there. Every network this run
// makes is noted (id and owner token, from the browser's storage), deleted at the end where the server allows it,
// and the count in /api/info before and after is compared. A run that grew the store fails, unless
// PREVIEW_ALLOW_GROWTH=1 says that is expected (a throwaway preview). The counts go to store-count-<browser>.json.
// With PREVIEW_STORE_URL the run creates its networks on PREVIEW_URL, a gate copy with a database of its own (#2247),
// and the counts are those of the other server, the live one: they prove that the run left nothing there.
interface Made { id: string; token?: string }
const made: Made[] = [];
let countBefore: number | null = null;

/**
 * Notes the networks this browser context made. The editor keeps each new network's owner token in localStorage
 * (unbbayes.owner.<id>, #1283), so the context's storage says which networks it made and lets this run delete them.
 * (The creating response's body is no use: a browser drops it once the page moves on.) Call before a context closes.
 */
async function harvest(context: BrowserContext) {
  const state = await context.storageState();
  for (const origin of state.origins) {
    for (const item of origin.localStorage) {
      if (item.name.startsWith('unbbayes.owner.') && !made.some((m) => m.id === item.name.slice('unbbayes.owner.'.length))) {
        made.push({ id: item.name.slice('unbbayes.owner.'.length), token: item.value });
      }
    }
  }
}

async function storeCount(baseURL: string): Promise<{ count: number | null; limit: number | null; deleteAllowed: boolean }> {
  const info = (await (await fetch(new URL('/api/info', baseURL))).json()) as { networkCount?: number; networkLimit?: number; deleteAllowed?: boolean };
  return { count: info.networkCount ?? null, limit: info.networkLimit ?? null, deleteAllowed: info.deleteAllowed ?? false };
}

/** The server whose store must not grow. */
const storeOf = (baseURL: string) => process.env.PREVIEW_STORE_URL || baseURL;

test.beforeAll(async ({}, testInfo) => {
  countBefore = (await storeCount(storeOf(testInfo.project.use.baseURL!))).count;
});

test.afterEach(async ({ context }) => {
  await harvest(context);
});

test.afterAll(async ({}, testInfo) => {
  const baseURL = testInfo.project.use.baseURL!;
  const before = await storeCount(baseURL);
  let deleted = 0;
  if (before.deleteAllowed) {
    for (const network of made) {
      const answer = await fetch(new URL(`/api/networks/${network.id}`, baseURL), {
        method: 'DELETE',
        headers: network.token ? { 'X-Owner-Token': network.token } : {},
      });
      deleted += answer.status === 204 ? 1 : 0;
    }
  }
  const store = storeOf(baseURL);
  const elsewhere = new URL(store).origin !== new URL(baseURL).origin;
  const after = await storeCount(store);
  const grew = countBefore !== null && after.count !== null ? after.count - countBefore : null;
  mkdirSync(SHOTS, { recursive: true });
  writeFileSync(`${SHOTS}/store-count-${testInfo.project.name}.json`, JSON.stringify({
    project: testInfo.project.name, url: store, ranOn: baseURL, countBefore, countAfter: after.count, limit: after.limit,
    created: made.length, deleted, deleteAllowed: before.deleteAllowed, grew,
  }, null, 2));
  console.log(`store of ${store}: ${countBefore} before, ${after.count} after (limit ${after.limit}); this run made ${made.length}, deleted ${deleted}`);
  if (grew === null && elsewhere) {
    throw new Error(`the number of networks on ${store} could not be read (before: ${countBefore}, after: ${after.count}), so nothing `
      + 'shows that this run left it alone. Is PREVIEW_STORE_URL the live server?');
  }
  if (grew !== null && grew > 0 && elsewhere) {
    throw new Error(`the store of ${store} grew by ${grew} during this run, which made its ${made.length} network(s) on ${baseURL}. `
      + 'A visitor may have made one there: run again, and look closer if it grows each time.');
  }
  if (grew !== null && grew > 0 && process.env.PREVIEW_ALLOW_GROWTH !== '1') {
    throw new Error(`this run left ${grew} network(s) in the server's store: it made ${made.length}, deleted ${deleted} (`
      + (before.deleteAllowed ? 'an unedited example copy cannot be deleted, and a deleted network counts until the purge' : 'deleting is off there')
      + '). Run against a throwaway server, or set PREVIEW_ALLOW_GROWTH=1 if growth is expected.');
  }
});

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
  const contextA = await browser.newContext();
  const contextB = await browser.newContext();
  const a = await contextA.newPage();
  const b = await contextB.newPage();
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

  await harvest(contextA);
  await harvest(contextB);
  await contextA.close();
  await contextB.close();
});

// The first five minutes of a new visitor (#1881): an empty canvas, two nodes and an arc, evidence. A visitor
// did none of the things that could go wrong yet, so nothing here may raise an alert or a toast the visitor did
// not cause. A watcher in the page records every alert that ever appears (an alert can come and go between two
// looks), and the test fails on any. On rc6 the empty canvas already showed "Beliefs could not be computed".
test('first five minutes: no alert nobody asked for', async ({ page }, testInfo) => {
  await reserveCreations(1);
  await page.addInitScript(() => {
    (window as unknown as { __alerts: string[] }).__alerts = [];
    const seen = (window as unknown as { __alerts: string[] }).__alerts;
    new MutationObserver(() => {
      document.querySelectorAll('[role="alert"]').forEach((el) => {
        const text = (el.textContent ?? '').trim();
        if (text && !seen.includes(text)) {
          seen.push(text);
        }
      });
    }).observe(document, { childList: true, subtree: true, characterData: true });
  });
  const alerts = () => page.evaluate(() => (window as unknown as { __alerts: string[] }).__alerts);
  const frames: string[] = [];
  page.on('websocket', (ws) => ws.on('framereceived', ({ payload }) => frames.push(typeof payload === 'string' ? payload : payload.toString())));

  // what this browser really ends up with: Set-Cookie of the page and the info call, outside hosts, storage (#2142)
  const observed = emptyObserved();
  const origin = new URL(testInfo.project.use.baseURL ?? process.env.PREVIEW_URL ?? '').origin;
  page.on('request', (r) => {
    const host = outsideHost(r.url(), origin);
    if (host && !observed.hosts.includes(host)) {
      observed.hosts.push(host);
    }
  });
  page.on('response', async (r) => {
    const u = new URL(r.url());
    if (u.origin === origin && (COOKIE_PATHS as readonly string[]).includes(u.pathname)) {
      for (const h of await r.headersArray()) {
        if (h.name.toLowerCase() === 'set-cookie') {
          observed.set_cookie[u.pathname].push(h.value);
        }
      }
    }
  });

  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await connected(page);
  await expect(page.getByText('0 nodes · 0 arcs')).toBeVisible();
  // the server answers the beliefs request of an empty network; give that answer time to arrive and to show
  await expect.poll(() => frames.some((f) => f.includes('beliefs'))).toBe(true);
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '6-first-five-minutes-1-empty');

  const pane = page.locator('.react-flow__pane');
  const chance = page.getByRole('button', { name: /^Chance node/ });
  await chance.click();
  await pane.click({ position: { x: 300, y: 150 } });
  await expect(page.getByTestId('node-Node1')).toBeVisible();
  await chance.click();
  await pane.click({ position: { x: 300, y: 450 } });
  await expect(page.getByTestId('node-Node2')).toBeVisible();

  // an arc from Node1 to Node2, drawn by hand; the drag is tried again if it started before the handles were ready
  const centre = async (selector: string) => {
    const box = (await page.locator(selector).boundingBox())!;
    return { x: box.x + box.width / 2, y: box.y + box.height / 2 };
  };
  for (let attempt = 0; attempt < 3 && (await page.locator('.react-flow__edge').count()) === 0; attempt++) {
    await page.waitForTimeout(500);
    const a = await centre('[data-testid="node-Node1"] .react-flow__handle.source');
    const b = await centre('[data-testid="node-Node2"] .react-flow__handle.target');
    await page.mouse.move(a.x, a.y);
    await page.mouse.down();
    await page.mouse.move(a.x + (b.x - a.x) / 4, a.y + (b.y - a.y) / 4, { steps: 4 });
    await page.mouse.move(b.x, b.y, { steps: 12 });
    await page.mouse.up();
    await page.waitForTimeout(500);
  }
  await expect(page.locator('.react-flow__edge')).toHaveCount(1);
  await expect(page.getByText('2 nodes · 1 arc')).toBeVisible();
  await page.waitForTimeout(1000);
  await shot(page, testInfo, '6-first-five-minutes-2-two-nodes-one-arc');

  await page.getByLabel('Observe Node1 = yes').first().click();
  await expect(page.getByText(/P\(evidence\) = /).first()).toBeVisible();
  await page.waitForTimeout(1500);
  await shot(page, testInfo, '6-first-five-minutes-3-evidence');

  // the storage the flow left, for the privacy check (#2142); the /api/info call is made in the page's own cookie jar
  await page.request.get('/api/info').then(async (r) => {
    for (const h of r.headersArray()) {
      if (h.name.toLowerCase() === 'set-cookie') {
        observed.set_cookie['/api/info'].push(h.value);
      }
    }
  });
  const inPage = await page.evaluate(() => ({
    document_cookie: document.cookie,
    local_storage: Object.keys(localStorage),
    session_storage: Object.keys(sessionStorage),
  }));
  Object.assign(observed, inPage, { cookies: (await page.context().cookies()).map((c) => c.name) });
  expect(problems(observed), 'the observed_storage block must have every key').toEqual([]);
  mkdirSync(SHOTS, { recursive: true });
  writeFileSync(`${SHOTS}/${testInfo.project.name}-6-first-five-minutes-observed-storage.json`, JSON.stringify(observed, null, 1));

  // the alerts go to a file per browser, for the gate's manifest (flow first-five-minutes, unexpected_alerts)
  const seen = await alerts();
  mkdirSync(SHOTS, { recursive: true });
  writeFileSync(`${SHOTS}/${testInfo.project.name}-6-first-five-minutes-alerts.json`, JSON.stringify({ unexpected_alerts: seen }, null, 1));
  expect(seen, 'alerts that appeared in the first five minutes').toEqual([]);
});

// Back from the editor to the start page, and Forward again (#2162, #4678). A browser may restore the start page from
// its back/forward cache exactly as it was left, "Working…" with every button disabled, or load it anew, as Chromium does
// for a page sent with no-store (#4622). The flow asserts what a person needs either way; the restored page itself is
// covered by the client test in App.test.tsx. Chromium only, with its back/forward cache on, as people have it:
// Playwright switches it off, so the test starts a browser of its own.
test.describe('Back to the start page', () => {
  test('after Back the start page is usable, and after Forward an edit made just before is there', async ({ browserName, baseURL }, testInfo) => {
    test.skip(browserName !== 'chromium', "the browser with its cache on is Chromium's");
    await reserveCreations(1);
    // a browser of its own, started without the flag that switches the cache off, so the other tests are unchanged
    const browser = await chromium.launch({ ignoreDefaultArgs: ['--disable-back-forward-cache'], channel: testInfo.project.use.channel });
    const ownContext = await browser.newContext({ baseURL: baseURL! });
    const page = await ownContext.newPage();
    await page.goto('/');
    await page.getByRole('button', { name: 'New network', exact: true }).click();
    await page.waitForURL(/\?network=/);
    await connected(page);

    // a node, and Back at once
    await page.getByRole('button', { name: /^Chance node/ }).click();
    await page.locator('.react-flow__pane').click({ position: { x: 300, y: 200 } });
    await expect(page.getByTestId('node-Node1')).toBeVisible();

    // a page restored from the cache fires no load event, so wait for the navigation to commit only
    await page.goBack({ waitUntil: 'commit' });
    await page.waitForURL((u) => !u.search.includes('network='), { waitUntil: 'commit' });
    await expect(page.getByRole('button', { name: 'New network', exact: true })).toBeEnabled();
    await expect(page.getByText('Working…')).toHaveCount(0);

    await page.goForward({ waitUntil: 'commit' });
    await page.waitForURL(/\?network=/, { waitUntil: 'commit' });
    await connected(page);
    await expect(page.getByTestId('node-Node1')).toBeVisible();
    await harvest(ownContext);
    await browser.close();
  });
});
