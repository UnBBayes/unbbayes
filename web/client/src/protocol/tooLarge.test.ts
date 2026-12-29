// Changes too large to send (issue #3670): the page says so once, goes on, and nothing after them is lost.
import { beforeEach, describe, expect, it, vi, afterEach } from 'vitest';

import { NetworkStore, TOO_LARGE_TO_SEND, type SocketLike } from './store';
import type { NetworkDoc } from './types';
import { keptIn } from '../test/unsent';

type Message = Record<string, unknown> & { clientOpId: string; action: string };

/** A server that closes the connection on a message over its limit, as EditingHandler does, and answers nothing by itself. */
class Server implements SocketLike {
  sent: Message[] = [];
  open = true;
  onopen: SocketLike['onopen'] = null;
  onmessage: SocketLike['onmessage'] = null;
  onclose: SocketLike['onclose'] = null;

  constructor(readonly limit: () => number) {}

  send(data: string) {
    if (!this.open) {
      return;
    }
    if (data.length > this.limit()) {
      this.open = false;
      setTimeout(() => this.onclose?.({ code: 1009 }), 0);
      return;
    }
    this.sent.push(JSON.parse(data) as Message);
  }

  close() {
    this.open = false;
  }

  push(message: Record<string, unknown>) {
    this.onmessage?.({ data: JSON.stringify(message) });
  }
}

const node = (name: string, rows = 1) => ({
  name, type: 'chance' as const, states: ['yes', 'no'], parents: [], children: [], x: 0, y: 0,
  table: { rows: Array.from({ length: rows }, () => ({ given: {}, probabilities: [0.25, 0.75] })), defaultTable: false },
});
const garden = (rows = 1): NetworkDoc => ({ networkId: 'n1', version: 2, name: 'Garden', nodes: [node('Rain', rows), node('Wet')], edges: [], evidence: {}, defaultTables: [] });
const long = (chars: number) => ({ name: 'Rain', new_name: 'Rain', description: 'd'.repeat(chars) });

describe('changes too large to send (#3670)', () => {
  let servers: Server[];
  let store: NetworkStore;
  /** What the server really takes, and what it says it takes. */
  let limit: number;
  let said: number | undefined;
  let version: number;

  const now = () => servers[servers.length - 1];
  function ready(doc: NetworkDoc | null = null) {
    if (doc) {
      now().push({ type: 'state', ...doc });
      version = doc.version;
    }
    now().push({ type: 'ready', networkId: 'n1', version, ...(said ? { maxMessage: said } : {}), logged: true });
    tell();
  }
  /** Answers the question which kept edits the server has (#3809): none. */
  function tell() {
    now().sent.filter((m) => m.type === 'logged').forEach((m) => {
      now().sent.splice(now().sent.indexOf(m), 1);
      now().push({ type: 'accepted', networkId: 'n1', clientOpId: m.clientOpId, version, logged: false, duplicate: false, result: { ok: true, data: { logged: [] } } });
    });
  }
  /** Accepts the oldest message without an answer; a read is not logged. */
  const answered = new Set<string>();
  function accept(result: Record<string, unknown> = { ok: true }) {
    const m = now().sent.find((x) => !answered.has(x.clientOpId))!;
    answered.add(m.clientOpId);
    const logged = !m.clientOpId.startsWith('read-') && !m.clientOpId.startsWith('table-');
    now().push({ type: 'accepted', networkId: 'n1', clientOpId: m.clientOpId, version: logged ? ++version : version, logged, duplicate: false, result });
    return m;
  }
  const waiting = () => now().sent.filter((m) => !answered.has(m.clientOpId)).map((m) => m.action);
  /** Time for the connection to end and to open again. */
  const again = () => vi.advanceTimersByTime(20_000);

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    answered.clear();
    servers = [];
    limit = 5000;
    said = 5000;
    let ids = 0;
    store = new NetworkStore({
      networkId: 'n1', author: 'ana', url: () => 'ws://test', newId: () => `id${++ids}`,
      socketFactory: () => {
        const server = new Server(() => limit);
        servers.push(server);
        return server;
      },
    });
    store.connect();
  });
  afterEach(() => vi.useRealTimers());

  describe('that the page refuses itself', () => {
    it('is not sent, is said once, and leaves undo and redo as they were', async () => {
      ready(garden());
      void store.edit('move_node', { name: 'Rain', x: 1, y: 1 });
      accept();
      void store.edit('move_node', { name: 'Rain', x: 2, y: 2 });
      accept();
      store.undo();
      accept();
      const before = store.view();
      const answer = await store.edit('rename_node', long(6000));
      expect(answer.error?.code).toBe(TOO_LARGE_TO_SEND);
      expect(waiting()).toEqual([]);
      expect(store.view()).toBe(before);
      expect(store.history).toMatchObject({ undo: 1, redo: 1, undoReady: true, redoReady: true });
      expect(store.notMade).toEqual({ kind: 'change', count: 1, change: null, needed: 0 });
      expect(store.lastRejection).toBeNull();
      void store.edit('rename_node', long(6000));
      expect(store.notMade).toEqual({ kind: 'change', count: 2, change: null, needed: 0 });
      void store.edit('move_node', { name: 'Rain', x: 9, y: 9 });
      expect(store.notMade?.count, 'the next edit leaves the notice').toBe(2);
      store.dismissNotMade();
      expect(store.notMade).toBeNull();
    });

    it('goes by the limit that the server says, and never lets a larger message out', () => {
      said = 1_048_576;
      limit = 1_048_576;
      ready(garden());
      for (const chars of [1_048_100, 1_048_200, 1_048_300, 1_048_400, 1_048_500, 1_048_576]) {
        void store.edit('rename_node', long(chars));
      }
      expect(now().open).toBe(true);
      expect(store.notMade?.count).toBeGreaterThan(0);
      expect(now().sent.length).toBeGreaterThan(0);
    });

    it('expects a million characters of a server that says nothing', () => {
      said = undefined;
      ready(garden());
      expect(store.tooLarge({ action: 'rename_node', args: long(999_000) })).toBe(false);
      expect(store.tooLarge({ action: 'rename_node', args: long(1_000_000) })).toBe(true);
    });

    it('starts undo again after an edit whose undo is too large, and says so unless the person agreed to it', () => {
      ready(garden(200));
      expect(store.undoTooLarge('remove_node', { name: 'Rain' })).toBe(true);
      expect(store.undoTooLarge('remove_node', { name: 'Wet' })).toBe(false);
      void store.edit('remove_node', { name: 'Rain' }, true);
      expect(store.notMade).toBeNull();
      accept();
      expect(store.history).toMatchObject({ undo: 0, resets: 0 });
      ready({ ...garden(200), version: 4 });
      void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [1, 0] }] });
      expect(store.history, 'not before the server has made it (#3742)').toMatchObject({ undoReady: false, resets: 0 });
      accept();
      expect(store.history, 'also with nothing to undo before').toMatchObject({ undo: 0, resets: 1 });
    });

    it('is a question, which gets its answer and no notice', async () => {
      ready(garden());
      const answer = await store.read('query_scenarios', { scenarios: 'x'.repeat(6000) });
      expect(answer.error?.code).toBe(TOO_LARGE_TO_SEND);
      expect(waiting()).toEqual([]);
      expect(store.notMade).toBeNull();
    });
  });

  describe('that the server refuses with 1009', () => {
    beforeEach(() => {
      said = 100_000; // more than it takes
    });

    it('finds the right change, names it, and makes the ones around it', async () => {
      ready(garden());
      void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
      const large = store.edit('rename_node', long(6000));
      void store.edit('move_node', { name: 'Wet', x: 2, y: 2 });
      again();
      ready();
      expect(waiting(), 'one at a time').toEqual(['move_node']);
      void store.edit('move_node', { name: 'Wet', x: 3, y: 3 }); // made meanwhile, waits its turn
      expect(waiting()).toEqual(['move_node']);
      accept();
      again();
      expect((await large).error?.code).toBe(TOO_LARGE_TO_SEND);
      expect(store.notMade).toMatchObject({ kind: 'change', count: 1, needed: 0, change: { action: 'rename_node' } });
      ready();
      expect(accept().args).toMatchObject({ x: 2 });
      expect(accept().args).toMatchObject({ x: 3 });
      expect(store.pending).toEqual([]);
      expect(store.confirmed!.nodes[1]).toMatchObject({ x: 3, y: 3 });
      expect(store.history).toMatchObject({ undo: 3, redo: 0 });
      const connections = servers.length;
      vi.advanceTimersByTime(600_000);
      expect(servers.length, 'it is not sent again').toBe(connections);
      void store.edit('move_node', { name: 'Wet', x: 4, y: 4 });
      void store.edit('move_node', { name: 'Wet', x: 5, y: 5 });
      expect(waiting(), 'all at once again').toEqual(['move_node', 'move_node']);
      void store.edit('rename_node', long(6000));
      expect(now().open, 'the page has learned the limit').toBe(true);
      expect(store.notMade?.count).toBe(2);
    });

    it('takes the later changes that need it along, and counts them', () => {
      ready(garden());
      void store.edit('add_node', { name: 'New', states: ['a', 'b'], x: 0, y: 0, description: 'd'.repeat(6000) });
      void store.edit('add_edge', { from: 'Rain', to: 'New' });
      void store.edit('move_node', { name: 'New', x: 3, y: 3 });
      void store.edit('move_node', { name: 'Rain', x: 3, y: 3 });
      again();
      ready();
      again();
      ready();
      expect(store.notMade).toMatchObject({ count: 1, needed: 2 });
      expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Rain', 'Wet']);
      expect(waiting()).toEqual(['move_node']);
      accept();
      expect(store.history.undo).toBe(1);
    });

    it('is an undo: then undo starts again, and redo keeps what it had', () => {
      ready(garden(200));
      void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
      accept();
      void store.edit('remove_node', { name: 'Rain' });
      accept();
      void store.edit('move_node', { name: 'Wet', x: 2, y: 2 });
      accept();
      store.undo();
      accept();
      expect(store.history).toMatchObject({ undo: 2, redo: 1 });
      store.undo(); // the node again, with its large table
      again();
      ready();
      again();
      expect(store.notMade).toEqual({ kind: 'undo', count: 1, change: null, needed: 0 });
      expect(store.history).toMatchObject({ undo: 0, redo: 1 });
      expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Wet']);
    });

    /** Undo of a delete that the server refuses with 1009, with an edit made before the page has connected again. */
    function editAfterRefusedUndo() {
      ready(garden(200));
      void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
      accept();
      void store.edit('remove_node', { name: 'Rain' });
      accept();
      store.undo(); // the node again, with its large table
      again();
      void store.edit('add_node', { name: 'New', states: ['a', 'b'], x: 0, y: 0 });
      ready();
      again();
    }

    it('is an undo with an edit made after it: the notice is for undo, which offers only that edit (#3791)', () => {
      editAfterRefusedUndo();
      expect(store.notMade).toEqual({ kind: 'undo', count: 1, change: null, needed: 0 });
      expect(store.history).toMatchObject({ undo: 1, redo: 0, undoReady: false });
      ready();
      expect(accept().action).toBe('add_node');
      expect(store.history).toMatchObject({ undo: 1, redo: 0, undoReady: true });
      expect(store.undo()).toBeNull();
      expect(accept().action).toBe('remove_node');
      expect(store.undo()).toEqual({ kind: 'nothing' });
      expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Wet']);
    });

    it('is an undo, and the server then rejects the edit made after it: nothing is left to undo or redo (#3791)', () => {
      editAfterRefusedUndo();
      ready();
      const added = now().sent.find((m) => m.action === 'add_node')!;
      answered.add(added.clientOpId);
      now().push({ type: 'rejected', networkId: 'n1', clientOpId: added.clientOpId, error: { code: 'invalid', message: 'no', hint: null } });
      expect(store.history).toMatchObject({ undo: 0, redo: 0 });
    });

    it('is a redo: then redo is empty, and undo keeps the steps before it', () => {
      ready(garden());
      void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
      accept();
      limit = 100_000; // it took the change once
      now().close();
      now().onclose?.({ code: 1006 });
      again();
      ready();
      void store.edit('rename_node', long(6000));
      accept();
      void store.edit('move_node', { name: 'Wet', x: 2, y: 2 });
      accept();
      store.undo();
      accept();
      store.undo();
      accept();
      expect(store.history).toMatchObject({ undo: 1, redo: 2 });
      limit = 5000;
      now().close();
      now().onclose?.({ code: 1006 });
      again();
      ready();
      store.redo();
      again();
      ready();
      again();
      expect(store.notMade).toMatchObject({ kind: 'change', count: 1 });
      expect(store.history).toMatchObject({ undo: 1, redo: 0 });
    });

    it('is a question: its answer says so, and the edits around it are made', async () => {
      ready(garden());
      const question = store.read('query_scenarios', { scenarios: 'x'.repeat(6000) });
      void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
      again();
      ready();
      accept();
      again();
      expect((await question).error?.code).toBe(TOO_LARGE_TO_SEND);
      ready();
      expect(waiting()).toEqual([]);
      expect(store.notMade).toBeNull();
      expect(store.pending).toEqual([]);
    });
  });

  it('gives redo back what it had when the server refuses the latest change with 1009 (#3742)', () => {
    said = 100_000;
    ready(garden());
    void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
    accept();
    void store.edit('move_node', { name: 'Wet', x: 2, y: 2 });
    accept();
    store.undo();
    accept();
    void store.edit('rename_node', long(6000));
    expect(store.history).toMatchObject({ redo: 0 });
    again();
    ready();
    again();
    expect(store.notMade).toMatchObject({ kind: 'change', count: 1 });
    expect(store.history).toMatchObject({ undo: 1, redo: 1, redoReady: true, resets: 0 });
    ready();
    expect(store.redo()).toBeNull();
    expect(accept().args).toMatchObject({ x: 2 });
  });

  it('refuses a waiting change when a new connection says a lower limit', () => {
    ready(garden());
    now().close();
    now().onclose?.({ code: 1006 });
    void store.edit('rename_node', long(4000));
    void store.edit('move_node', { name: 'Wet', x: 1, y: 1 });
    said = 2000;
    limit = 2000;
    again();
    ready();
    expect(waiting()).toEqual(['move_node']);
    expect(store.notMade).toMatchObject({ count: 1, change: { action: 'rename_node' } });
  });

  it('keeps the inverse of its own if the server sends one that is too large', () => {
    ready(garden());
    void store.edit('remove_node', { name: 'Wet' });
    accept({ ok: true, inverse: { action: 'add_node', args: { name: 'Wet', description: 'd'.repeat(6000) } } });
    expect(store.undo()).toBeNull();
    expect(store.notMade).toBeNull();
    expect(JSON.stringify(now().sent.at(-1)).length).toBeLessThan(5000);
  });

  it.each(['before', 'after'])('lists a kept change that is too large, and one that needed it, without a notice, with the account known %s the connection', (known) => {
    const doc = garden();
    const add = { clientOpId: 'k1', action: 'add_node', args: { name: 'New', states: ['a', 'b'], x: 0, y: 0, description: 'd'.repeat(6000) }, baseVersion: 2 };
    const move = { clientOpId: 'k2', action: 'move_node', args: { name: 'New', x: 5, y: 5 }, baseVersion: 2 };
    // as a page with a larger limit would have kept them
    said = 100_000;
    limit = 100_000;
    store.signedInAs('ana');
    ready(doc);
    void store.edit(add.action, add.args);
    void store.edit(move.action, move.args);
    now().onclose?.({ code: 4401 });
    now().onclose?.({ code: 4401 });
    expect(store.ended).toBe('signed-out');
    expect(keptIn('ana', 'n1')).toHaveLength(2);

    said = 5000;
    limit = 5000;
    store = new NetworkStore({ networkId: 'n1', author: 'ana', url: () => 'ws://test', socketFactory: () => { const s = new Server(() => limit); servers.push(s); return s; } });
    if (known === 'before') {
      store.signedInAs('ana');
    }
    store.connect();
    ready(doc);
    store.signedInAs('ana');
    tell();
    expect(store.dropped.map((d) => [d.action, d.why])).toEqual([['add_node', 'too-large'], ['move_node', 'needed']]);
    expect(store.notMade).toBeNull();
    expect(keptIn('ana', 'n1')).toEqual([]);
    expect(waiting()).toEqual([]);
  });
});
