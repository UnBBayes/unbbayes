// Leaving the page while the server doesn't have an edit yet (issue #3809), in a real browser with the real server.
import { expect, test, type Page } from '@playwright/test';

import { waitForEditor } from './helpers';

const nodes = (page: Page) => page.locator('.react-flow__node');
const pane = (page: Page) => page.locator('.react-flow__pane');
const status = (page: Page) => page.locator('.ub-connection');
const kept = (page: Page) => page.evaluate(() => Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.')).length);

/** What gets through between the page and the server; the page itself keeps its connection. */
interface Line {
  toServer: boolean;
  toPage: boolean;
}

async function lineOf(page: Page): Promise<Line> {
  const line = { toServer: true, toPage: true };
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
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
  });
  return line;
}

/** The questions of the browser itself; each is answered with `stay`. */
function questions(page: Page, stay = false): string[] {
  const asked: string[] = [];
  page.on('dialog', (dialog) => {
    asked.push(dialog.type());
    void (stay ? dialog.dismiss() : dialog.accept());
  });
  return asked;
}

async function newNetwork(page: Page) {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  await expect(page.getByRole('contentinfo')).toContainText('0 nodes');
}

async function addNode(page: Page, x: number, count: number) {
  await pane(page).dblclick({ position: { x, y: 250 } });
  await expect(nodes(page)).toHaveCount(count);
}

/** The latest version of the network, as the server has it. */
const version = async (page: Page, url = page.url()) =>
  (await (await page.request.get(`/api/networks/${new URL(url).searchParams.get('network')}`)).json()).version as number;

test('an edit that had not reached the server is there after a reload, once, and nothing was asked', async ({ page }) => {
  const line = await lineOf(page);
  const asked = questions(page);
  await newNetwork(page);
  const before = await version(page);
  line.toServer = false;
  await addNode(page, 300, 1);
  line.toServer = true;
  await page.reload();
  await expect(nodes(page)).toHaveCount(1);
  await expect.poll(() => version(page)).toBe(before + 1);
  await expect.poll(() => kept(page)).toBe(0);
  await page.reload();
  await expect(nodes(page)).toHaveCount(1);
  expect(await version(page)).toBe(before + 1);
  expect(asked).toEqual([]);
  await expect(page.getByText(/had.?n.t been saved|couldn.t be made/)).toHaveCount(0);
});

test('an edit whose answer was lost is neither made again nor listed, though its node is gone since', async ({ page, context }) => {
  const line = await lineOf(page);
  questions(page);
  await newNetwork(page);
  const url = page.url();
  const before = await version(page);
  line.toPage = false;
  await addNode(page, 300, 1);
  await expect.poll(() => version(page)).toBe(before + 1);
  await page.goto('/');
  expect(await kept(page)).toBe(1);
  // somebody else deletes the node meanwhile
  const stranger = await (await context.browser()!.newContext()).newPage();
  await stranger.goto(url);
  await nodes(stranger).getByText('Node1').click(); // its title: a click on a state enters evidence
  await stranger.keyboard.press('Delete');
  await expect(nodes(stranger)).toHaveCount(0);
  await expect.poll(() => version(page, url)).toBe(before + 2);
  await stranger.context().close();
  const again = await context.newPage(); // another tab, so another author
  await again.goto(url);
  await waitForEditor(again);
  await expect.poll(() => kept(again)).toBe(0);
  await expect(nodes(again)).toHaveCount(0);
  expect(await version(again)).toBe(before + 2);
  await expect(again.getByText(/couldn.t be made/)).toHaveCount(0);
});

test('with a longer wait the status line says so and the browser asks: Stay loses nothing, and Leave brings the edit back', async ({ page }) => {
  const line = await lineOf(page);
  await newNetwork(page);
  line.toServer = false;
  await addNode(page, 300, 1);
  await expect(status(page)).toHaveText('Saving changes…');
  await expect(status(page)).not.toHaveClass(/\bok\b/);
  await expect(page.getByText('Updating beliefs')).toHaveCount(0);
  let stay = true;
  const asked: string[] = [];
  page.on('dialog', (dialog) => {
    asked.push(dialog.type());
    void (stay ? dialog.dismiss() : dialog.accept());
  });
  await page.evaluate(() => void setTimeout(() => location.reload()));
  await expect.poll(() => asked).toEqual(['beforeunload']);
  await expect(nodes(page)).toHaveCount(1);
  await expect(status(page)).toHaveText('Saving changes…');
  stay = false;
  line.toServer = true;
  await page.goto('/');
  expect(asked).toEqual(['beforeunload', 'beforeunload']);
  await page.goBack();
  await expect(nodes(page)).toHaveCount(1);
  await expect.poll(() => kept(page)).toBe(0);
  await expect(status(page)).toHaveText('Connected');
  await page.reload();
  await expect(nodes(page)).toHaveCount(1);
  expect(asked).toHaveLength(2); // every edit is confirmed
});

test('with the storage full the browser asks at once', async ({ page }) => {
  const line = await lineOf(page);
  const asked = questions(page);
  await newNetwork(page);
  line.toServer = false;
  await page.evaluate(() => {
    Storage.prototype.setItem = () => {
      throw new DOMException('full', 'QuotaExceededError');
    };
  });
  await addNode(page, 300, 1);
  await page.reload();
  expect(asked).toEqual(['beforeunload']);
});

test('two tabs: an edit belongs to its tab while that one is open, and is made once after it is closed', async ({ page, context }) => {
  const line = await lineOf(page);
  questions(page);
  await newNetwork(page);
  const before = await version(page);
  line.toServer = false;
  await addNode(page, 300, 1);
  // as when it goes into the background
  await page.evaluate(() => {
    Object.defineProperty(document, 'visibilityState', { value: 'hidden', configurable: true });
    document.dispatchEvent(new Event('visibilitychange'));
  });
  expect(await kept(page)).toBe(1);
  const other = await context.newPage();
  const url = page.url();
  await other.goto(url);
  await waitForEditor(other);
  await expect(other.getByRole('contentinfo')).toContainText('0 nodes');
  await other.reload();
  await waitForEditor(other);
  expect(await version(other)).toBe(before);
  expect(await kept(other)).toBe(1);
  await page.goto('/');
  await other.reload();
  await expect(nodes(other)).toHaveCount(1);
  await expect.poll(() => version(other)).toBe(before + 1);
  await expect.poll(() => kept(other)).toBe(0);
  await expect(other.getByText(/couldn.t be made/)).toHaveCount(0);
});
