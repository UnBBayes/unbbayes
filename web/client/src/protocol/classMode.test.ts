// Class mode (issue #3888): while the owner has switched editing off for everybody else, a page only watches.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { keepAs, keptIn } from '../test/unsent';
import { touchedBy } from './kept';
import { NetworkStore, type SocketLike } from './store';
import type { NetworkDoc } from './types';

const node = (name: string, x: number) => ({
  name, type: 'chance' as const, states: ['yes', 'no'], parents: [], children: [], x, y: 80, table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false },
});
const garden: NetworkDoc = { networkId: 'n1', version: 2, name: 'Garden', nodes: [node('Rain', 100), node('Sun', 200)], edges: [], evidence: {}, defaultTables: [] };
const EDITOR = { role: 'editor', member: true };
const WATCHES = { role: 'viewer', member: true };

describe('while only the owner may edit (#3888)', () => {
  let store: NetworkStore;
  let sent: { type: string; clientOpId: string; action: string; args: Record<string, unknown> }[];
  let socket: SocketLike;
  let version: number;

  const push = (message: Record<string, unknown>) => socket.onmessage?.({ data: JSON.stringify({ networkId: 'n1', version, ...message }) });
  const ops = () => sent.filter((m) => m.type === 'op');
  const at = (name = 'Rain') => store.view()!.nodes.find((n) => n.name === name)!.x;
  const move = (x: number, name = 'Rain') => void store.edit('move_node', { name, x, y: 80 });
  const accept = (op = ops().at(-1)!) => push({ type: 'accepted', clientOpId: op.clientOpId, version: ++version, logged: true, duplicate: false, result: { ok: true } });
  const refuse = (op = ops().at(-1)!) =>
    push({ type: 'rejected', clientOpId: op.clientOpId, logged: false, duplicate: false, error: { code: 'forbidden_role', message: 'the owner has switched editing off for everybody else', hint: null } });
  const switched = (onlyOwnerEdits: boolean, role: string | undefined = onlyOwnerEdits ? 'viewer' : 'editor') => push({ type: 'editing', onlyOwnerEdits, role });
  const ready = (more: object = { shared: EDITOR }) => push({ type: 'ready', ...more });
  const refused = () => store.dropped.map((d) => [d.args?.x, d.refused]);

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
    store.signedInAs('bruno');
    store.connect();
    push({ type: 'state', ...garden });
  });
  afterEach(() => {
    store.close();
    vi.useRealTimers();
  });

  it('takes no edit, and keeps undo for afterwards', () => {
    ready();
    move(110);
    accept();
    switched(true);
    expect([store.viewOnly, store.watching]).toEqual([true, true]);
    move(120);
    store.nudge('move_node', { name: 'Rain', x: 115, y: 80 });
    expect(store.undo()).toEqual({ kind: 'nothing' });
    expect(ops()).toHaveLength(1);
    expect(at()).toBe(110);
    switched(false);
    expect([store.viewOnly, store.watching]).toEqual([false, false]);
    expect(store.history).toMatchObject({ undo: 1, undoReady: true });
    expect(store.undo()).toBeNull();
    accept();
    expect(at()).toBe(100);
  });

  it.each(['before', 'after'])('lists an edit that was on its way when the answer comes %s the message', (order) => {
    ready();
    move(110);
    if (order === 'before') {
      refuse();
      switched(true);
    } else {
      switched(true);
      expect(store.dropped, 'the server may have made it before the switch').toEqual([]);
      refuse();
    }
    expect(refused()).toEqual([[110, true]]);
    expect(at()).toBe(100);
    expect(store.pending).toEqual([]);
    expect(store.lastRejection, 'the list says it').toBeNull();
    expect(store.history).toMatchObject({ undo: 0, undoReady: false });
  });

  it('counts an edit that the server made just before the switch', () => {
    ready();
    move(110);
    switched(true);
    accept();
    expect(store.dropped).toEqual([]);
    expect(at()).toBe(110);
    switched(false);
    expect(ops(), 'not sent twice').toHaveLength(1);
  });

  it('sends an edit once when editing is off and on again before its answer', () => {
    ready();
    move(110);
    switched(true);
    switched(false);
    expect(ops()).toHaveLength(1);
    accept();
    expect([at(), store.pending.length, store.dropped.length]).toEqual([110, 0, 0]);
  });

  it('sends a move with the keys that was still waiting, which the server refuses', () => {
    ready();
    store.nudge('move_node', { name: 'Rain', x: 105, y: 80 });
    switched(true);
    expect(ops()).toHaveLength(1);
    refuse();
    expect(refused()).toEqual([[105, true]]);
  });

  it('lists an edit made without a connection when the switch came meanwhile', () => {
    ready();
    socket.onclose?.({ code: 1006 });
    move(110);
    store.reconnect();
    push({ type: 'state', ...garden });
    ready({ shared: WATCHES, onlyOwnerEdits: true });
    expect(ops()).toEqual([]);
    expect(refused()).toEqual([[110, true]]);
    expect(at()).toBe(100);
  });

  it('keeps the older steps when an edit made without a connection is refused at the return', () => {
    ready();
    move(110);
    accept();
    socket.onclose?.({ code: 1006 });
    move(120);
    store.reconnect();
    push({ type: 'state', ...garden, version, nodes: [node('Rain', 110), node('Sun', 200)] });
    ready({ shared: WATCHES, onlyOwnerEdits: true });
    expect(refused()).toEqual([[120, true]]);
    switched(false);
    expect(store.history).toMatchObject({ undo: 1, undoReady: true });
    expect(store.undo()).toBeNull();
    accept();
    expect(at()).toBe(100);
  });

  describe('edits kept from a page that is gone', () => {
    const kept = (clientOpId: string, name: string, x: number) => {
      const op = { clientOpId, action: 'move_node', args: { name, x, y: 80 }, baseVersion: 2 };
      return { ...op, touched: touchedBy(garden, op)!.touched };
    };
    const open = (more: object) => {
      store.close();
      store = new NetworkStore({
        networkId: 'n1', author: 'ana', newId: () => 'new', locks: null,
        socketFactory: () => (socket = { onopen: null, onmessage: null, onclose: null, send: (data) => sent.push(JSON.parse(data)), close: () => {} }),
      });
      keepAs('bruno', 'n1', [kept('k1', 'Rain', 110), kept('k2', 'Sun', 210)]);
      store.signedInAs('bruno');
      store.connect();
      push({ type: 'state', ...garden });
      ready({ ...more, logged: true });
      tell();
    };
    /** The server has none of the edits that the page asks about. */
    const tell = () =>
      push({ type: 'accepted', clientOpId: sent.filter((m) => m.type === 'logged').at(-1)!.clientOpId, logged: false, duplicate: false, result: { ok: true, data: { logged: [] } } });

    it('wait, and afterwards one is made and the one that no longer fits is listed with its reason', () => {
      open({ shared: WATCHES, onlyOwnerEdits: true });
      expect(ops()).toEqual([]);
      expect(store.dropped).toEqual([]);
      expect(at(), 'not shown as made').toBe(100);
      push({ type: 'op', clientOpId: 'teacher', author: 'ana', action: 'move_node', args: { name: 'Rain', x: 300, y: 80 }, version: ++version });
      switched(false);
      tell();
      expect(ops().map((o) => o.args)).toEqual([{ name: 'Sun', x: 210, y: 80 }]);
      accept();
      expect([at(), at('Sun')]).toEqual([300, 210]);
      expect(store.dropped.map((d) => [d.clientOpId, d.why, d.refused])).toEqual([['k1', 'changed', undefined]]);
      expect(keptIn('bruno', 'n1')).toEqual([]);
    });

    it('go back to waiting when the switch comes while they are made', () => {
      open({ shared: EDITOR });
      expect(ops()).toHaveLength(2);
      switched(true);
      ops().slice().forEach((op) => refuse(op));
      expect(store.dropped).toEqual([]);
      expect([at(), at('Sun')]).toEqual([100, 200]);
      switched(false);
      tell();
      expect(ops().slice(2).map((o) => o.args.x)).toEqual([110, 210]);
    });

    it('go back to waiting when the connection drops while they are made, and only the owner may edit at the return', () => {
      open({ shared: EDITOR });
      expect(ops()).toHaveLength(2);
      socket.onclose?.({ code: 1006 });
      store.reconnect();
      push({ type: 'state', ...garden });
      ready({ shared: WATCHES, onlyOwnerEdits: true, logged: true });
      tell();
      expect(store.dropped).toEqual([]);
      expect([at(), at('Sun')], 'not shown as made').toEqual([100, 200]);
      expect(keptIn('bruno', 'n1')).toHaveLength(2);
      switched(false);
      tell();
      expect(ops().slice(2).map((o) => o.args.x)).toEqual([110, 210]);
    });

    it('are listed, as today, when the person may only view', () => {
      open({ shared: WATCHES });
      expect(store.watching).toBe(false);
      expect(store.dropped.map((d) => d.clientOpId)).toEqual(['k1', 'k2']);
    });
  });

  it('knows the newest state for the owner, whichever comes first: the answer or the message', () => {
    ready({});
    expect([store.onlyOwnerEdits, store.viewOnly]).toEqual([false, false]);
    const heard = store.editingHeard;
    store.editingSwitched(true, heard);
    expect(store.onlyOwnerEdits).toBe(true);
    push({ type: 'editing', onlyOwnerEdits: true });
    push({ type: 'editing', onlyOwnerEdits: false }); // switched off in another window
    store.editingSwitched(true, heard);
    expect(store.onlyOwnerEdits).toBe(false);
    expect(store.viewOnly).toBe(false);
    move(110);
    expect(ops()).toHaveLength(1);
  });
});
