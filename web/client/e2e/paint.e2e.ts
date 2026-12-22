// A canvas card is painted with the beliefs it holds (#1880). After observing X = yes in the evidence panel
// with a real click, the screen showed X's card still painted "11.0% / no 89.0%" in one embedded Chromium while
// the page itself held 100% / 0%. This checks, in every engine the editor's users have (Chromium, Firefox,
// WebKit), that the card as painted after the click matches the card painted afresh (hidden and shown again, with
// no change of layout or zoom) within a 1% tolerance on a coarse grid of averaged blocks, so anti-aliasing and a
// one-pixel shift do not count, and that the text is right. A control checks the other side: the card before the
// click (the priors) must differ clearly from the fresh one, so a stale card would fail the test.
import { expect, test } from '@playwright/test';
import type { Locator, Page } from '@playwright/test';
import { openFile } from './helpers';

/**
 * The share of pixels that differ clearly (more than 24 of 255 in some channel, on a coarse grid) between two PNG pictures of the
 * same card. Decoded in the page with a canvas. Two draws of an identical card differ a little (anti-aliasing,
 * sub-pixel position: a few levels), so equality of bytes is too strict; a stale card (other numbers, other bar
 * length) differs clearly over several percent of its area.
 */
async function clearlyDifferent(page: Page, a: Buffer, b: Buffer): Promise<number> {
  // a picture of another size counts as entirely different
  return page.evaluate(async ([x, y]) => {
    // both pictures are shrunk to a 46 x 20 grid of averaged blocks, so a shift of a pixel or two (sub-pixel layout,
    // seen in WebKit) does not count, while other numbers or another bar length still do
    const COLS = 46;
    const ROWS = 20;
    const load = async (b64: string) => {
      const img = new Image();
      img.src = 'data:image/png;base64,' + b64;
      await img.decode();
      const c = document.createElement('canvas');
      c.width = COLS;
      c.height = ROWS;
      const g = c.getContext('2d')!;
      g.imageSmoothingQuality = 'high';
      g.drawImage(img, 0, 0, COLS, ROWS);
      return { w: img.width, h: img.height, d: g.getImageData(0, 0, COLS, ROWS).data };
    };
    const p = await load(x);
    const q = await load(y);
    // another size is clearly another card
    if (Math.abs(p.w - q.w) > 4 || Math.abs(p.h - q.h) > 4) return 1;
    let n = 0;
    for (let i = 0; i < p.d.length; i += 4) {
      if (Math.max(Math.abs(p.d[i] - q.d[i]), Math.abs(p.d[i + 1] - q.d[i + 1]), Math.abs(p.d[i + 2] - q.d[i + 2])) > 24) n++;
    }
    return n / (COLS * ROWS);
  }, [a.toString('base64'), b.toString('base64')] as const);
}

/** Waits until the card stops moving or resizing (the view fits itself after the editor opens), then returns. */
async function settled(card: Locator) {
  let last = '';
  for (let i = 0; i < 40; i++) {
    const b = await card.boundingBox();
    const now = JSON.stringify(b);
    if (now === last) return;
    last = now;
    await card.page().waitForTimeout(100);
  }
}

test('the card of an observed node is painted with its new beliefs', async ({ page }, testInfo) => {
  await openFile(page, 'asia.net');
  const card = page.getByTestId('node-X');
  await expect(card).toContainText('11.0%');

  await settled(card);
  const before = await card.screenshot(); // the card with the priors, for the control below

  // a real mouse click on the panel's button, as a person does it
  await page.getByLabel('Observe X = yes').first().click();
  await expect(card).toContainText('100%');
  await expect(card).toContainText('0%');
  await settled(card);
  await page.waitForTimeout(500); // let any transition and repaint settle
  const painted = await card.screenshot();

  // draw the card afresh without touching the layout or the zoom: hide it, force a reflow and a frame, show it again
  await card.evaluate(async (el) => {
    const node = el as HTMLElement;
    node.style.visibility = 'hidden';
    void node.offsetHeight;
    await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
    node.style.visibility = '';
  });
  await settled(card);
  await expect(card).toContainText('100%');
  await page.waitForTimeout(300);
  const fresh = await card.screenshot();

  // keep both pictures with the report so a difference can be looked at, not guessed
  await testInfo.attach('painted-after-click', { body: painted, contentType: 'image/png' });
  await testInfo.attach('drawn-afresh', { body: fresh, contentType: 'image/png' });
  await testInfo.attach('before-the-click', { body: before, contentType: 'image/png' });

  const painter = await clearlyDifferent(page, painted, fresh);
  const stale = await clearlyDifferent(page, before, fresh);
  console.log(`paint check: painted against fresh differ in ${(painter * 100).toFixed(2)}% of the grid; stale (priors) against fresh in ${(stale * 100).toFixed(2)}%`);

  // the card as painted matches the card drawn afresh (up to anti-aliasing) ...
  const sizes = (b: Buffer) => `${b.readUInt32BE(16)}x${b.readUInt32BE(20)}`; // PNG header
  expect(painter, `the card as painted after the click (${sizes(painted)}) equals the card drawn afresh (${sizes(fresh)})`).toBeLessThan(0.01);
  // ... and the check can tell: the card before the click, with the priors, is clearly not the fresh one
  expect(stale, 'control: a stale card (the priors) is told from the fresh one').toBeGreaterThan(0.01);
});
