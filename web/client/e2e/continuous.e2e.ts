// A continuous node is only shown here (#3742): what it forbids is said by the page, nothing is sent, and undo keeps the
// change from before. In examples/bn/xml-bif/CN.xml, C0, C1 and C2 are continuous, and C3 -> C2.
import { expect, test, type Page } from '@playwright/test';
import { EXAMPLES, sentOps, waitForEditor } from './helpers';

for (const [locale, words] of [
  ['en-US', { undo: 'Undo', state: 'State 1', apply: 'Apply states',
    node: 'Nothing was deleted: C2 is a continuous node,', parent: 'Nothing was deleted: C3 is a parent of C2,', arc: 'Nothing was deleted: the arc from C3 to C2',
    draw: 'No arc was added: C0 is a continuous node,', states: "The states weren't changed: C3 is a parent of C2," }],
  ['pt-BR', { undo: 'Desfazer', state: 'Estado 1', apply: 'Aplicar estados',
    node: 'Nada foi removido: C2 é um nó contínuo,', parent: 'Nada foi removido: C3 é pai de C2,', arc: 'Nada foi removido: o arco de C3 para C2',
    draw: 'Nenhum arco foi criado: C0 é um nó contínuo,', states: 'Os estados não foram alterados: C3 é pai de C2,' }],
] as const) {
  test.describe(locale, () => {
    test.use({ locale });

    test('says what a continuous node forbids, and undo still has the change from before', async ({ page }) => {
      const ops = sentOps(page);
      await page.goto('/');
      await page.locator('input[type=file]').first().setInputFiles(EXAMPLES + '../xml-bif/CN.xml');
      await page.waitForURL(/\?network=/);
      if (locale === 'en-US') {
        await waitForEditor(page);
      }
      const edits = () => ops.filter((o) => o.action !== 'get_cpt' && o.action !== 'query');
      // the one in the bar: in Portuguese, two buttons in the panel of a node have the same name
      const undo = page.locator(`button.ub-icon-button[aria-label="${words.undo}"]`);
      const said = (text: string) => expect(page.getByRole('alert').filter({ hasText: text })).toBeVisible();
      const card = (name: string) => page.getByTestId(`node-${name}`);
      await expect(card('C3')).toBeVisible();

      // the change from before: C3 moves with the keys
      await still(page, 'C3');
      await card('C3').click({ position: { x: 4, y: 4 } });
      await page.keyboard.press('ArrowLeft');
      await expect.poll(() => edits().length).toBe(1);
      await expect(undo).toBeEnabled();

      await page.keyboard.press('Delete');
      await said(words.parent);
      await still(page, 'C2');
      await card('C2').click({ position: { x: 4, y: 4 } });
      await page.keyboard.press('Delete');
      await said(words.node);

      const edge = page.getByTestId('rf__edge-C3->C2');
      await expect(async () => {
        await edge.click({ force: true, timeout: 2_000 });
        await expect(page.locator('.react-flow__edge.selected')).toHaveCount(1, { timeout: 1_000 });
      }).toPass({ timeout: 15_000 });
      await page.keyboard.press('Delete');
      await said(words.arc);
      await expect(page.locator('.react-flow__edge')).toHaveCount(3);

      const from = await still(page, 'C3', '.react-flow__handle.source');
      const to = await still(page, 'C0', '.react-flow__handle.target');
      await page.mouse.move(from.x, from.y);
      await page.mouse.down();
      await page.mouse.move((from.x + to.x) / 2, (from.y + to.y) / 2, { steps: 6 });
      await page.mouse.move(to.x, to.y, { steps: 12 });
      await page.mouse.up();
      await said(words.draw);
      await expect(page.locator('.react-flow__edge')).toHaveCount(3);

      await card('C3').locator('.belief-title').click();
      await page.getByLabel(words.state, { exact: true }).fill('typed');
      await page.getByRole('button', { name: words.apply }).click();
      await said(words.states);
      await expect(page.getByLabel(words.state, { exact: true })).toHaveValue('typed');

      for (const name of ['C0', 'C1', 'C2', 'C3']) {
        await expect(card(name)).toBeVisible();
      }
      expect(edits(), 'nothing was sent').toHaveLength(1);
      await undo.click();
      await expect.poll(() => edits().length).toBe(2);
      expect(JSON.stringify(edits()[1])).toContain('move_node');
      await expect(undo).toBeDisabled();
    });
  });
}

/** The centre of a card, or of something in it, once the canvas stands still. */
async function still(page: Page, node: string, inside = '') {
  const at = page.locator(`[data-testid="node-${node}"] ${inside}`.trim());
  let last = '';
  let box = (await at.boundingBox())!;
  await expect
    .poll(async () => {
      box = (await at.boundingBox())!;
      const was = last;
      last = JSON.stringify(box);
      return last === was;
    }, { intervals: [100] })
    .toBe(true);
  return { x: box.x + box.width / 2, y: box.y + box.height / 2 };
}
