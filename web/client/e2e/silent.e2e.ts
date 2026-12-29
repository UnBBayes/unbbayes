// A connection that goes silent without closing (issue #3809, section 5 of its design), in a real browser with the real server.
// The page's clock runs ahead, so that nobody waits for the 45 seconds.
import { expect, test, type Page } from '@playwright/test';
import { connect, waitForEditor } from './helpers';

const nodes = (page: Page) => page.locator('.react-flow__node');
const status = (page: Page) => page.getByRole('contentinfo');

/** One connection of a page, as the server sees it. */
interface Line {
  url: URL;
  /** Whether messages get through; the server never hears that the page gave the connection up. */
  toServer: boolean;
  toPage: boolean;
  endedByServer: boolean;
}

/** The page's connections, the newest last. Each works until somebody cuts it. */
async function linesOf(page: Page): Promise<Line[]> {
  const lines: Line[] = [];
  await page.clock.install();
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const line: Line = { url: new URL(ws.url()), toServer: true, toPage: true, endedByServer: false };
    lines.push(line);
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (line.toServer) {
        server.send(message);
      }
    });
    server.onMessage((message) => {
      if (line.toPage) {
        ws.send(message);
      }
    });
    ws.onClose(() => undefined); // the network is away: the server isn't told
    server.onClose(() => {
      line.endedByServer = true;
    });
  });
  return lines;
}

async function twoNodes(page: Page) {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  const pane = page.locator('.react-flow__pane');
  await pane.dblclick({ position: { x: 300, y: 150 } });
  await expect(nodes(page)).toHaveCount(1);
  await pane.dblclick({ position: { x: 300, y: 450 } });
  await expect(nodes(page)).toHaveCount(2);
}

interface Saved {
  version: number;
  nodes: { name: string; x: number; probabilities?: number[] }[];
  edges: unknown[];
}

/** The network as the server has it, with its version. */
const saved = async (page: Page) => {
  const answer = await (await page.request.get(`/api/networks/${new URL(page.url()).searchParams.get('network')}`)).json();
  return { ...(answer.data), version: answer.version } as Saved;
};

for (const lost of ['everything', 'only the answers'] as const) {
  test(`the page connects again within a minute and each edit made meanwhile is there once (${lost} lost)`, async ({ page }) => {
    const lines = await linesOf(page);
    await twoNodes(page);
    await expect.poll(async () => (await saved(page)).nodes.length).toBe(2);
    await expect(status(page)).not.toContainText('Updating');
    const before = await saved(page);
    const x = before.nodes.find((n) => n.name === 'Node1')!.x;

    lines[0].toPage = false;
    lines[0].toServer = lost !== 'everything';
    await page.getByLabel('Observe Node2 = yes').first().click();
    await connect(page, 'Node1', 'Node2');
    await page.getByTestId('node-Node1').locator('.belief-title').click();
    const panel = page.getByRole('complementary', { name: 'Node Node1' });
    await panel.locator('input.cpt-cell').first().fill('0.9');
    await panel.locator('input.cpt-cell').nth(1).fill('0.1');
    await panel.getByRole('button', { name: 'Apply table' }).click();
    await page.getByTestId('node-Node1').locator('.belief-title').click();
    await page.keyboard.press('ArrowRight');
    if (lost === 'everything') {
      await page.clock.runFor(3_000);
      await expect(status(page)).toContainText('Saving changes…');
      expect((await saved(page)).version).toBe(before.version);
    } else {
      await expect.poll(async () => (await saved(page)).version).toBe(before.version + 4);
    }

    await page.clock.runFor(51_000);
    await waitForEditor(page);
    expect(lines).toHaveLength(2);
    await expect.poll(async () => (await saved(page)).version).toBe(before.version + 4);
    const after = await saved(page);
    expect(after.edges).toHaveLength(1);
    expect(after.nodes.find((n) => n.name === 'Node1')!.x).toBeGreaterThan(x);
    await expect(status(page)).not.toContainText(/Updating|Saving/);
    // the same page, so its place went over and the server closed the old connection
    expect(lines[1].url.searchParams.get('page')).toBe(lines[0].url.searchParams.get('page'));
    await expect.poll(() => lines[0].endedByServer).toBe(true);
  });
}

test('somebody who only watches gets what they missed, and another page keeps its connection', async ({ page, browser }) => {
  // each in a context of its own, because the tabs of one context share the test's clock
  await twoNodes(page);
  const watcher = await (await browser.newContext()).newPage();
  const lines = await linesOf(watcher);
  await watcher.goto(page.url());
  await waitForEditor(watcher);
  const copy = await (await browser.newContext()).newPage();
  const others = await linesOf(copy);
  await copy.goto(page.url());
  await waitForEditor(copy);
  expect(others[0].url.searchParams.get('page')).not.toBe(lines[0].url.searchParams.get('page'));

  lines[0].toPage = false;
  await page.locator('.react-flow__pane').dblclick({ position: { x: 500, y: 300 } });
  await expect(nodes(copy)).toHaveCount(3);
  await expect(nodes(watcher)).toHaveCount(2);
  await watcher.clock.runFor(51_000);
  await expect(nodes(watcher)).toHaveCount(3);
  await waitForEditor(watcher);
  await expect.poll(() => lines[0].endedByServer).toBe(true);
  expect(others).toHaveLength(1);
  expect(others[0].endedByServer).toBe(false);
  await watcher.context().close();
  await copy.context().close();
});
