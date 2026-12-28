// Moves that don't end with the mouse button (issue #4038): with the arrow keys, and a drag that a second finger cuts short.
// A second browser with the same network sees every new place.
import { expect, test, type Browser, type Page } from '@playwright/test';

import { openFile, sentOps, waitForEditor } from './helpers';

type Op = { action: string; args: Record<string, unknown> };
type Places = Record<string, { x: number; y: number }>;

const card = (page: Page, name: string) => page.getByTestId(`node-${name}`);
/** The moves among the ops, each as the nodes it moved. */
const moves = (ops: Op[]) => ops.map((op) => (op.action === 'batch' ? (op.args.actions as Op[]) : [op]))
  .filter((step) => step.every((op) => op.action === 'move_node')).map((step) => step.map((op) => op.args.name as string).sort());

/** Where the server has the nodes. */
async function places(page: Page): Promise<Places> {
  const id = new URL(page.url()).searchParams.get('network')!;
  const { data } = (await (await page.request.get(`/api/networks/${id}`)).json()) as { data: { nodes: { name: string; x: number; y: number }[] } };
  return Object.fromEntries(data.nodes.map(({ name, x, y }) => [name, { x, y }]));
}

/** Another browser that has the network open. */
async function second(browser: Browser, page: Page): Promise<Page> {
  const other = await (await browser.newContext()).newPage();
  await other.goto(page.url());
  await waitForEditor(other);
  return other;
}

/** Where the node is on the page's canvas, in the canvas's own units. */
const shown = (page: Page, name: string) => page.locator(`.react-flow__node[data-id="${name}"]`).evaluate((e) => {
  const at = new DOMMatrix((e as HTMLElement).style.transform);
  return { x: at.e, y: at.f };
});

/** Waits until the other page shows the node where this one does, moved by so much from the place it had; a unit of the file can be lost. */
async function movedBy(pages: Page[], name: string, from: { x: number; y: number }, dx: number, dy: number) {
  for (const p of pages) {
    await expect.poll(async () => {
      const now = await shown(p, name);
      return Math.abs(now.x - from.x - dx) <= 1.5 && Math.abs(now.y - from.y - dy) <= 1.5 ? 'there' : `${now.x - from.x}, ${now.y - from.y}`;
    }).toBe('there');
  }
}

test('nodes moved with the arrow keys are saved, and one undo takes a row of presses back', async ({ page, browser }) => {
  const ops = sentOps(page);
  await openFile(page, 'asia.net');
  const other = await second(browser, page);
  const before = await places(page);
  const a = await shown(page, 'A');
  const s = await shown(page, 'S');

  await card(page, 'A').locator('.belief-title').click();
  for (let i = 0; i < 4; i++) {
    await page.keyboard.press('Shift+ArrowUp');
  }
  await expect.poll(() => moves(ops)).toEqual([['A']]);
  await movedBy([page, other], 'A', a, 0, -80);

  // a selection moves as a whole
  await page.keyboard.press('ControlOrMeta+a');
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowRight');
  await expect.poll(() => moves(ops)).toEqual([['A'], ['A', 'B', 'D', 'E', 'L', 'S', 'T', 'X']]);
  await movedBy([page, other], 'A', a, 10, -80);
  await movedBy([page, other], 'S', s, 10, 0);

  const undo = page.getByRole('button', { name: 'Undo', exact: true });
  await undo.click();
  await expect.poll(async () => (await places(page)).S).toEqual(before.S);
  await expect(undo).toBeEnabled();
  await undo.click();
  await expect.poll(() => places(page)).toEqual(before);
  await expect(undo).toBeDisabled();
});

test('undo right after a press takes the move back, and redo makes it again', async ({ page, browser }) => {
  await openFile(page, 'asia.net');
  const other = await second(browser, page);
  const before = await places(page);
  const a = await shown(page, 'A');
  await card(page, 'A').locator('.belief-title').click();
  await page.keyboard.press('Shift+ArrowUp');
  await page.keyboard.press('ControlOrMeta+z');
  await movedBy([page], 'A', a, 0, 0);
  await page.keyboard.press('ControlOrMeta+Shift+z');
  await movedBy([page, other], 'A', a, 0, -20);
  await page.getByRole('button', { name: 'Undo', exact: true }).click();
  await movedBy([page, other], 'A', a, 0, 0);
  expect(await places(page)).toEqual(before);
});

test('a move with the keys is saved when the page is reloaded at once', async ({ page }) => {
  await openFile(page, 'asia.net');
  const before = await places(page);
  await card(page, 'A').locator('.belief-title').click();
  await page.keyboard.press('Shift+ArrowUp');
  await page.reload();
  await waitForEditor(page);
  await expect.poll(async () => (await places(page)).A.y).toBeLessThan(before.A.y);
});

test('a drag that a second finger ends is saved, as one step', async ({ browser, browserName }) => {
  test.skip(browserName !== 'chromium', 'the touches are sent through the browser\'s own protocol, which only Chromium has');
  const page = await (await browser.newContext({ hasTouch: true, viewport: { width: 1280, height: 800 } })).newPage();
  const ops = sentOps(page);
  await openFile(page, 'asia.net');
  const other = await second(browser, page);
  const before = await places(page);
  const a = await shown(page, 'A');

  const box = (await card(page, 'A').locator('.belief-title').boundingBox())!;
  const finger = { x: box.x + box.width / 2, y: box.y + box.height / 2, id: 0 };
  const cdp = await page.context().newCDPSession(page);
  const touch = (type: 'touchStart' | 'touchMove' | 'touchEnd', touchPoints: { x: number; y: number; id: number }[]) =>
    cdp.send('Input.dispatchTouchEvent', { type, touchPoints });
  await touch('touchStart', [finger]);
  for (let i = 1; i <= 5; i++) {
    await touch('touchMove', [{ ...finger, y: finger.y + 10 * i }]);
  }
  const first = { ...finger, y: finger.y + 50 };
  const another = { x: finger.x + 150, y: finger.y + 200, id: 1 };
  await touch('touchStart', [first, another]);
  await touch('touchMove', [{ ...first, y: first.y + 5 }, { ...another, y: another.y + 5 }]);
  await touch('touchEnd', []);

  await expect.poll(() => moves(ops)).toEqual([['A']]);
  await expect.poll(async () => (await places(page)).A.y).toBeGreaterThan(before.A.y);
  const now = await shown(page, 'A');
  await movedBy([other], 'A', a, now.x - a.x, now.y - a.y);
  await page.getByRole('button', { name: 'Undo', exact: true }).click();
  await expect.poll(() => places(page)).toEqual(before);
});
