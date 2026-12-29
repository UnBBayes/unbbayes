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

/** Sends touches as fingers do: Playwright itself only taps. */
async function fingers(page: Page) {
  const cdp = await page.context().newCDPSession(page);
  return (type: 'touchStart' | 'touchMove' | 'touchEnd', touchPoints: { x: number; y: number; id: number }[]) =>
    cdp.send('Input.dispatchTouchEvent', { type, touchPoints });
}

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
  const touch = await fingers(page);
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

/** Where the canvas is scrolled to. */
const scrolled = (page: Page) => page.locator('.react-flow__viewport').evaluate((e) => (e as HTMLElement).style.transform);

/** Waits until the view that fits the network on the screen no longer changes, or a finger would miss its node. */
async function settled(page: Page) {
  let last = '';
  await expect.poll(async () => {
    const before = last;
    last = await scrolled(page);
    return last === before;
  }, { intervals: [150] }).toBe(true);
}

/** That the node is held, and not the canvas behind it. */
const holds = (page: Page, name: string) => expect(page.locator(`.react-flow__node[data-id="${name}"]`)).toHaveClass(/dragging/);

/** The canvas scrolls by itself while a node is held at its edge, and stays where it is afterwards. */
async function staysStill(page: Page) {
  const at = await scrolled(page);
  await page.waitForTimeout(300);
  expect(await scrolled(page), 'the canvas is still').toBe(at);
}

test('the canvas stops scrolling when a second finger ends a drag at its edge', async ({ browser, browserName }) => {
  test.skip(browserName !== 'chromium', 'the touches are sent through the browser\'s own protocol, which only Chromium has');
  const page = await (await browser.newContext({ hasTouch: true, viewport: { width: 1280, height: 800 } })).newPage();
  await openFile(page, 'asia.net');
  const canvas = (await page.locator('.react-flow').boundingBox())!;
  const touch = await fingers(page);
  /** Drags the node to the canvas's lower edge and holds it there; answers where the finger is. */
  const hold = async (name: string) => {
    await settled(page);
    const start = await scrolled(page);
    const box = (await card(page, name).locator('.belief-title').boundingBox())!;
    const finger = { x: box.x + box.width / 2, y: box.y + box.height / 2, id: 0 };
    const edge = { ...finger, y: canvas.y + canvas.height - 10 };
    await touch('touchStart', [finger]);
    await touch('touchMove', [{ ...finger, y: finger.y + 30 }]);
    await touch('touchMove', [edge]);
    await touch('touchMove', [{ ...edge, y: edge.y + 1 }]);
    await holds(page, name);
    await expect.poll(() => scrolled(page), 'it scrolls at the edge').not.toBe(start);
    return edge;
  };

  const edge = await hold('A');
  const another = { x: edge.x + 150, y: edge.y - 200, id: 1 };
  await touch('touchStart', [edge, another]);
  // both move: React Flow ends the drag when the first finger moves while there is a second one
  await touch('touchMove', [{ ...edge, y: edge.y + 2 }, { ...another, y: another.y + 5 }]);
  await touch('touchEnd', []);
  await page.waitForTimeout(50);
  await staysStill(page);

  // the next drag scrolls again; T is still in view beside the panel that opened
  await hold('T');
  await touch('touchEnd', []);
  await page.waitForTimeout(50);
  await staysStill(page);
});

test('the canvas stops scrolling when somebody deletes the node that is held at its edge', async ({ browser, page }) => {
  await openFile(page, 'asia.net');
  const other = await second(browser, page);
  await settled(page);
  const box = (await card(page, 'A').locator('.belief-title').boundingBox())!;
  const canvas = (await page.locator('.react-flow').boundingBox())!;
  const start = await scrolled(page);
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.down();
  await page.mouse.move(box.x + box.width / 2, canvas.y + canvas.height - 10, { steps: 5 });
  await holds(page, 'A');
  await expect.poll(() => scrolled(page), 'it scrolls at the edge').not.toBe(start);
  await card(other, 'A').locator('.belief-title').click();
  await other.keyboard.press('Delete');
  await expect(card(page, 'A')).toHaveCount(0);
  await page.mouse.move(box.x + box.width / 2 + 3, canvas.y + canvas.height - 12);
  await page.mouse.up();
  await page.waitForTimeout(50);
  await staysStill(page);
});
