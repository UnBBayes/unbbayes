// Where the window is narrower than 960 px, one side panel is in sight at a time and the network keeps its room (#3745).
import { expect, test, type Locator, type Page } from '@playwright/test';
import { openFile } from './helpers';

const PHONE = { width: 375, height: 812 };
const SIDEWAYS = { width: 844, height: 390 };
const TABLET = { width: 768, height: 1024 };

const evidence = (page: Page) => page.locator('.evidence-panel');
const inspector = (page: Page) => page.locator('.node-panel');
const analysis = (page: Page) => page.locator('.analysis-panel');
const card = (page: Page, node: string) => page.getByTestId(`node-${node}`);
const rail = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name, exact: true });
const close = (page: Page) => inspector(page).getByRole('button', { name: 'Close' });
const pageWidth = (page: Page) => page.evaluate(() => document.documentElement.scrollWidth);

async function open(page: Page, size: { width: number; height: number }) {
  await page.setViewportSize(size);
  await openFile(page, 'asia.net');
  await still(page);
}

/** Waits until the canvas has stood still for some frames: it moves for 0.2 s, and starts a frame or two late. */
async function still(page: Page) {
  await page.evaluate(async () => {
    const look = () => document.querySelector('.react-flow__viewport')!.getAttribute('style') + String(document.querySelector('.canvas')!.clientWidth);
    for (let same = 0, last = look(); same < 6; ) {
      await new Promise((resolve) => requestAnimationFrame(resolve));
      const now = look();
      same = now === last ? same + 1 : 0;
      last = now;
    }
  });
}

const choose = (page: Page, node: string) => card(page, node).locator('.belief-title').click();

async function chooseInList(page: Page, node: string) {
  await evidence(page).getByRole('tab', { name: 'Nodes' }).click();
  await listed(page, node).click();
}
const listed = (page: Page, node: string) => evidence(page).getByRole('tabpanel').getByRole('button', { name: node, exact: true });

async function command(page: Page, words: string, option: RegExp) {
  await page.keyboard.press('ControlOrMeta+k');
  await page.getByRole('combobox', { name: 'Command palette' }).fill(words);
  await page.getByRole('option', { name: option }).first().click();
}

/** Only this panel is in sight, the network has its share of the room, and the page is as wide as the window. */
async function alone(page: Page, panel: Locator) {
  await expect(panel).toBeVisible();
  for (const other of [evidence(page), inspector(page), analysis(page)]) {
    if ((await other.count()) > 0 && (await other.getAttribute('class')) !== (await panel.getAttribute('class'))) {
      await expect(other).toBeHidden();
    }
  }
  const { width } = page.viewportSize()!;
  const body = (await page.locator('.editor-body').boundingBox())!;
  const canvas = (await page.locator('.canvas').boundingBox())!;
  const box = (await panel.boundingBox())!;
  if (width < 600) {
    expect(canvas.height / body.height).toBeCloseTo(0.45, 2);
    expect(box.y).toBeCloseTo(canvas.y + canvas.height, 0);
    expect(box.width).toBeCloseTo(canvas.width, 0);
    expect(box.y + box.height).toBeCloseTo(body.y + body.height, 0);
  } else {
    expect(canvas.width).toBeGreaterThanOrEqual(body.width / 2 - 1);
    expect(box.height).toBeCloseTo(body.height, 0);
  }
  expect(await pageWidth(page)).toBe(width);
}

/** The whole card is inside the canvas, and not behind what lies over it. */
async function cardInSight(page: Page, node: string) {
  await still(page);
  const canvas = (await page.locator('.canvas').boundingBox())!;
  const box = (await card(page, node).boundingBox())!;
  expect(box.x).toBeGreaterThanOrEqual(canvas.x);
  expect(box.y).toBeGreaterThanOrEqual(canvas.y);
  expect(box.x + box.width).toBeLessThanOrEqual(canvas.x + canvas.width);
  expect(box.y + box.height).toBeLessThanOrEqual(canvas.y + canvas.height);
  for (const cover of ['.ub-view-switch', '.react-flow__minimap']) {
    const over = await page.locator(cover).boundingBox(); // null where it is hidden
    const apart = !over || box.y >= over.y + over.height || box.y + box.height <= over.y || box.x >= over.x + over.width || box.x + box.width <= over.x;
    expect(apart, `not behind ${cover}`).toBe(true);
  }
}

for (const [name, size] of [['a phone', PHONE], ['a phone held sideways', SIDEWAYS], ['a tablet', TABLET]] as const) {
  test(`on ${name}, a node chosen on the canvas, in the list or with Search stays in sight beside its panel`, async ({ page }) => {
    await open(page, size);
    const zoom = () => page.evaluate(() => /scale\(([^)]+)\)/.exec(document.querySelector('.react-flow__viewport')!.getAttribute('style')!)![1]);
    if (size !== PHONE) {
      await rail(page, 'Hide the evidence panel').click();
      await still(page);
    }
    // the lowest card, and the one furthest to the right: the panel comes over their place
    for (const node of ['X', 'D']) {
      const before = await zoom();
      await choose(page, node);
      await alone(page, inspector(page));
      await expect(inspector(page)).toHaveAccessibleName(`Node ${node}`);
      await cardInSight(page, node);
      expect(await zoom(), 'the zoom stays').toBe(before);
      await close(page).click();
      await rail(page, 'Fit the network on screen').click();
      await still(page);
    }

    await rail(page, 'Show the evidence panel').click();
    await alone(page, evidence(page));
    await chooseInList(page, 'S');
    await alone(page, inspector(page));
    await cardInSight(page, 'S');

    await command(page, 'X', /^X.*Go to/);
    await expect(inspector(page)).toHaveAccessibleName('Node X');
    await alone(page, inspector(page));
    await cardInSight(page, 'X');
    await expect(close(page)).toBeFocused();
  });
}

test('panels wait for each other, with what was typed, and close in the order of the design', async ({ page }) => {
  await open(page, PHONE);
  await choose(page, 'S');
  await inspector(page).getByLabel('Description').fill('typed, not saved');
  await rail(page, 'Show the evidence panel').click();
  await alone(page, evidence(page));
  await expect(rail(page, 'Show the analysis panel')).toHaveAttribute('aria-pressed', 'false');
  await evidence(page).getByLabel('Filter nodes').fill('a');

  await rail(page, 'Show the analysis panel').click();
  await alone(page, analysis(page));
  // all three are open: the rail and Search speak of the one in sight
  await expect(rail(page, 'Hide the analysis panel')).toHaveClass(/active/);
  await expect(rail(page, 'Show the evidence panel')).not.toHaveClass(/active/);
  await command(page, 'evidence panel', /^Show the evidence panel/);
  await alone(page, evidence(page));
  await expect(evidence(page).getByLabel('Filter nodes')).toHaveValue('a');

  // nothing of a waiting panel is reached with Tab
  await evidence(page).getByLabel('Filter nodes').focus();
  for (let i = 0; i < 60; i++) {
    await page.keyboard.press('Tab');
    expect(await page.evaluate(() => document.activeElement!.closest('[data-waiting]') === null)).toBe(true);
  }

  // the evidence panel gives way to the analysis, and that to the node
  await evidence(page).getByRole('button', { name: 'Hide the evidence panel' }).click();
  await alone(page, analysis(page));
  await expect(rail(page, 'Show the evidence panel')).toBeFocused();
  await analysis(page).getByRole('button', { name: 'Hide the analysis panel' }).click();
  await alone(page, inspector(page));
  await expect(rail(page, 'Show the analysis panel')).toBeFocused();
  await expect(inspector(page).getByLabel('Description')).toHaveValue('typed, not saved');

  // the node's panel gives way to the evidence panel, or to nothing
  await page.keyboard.press('ControlOrMeta+l');
  await expect(evidence(page).getByLabel('Filter nodes')).toBeFocused();
  await choose(page, 'S'); // chosen already
  await alone(page, inspector(page));
  await close(page).click();
  await alone(page, evidence(page));
  await rail(page, 'Show the analysis panel').click();
  await rail(page, 'Hide the analysis panel').click();
  await alone(page, evidence(page)); // no node is chosen now
  await rail(page, 'Hide the evidence panel').click();
  await expect(page.locator('.editor-body > aside')).toHaveCount(0);
  const body = (await page.locator('.editor-body').boundingBox())!;
  expect((await page.locator('.canvas').boundingBox())!.height, 'all the room again').toBeCloseTo(body.height, 0);
});

test('the list comes back at its place, with the focus on the node that was chosen there', async ({ page }) => {
  await page.setViewportSize(PHONE);
  await openFile(page, 'alarm.net');
  await rail(page, 'Show the evidence panel').click();
  await evidence(page).getByRole('tab', { name: 'Nodes' }).click();
  const last = evidence(page).getByRole('tabpanel').getByRole('button').last();
  await last.scrollIntoViewIfNeeded();
  const scrolled = () => evidence(page).evaluate((panel) => [panel, ...panel.querySelectorAll('*')].reduce((sum, e) => sum + e.scrollTop, 0));
  const place = await scrolled();
  expect(place).toBeGreaterThan(200);
  await last.click();
  await alone(page, inspector(page));
  await expect(close(page), 'the panel that comes has the focus').toBeFocused();
  await still(page);
  await expect(page.getByRole('tooltip'), 'which opens no tooltip after a click').toHaveCount(0);
  // its first line stays when the panel scrolls
  await inspector(page).evaluate((panel) => panel.scrollTo(0, panel.scrollHeight));
  await expect(close(page)).toBeInViewport({ ratio: 1 });
  expect((await close(page).boundingBox())!.width).toBe(40);

  await close(page).click();
  await alone(page, evidence(page));
  await expect(last).toBeFocused();
  expect(await scrolled()).toBe(place);
});

test('after a choice on the canvas or with Search, closing the panel leads to the card', async ({ page }) => {
  await open(page, TABLET); // where the evidence panel starts open
  await alone(page, evidence(page));
  await choose(page, 'S');
  await alone(page, inspector(page));
  await expect(close(page), 'a choice on the canvas leaves the focus there').not.toBeFocused();
  const card = page.locator('.react-flow__node[data-id="S"]');
  await expect(card).toBeFocused();
  await close(page).click();
  await alone(page, evidence(page));
  await expect(card).toBeFocused();

  await evidence(page).getByLabel('Filter nodes').focus();
  await command(page, 'S', /^S.*Go to/);
  await expect(close(page)).toBeFocused(); // and not taken back by Search
  await page.keyboard.press('Enter');
  await expect(card).toBeFocused();
});

test('the focus goes along when Search brings the evidence panel to the place of the one it was in', async ({ page }) => {
  await open(page, TABLET);
  await choose(page, 'S');
  const hide = evidence(page).getByRole('button', { name: 'Hide the evidence panel' });
  await inspector(page).getByLabel('Description').focus();
  await command(page, 'evidence panel', /^Show the evidence panel/);
  await alone(page, evidence(page));
  await expect(hide).toBeFocused();

  await rail(page, 'Show the analysis panel').click();
  await analysis(page).getByRole('tab').first().focus();
  await command(page, 'evidence panel', /^Show the evidence panel/);
  await alone(page, evidence(page));
  await expect(hide).toBeFocused();
});

test('the focus goes along when the window gets narrower and the panel it is in has to wait', async ({ page }) => {
  await open(page, { width: 1280, height: 812 });
  await choose(page, 'S');
  await evidence(page).getByLabel('Filter nodes').focus();
  await page.setViewportSize(TABLET);
  await expect(evidence(page)).toBeHidden();
  await expect(close(page)).toBeFocused();

  await page.keyboard.press('ControlOrMeta+l');
  await expect(evidence(page).getByLabel('Filter nodes'), 'Ctrl+L leads to the filter, as ever').toBeFocused();
  await page.setViewportSize({ width: 1280, height: 812 });
  await expect(inspector(page)).toBeVisible(); // what is still hidden takes no focus
  await inspector(page).getByLabel('Description').focus();
  await expect(inspector(page).getByLabel('Description')).toBeFocused();
  await page.setViewportSize(PHONE);
  await expect(inspector(page)).toBeHidden();
  await expect(evidence(page).getByRole('button', { name: 'Hide the evidence panel' })).toBeFocused();

  // a focus that no panel had stays where it is
  await page.setViewportSize({ width: 1280, height: 812 });
  await expect(inspector(page)).toBeVisible();
  await rail(page, 'Show the analysis panel').focus();
  await page.setViewportSize(TABLET);
  await expect(inspector(page)).toBeHidden();
  await expect(rail(page, 'Show the analysis panel')).toBeFocused();
});

test('a node chosen in the list is in the middle of the room that its panel leaves', async ({ page }) => {
  await open(page, PHONE);
  await rail(page, 'Show the evidence panel').click();
  await chooseInList(page, 'S');
  await alone(page, inspector(page));
  await still(page);
  const canvas = (await page.locator('.canvas').boundingBox())!;
  const box = (await card(page, 'S').boundingBox())!;
  expect(Math.abs(box.x + box.width / 2 - canvas.x - canvas.width / 2)).toBeLessThan(5);
  expect(Math.abs(box.y + box.height / 2 - canvas.y - canvas.height / 2)).toBeLessThan(5);
});

test('Enter on a card brings its panel, also for a node that is chosen already, and a drag only for a new one', async ({ page }) => {
  await open(page, TABLET); // where the evidence panel starts open
  const node = (name: string) => page.locator(`.react-flow__node[data-id="${name}"]`);
  const evidenceWithKey = async () => {
    await page.keyboard.press('ControlOrMeta+l');
    await expect(evidence(page).getByLabel('Filter nodes')).toBeFocused(); // a frame later, which would take the focus from a card
    await alone(page, evidence(page));
  };
  await chooseInList(page, 'S');
  await alone(page, inspector(page));
  await evidenceWithKey();
  await node('B').focus();
  await page.keyboard.press('Enter');
  await expect(inspector(page)).toHaveAccessibleName('Node B');
  await alone(page, inspector(page));
  await cardInSight(page, 'B');

  await evidenceWithKey();
  await node('B').focus();
  await page.keyboard.press('Enter');
  await alone(page, inspector(page));
  await expect(node('B'), 'the focus stays on the canvas').toBeFocused();
  await close(page).click();
  await expect(node('B'), 'and comes back there, not to the list').toBeFocused();

  // Enter on a state sets the evidence and leaves the panel of the chosen node waiting
  await page.keyboard.press('Enter');
  await alone(page, inspector(page));
  await evidenceWithKey();
  await card(page, 'B').locator('.belief-bar').getByRole('button').first().focus();
  await page.keyboard.press('Enter');
  await expect(card(page, 'B')).toHaveClass(/observed/);
  await still(page);
  await alone(page, evidence(page));

  const drag = async (name: string) => {
    const at = (await card(page, name).locator('.belief-title').boundingBox())!;
    await page.mouse.move(at.x + 5, at.y + 5);
    await page.mouse.down();
    await page.mouse.move(at.x + 25, at.y + 25, { steps: 4 });
    await expect(page.locator('.react-flow__node.dragging')).toHaveCount(1);
    await page.mouse.up();
    await still(page);
  };
  await drag('B');
  await alone(page, evidence(page));
  await drag('S');
  await expect(inspector(page)).toHaveAccessibleName('Node S');
  await alone(page, inspector(page));
});

test('while a node is dragged the canvas keeps its size, and the panel comes when it is let go', async ({ page }) => {
  await open(page, PHONE);
  const size = async () => (await page.locator('.canvas').boundingBox())!.height;
  const before = await size();
  const at = (await card(page, 'S').locator('.belief-title').boundingBox())!;
  await page.mouse.move(at.x + 10, at.y + 5);
  await page.mouse.down();
  await page.mouse.move(at.x + 30, at.y + 25, { steps: 4 });
  await expect(page.locator('.react-flow__node.dragging')).toHaveCount(1);
  await expect(card(page, 'S')).toHaveClass(/selected/);
  await still(page);
  expect(await size()).toBe(before);
  await expect(inspector(page)).toHaveCount(0);
  await page.mouse.up();
  await alone(page, inspector(page));
  await cardInSight(page, 'S');
});

test('the overview gives way to a panel on a phone only, and a tap on a state opens none', async ({ page }) => {
  await open(page, PHONE);
  const overview = page.locator('.react-flow__minimap');
  await expect(overview).toBeVisible();
  await card(page, 'S').locator('.belief-bar').getByRole('button').first().click();
  await expect(card(page, 'S')).toHaveClass(/observed/);
  await expect(inspector(page)).toHaveCount(0);
  await choose(page, 'S');
  await expect(inspector(page)).toBeVisible();
  await expect(overview).toBeHidden();
  await close(page).click();
  await expect(overview).toBeVisible();

  // a window that changes its width closes nothing
  await rail(page, 'Show the evidence panel').click();
  await choose(page, 'S');
  await page.setViewportSize({ width: 959, height: 812 });
  await alone(page, inspector(page));
  await expect(overview).toBeVisible();
  await page.setViewportSize({ width: 960, height: 812 });
  await expect(evidence(page)).toBeVisible();
  await expect(inspector(page)).toBeVisible();
  await expect(close(page), 'its panel has no button there, as before').toHaveCount(0);
});

test('at 1280 px both sides are in sight, and what was typed survives the analysis', async ({ page }) => {
  await open(page, { width: 1280, height: 812 });
  await choose(page, 'S');
  await expect(evidence(page)).toBeVisible();
  await expect(inspector(page)).toBeVisible();
  await inspector(page).getByLabel('Description').fill('typed, not saved');
  await rail(page, 'Show the analysis panel').click();
  await expect(analysis(page)).toBeVisible();
  await expect(evidence(page)).toBeVisible();
  await expect(inspector(page)).toBeHidden();
  expect(await pageWidth(page)).toBe(1280);
  await rail(page, 'Hide the analysis panel').click();
  await expect(inspector(page).getByLabel('Description')).toHaveValue('typed, not saved');
});

test('a button of the tool rail that is on looks the same under the pointer', async ({ page }) => {
  await open(page, { width: 1280, height: 812 });
  const button = rail(page, 'Hide the evidence panel');
  const look = () => button.evaluate((b) => [getComputedStyle(b).backgroundColor, getComputedStyle(b).color]);
  const before = await look();
  await button.hover();
  expect(await look()).toEqual(before);
  const off = rail(page, 'Show the analysis panel');
  const grey = await off.evaluate((b) => getComputedStyle(b).backgroundColor);
  await off.hover();
  expect(await off.evaluate((b) => getComputedStyle(b).backgroundColor), 'one that is off still answers').not.toBe(grey);
});
