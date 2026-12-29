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

// What the server's way back leaves out (Inverses.java), the page puts back itself (#3742): the folder, colour, explanation
// and finding. With the tables read, the page has a way back of its own; while they are being read again, only the server has one.
for (const tables of ['read', 'being read again'] as const) {
  test(`a deleted node comes back with its folder, colour, explanation and finding, its tables ${tables}`, async ({ page }) => {
    let held = 0;
    if (tables === 'being read again') {
      await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
        const server = ws.connectToServer();
        ws.onMessage((message) => {
          if (JSON.parse(message.toString()).action === 'get_cpt') {
            held++; // the read of the table never ends
          } else {
            server.send(message);
          }
        });
      });
    }
    await openFile(page, 'asia.net');
    const network = `/api/v1/networks/${encodeURIComponent(new URL(page.url()).searchParams.get('network')!)}`;
    const described = async () => {
      const { data } = await (await page.request.get(network)).json();
      const byName = (a: { name: string }, b: { name: string }) => a.name.localeCompare(b.name);
      const nodes = data.nodes.map(({ name, color, explanation }: Record<string, unknown>) => ({ name, color, explanation })).sort(byName);
      return JSON.stringify({ nodes, evidence: data.evidence, folder: data.hierarchy?.find((item: unknown) => typeof item === 'object') });
    };
    const run = async (action: string, args: object) => {
      const response = await page.request.post(`${network}/actions/${action}`, { data: args });
      expect(response.status(), await response.text()).toBe(200);
    };
    await run('set_explanation', { name: 'S', explanation: true, description: 'Smoking', phrases: [{ node: 'A', type: 'trigger', phrase: 'a trip' }] });
    await run('set_hierarchy', { hierarchy: [{ folder: 'Travel', items: ['A'] }] });
    await run('set_node_color', { name: 'S', color: '#ff0000' });
    await run('set_node_color', { name: 'A', color: '#00ff00' });
    await run('set_states', { name: 'S', states: ['smokes', 'does not'] });
    await run('set_states', { name: 'A', states: ['went', 'stayed'] });
    await run('set_evidence', { evidence: { S: 'smokes', A: { likelihood: [0.8, 0.2] } } });
    await expect(page.getByLabel('Observe A = went').first()).toBeVisible();
    await expect(page.getByText(/Likelihood of the evidence = /).first()).toBeVisible();
    if (tables === 'being read again') {
      await expect.poll(() => held).toBeGreaterThan(0);
    }

    const before = await described();
    expect(before).toContain('"S":');
    expect(before).toContain('Travel');
    const undo = page.getByRole('button', { name: 'Undo', exact: true });
    const redo = page.getByRole('button', { name: 'Redo', exact: true });
    const card = (name: string) => page.getByTestId(`node-${name}`);
    for (const names of [['S'], ['A'], ['A', 'B', 'D', 'E', 'L', 'S', 'T', 'X']]) {
      // a card's own box, not its title, so that the canvas has the keys
      await card(names[0]).click({ position: { x: 4, y: 4 } });
      if (names.length > 1) {
        await page.keyboard.press('ControlOrMeta+a');
      }
      await page.keyboard.press('Delete');
      for (const step of ['deleted', 'undone', 'redone', 'undone again']) {
        if (step.startsWith('undone')) {
          await undo.click();
        } else if (step === 'redone') {
          await redo.click();
        }
        const back = step.startsWith('undone');
        for (const name of names) {
          await expect(card(name), `${names}: ${step}`).toHaveCount(back ? 1 : 0);
        }
        if (back) {
          await expect.poll(described, { message: `${names}: ${step}` }).toBe(before);
        } else {
          await expect.poll(described).not.toBe(before);
        }
      }
    }
  });
}
