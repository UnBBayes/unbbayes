// Moves with the arrow keys (issue #4038): a row of presses is one edit and one step in undo.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { keptIn } from '../test/unsent';
import { NUDGE_MS, NetworkStore, type SocketLike } from './store';
import type { NetworkDoc } from './types';
import { BROWSER } from './unsent';

const node = (name: string, x: number) => ({
  name, type: 'chance' as const, states: ['yes', 'no'], parents: [], children: [], x, y: 80, table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false },
});
const garden: NetworkDoc = { networkId: 'n1', version: 2, name: 'Garden', nodes: [node('Rain', 100), node('Sun', 200)], edges: [], evidence: {}, defaultTables: [] };

describe('moves with the arrow keys (#4038)', () => {
  let store: NetworkStore;
  let sent: { type: string; clientOpId: string; action: string; args: Record<string, unknown> }[];
  let socket: SocketLike;
  let version: number;

  const push = (message: Record<string, unknown>) => socket.onmessage?.({ data: JSON.stringify({ networkId: 'n1', version, ...message }) });
  const ops = () => sent.filter((m) => m.type === 'op');
  const press = (x: number, name = 'Rain') => store.nudge('move_node', { name, x, y: 80 });
  const at = (name = 'Rain') => store.view()!.nodes.find((n) => n.name === name)!.x;
  const accept = () => push({ type: 'accepted', clientOpId: ops().at(-1)!.clientOpId, version: ++version, logged: true, duplicate: false, result: { ok: true } });

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    sent = [];
    version = 2;
    let ids = 0;
    store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      newId: () => `id${++ids}`,
      locks: null,
      socketFactory: () => (socket = { onopen: null, onmessage: null, onclose: null, send: (data) => sent.push(JSON.parse(data)), close: () => {} }),
    });
    store.signedInAs(null);
    store.connect();
    push({ type: 'state', ...garden });
    push({ type: 'ready' });
  });
  afterEach(() => {
    store.close();
    vi.useRealTimers();
  });

  it('sends a row of presses as one edit, which one undo takes back and one redo makes again', () => {
    for (const x of [105, 110, 115]) {
      press(x);
      expect(at(), 'shown at once').toBe(x);
      vi.advanceTimersByTime(NUDGE_MS - 1);
    }
    expect(ops()).toEqual([]);
    vi.advanceTimersByTime(1);
    expect(ops().map((o) => o.args)).toEqual([{ name: 'Rain', x: 115, y: 80 }]);
    accept();
    expect(store.pending).toEqual([]);
    expect(store.history.undo).toBe(1);

    expect(store.undo()).toBeNull();
    accept();
    expect(at()).toBe(100);
    expect(store.redo()).toBeNull();
    accept();
    expect(at()).toBe(115);
  });

  it('starts a new edit after a pause, for other nodes, and after anything else', () => {
    press(105);
    vi.advanceTimersByTime(NUDGE_MS);
    press(110);
    press(205, 'Sun');
    void store.edit('rename_network', { name: 'Yard' });
    press(210, 'Sun');
    vi.advanceTimersByTime(NUDGE_MS);
    expect(ops().map((o) => o.args.x ?? o.action)).toEqual([105, 110, 205, 'rename_network', 210]);
    expect(store.history.undo).toBe(5);
  });

  it('keeps the move when the connection is gone, and when the page is left', () => {
    press(105);
    store.hidden();
    expect(ops(), 'a phone may end the page now').toHaveLength(1);
    socket.onclose?.({ code: 1006 });
    press(110);
    press(115);
    store.left();
    expect(keptIn(BROWSER, 'n1').map((op) => op.args?.x)).toEqual([105, 115]);
    expect(ops()).toHaveLength(1);
  });

  it('is not sent by a connection that comes back in between', () => {
    press(105);
    socket.onclose?.({ code: 1006 });
    store.reconnect();
    push({ type: 'state', ...garden });
    push({ type: 'ready' });
    press(110);
    vi.advanceTimersByTime(NUDGE_MS);
    expect(ops().map((o) => o.args.x)).toEqual([110]);
  });

  it('does nothing for somebody who may only view', () => {
    push({ type: 'ready', shared: { role: 'viewer' } });
    press(105);
    press(110);
    vi.advanceTimersByTime(NUDGE_MS);
    expect(at()).toBe(100);
    expect(ops()).toEqual([]);
  });

  it('leaves the beliefs as they are until it is sent', () => {
    push({ type: 'beliefs', posteriors: [] });
    expect(store.beliefsStale()).toBe(false);
    press(105);
    expect(store.beliefsStale()).toBe(false);
  });
});
