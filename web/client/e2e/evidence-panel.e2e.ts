// The words of the evidence panel can be read whole, in both languages (#3777).
import { expect, test, type Locator } from '@playwright/test';
import { EXAMPLES } from './helpers';

/** The texts of the panel that go past its edge, or past the element they are in (a button, a shortened name). */
const cut = (panel: Locator) =>
  panel.evaluate((aside) => {
    const left = aside.getBoundingClientRect().left + aside.clientLeft;
    const right = left + aside.clientWidth;
    const found: string[] = [];
    const texts = document.createTreeWalker(aside, NodeFilter.SHOW_TEXT);
    while (texts.nextNode()) {
      const text = texts.currentNode;
      const parent = text.parentElement!;
      if (!text.textContent!.trim() || parent.closest('select')) {
        continue; // the browser draws the words of a list field itself
      }
      const range = document.createRange();
      range.selectNodeContents(text);
      const words = range.getBoundingClientRect();
      const around = parent.getBoundingClientRect();
      if (words.left < Math.max(left, around.left) - 1 || words.right > Math.min(right, around.right) + 1) {
        found.push(text.textContent!);
      }
    }
    return found;
  });

for (const { locale, open, load, save, nodes } of [
  { locale: 'en-US', open: 'Open a file…', load: 'Load evidence…', save: 'Save evidence', nodes: 'Nodes' },
  { locale: 'pt-BR', open: 'Abrir um arquivo…', load: 'Carregar evidências…', save: 'Salvar evidências', nodes: 'Nós' },
]) {
  test.describe(locale, () => {
    test.use({ locale });

    test('the buttons for evidence files lie inside the panel, and no text of it is cut', async ({ page }) => {
      await page.setViewportSize({ width: 1400, height: 860 });
      await page.goto('/');
      await page.getByLabel(open).setInputFiles(EXAMPLES + 'asia.net'); // openFile() knows the English words only
      const panel = page.locator('.evidence-panel');
      const loadButton = panel.getByRole('button', { name: load, exact: true });
      const saveButton = panel.getByRole('button', { name: save, exact: true });
      await panel.locator('.evidence-row > button').first().click();
      await expect(saveButton, 'there is evidence to save').toBeEnabled();
      await page.evaluate(() => document.fonts.ready);

      // the panel stays open when the window gets narrower
      for (const width of [1400, 375]) {
        await page.setViewportSize({ width, height: 860 });
        await expect(page.locator('.editor-body.phone')).toHaveCount(width === 375 ? 1 : 0);
        const around = (await panel.boundingBox())!;
        const first = (await loadButton.boundingBox())!;
        const second = (await saveButton.boundingBox())!;
        for (const [name, box] of [[load, first], [save, second]] as const) {
          expect(box.x, `${name} at ${width} px, left`).toBeGreaterThanOrEqual(around.x);
          expect(box.x + box.width, `${name} at ${width} px, right`).toBeLessThanOrEqual(around.x + around.width);
        }
        if (locale === 'en-US') {
          expect(second.y, `one line at ${width} px`).toBe(first.y);
        }
        expect(await cut(panel), `cut at ${width} px`).toEqual([]);
      }

      await panel.getByRole('tab', { name: nodes, exact: true }).click();
      for (const width of [375, 1400]) {
        await page.setViewportSize({ width, height: 860 });
        await expect(page.locator('.editor-body.phone')).toHaveCount(width === 375 ? 1 : 0);
        expect(await cut(panel), `cut in the list of nodes at ${width} px`).toEqual([]);
      }
    });
  });
}
