import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ACCOUNT_DELETED, NETWORK_DELETED, NO_ACCESS, NetworkStore, SERVER_FULL, SIGN_IN_NEEDED, TOO_MANY_HERE, TOO_MANY_OF_YOURS, defaultId, type SocketLike } from './store';
import { judge } from './kept';
import { BROWSER, UNSENT_KEPT_MS, accountWasDeleted, forgetExpired } from './unsent';
import type { NetworkDoc } from './types';
import { keepAs, keptIn } from '../test/unsent';

class FakeSocket implements SocketLike {
  sent: Record<string, unknown>[] = [];
  closed = false;
  onopen: ((event: unknown) => void) | null = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: ((event: { code: number; reason?: string }) => void) | null = null;

  constructor(readonly url: string) {}

  send(data: string) {
    this.sent.push(JSON.parse(data));
  }

  close() {
    this.closed = true;
  }

  /** A message from the server. */
  push(message: Record<string, unknown>) {
    this.onmessage?.({ data: JSON.stringify(message) });
  }

  /** The connection drops. */
  drop() {
    this.onclose?.({ code: 1006 });
  }

  ops() {
    return this.sent.filter((m) => m.type === 'op');
  }
}

const garden: NetworkDoc = {
  networkId: 'n1',
  version: 2,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: [], x: 100, y: 80, table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false } },
  ],
  edges: [],
  evidence: {},
  defaultTables: [],
};

describe('defaultId', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('is random also where there is no randomUUID, as on plain http', () => {
    const { getRandomValues } = crypto;
    vi.stubGlobal('crypto', { getRandomValues: getRandomValues.bind(crypto) });
    const ids = new Set(Array.from({ length: 100 }, defaultId));
    expect(ids.size).toBe(100);
    ids.forEach((id) => expect(id).toMatch(/^op-[0-9a-f]{32}$/));
  });
});

describe('NetworkStore', () => {
  let sockets: FakeSocket[];
  let store: NetworkStore;
  let ids: number;

  const socket = () => sockets[sockets.length - 1];

  /** Connects and answers with a state and ready. */
  function join(doc: NetworkDoc = garden) {
    store.connect();
    socket().push({ type: 'state', ...doc });
    socket().push({ type: 'ready', networkId: doc.networkId, version: doc.version });
  }

  function answer(type: string, clientOpId: string, version: number, extra: Record<string, unknown> = {}) {
    socket().push({ type, networkId: 'n1', version, clientOpId, logged: type === 'accepted', duplicate: false, ...extra });
  }

  beforeEach(() => {
    vi.useFakeTimers();
    sockets = [];
    ids = 0;
    store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      url: (since) => `ws://test/ws/networks/n1?since=${since}&author=ana`,
      socketFactory: (url) => {
        const s = new FakeSocket(url);
        sockets.push(s);
        return s;
      },
      newId: () => `id${++ids}`,
      reconnectDelay: () => 100,
      busyRetryMs: 50,
    });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  describe('long messages in pieces (#3809)', () => {
    const text = JSON.stringify({ type: 'state', ...garden });
    const confirmations = () => socket().sent.filter((m) => m.type === 'piece').length;

    it('puts them together, confirms each, and takes whole messages as before', () => {
      store.connect();
      socket().onmessage?.({ data: `+${text.slice(0, 20)}` });
      socket().onmessage?.({ data: `+${text.slice(20, 40)}` });
      expect(store.confirmed).toBeNull();
      expect(confirmations()).toBe(2);
      socket().onmessage?.({ data: `.${text.slice(40)}` });
      expect(confirmations()).toBe(3);
      expect(store.confirmed?.nodes.map((n) => n.name)).toEqual(['Rain']);
      socket().push({ type: 'ready', networkId: 'n1', version: 2 });
      expect(store.status).toBe('ready');
      expect(confirmations()).toBe(3);
    });

    it('takes a second long message on the same connection', () => {
      join();
      const beliefs = JSON.stringify({ type: 'beliefs', networkId: 'n1', version: 2, posteriors: { Rain: { yes: 0.2, no: 0.8 } } });
      for (const message of [JSON.stringify({ type: 'state', ...garden, name: 'Large' }), beliefs]) {
        socket().onmessage?.({ data: `+${message.slice(0, 30)}` });
        socket().onmessage?.({ data: `.${message.slice(30)}` });
      }
      expect(store.confirmed?.name).toBe('Large');
      expect(store.beliefs?.version).toBe(2);
    });

    it('starts afresh after a lost connection', () => {
      store.connect();
      socket().onmessage?.({ data: `+${text.slice(0, 20)}` });
      socket().drop();
      vi.advanceTimersByTime(60_000);
      expect(sockets).toHaveLength(2);
      socket().onmessage?.({ data: `.${text}` });
      expect(store.confirmed?.name).toBe('Garden');
    });

    it('asks for them in the address', () => {
      vi.stubGlobal('location', { protocol: 'https:', host: 'example.org' });
      let asked = '';
      const page = new NetworkStore({ networkId: 'n1', author: 'ana', socketFactory: (url) => { asked = url; return new FakeSocket(url); } });
      page.connect();
      expect(new URL(asked).searchParams.get('pieces')).toBe('1');
      page.close();
      vi.unstubAllGlobals();
    });
  });

  it('starts from the state and is ready after ready', () => {
    const changes = vi.fn();
    store.subscribe(changes);
    join();
    expect(socket().url).toContain('since=0');
    expect(store.status).toBe('ready');
    expect(store.confirmed?.version).toBe(2);
    expect(store.view()).toBe(store.confirmed);
    expect(changes).toHaveBeenCalled();
  });

  it('shows an edit at once and confirms it when accepted', async () => {
    join();
    const done = store.edit('add_node', { name: 'Sprinkler', states: ['on', 'off'], x: 300, y: 80 });
    expect(store.view()?.nodes.map((n) => n.name)).toEqual(['Rain', 'Sprinkler']);
    expect(store.confirmed?.nodes).toHaveLength(1);
    expect(socket().ops()[0]).toMatchObject({ clientOpId: 'id1', action: 'add_node', baseVersion: 2 });

    answer('accepted', 'id1', 3);
    expect((await done).type).toBe('accepted');
    expect(store.pending).toEqual([]);
    expect(store.confirmed?.version).toBe(3);
    expect(store.confirmed?.nodes.map((n) => n.name)).toEqual(['Rain', 'Sprinkler']);
  });

  it('rolls a rejected edit back and keeps its error', async () => {
    join();
    const done = store.edit('add_node', { name: 'Sprinkler', states: ['on', 'off'] });
    expect(store.view()?.nodes).toHaveLength(2);
    answer('rejected', 'id1', 2, { error: { code: 'too_large', message: 'too many nodes', hint: null } });
    expect((await done).type).toBe('rejected');
    expect(store.view()?.nodes).toHaveLength(1);
    expect(store.lastRejection).toMatchObject({ action: 'add_node', error: { code: 'too_large' } });
  });

  it("applies other clients' ops in order, skips old ones and resyncs on a gap", () => {
    join();
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'Rain', x: 7, y: 8 } });
    expect(store.confirmed).toMatchObject({ version: 3 });
    expect(store.confirmed?.nodes[0]).toMatchObject({ x: 7, y: 8 });
    // an op the store already has (e.g. from the state) changes nothing
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'Rain', x: 0, y: 0 } });
    expect(store.confirmed?.nodes[0]).toMatchObject({ x: 7, y: 8 });

    // version 5 after 3: one is missing, so start again from the state
    socket().push({ type: 'op', networkId: 'n1', version: 5, author: 'bob', clientOpId: 'b3', action: 'move_node', args: { name: 'Rain', x: 1, y: 1 } });
    expect(sockets).toHaveLength(2);
    expect(sockets[0].closed).toBe(true);
    expect(socket().url).toContain('since=0');
  });

  it('resyncs on an accepted op the reducers do not know, such as an import', () => {
    join();
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'import_network', args: { fileName: 'x.net' } });
    expect(sockets).toHaveLength(2);
    expect(socket().url).toContain('since=0');
    socket().push({ type: 'state', ...garden, version: 3, name: 'Imported' });
    expect(store.confirmed).toMatchObject({ version: 3, name: 'Imported' });
  });

  it('reconnects from its version and resends pending ops with the same id', () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    expect(socket().ops()).toHaveLength(1);
    socket().drop();
    expect(store.status).toBe('connecting');
    // while disconnected, edits wait
    store.edit('move_node', { name: 'Rain', x: 3, y: 4 });
    expect(store.view()?.nodes[0]).toMatchObject({ x: 3, y: 4 });

    vi.advanceTimersByTime(100);
    expect(sockets).toHaveLength(2);
    expect(socket().url).toContain('since=2');
    socket().push({ type: 'ready', networkId: 'n1', version: 2 });
    expect(socket().ops().map((m) => m.clientOpId)).toEqual(['id1', 'id2']);
  });

  it("drops a pending op that comes back as its own replayed op, without applying it twice", () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    socket().drop();
    vi.advanceTimersByTime(100);
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'ana', clientOpId: 'id1', action: 'move_node', args: { name: 'Rain', x: 1, y: 2 } });
    socket().push({ type: 'ready', networkId: 'n1', version: 3 });
    expect(store.pending).toEqual([]);
    expect(store.confirmed?.version).toBe(3);
    expect(socket().ops()).toEqual([]);
  });

  // with sign-in on, the server names the author and ignores the name this client sent (#2973)
  it.each(['user:0b8f3c1e-8a3e-4a55-9d0e-3f6f0c1a2b3c', 'anonymous'])('knows its own replayed op when the server logged it under %s', (author) => {
    join();
    store.edit('add_node', { name: 'Wet', states: ['y', 'n'], x: 1, y: 2 });
    socket().drop();
    vi.advanceTimersByTime(100);
    socket().push({ type: 'op', networkId: 'n1', version: 3, author, clientOpId: 'id1', action: 'add_node', args: { name: 'Wet', states: ['y', 'n'], x: 1, y: 2 } });
    expect(store.pending).toEqual([]);
    expect(store.view()?.nodes.map((n) => n.name)).toEqual(['Rain', 'Wet']);
    socket().push({ type: 'ready', networkId: 'n1', version: 3 });
    expect(socket().ops()).toEqual([]);
  });

  it("keeps a pending op when someone else's op arrives", () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'anonymous', clientOpId: 'other', action: 'move_node', args: { name: 'Rain', x: 9, y: 9 } });
    expect(store.pending.map((p) => p.clientOpId)).toEqual(['id1']);
    expect(store.view()?.nodes[0]).toMatchObject({ x: 1, y: 2 });
  });

  it('a resend answered as a duplicate does not apply the op twice', () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'Rain', x: 5, y: 5 } });
    // our op ran after bob's, so it got version 4
    answer('accepted', 'id1', 4);
    expect(store.confirmed?.nodes[0]).toMatchObject({ x: 1, y: 2 });
    answer('accepted', 'id1', 4, { duplicate: true });
    expect(store.confirmed?.version).toBe(4);
  });

  describe('renaming a network made before accounts, with sign-in on (#2972)', () => {
    /** Connects; the server says that renaming needs the owner token. */
    function joinAskedForToken(token: string | null) {
      store = new NetworkStore({
        networkId: 'n1',
        author: 'ana',
        url: () => 'ws://test',
        socketFactory: (url) => {
          const s = new FakeSocket(url);
          sockets.push(s);
          return s;
        },
        newId: () => `id${++ids}`,
        reconnectDelay: () => 100,
        ownerToken: () => token,
      });
      store.connect();
      socket().push({ type: 'state', ...garden });
      socket().push({ type: 'ready', networkId: 'n1', version: 2, renameNeedsToken: true });
    }

    it('sends the owner token with a rename, its undo, its redo and a batch with one, and with nothing else', () => {
      joinAskedForToken('secret');
      expect(store.canRename).toBe(true);
      void store.edit('rename_network', { name: 'Jardim' });
      answer('accepted', 'id1', 3);
      expect(store.undo()).toBeNull();
      answer('accepted', 'id2', 4);
      expect(store.view()?.name).toBe('Garden');
      expect(store.redo()).toBeNull();
      answer('accepted', 'id3', 5);
      expect(store.view()?.name).toBe('Jardim');
      void store.edit('batch', { actions: [{ action: 'rename_network', args: { name: 'X' } }] });
      void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
      expect(socket().ops().map((m) => m.ownerToken)).toEqual(['secret', 'secret', 'secret', 'secret', undefined]);
    });

    it('sends it again with a resend, on a new connection', () => {
      joinAskedForToken('secret');
      void store.edit('rename_network', { name: 'Jardim' });
      socket().drop();
      vi.advanceTimersByTime(100);
      socket().push({ type: 'ready', networkId: 'n1', version: 2, renameNeedsToken: true });
      expect(socket().ops()).toMatchObject([{ clientOpId: 'id1', ownerToken: 'secret' }]);
    });

    it('may not rename without the token', () => {
      joinAskedForToken(null);
      expect(store.canRename).toBe(false);
    });

    it('keeps the token to itself when the server does not ask for it', () => {
      joinAskedForToken('secret');
      socket().push({ type: 'ready', networkId: 'n1', version: 2 });
      void store.edit('rename_network', { name: 'Jardim' });
      expect(store.canRename).toBe(true);
      expect(socket().ops()[0]).not.toHaveProperty('ownerToken');
    });
  });

  it('goes on after a message it does not know, and rolls back an edit that the owner has switched off (#3888)', async () => {
    join();
    socket().push({ type: 'editing-of-a-later-server', networkId: 'n1', onlyOwnerEdits: true, role: 'viewer' });
    const answer = store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    const [op] = socket().ops();
    socket().push({ type: 'rejected', status: 'rejected', clientOpId: op.clientOpId, error: { code: 'forbidden_role', message: 'the owner has switched editing off for everybody else', hint: null } });
    expect((await answer).type).toBe('rejected');
    expect(store.view()?.nodes[0]).toMatchObject({ x: 100, y: 80 });
    expect(sockets).toHaveLength(1);
    expect(socket().closed).toBe(false);
  });

  it('sends an op again when the server is busy', () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    answer('busy', 'id1', -1);
    expect(store.pending).toHaveLength(1);
    expect(socket().ops()).toHaveLength(1);
    vi.advanceTimersByTime(50);
    expect(socket().ops()).toHaveLength(2);
    expect(socket().ops()[1].clientOpId).toBe('id1');
  });

  it('keeps the newest beliefs and says when they are stale', () => {
    join();
    expect(store.beliefsStale()).toBe(true);
    socket().push({ type: 'beliefs', networkId: 'n1', version: 2, posteriors: [{ node: 'Rain', states: ['yes', 'no'], probabilities: [0.2, 0.8] }] });
    expect(store.beliefsStale()).toBe(false);
    socket().push({ type: 'beliefs', networkId: 'n1', version: 1, posteriors: [] });
    expect(store.beliefs?.version).toBe(2);
    store.edit('set_evidence', { evidence: { Rain: 'yes' } });
    expect(store.beliefsStale()).toBe(true);
  });

  it('reads a table again when an op makes it stale', () => {
    join();
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'add_node', args: { name: 'Wet', states: ['y', 'n'] } });
    socket().push({ type: 'op', networkId: 'n1', version: 4, author: 'bob', clientOpId: 'b2', action: 'add_edge', args: { from: 'Rain', to: 'Wet' } });
    expect(store.confirmed?.nodes[1].table).toBeNull();
    const read = socket().ops().find((m) => m.action === 'get_cpt');
    expect(read).toMatchObject({ args: { node: 'Wet' } });

    const rows = [
      { given: { Rain: 'yes' }, probabilities: [0.5, 0.5] },
      { given: { Rain: 'no' }, probabilities: [0.5, 0.5] },
    ];
    answer('accepted', read!.clientOpId as string, 4, { logged: false, result: { ok: true, action: 'get_cpt', data: { rows, defaultTable: true } } });
    expect(store.confirmed?.nodes[1].table).toEqual({ rows, defaultTable: true });
  });

  it('reads a stale table again after the connection drops with the read in flight', () => {
    join();
    socket().push({ type: 'op', networkId: 'n1', version: 3, author: 'bob', clientOpId: 'b1', action: 'add_node', args: { name: 'Wet', states: ['y', 'n'] } });
    socket().push({ type: 'op', networkId: 'n1', version: 4, author: 'bob', clientOpId: 'b2', action: 'add_edge', args: { from: 'Rain', to: 'Wet' } });
    expect(socket().ops().filter((m) => m.action === 'get_cpt')).toHaveLength(1);

    socket().drop(); // the read is lost with the connection
    vi.advanceTimersByTime(100);
    expect(sockets).toHaveLength(2);
    socket().push({ type: 'ready', networkId: 'n1', version: 4 });
    const again = socket().ops().filter((m) => m.action === 'get_cpt');
    expect(again).toHaveLength(1);
    expect(again[0]).toMatchObject({ args: { node: 'Wet' } });

    const rows = [
      { given: { Rain: 'yes' }, probabilities: [0.5, 0.5] },
      { given: { Rain: 'no' }, probabilities: [0.5, 0.5] },
    ];
    answer('accepted', again[0].clientOpId as string, 4, { logged: false, result: { ok: true, action: 'get_cpt', data: { rows, defaultTable: true } } });
    expect(store.confirmed?.nodes[1].table).toEqual({ rows, defaultTable: true });
  });

  it('sends a read made while offline once it is ready, and resolves it', async () => {
    join();
    socket().drop();
    const done = store.read('query', { nodes: ['Rain'] });
    expect(socket().ops()).toHaveLength(0);

    vi.advanceTimersByTime(100);
    socket().push({ type: 'ready', networkId: 'n1', version: 2 });
    const sent = socket().ops();
    expect(sent).toHaveLength(1);
    expect(sent[0]).toMatchObject({ action: 'query', args: { nodes: ['Rain'] } });

    answer('accepted', sent[0].clientOpId as string, 2, { logged: false, result: { ok: true, action: 'query' } });
    await expect(done).resolves.toMatchObject({ type: 'accepted', clientOpId: sent[0].clientOpId });
  });

  it('sends a read again when the connection drops before its answer, with the same id', async () => {
    join();
    const done = store.read('query', null);
    const first = socket().ops()[0];
    socket().drop();
    vi.advanceTimersByTime(100);
    socket().push({ type: 'ready', networkId: 'n1', version: 2 });
    expect(socket().ops()).toEqual([first]);

    answer('accepted', first.clientOpId as string, 2, { logged: false });
    await expect(done).resolves.toMatchObject({ type: 'accepted' });
    // answered reads are not sent again on the next reconnect
    socket().drop();
    vi.advanceTimersByTime(100);
    socket().push({ type: 'ready', networkId: 'n1', version: 2 });
    expect(socket().ops()).toHaveLength(0);
  });

  it('settles edits and reads still waiting when it is closed', async () => {
    join();
    socket().drop();
    const read = store.read('query', null);
    const edit = store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    store.close();
    await expect(read).resolves.toMatchObject({ type: 'rejected', error: { code: 'closed' } });
    await expect(edit).resolves.toMatchObject({ type: 'rejected', error: { code: 'closed' } });
    await expect(store.read('query', null)).resolves.toMatchObject({ type: 'rejected', error: { code: 'closed' } });
  });

  it('stops for good, marked deleted, when the network was deleted elsewhere (#1261)', () => {
    join();
    store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    socket().onclose?.({ code: NETWORK_DELETED, reason: 'this network was deleted' });
    expect(store.deleted).toBe(true);
    expect(store.status).toBe('closed');
    // no reconnecting: it would only find no network
    vi.advanceTimersByTime(10_000);
    expect(sockets).toHaveLength(1);
  });

  it('closes for good', () => {
    join();
    store.close();
    expect(socket().closed).toBe(true);
    expect(store.status).toBe('closed');
    vi.advanceTimersByTime(10_000);
    expect(sockets).toHaveLength(1);
  });
});

describe('when the sign-in or the access ends (#3075)', () => {
  let sockets: FakeSocket[];
  const last = () => sockets[sockets.length - 1];
  const close = (code: number, reason?: string) => last().onclose?.({ code, reason });
  /** The edits that the server has, for the page's question (#3809). */
  let there: string[];
  /** Answers that question, if the page asked it. */
  const tell = () => last().sent.splice(0).forEach((m) => (m.type === 'logged'
    ? last().push({ type: 'accepted', networkId: 'n1', version: 2, clientOpId: m.clientOpId, logged: false, duplicate: false, result: { ok: true, data: { logged: there.filter((id) => (m.ids as string[]).includes(id)) } } })
    : last().sent.push(m)));
  const ready = (extra: Record<string, unknown> = {}) => {
    last().push({ type: 'ready', networkId: 'n1', version: 2, logged: true, ...extra });
    tell();
  };
  const state = () => last().push({ type: 'state', ...garden });

  /** A page of the editor: its own store, with ids no other page has. */
  function page(name: string, account?: string): NetworkStore {
    let ids = 0;
    const store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      url: (since) => `ws://test?since=${since}`,
      socketFactory: (url) => {
        sockets.push(new FakeSocket(url));
        return last();
      },
      newId: () => `${name}${++ids}`,
    });
    store.connect();
    if (account) {
      store.signedInAs(account);
    }
    return store;
  }

  /** Ana adds B and moves Rain, and her sign-in ends before the server hears of it. */
  async function signedOutWithEdits(): Promise<NetworkStore> {
    const store = page('a', 'ana');
    state();
    ready();
    const answers = [store.edit('add_node', { name: 'B', states: ['x', 'y'] }), store.edit('move_node', { name: 'Rain', x: 1, y: 2 })];
    close(SIGN_IN_NEEDED);
    close(SIGN_IN_NEEDED);
    expect((await Promise.all(answers)).map((a) => a.error?.code)).toEqual(['closed', 'closed']);
    return store;
  }

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    sockets = [];
    there = [];
  });
  afterEach(() => vi.useRealTimers());

  it('tries once more after a 4401 and then stops, read-only, with the edits still shown', async () => {
    const store = await signedOutWithEdits();
    expect(store.ended).toBe('signed-out');
    expect(store.status).toBe('closed');
    expect(sockets).toHaveLength(2);
    vi.advanceTimersByTime(60_000);
    expect(sockets).toHaveLength(2);
    expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Rain', 'B']);
    expect((await store.edit('add_node', { name: 'C', states: ['x', 'y'] })).error?.code).toBe('closed');
    expect(store.pending).toHaveLength(2);
  });

  it('goes on without the account where anyone with the link may edit', () => {
    const store = page('a', 'ana');
    state();
    for (let i = 0; i < 3; i++) {
      ready();
      close(SIGN_IN_NEEDED);
    }
    ready();
    expect(store.ended).toBeNull();
    expect(store.status).toBe('ready');
  });

  it('counts the unsent edits and keeps none once the account is deleted (#3824)', async () => {
    const store = page('a', 'ana');
    state();
    ready();
    const answers = [store.edit('add_node', { name: 'B', states: ['x', 'y'] }), store.edit('move_node', { name: 'Rain', x: 1, y: 2 })];
    localStorage.setItem('unbbayes.unsent.ana.n2', '[]'); // from another network's tab
    close(SIGN_IN_NEEDED, ACCOUNT_DELETED);
    expect(store.ended).toBeNull(); // it may open without the account
    close(SIGN_IN_NEEDED, 'sign in');
    expect([store.ended, store.lostCount, store.keptCount, store.status]).toEqual(['account-deleted', 2, 0, 'closed']);
    expect((await Promise.all(answers)).map((a) => a.error?.code)).toEqual(['closed', 'closed']);
    expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Rain']);
    expect(store.dropped).toEqual([]); // the strip has said it
    expect(localStorage).toHaveLength(0);
  });

  it('does not keep edits for a deleted account where a link to look at it is left (#3824)', () => {
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    close(SIGN_IN_NEEDED, ACCOUNT_DELETED);
    ready({ shared: { role: 'viewer' } });
    expect([store.ended, store.lostCount]).toEqual(['account-deleted', 1]);
    expect(localStorage).toHaveLength(0);
  });

  it('sends the edits of a deleted account where anyone with the link may edit, and a later sign-in that ends is only that (#3824)', () => {
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    close(SIGN_IN_NEEDED, ACCOUNT_DELETED);
    ready();
    expect(last().ops().map((o) => o.action)).toEqual(['move_node']);
    close(SIGN_IN_NEEDED);
    close(SIGN_IN_NEEDED);
    expect(store.ended).toBe('signed-out');
  });

  describe('while the account was deleted in this browser and the tab was offline (#3848)', () => {
    const NOTE = 'unbbayes.deleted-account.ana';
    const op = { clientOpId: 'k1', action: 'move_node', args: {}, baseVersion: 1 };

    /** A tab of Ana's with an edit that the server never hears of, and her account is deleted in another tab. */
    function offline(): NetworkStore {
      const store = page('a', 'ana');
      state();
      ready();
      void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
      store.hidden();
      accountWasDeleted('ana');
      return store;
    }

    it('says that it was deleted, counts the edits and keeps none', () => {
      const store = offline();
      close(SIGN_IN_NEEDED);
      expect(store.ended).toBeNull(); // it may open without the account
      close(SIGN_IN_NEEDED);
      expect([store.ended, store.lostCount, store.keptCount]).toEqual(['account-deleted', 1, 0]);
      expect(store.dropped).toEqual([]);
      expect(Object.keys(localStorage)).toEqual([NOTE]);
    });

    it('says so too where only a link to look at it is left', () => {
      const store = offline();
      close(SIGN_IN_NEEDED);
      ready({ shared: { role: 'viewer' } });
      expect([store.ended, store.lostCount, store.keptCount]).toEqual(['account-deleted', 1, 0]);
      expect(Object.keys(localStorage)).toEqual([NOTE]);
    });

    it('sends the edits where the network opens without an account', () => {
      const store = offline();
      close(SIGN_IN_NEEDED);
      ready();
      expect(last().ops().map((o) => o.action)).toEqual(['move_node']);
      expect(store.ended).toBeNull();
    });

    it('lists the edits and keeps none if the person has signed in again with a new account that has no access', () => {
      const store = offline();
      close(1006);
      vi.advanceTimersByTime(1000);
      close(NO_ACCESS);
      expect(store.ended).toBe('no-access');
      expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1']);
      expect(Object.keys(localStorage)).toEqual([NOTE]);
    });

    describe.each([['hidden first', true], ['not hidden', false]])('when the network that went on without the account closes too, %s', (_name, hide) => {
      /** Ana's tab after the network opened without her account, which was deleted; her own edit was answered or not. */
      function wentOn(answered: boolean): NetworkStore {
        const store = offline();
        close(SIGN_IN_NEEDED);
        ready();
        if (answered) {
          last().push({ type: 'accepted', networkId: 'n1', version: 3, clientOpId: 'a1', logged: true, duplicate: false, result: { ok: true } });
        }
        void store.edit('add_node', { name: 'B', states: ['x', 'y'] });
        if (hide) {
          store.hidden();
        }
        return store;
      }

      it.each([
        ['closes for good', () => close(SIGN_IN_NEEDED)],
        ['may only be looked at', () => ready({ shared: { role: 'viewer' } })],
      ])('keeps an edit made without it for the browser, where the network %s', (_how, closes) => {
        const store = wentOn(true);
        close(SIGN_IN_NEEDED);
        closes();
        expect([store.ended, store.keptCount, store.lostCount]).toEqual(['signed-out', 1, 0]);
        expect(keptIn(BROWSER, 'n1').map((o) => o.clientOpId)).toEqual(['a2']);
        expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Rain', 'B']);
        expect(store.keepToLeave()).toBe(false); // it is kept, so the browser needn't ask
      });

      it.each([
        ['closes for good', () => close(SIGN_IN_NEEDED)],
        ['may only be looked at', () => ready({ shared: { role: 'viewer' } })],
      ])('loses only the account\'s edit if both kinds wait, where the network %s', (_how, closes) => {
        const store = wentOn(false);
        close(SIGN_IN_NEEDED);
        closes();
        expect([store.ended, store.keptCount, store.lostCount]).toEqual(['account-deleted', 1, 1]);
        expect(keptIn(BROWSER, 'n1').map((o) => o.clientOpId)).toEqual(['a2']);
        expect(keptIn('ana', 'n1')).toEqual([]);
        // the lost one isn't shown as made any more, and the kept one is
        expect([store.view()!.nodes.map((n) => n.name), store.view()!.nodes[0].x]).toEqual([['Rain', 'B'], garden.nodes[0].x]);
        expect(store.keepToLeave()).toBe(false);
        // the next page here makes the kept one, whoever opens it
        const next = page('b');
        next.signedInAs(null);
        state();
        ready();
        expect(last().ops().map((o) => o.clientOpId)).toEqual(['a2']);
      });
    });

    it('counts an edit made without the account as lost too if the browser can\'t keep it', () => {
      const store = offline();
      close(SIGN_IN_NEEDED);
      ready();
      void store.edit('add_node', { name: 'B', states: ['x', 'y'] });
      const full = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
        throw new Error('storage full');
      });
      close(SIGN_IN_NEEDED);
      close(SIGN_IN_NEEDED);
      full.mockRestore();
      expect([store.ended, store.keptCount, store.lostCount]).toEqual(['account-deleted', 0, 2]);
    });

    it('leaves the edits of another account alone, whose sign-in only ended', () => {
      keepAs('bruno', 'n2', [op]);
      offline();
      forgetExpired();
      const store = page('b', 'bruno');
      state();
      ready();
      void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
      close(SIGN_IN_NEEDED);
      close(SIGN_IN_NEEDED);
      expect([store.ended, store.keptCount]).toEqual(['signed-out', 1]);
      expect([keptIn('bruno', 'n1').length, keptIn('bruno', 'n2').length]).toEqual([1, 1]);
    });

    it('takes it for a sign-in that ended if the browser\'s storage is off', () => {
      const off = () => {
        throw new Error('storage off');
      };
      const spies = (['getItem', 'setItem', 'removeItem'] as const).map((name) => vi.spyOn(Storage.prototype, name).mockImplementation(off));
      const store = offline();
      close(SIGN_IN_NEEDED);
      close(SIGN_IN_NEEDED);
      spies.forEach((spy) => spy.mockRestore());
      expect([store.ended, store.keptCount, store.lostCount]).toEqual(['signed-out', 0, 0]);
    });

    it('clears at the next start what was kept all the same, and forgets the note after 30 days', () => {
      accountWasDeleted('ana');
      keepAs('bruno', 'n1', [op]);
      localStorage.setItem('unbbayes.unsent.ana.n1.late', JSON.stringify([{ at: Date.now(), op }]));
      vi.advanceTimersByTime(UNSENT_KEPT_MS - 1);
      forgetExpired();
      expect([keptIn('ana', 'n1').length, keptIn('bruno', 'n1').length, localStorage.getItem(NOTE) !== null]).toEqual([0, 1, true]);
      vi.advanceTimersByTime(1);
      forgetExpired();
      expect(localStorage).toHaveLength(0);
    });
  });

  it('is not available to a browser that never had access, nor to a guest whose cookie is gone', () => {
    const never = page('a');
    close(SIGN_IN_NEEDED);
    expect(never.ended).toBe('unavailable');
    const guest = page('b');
    state();
    ready({ guest: true });
    void guest.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    close(SIGN_IN_NEEDED);
    close(SIGN_IN_NEEDED);
    expect(guest.ended).toBe('unavailable');
    expect(localStorage).toHaveLength(0);
  });

  it('does not tell a visitor who never signed in that they were signed out, when the network is claimed (#3083)', () => {
    const visitor = page('a');
    state();
    ready();
    close(SIGN_IN_NEEDED);
    close(SIGN_IN_NEEDED);
    expect(visitor.ended).toBe('unavailable');
  });

  it.each([false, true])('makes no edit twice when it goes on without the account (reloading: %s)', (reloading) => {
    const urls: number[] = [];
    const store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      url: (since) => {
        urls.push(since);
        return 'ws://test';
      },
      socketFactory: (url) => {
        sockets.push(new FakeSocket(url));
        return last();
      },
      newId: () => 'a1',
    });
    store.connect();
    store.signedInAs('ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    if (reloading) {
      last().push({ type: 'op', networkId: 'n1', version: 9, author: 'bia', clientOpId: 'b1', action: 'move_node', args: {} });
    }
    close(SIGN_IN_NEEDED);
    expect(urls[urls.length - 1]).toBe(2);
    // the server had made it: it comes back in the replay, so it is not sent again
    last().push({ type: 'op', networkId: 'n1', version: 3, author: 'user:1', clientOpId: 'a1', action: 'move_node', args: { name: 'Rain', x: 1, y: 2 } });
    ready({ version: 3 });
    expect(last().ops()).toEqual([]);
    expect(store.pending).toEqual([]);
  });

  it.each([[TOO_MANY_OF_YOURS, 'person'], [TOO_MANY_HERE, 'address'], [SERVER_FULL, 'server']])('waits for room after a %i and keeps its edits (#3592)', (code, whose) => {
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    close(code);
    // a page that was reloaded can be refused once, until its old connection is gone
    expect(store.full).toBeNull();
    vi.advanceTimersByTime(60_000);
    close(code);
    expect([store.full, store.status, store.ended]).toEqual([whose, 'connecting', null]);
    vi.advanceTimersByTime(60_000);
    expect(sockets).toHaveLength(3);
    expect([store.full, store.status]).toEqual([whose, 'connecting']);
    ready();
    expect([store.full, store.status]).toEqual([null, 'ready']);
    expect(last().ops().map((o) => o.action)).toEqual(['move_node']);
    // a connection lost for another reason says nothing about room
    close(code);
    vi.advanceTimersByTime(60_000);
    close(1006);
    vi.advanceTimersByTime(60_000);
    close(code);
    expect(store.full).toBeNull();
  });

  it.each([[NETWORK_DELETED, null], [NO_ACCESS, 'no-access']])('does not wait for room any more after a %i (#3592)', (code, ended) => {
    const store = page('a', 'ana');
    state();
    ready();
    for (let i = 0; i < 2; i++) {
      close(TOO_MANY_HERE);
      vi.advanceTimersByTime(60_000);
    }
    expect(store.full).toBe('address');
    close(code);
    expect([store.full, store.status, store.ended]).toEqual([null, 'closed', ended]);
  });

  it('stops at once on a 4403', () => {
    const store = page('a', 'ana');
    state();
    ready();
    close(NO_ACCESS);
    expect(store.ended).toBe('no-access');
    vi.advanceTimersByTime(60_000);
    expect(sockets).toHaveLength(1);
  });

  it.each(['before', 'after'])('makes the kept edits with their own ids when the account is known %s the connection is ready', async (when) => {
    await signedOutWithEdits();
    const store = page('b', when === 'before' ? 'ana' : undefined);
    state();
    ready();
    store.signedInAs('ana');
    tell();
    expect(last().ops().map((o) => [o.clientOpId, o.action])).toEqual([['a1', 'add_node'], ['a2', 'move_node']]);
    last().push({ type: 'accepted', networkId: 'n1', version: 3, clientOpId: 'a1', logged: true, duplicate: false });
    // Rain is gone meanwhile: listed, and not shown as a refusal of something just done
    last().push({ type: 'rejected', networkId: 'n1', version: 3, clientOpId: 'a2', logged: false, duplicate: false, error: { code: 'unknown_node', message: 'm', hint: null } });
    expect(store.confirmed!.nodes.map((n) => n.name)).toEqual(['Rain', 'B']);
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a2']);
    expect(store.lastRejection).toBeNull();
    expect(localStorage).toHaveLength(0);
    store.dismissDropped();
    expect(store.dropped).toEqual([]);
  });

  it('does not replace what somebody changed since, and lists that edit (#3376)', async () => {
    await signedOutWithEdits();
    const store = page('b', 'ana');
    last().push({ type: 'state', ...garden, version: 7, nodes: garden.nodes.map((n) => (n.name === 'Rain' ? { ...n, x: 77 } : n)) });
    ready({ version: 7 });
    expect(last().ops().map((o) => o.clientOpId)).toEqual(['a1']); // the new node; not the move of Rain
    expect(last().ops()[0]).not.toHaveProperty('touched');
    expect(store.view()!.nodes.find((n) => n.name === 'Rain')!.x).toBe(77);
    expect(store.dropped.map((o) => [o.clientOpId, o.why])).toEqual([['a2', 'changed']]);
    expect(keptIn('ana', 'n1').map((o) => o.clientOpId)).toEqual(['a1']);
  });

  it('forgets without a word what the server already has, also if it is gone again since (#3376, #3809)', async () => {
    await signedOutWithEdits();
    there = ['a1'];
    const store = page('b', 'ana');
    last().push({ type: 'state', ...garden, version: 3 });
    ready({ version: 3 });
    expect(last().ops().map((o) => o.clientOpId)).toEqual(['a2']);
    expect(store.dropped).toEqual([]);
    expect(keptIn('ana', 'n1').map((o) => o.clientOpId)).toEqual(['a2']);
  });

  it('sends them again after another reload in between, until each is answered', async () => {
    await signedOutWithEdits();
    page('b', 'ana');
    state();
    ready();
    last().push({ type: 'accepted', networkId: 'n1', version: 3, clientOpId: 'a1', logged: true, duplicate: false });
    page('c', 'ana');
    state();
    ready();
    expect(last().ops().map((o) => o.clientOpId)).toEqual(['a2']);
  });

  it('neither shows nor makes them for another account, and keeps them for theirs', async () => {
    await signedOutWithEdits();
    const other = page('b', 'bia');
    state();
    ready();
    expect(last().ops()).toEqual([]);
    close(NO_ACCESS);
    expect(other.dropped).toEqual([]);
    expect(localStorage).toHaveLength(1);
  });

  it.each([NO_ACCESS, NETWORK_DELETED])('lists them all when the network is closed to the account or gone (%i)', async (code) => {
    await signedOutWithEdits();
    const store = page('b');
    close(code);
    store.signedInAs('ana');
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1', 'a2']);
    expect(localStorage).toHaveLength(0);
  });

  it('forgets them after 30 days', async () => {
    await signedOutWithEdits();
    vi.advanceTimersByTime(UNSENT_KEPT_MS - 1);
    forgetExpired();
    expect(localStorage).toHaveLength(1);
    vi.advanceTimersByTime(1);
    page('b', 'ana');
    state();
    ready();
    expect(last().ops()).toEqual([]);
    localStorage.setItem('unbbayes.theme', 'dark');
    forgetExpired();
    expect(Object.keys(localStorage)).toEqual(['unbbayes.theme']);
  });

  it('forgets each one 30 days after it was kept, also when a later one joins it', () => {
    const op = (clientOpId: string) => ({ clientOpId, action: 'move_node', args: {}, baseVersion: 1 });
    const ids = () => keptIn('ana', 'n1').map((o) => o.clientOpId);
    keepAs('ana', 'n1', [op('old'), op('older')]);
    vi.advanceTimersByTime(1000);
    keepAs('ana', 'n1', [op('new')]);
    expect(ids()).toEqual(['old', 'older', 'new']);
    vi.advanceTimersByTime(UNSENT_KEPT_MS - 1000);
    forgetExpired();
    expect(ids()).toEqual(['new']);
  });

  it.each([NO_ACCESS, NETWORK_DELETED])('lists this page\'s unanswered edits too, and stops showing them (%i)', (code) => {
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('add_node', { name: 'B', states: ['x', 'y'] });
    close(code);
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1']);
    expect(store.pending).toEqual([]);
    expect(store.view()!.nodes.map((n) => n.name)).toEqual(['Rain']);
  });

  it('lists a kept edit once when the access ends before its answer', async () => {
    await signedOutWithEdits();
    const store = page('b', 'ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 5 });
    close(NO_ACCESS);
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1', 'a2', 'b1']);
    expect(localStorage).toHaveLength(0);
  });

  it('says that the sign-in ended when the network opens again without it', () => {
    const store = page('a', 'ana');
    state();
    ready();
    expect(store.signInEnded).toBe(false);
    close(SIGN_IN_NEEDED);
    expect(store.signInEnded).toBe(false);
    ready();
    expect(store.signInEnded).toBe(true);
  });

  it.each([
    ['viewer', true],
    ['editor', false],
  ])('keeps the edits for the account when only a link is left, unless the link may edit (%s)', (role, keeps) => {
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    close(SIGN_IN_NEEDED);
    ready({ shared: { role } });
    expect(store.ended).toBe(keeps ? 'signed-out' : null);
    expect(last().ops().map((o) => o.clientOpId)).toEqual(keeps ? [] : ['a1']);
    expect(keptIn('ana', 'n1').map((o) => o.clientOpId)).toEqual(keeps ? ['a1'] : []);
  });

  it.each([
    [NO_ACCESS, []],
    [NETWORK_DELETED, ['a1']],
  ])('leaves what another tab kept to the account, while it is open without it (then %i)', (code, dropped) => {
    const store = page('b', 'ana');
    state();
    ready();
    close(SIGN_IN_NEEDED);
    keepAs('ana', 'n1', [{ clientOpId: 'a1', action: 'move_node', args: { name: 'Rain', x: 1, y: 2 }, baseVersion: 2 }]);
    ready({ shared: { role: 'viewer' } });
    expect(last().ops()).toEqual([]);
    expect(keptIn('ana', 'n1')).toHaveLength(1);
    close(code);
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(dropped);
    expect(keptIn('ana', 'n1')).toHaveLength(1 - dropped.length);
  });

  it('connects again after a claim, from the version it has, and hears that the network is no longer from before accounts', () => {
    const store = page('a', 'ana');
    state();
    ready({ legacy: true, linkEnds: '2030-01-31T00:00:00Z', renameNeedsToken: true });
    expect([store.legacy, store.linkEnds, store.canRename]).toEqual([true, '2030-01-31T00:00:00Z', false]);
    const before = last();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    store.reconnect();
    expect(last()).not.toBe(before);
    expect(last().url).toContain('since=2');
    ready();
    expect([store.legacy, store.linkEnds, store.canRename]).toEqual([false, null, true]);
    expect(last().ops()).toHaveLength(1); // the unanswered edit goes along
  });

  it('keeps how the table looked when the edit was made, not after somebody\'s change (review of #3452)', () => {
    const rain = (p: number) => ({ node: 'Rain', rows: [{ given: {}, probabilities: [p, 1 - p] }] });
    const store = page('a', 'ana');
    state();
    ready();
    void store.edit('set_cpt', rain(0.3));
    close(SIGN_IN_NEEDED);
    // the page opens again without the account, and gets what happened meanwhile before it learns that it may only look
    last().push({ type: 'op', networkId: 'n1', version: store.confirmed!.version + 1, clientOpId: 'b', author: 'bruno', action: 'set_cpt', args: rain(0.6) });
    ready({ shared: { role: 'viewer' } });
    expect(store.ended).toBe('signed-out');
    const [kept] = keptIn('ana', 'n1');
    expect(judge(store.confirmed!, [kept])).toEqual(['changed']);
  });

  it('lists the unanswered and the kept edits when the role is now viewer, and takes no new one (#1349)', async () => {
    await signedOutWithEdits();
    const store = page('b', 'ana');
    state();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 5 });
    ready({ shared: { role: 'viewer', member: true } });
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1', 'a2', 'b1']);
    expect(localStorage).toHaveLength(0);
    expect([store.pending, store.history.undo, last().ops()]).toEqual([[], 0, []]);
    expect(await store.edit('move_node', { name: 'Rain', x: 6, y: 6 })).toMatchObject({ type: 'rejected' });
    expect(last().ops()).toEqual([]);
    ready({ shared: { role: 'editor', member: true } });
    void store.edit('move_node', { name: 'Rain', x: 7, y: 7 });
    expect(last().ops()).toHaveLength(1);
  });

  it('lists the kept edits of a viewer whose account is known after the connection is ready', async () => {
    await signedOutWithEdits();
    const store = page('b');
    state();
    ready({ shared: { role: 'viewer', member: true } });
    expect(store.dropped).toEqual([]);
    store.signedInAs('ana');
    tell();
    expect(store.dropped.map((o) => o.clientOpId)).toEqual(['a1', 'a2']);
    expect(last().ops()).toEqual([]);
  });

  it('stays open for looking when only a link to look is left and no edit waits', () => {
    const store = page('a', 'ana');
    state();
    ready();
    close(SIGN_IN_NEEDED);
    ready({ shared: { role: 'viewer' } });
    expect(store.ended).toBeNull();
    expect(store.status).toBe('ready');
  });
});
