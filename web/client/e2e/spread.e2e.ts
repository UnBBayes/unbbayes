// Cards must not stack when a file is opened (#1257): the file's positions are in the desktop's
// units, and the web cards are several times larger. The editor spreads the positions in its view;
// here the real cards are measured in the browser, in both views.
import { expect, test, type Page } from '@playwright/test';
import { openFile } from './helpers';

/** Every pair of cards on the canvas that overlaps, by test id. */
async function overlapping(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const boxes = [...document.querySelectorAll<HTMLElement>('.react-flow__node')].map((el) => ({ id: el.dataset.id ?? '', r: el.getBoundingClientRect() }));
    const bad: string[] = [];
    for (let i = 0; i < boxes.length; i++) {
      for (let j = i + 1; j < boxes.length; j++) {
        const a = boxes[i].r;
        const b = boxes[j].r;
        if (a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom) {
          bad.push(`${boxes[i].id} / ${boxes[j].id}`);
        }
      }
    }
    return bad;
  });
}

const FILES: [string, number][] = [
  ['../xml-bif/WetGrass.xml', 4], // Sprinkler
  ['asia.net', 8],
  ['oil-wildcatter.net', 6],
  ['alarm.net', 37],
];

for (const [file, count] of FILES) {
  test(`${file} opens with no overlapping cards, in Beliefs and in Compact`, async ({ page }) => {
    await openFile(page, file);
    await expect(page.locator('.react-flow__node')).toHaveCount(count);
    // the spread (or the layout it falls back to) settles after the cards are measured
    await expect.poll(() => overlapping(page), { timeout: 10_000 }).toEqual([]);
    await page.getByRole('button', { name: 'Compact' }).click();
    await expect.poll(() => overlapping(page), { timeout: 10_000 }).toEqual([]);
    await page.getByRole('button', { name: 'Beliefs' }).click();
    await expect.poll(() => overlapping(page), { timeout: 10_000 }).toEqual([]);
  });
}

test('the Sprinkler example is named Sprinkler', async ({ page }) => {
  await openFile(page, '../xml-bif/WetGrass.xml');
  await expect(page.getByTestId('node-Sprinkler')).toBeVisible();
  await expect(page.getByTestId('node-Springler')).toHaveCount(0);
});
