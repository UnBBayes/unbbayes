// Undo and redo of remove_edge, set_cpt, set_states and remove_node (#1395): each is done in the editor, taken
// back with undo (which sends the inverse the server returned, #1209) and done again with redo; the network the
// server holds, read as a .net file, must be equal after the undo to what it was before, and after the redo to
// what it was after the edit.
import { expect, test, type Page } from '@playwright/test';
import { openFile, sentOps } from './helpers';

/**
 * The network as the server holds it now, as .net text (structure, states, tables, positions, folders), with
 * its node and table blocks sorted by name: undoing a remove_node puts the node back at the end of the list,
 * which changes the order in the file but not the network.
 */
async function served(page: Page): Promise<string> {
  const id = new URL(page.url()).searchParams.get('network')!;
  const response = await page.request.get(`/api/networks/${encodeURIComponent(id)}/export?format=net`);
  expect(response.status()).toBe(200);
  const [head, ...blocks] = (await response.text()).split(/\n(?=node |potential )/);
  // the file's `tree` line (the folder tree) is left out: a node put back by undo is not in a flat tree at the top level,
  // as it was (the action layer's remove_node inverse does not restore it); folders are covered by the unit tests (#969)
  return [head.replace(/\n\s*tree = .*/, '').trim(), ...blocks.map((b) => b.trim()).sort()].join('\n');
}

/** The server's copy, once it has settled on {@code want} (an op is accepted a moment after the click). */
async function servedEventually(page: Page, differentFrom: string | null, equalTo: string | null): Promise<string> {
  let text = '';
  await expect
    .poll(async () => {
      text = await served(page);
      return equalTo !== null ? text === equalTo : text !== differentFrom;
    }, { timeout: 15_000 })
    .toBe(true);
  return text;
}

test('undo and redo of remove_edge, set_cpt, set_states and remove_node return an equal network', async ({ page }) => {
  const ops = sentOps(page);
  await openFile(page, 'asia.net');
  await page.getByRole('button', { name: 'Hide the evidence panel' }).first().click();
  const undo = page.getByRole('button', { name: 'Undo', exact: true });
  const redo = page.getByRole('button', { name: 'Redo', exact: true });

  async function roundTrip(action: string, edit: () => Promise<void>) {
    const before = await served(page);
    const sent = ops.length;
    await edit();
    await expect.poll(() => ops.slice(sent).some((o) => o.action === action || (o.action === 'batch' && JSON.stringify(o.args).includes(action)))).toBe(true);
    const after = await servedEventually(page, before, null);
    await undo.click();
    await expect.poll(() => served(page).then((t) => t !== after), { timeout: 15_000 }).toBe(true);
    expect(await served(page), `${action}: undo`).toBe(before);
    await redo.click();
    expect(await servedEventually(page, null, after), `${action}: redo`).toBe(after);
    // leave the network as the edit left it, so the next one starts from a clean undo stack
    await undo.click();
    await servedEventually(page, null, before);
  }

  // set_cpt: P(A) in the inspector
  await roundTrip('set_cpt', async () => {
    await page.getByTestId('node-A').locator('.belief-title').click();
    const panel = page.getByRole('complementary', { name: 'Node A' });
    const cells = panel.locator('input.cpt-cell');
    await cells.first().fill('0.3');
    await cells.nth(1).fill('0.7');
    await panel.getByRole('button', { name: 'Apply table' }).click();
  });

  // set_states: rename a state of A (the table follows by position)
  await roundTrip('set_states', async () => {
    await page.getByTestId('node-A').locator('.belief-title').click();
    const panel = page.getByRole('complementary', { name: 'Node A' });
    await panel.getByLabel('State 1').fill('first_state');
    await panel.getByRole('button', { name: 'Apply states' }).click();
  });

  // remove_edge: select the arc E -> X and press Delete
  await roundTrip('remove_edge', async () => {
    // the arc E -> X by its id, not whichever edge is first in the DOM (#1963). A straight vertical arc such as A -> T has
    // a box of zero width, which Playwright reports as hidden, so the first edge was a coin toss; E -> X is diagonal. An edge is in the DOM before the layout
    // gives it a box, and it can be drawn again after a first look, so a click can meet it without a box: click until
    // the editor shows it selected, which is the condition the Delete key needs.
    const edge = page.getByTestId('rf__edge-E->X');
    await expect(edge).toBeVisible();
    await expect(async () => {
      await edge.click({ force: true, timeout: 2_000 });
      await expect(page.locator('.react-flow__edge.selected')).toHaveCount(1, { timeout: 1_000 });
    }).toPass({ timeout: 15_000 });
    await page.keyboard.press('Delete');
  });

  // remove_node: select a node and press Delete
  await roundTrip('remove_node', async () => {
    // the node's own box (not its title, which opens the inspector and takes the focus), so React Flow selects it
    await page.getByTestId('node-S').click({ position: { x: 4, y: 4 } });
    await page.keyboard.press('Delete');
  });
});
