import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { Canvas } from '../canvas/Canvas';
import type { Layouter } from '../layout/runLayout';
import { messagesFor } from '../i18n';
import { connectedStore } from '../test/fakeSocket';
import type { Account } from './account';
import { AccountProvider } from './AccountProvider';
import { placeBeside } from './NoteBeside';
import type { Shared } from './sharing';


const WHY = 'You can view this network, not change it. To try evidence, open a copy.';
const GUEST: Account = { signedIn: false, providers: [{ id: 'google', name: 'Google' }] };
const VIEWER: Shared = { role: 'viewer', member: false };
const RAIN = { networkId: 'n1', version: 1, name: 'Weather', edges: [], evidence: {}, defaultTables: [], nodes: [{ name: 'Rain', type: 'chance', states: ['yes', 'no'], x: 0, y: 0 }] };

// React Flow measures with these, which jsdom lacks
beforeAll(() => {
  vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} });
  vi.stubGlobal('DOMMatrixReadOnly', class { m22 = 1; });
});
beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});
afterEach(cleanup);

/** The editor on somebody else's network; `copy` answers the import that makes a copy. */
async function open(shared: Shared, copy: () => Response = () => Response.json({ id: 'copy' }), doc: object = RAIN, layouter?: Layouter) {
  const calls: string[] = [];
  const go = vi.fn();
  const fetcher = (async (path: string, init?: RequestInit) => {
    calls.push(`${init?.method ?? 'GET'} ${path}`);
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true });
    }
    if (path === '/api/account') {
      return Response.json(GUEST);
    }
    if (path.includes('/export')) {
      return new Response('net {}');
    }
    return path.includes('import') ? copy() : Response.json({});
  }) as typeof fetch;
  const { store, socket } = connectedStore();
  render(
    <AccountProvider messages={messagesFor('en')} fetcher={fetcher} go={go}>
      <Canvas store={store} messages={messagesFor('en')} fitView={false} layouter={layouter} start={{ fetcher }} />
    </AccountProvider>,
  );
  const ready = (as: Shared) => socket().push({ type: 'ready', networkId: 'n1', version: 1, shared: as });
  socket().push({ type: 'state', ...doc });
  ready(shared);
  await screen.findByRole('complementary', { name: 'Shared with you' });
  return { socket, store, ready, calls, go };
}

const chip = () => screen.getByRole('button', { name: 'View only' });
const note = () => screen.queryByRole('dialog', { name: 'View only' });
const ariaDisabled = (name: string) => screen.getAllByRole('button', { name }).map((b) => [b.getAttribute('aria-disabled'), (b as HTMLButtonElement).disabled]);

describe('a network the person may only view (#1349)', () => {
  it('has a chip that says so, also to a screen reader, and opens its text', async () => {
    await open(VIEWER);
    expect(document.getElementById(chip().getAttribute('aria-describedby')!)!.textContent).toBe(WHY);
    fireEvent.click(chip());
    expect(within(note()!).getByText(WHY)).toBeTruthy();
    expect(document.activeElement).toBe(within(note()!).getByRole('button', { name: 'Open a copy' }));
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(note()).toBeNull();
    expect(document.activeElement).toBe(chip());
    fireEvent.click(chip());
    fireEvent.pointerDown(document.body);
    expect(note()).toBeNull();
  });

  it('keeps the tools in reach, and each says why it does nothing', async () => {
    const { socket } = await open(VIEWER);
    for (const name of ['Undo', 'Redo', 'Arrange', 'Clear evidence', 'Clear all', messagesFor('en').autoLayout, messagesFor('en').toolChance, messagesFor('en').evidenceLoad]) {
      expect(ariaDisabled(name), name).toEqual([['true', false]]);
      fireEvent.click(screen.getByRole('button', { name }));
      expect(note(), name).toBeTruthy();
      fireEvent.pointerDown(document.body);
    }
    expect(socket().ops().filter((o) => o.action !== 'expected_utilities')).toEqual([]);
  });

  it('opens the text on a click on a state, on the canvas and in the panel, and sends no evidence', async () => {
    const { socket } = await open(VIEWER);
    // jsdom measures no node, so the canvas hides them from the roles
    const states = [screen.getByTestId('node-Rain').querySelector<HTMLElement>('.belief-state-button')!, screen.getByRole('button', { name: /^yes/ })];
    for (const state of states) {
      fireEvent.click(state);
      expect(note()).toBeTruthy();
      fireEvent.pointerDown(document.body);
    }
    fireEvent.keyDown(window, { key: 'n' });
    fireEvent.keyDown(window, { key: 'l' });
    fireEvent.doubleClick(document.querySelector('.react-flow__pane')!);
    fireEvent.keyDown(window, { key: 'F2' });
    expect(socket().ops().some((o) => ['set_evidence', 'add_node', 'layout_network', 'batch'].includes(String(o.action)))).toBe(false);
    expect(screen.queryByRole('textbox', { name: messagesFor('en').networkNameLabel })).toBeNull();
  });

  it('shows the table by rows or by columns, and lets nobody change it', async () => {
    const table = { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false };
    await open(VIEWER, undefined, { ...RAIN, nodes: [{ ...RAIN.nodes[0], parents: [], table }] });
    fireEvent.click(screen.getByTestId('node-Rain'));
    const panel = await screen.findByRole('complementary', { name: 'Node Rain' });
    const layouts = within(within(panel).getByRole('group', { name: messagesFor('en').tableLayout })).getAllByRole('button');
    for (const button of layouts) {
      expect(button.matches(':disabled')).toBe(false);
      fireEvent.click(button);
      expect(button.getAttribute('aria-pressed')).toBe('true');
      const cells = [...panel.querySelectorAll('.cpt-scroll input')];
      expect(cells).toHaveLength(2);
      expect(cells.every((cell) => cell.matches(':disabled'))).toBe(true);
    }
  });

  it('does not lay out a network whose nodes overlap: that would be an edit', async () => {
    const layouter = vi.fn(async (nodes: { name: string }[]) => new Map(nodes.map((n, i) => [n.name, { x: 100 * i, y: 0 }])));
    const twins = { ...RAIN, nodes: [RAIN.nodes[0], { ...RAIN.nodes[0], name: 'Snow' }] };
    // the network comes before `ready` says that it can't be changed
    const { socket, store } = await open(VIEWER, undefined, twins, layouter);
    await screen.findByTestId('node-Snow');
    expect(layouter).not.toHaveBeenCalled();
    expect(socket().ops()).toEqual([]);
    expect(store.dropped).toEqual([]);
    cleanup();
    await open({ role: 'editor', member: false }, undefined, twins, layouter);
    await waitFor(() => expect(layouter).toHaveBeenCalledOnce()); // as it does for somebody who may edit it
  });

  it('opens a copy with the network\'s name', async () => {
    const { calls, go } = await open(VIEWER);
    fireEvent.click(chip());
    const button = screen.getByRole('button', { name: 'Open a copy' });
    fireEvent.click(button);
    fireEvent.click(button); // a double click makes one copy
    await waitFor(() => expect(go).toHaveBeenCalledWith('copy'));
    expect(calls.filter((c) => c.includes('import'))).toHaveLength(1);
    expect(Object.values({ ...sessionStorage })).toContain(JSON.stringify({ text: "This is your copy, without the evidence. The original hasn't changed." }));
  });

  it('offers to sign in when a guest has no room for a copy', async () => {
    const { go } = await open(VIEWER, () => Response.json({ code: 'login_required', message: 'm', hint: null, details: { guestLimit: 'networks' } }, { status: 401 }));
    fireEvent.click(chip());
    fireEvent.click(screen.getByRole('button', { name: 'Open a copy' }));
    expect(await screen.findByRole('button', { name: /Continue with Google/ })).toBeTruthy();
    expect(note()).toBeNull();
    expect(go).not.toHaveBeenCalled();
  });

  it('says when the role changes, and turns the tools on and off', async () => {
    const { ready } = await open(VIEWER);
    ready({ ...VIEWER, role: 'editor' });
    expect(await screen.findByText('You can now edit this network.')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'View only' })).toBeNull();
    expect(ariaDisabled(messagesFor('en').toolChance)).toEqual([[null, false]]);
    ready(VIEWER);
    expect(await screen.findByText('You can now only view this network.')).toBeTruthy();
    expect(chip()).toBeTruthy();
  });
});

describe('where the text goes', () => {
  const view = { width: 1000, height: 600 };
  const size = { width: 280, height: 100 };
  it.each([
    ['right of a node', { left: 100, top: 50, right: 300, bottom: 150 }, view, false, { left: 308, top: 50 }],
    ['left of it at the right edge', { left: 700, top: 50, right: 900, bottom: 150 }, view, false, { left: 412, top: 50 }],
    ['under it on a phone', { left: 90, top: 50, right: 290, bottom: 150 }, { width: 375, height: 600 }, false, { left: 87, top: 158 }],
    ['under the chip', { left: 100, top: 10, right: 160, bottom: 30 }, view, true, { left: 100, top: 38 }],
    ['never below the window', { left: 100, top: 580, right: 300, bottom: 640 }, view, false, { left: 308, top: 492 }],
  ])('%s', (_name, box, window, under, at) => {
    expect(placeBeside(box, size, window, under)).toEqual(at);
  });
});
