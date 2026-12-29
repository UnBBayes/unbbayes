// Leaving a page with edits that the server doesn't have yet, and opening the network again (issue #3809).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { keepAs, keptIn } from '../test/unsent';
import { leaveQuietly, watchLeaving } from './leaving';
import { LATE_MS, NETWORK_DELETED, NO_ACCESS, NetworkStore, SIGN_IN_NEEDED, type SocketLike } from './store';
import type { NetworkDoc } from './types';
import { BROWSER, accountWasDeleted, type Locks } from './unsent';

type Message = Record<string, unknown> & { clientOpId: string };

const node = (name: string, x: number) => ({
  name, type: 'chance' as const, states: ['yes', 'no'], parents: [], children: [], x, y: 80, table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false },
});
const garden: NetworkDoc = { networkId: 'n1', version: 2, name: 'Garden', nodes: [node('Rain', 100), node('Sun', 200)], edges: [], evidence: {}, defaultTables: [] };

class Socket implements SocketLike {
  sent: Message[] = [];
  onopen: SocketLike['onopen'] = null;
  onmessage: SocketLike['onmessage'] = null;
  onclose: SocketLike['onclose'] = null;
  send(data: string) {
    this.sent.push(JSON.parse(data) as Message);
  }
  close() {}
  push(message: Record<string, unknown>) {
    this.onmessage?.({ data: JSON.stringify({ networkId: 'n1', version: 2, ...message }) });
  }
  /** The ids of the edits sent so far. */
  ops() {
    return this.sent.filter((m) => m.type === 'op').map((m) => m.clientOpId);
  }
  questions() {
    return this.sent.filter((m) => m.type === 'logged');
  }
  /** Tells which of the edits it was asked for are in the log. */
  tell(...logged: string[]) {
    this.push({ type: 'accepted', clientOpId: this.questions().at(-1)!.clientOpId, logged: false, duplicate: false, result: { ok: true, data: { logged } } });
  }
  accept(clientOpId: string, version: number) {
    this.push({ type: 'accepted', clientOpId, version, logged: true, duplicate: false, result: { ok: true } });
  }
}

/** The lock manager that all pages of one browser share: a lock is held until its promise ends. */
function sharedLocks(): Locks {
  const held = new Set<string>();
  return {
    request: async (name, _options, use) => {
      if (held.has(name)) {
        await use(null);
        return;
      }
      held.add(name);
      try {
        await use({ name });
      } finally {
        held.delete(name);
      }
    },
  };
}

describe.each([['with locks', true], ['without locks', false]])('edits that wait when the page is left, %s (#3809)', (_name, withLocks) => {
  let locks: Locks | null;
  let stops: (() => void)[];

  /** Lets the promises of the locks run. */
  const settle = () => vi.advanceTimersByTimeAsync(0);

  interface Page {
    store: NetworkStore;
    socket: () => Socket;
    ready: (extra?: Record<string, unknown>, doc?: NetworkDoc) => Promise<void>;
  }

  /** A page with the network, before it is connected; `account` undefined for a page that doesn't know who is signed in. */
  function page(name: string, account?: string | null): Page {
    const sockets: Socket[] = [];
    let ids = 0;
    const store = new NetworkStore({
      networkId: 'n1', author: name, url: () => 'ws://test', newId: () => `${name}${++ids}`, locks, reconnectDelay: () => 10,
      socketFactory: () => {
        sockets.push(new Socket());
        return sockets.at(-1)!;
      },
    });
    store.connect();
    if (account !== undefined) {
      store.signedInAs(account);
    }
    const socket = () => sockets.at(-1)!;
    return {
      store,
      socket,
      ready: async (extra = {}, doc = garden) => {
        await settle();
        socket().push({ type: 'state', ...doc });
        socket().push({ type: 'ready', version: doc.version, logged: true, ...extra });
        await settle();
      },
    };
  }
  const move = (p: Page, x: number, name = 'Rain') => void p.store.edit('move_node', { name, x, y: 80 });
  const x = (p: Page, name = 'Rain') => p.store.view()!.nodes.find((n) => n.name === name)!.x;

  /** A page that made one edit and went away before the server answered. */
  async function gone(account: string | null = null): Promise<void> {
    const p = page('a', account);
    await p.ready();
    move(p, 5);
    p.store.left();
    await settle();
  }

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    locks = withLocks ? sharedLocks() : null;
    stops = [];
  });
  afterEach(() => {
    stops.forEach((stop) => stop());
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it('asks for an edit that has waited, and only keeps one that has not', async () => {
    const p = page('a', null);
    await p.ready();
    expect(p.store.keepToLeave()).toBe(false);
    void p.store.read('query'); // a question to the server is no edit
    vi.advanceTimersByTime(10 * LATE_MS);
    expect([p.store.keepToLeave(), p.store.late, localStorage.length]).toEqual([false, false, 0]);
    move(p, 5);
    expect([p.store.keepToLeave(), keptIn(BROWSER, 'n1').map((o) => o.clientOpId)]).toEqual([false, ['a2']]);
    vi.advanceTimersByTime(LATE_MS);
    expect(p.store.keepToLeave()).toBe(true);
    p.socket().accept('a2', 3);
    expect([p.store.keepToLeave(), localStorage.length]).toEqual([false, 0]);
  });

  it('asks at once if the edits can\'t be kept, or if nobody knows yet for whom', async () => {
    const unknown = page('a');
    await unknown.ready();
    move(unknown, 5);
    expect(unknown.store.keepToLeave()).toBe(true);
    unknown.store.signedInAs('ana');
    expect(unknown.store.keepToLeave()).toBe(false);
    localStorage.clear();
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('full');
    });
    expect(unknown.store.keepToLeave()).toBe(true);
  });

  it('says that an edit waits from two seconds on until none does, and that it is late once', async () => {
    const p = page('a', null);
    await p.ready();
    move(p, 5);
    vi.advanceTimersByTime(LATE_MS - 1);
    expect(p.store.late).toBe(false);
    vi.advanceTimersByTime(1);
    expect(p.store.late).toBe(true);
    move(p, 6);
    p.socket().accept('a1', 3);
    expect(p.store.late).toBe(true); // it would flicker otherwise
    p.socket().accept('a2', 4);
    expect(p.store.late).toBe(false);
    move(p, 7);
    vi.advanceTimersByTime(LATE_MS - 1);
    expect(p.store.late).toBe(false);
  });

  it('makes the edit after a reload, before any new one, and says nothing', async () => {
    await gone();
    const p = page('b', null);
    await p.ready();
    move(p, 9); // made while the page still asks: it would be overwritten if it went first
    expect(p.socket().ops()).toEqual([]);
    expect(p.socket().questions().map((q) => q.ids)).toEqual([['a1']]);
    p.socket().tell();
    expect(p.socket().ops()).toEqual(['a1', 'b1']);
    expect(x(p)).toBe(9);
    p.socket().accept('a1', 3);
    p.socket().accept('b1', 4);
    expect([x(p), p.store.keptMade, p.store.dropped, localStorage.length]).toEqual([9, 0, [], 0]);
  });

  it('says so when edits from an earlier visit are made, after the server has them', async () => {
    await gone();
    vi.advanceTimersByTime(60_000);
    const p = page('b', null);
    await p.ready();
    p.socket().tell();
    expect(p.store.keptMade).toBe(0);
    p.socket().accept('a1', 3);
    expect(p.store.keptMade).toBe(1);
  });

  it('only lists it if one of several could not be made', async () => {
    const a = page('a', null);
    await a.ready();
    move(a, 5);
    move(a, 6, 'Sun');
    a.store.left();
    vi.advanceTimersByTime(60_000);
    const p = page('b', null);
    await p.ready({}, { ...garden, nodes: [node('Rain', 77), node('Sun', 200)] });
    p.socket().tell();
    p.socket().accept('a2', 3);
    expect(p.store.dropped.map((o) => [o.clientOpId, o.why])).toEqual([['a1', 'changed']]);
    expect([p.store.keptMade, x(p), localStorage.length]).toEqual([0, 77, 0]);
  });

  it('neither makes nor lists an edit that the server has, though its node was changed or deleted since', async () => {
    await gone();
    const p = page('b', null);
    await p.ready({}, { ...garden, nodes: [node('Sun', 200)] });
    p.socket().tell('a1');
    expect([p.socket().ops(), p.store.dropped, p.store.pending, localStorage.length]).toEqual([[], [], [], 0]);
  });

  it.each([['an older server', { logged: undefined }], ['a refusal', {}]])('lets them wait for the next connection after %s', async (what, extra) => {
    await gone();
    const p = page('b', null);
    await p.ready(extra);
    move(p, 9, 'Sun');
    if (what === 'a refusal') {
      p.socket().push({ type: 'rejected', clientOpId: p.socket().questions()[0].clientOpId, logged: false, duplicate: false, error: { code: 'x', message: 'm', hint: null } });
    }
    expect([p.socket().ops().length, p.store.dropped, keptIn(BROWSER, 'n1').length]).toEqual([1, [], 1]);
    p.socket().accept(p.socket().ops()[0], 3);
    p.socket().onclose?.({ code: 1006 });
    await vi.advanceTimersByTimeAsync(10);
    await p.ready({}, { ...garden, version: 3 });
    p.socket().tell();
    expect(p.socket().ops()).toEqual(['a1']);
  });

  it('asks again when the server is busy, and on the next connection when this one ends', async () => {
    await gone();
    const p = page('b', null);
    await p.ready();
    p.socket().push({ type: 'busy', clientOpId: p.socket().questions()[0].clientOpId, logged: false, duplicate: false });
    vi.advanceTimersByTime(1000);
    expect(p.socket().questions()).toHaveLength(2);
    p.socket().onclose?.({ code: 1006 });
    await vi.advanceTimersByTimeAsync(10);
    await p.ready();
    expect(p.socket().questions().map((q) => q.ids)).toEqual([['a1']]);
    p.socket().tell();
    expect(p.socket().ops()).toEqual(['a1']);
  });

  it('makes a guest\'s edit after somebody signed in, and an account\'s only for that account', async () => {
    await gone(null);
    const ana = page('b', 'ana');
    await ana.ready();
    ana.socket().tell();
    expect(ana.socket().ops()).toEqual(['a1']);
    ana.socket().accept('a1', 3);
    await gone('ana');
    for (const other of [page('c', 'bia'), page('d', null)]) {
      await other.ready();
      expect([other.socket().questions(), other.store.dropped]).toEqual([[], []]);
    }
    expect(keptIn('ana', 'n1')).toHaveLength(1);
  });

  it('lists an account\'s edits where it may only look, but for those the server has, and lets a guest\'s wait', async () => {
    await gone('ana');
    keepAs('ana', 'n1', [{ clientOpId: 'k1', action: 'move_node', args: { name: 'Sun', x: 1, y: 1 }, baseVersion: 1 }]);
    keepAs(BROWSER, 'n1', [{ clientOpId: 'k2', action: 'move_node', args: { name: 'Sun', x: 1, y: 1 }, baseVersion: 1 }]);
    const p = page('b', 'ana');
    await p.ready({ shared: { role: 'viewer' } });
    expect([...(p.socket().questions()[0].ids as string[])].sort()).toEqual(['a1', 'k1', 'k2']);
    p.socket().tell('a1');
    expect(p.store.dropped.map((o) => o.clientOpId)).toEqual(['k1']);
    expect([keptIn('ana', 'n1'), keptIn(BROWSER, 'n1').map((o) => o.clientOpId), p.socket().ops()]).toEqual([[], ['k2'], []]);
  });

  it('asks also for this page\'s own edit when the role is now viewer', async () => {
    const p = page('a', 'ana');
    await p.ready();
    move(p, 5);
    move(p, 6, 'Sun');
    p.socket().onclose?.({ code: 1013 });
    await vi.advanceTimersByTimeAsync(10);
    await p.ready({ shared: { role: 'viewer' } });
    p.socket().tell('a1');
    expect([p.store.dropped.map((o) => o.clientOpId), p.store.pending]).toEqual([['a2'], []]);
  });

  it.each([[NO_ACCESS], [NETWORK_DELETED]])('lets a guest\'s edits wait when the network does not open (%i), also if they were being made', async (code) => {
    await gone(null);
    const closed = page('b', 'ana');
    closed.socket().onclose?.({ code });
    await settle();
    expect(closed.store.dropped).toEqual([]);
    const p = page('c', 'ana');
    await p.ready();
    p.socket().tell();
    move(p, 9, 'Sun');
    p.socket().onclose?.({ code });
    await settle();
    expect(p.store.dropped.map((o) => o.clientOpId)).toEqual(['c1']);
    expect(keptIn(BROWSER, 'n1').map((o) => o.clientOpId)).toEqual(['a1']);
    p.store.left();
    p.store.close();
    await settle();
    const later = page('d', null);
    await later.ready();
    later.socket().tell();
    expect(later.socket().ops()).toEqual(['a1']);
  });

  it('finds what a page before Web 1.3.0 kept', async () => {
    await gone('ana');
    const [key] = Object.keys(localStorage);
    const kept = localStorage.getItem(key)!;
    localStorage.clear();
    localStorage.setItem('unbbayes.unsent.ana.n1', kept);
    localStorage.setItem('unbbayes.unsent.ana.n12', kept); // another network
    const p = page('b', 'ana');
    await p.ready();
    p.socket().tell();
    p.socket().accept('a1', 3);
    expect([p.socket().ops(), Object.keys(localStorage)]).toEqual([['a1'], ['unbbayes.unsent.ana.n12']]);
  });

  it('goes on after Back with its own edits, but for those that another page has taken', async () => {
    const p = page('a', null);
    await p.ready();
    move(p, 5);
    move(p, 6, 'Sun');
    p.store.left();
    await settle();
    const other = page('b', null);
    await other.ready();
    other.socket().tell();
    expect(other.socket().ops()).toEqual(['a1', 'a2']);
    other.socket().accept('a1', 3);
    p.store.cameBack();
    await settle();
    // with locks both belong to the other page now; without them only what it has done can be seen
    expect(p.store.pending.map((o) => o.clientOpId)).toEqual(withLocks ? [] : ['a2']);
    expect(p.store.dropped).toEqual([]);
  });

  it('starts undo again after Back if another page has taken an edit without a way back (#3742)', async () => {
    const p = page('a', null);
    await p.ready();
    move(p, 5);
    p.socket().accept('a1', 3);
    void p.store.edit('clear_evidence', { nodes: ['Rain'] }); // nothing to put back
    expect(p.store.history).toMatchObject({ undo: 2, undoReady: false, resets: 0 });
    p.store.left();
    await settle();
    const other = page('b', null);
    await other.ready();
    other.socket().tell();
    other.socket().accept('a2', 4);
    p.store.cameBack();
    await settle();
    expect(p.store.pending).toEqual([]);
    expect(p.store.history).toMatchObject({ undo: 0, resets: 1 });
  });

  it('goes on after Back with all its edits if nobody took them', async () => {
    const p = page('a', null);
    await p.ready();
    move(p, 5);
    p.store.left();
    await settle();
    p.store.cameBack();
    await settle();
    expect(p.store.pending.map((o) => o.clientOpId)).toEqual(['a1']);
    p.socket().accept('a1', 3);
    expect(localStorage).toHaveLength(0);
  });

  it('watches the page itself: hiding, leaving and staying', async () => {
    const p = page('a', null);
    const listens = vi.spyOn(window, 'addEventListener');
    stops.push(watchLeaving(p.store));
    await p.ready();
    const leave = () => {
      const event = new Event('beforeunload', { cancelable: true });
      window.dispatchEvent(event);
      return event.defaultPrevented;
    };
    expect(leave()).toBe(false);
    expect(listens.mock.calls.map(([type]) => type)).not.toContain('beforeunload');
    move(p, 5);
    expect(leave()).toBe(false);
    vi.advanceTimersByTime(LATE_MS);
    expect(leave()).toBe(true);
    await settle(); // the person stays
    // another page can't tell that this one is open without locks, so nothing is kept while it is
    expect(keptIn(BROWSER, 'n1')).toHaveLength(withLocks ? 1 : 0);
    localStorage.clear();
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    document.dispatchEvent(new Event('visibilitychange'));
    expect(keptIn(BROWSER, 'n1')).toHaveLength(withLocks ? 1 : 0);
    const other = page('b', null);
    await other.ready();
    expect([other.socket().questions(), other.store.dropped]).toEqual([[], []]);
    leaveQuietly();
    expect(leave()).toBe(false);
    window.dispatchEvent(new Event('pagehide'));
    expect(keptIn(BROWSER, 'n1').map((o) => o.clientOpId)).toEqual(['a1']);
    await settle();
    window.dispatchEvent(Object.assign(new Event('pageshow'), { persisted: true }));
    await settle();
    expect(leave()).toBe(true); // signing out was then
  });

  it('keeps nothing for an account that was deleted here, and the browser asks before leaving (#3848)', async () => {
    const p = page('a', 'ana');
    await p.ready();
    move(p, 5);
    expect(p.store.keepToLeave()).toBe(false);
    accountWasDeleted('ana');
    expect(p.store.keepToLeave()).toBe(true);
    p.store.hidden();
    p.store.left();
    await settle();
    expect(keptIn('ana', 'n1')).toEqual([]);
  });

  it('still counts its edits after Back if the account was deleted meanwhile (#3848)', async () => {
    const p = page('a', 'ana');
    await p.ready();
    move(p, 5);
    p.store.left();
    await settle();
    expect(keptIn('ana', 'n1')).toHaveLength(1);
    accountWasDeleted('ana');
    p.store.cameBack();
    await settle();
    for (let i = 0; i < 2; i++) {
      p.socket().onclose?.({ code: SIGN_IN_NEEDED });
    }
    expect([p.store.ended, p.store.lostCount, keptIn('ana', 'n1')]).toEqual(['account-deleted', 1, []]);
  });

  it('asks before leaving also if the account was deleted after the strip said what is kept (#3848)', async () => {
    const p = page('a', 'ana');
    await p.ready();
    move(p, 5);
    for (let i = 0; i < 2; i++) {
      p.socket().onclose?.({ code: SIGN_IN_NEEDED });
    }
    expect([p.store.ended, p.store.keepToLeave()]).toEqual(['signed-out', false]);
    accountWasDeleted('ana');
    expect(p.store.keepToLeave()).toBe(true);
  });

  it('gives its edits up when the sign-in ends, so that another tab can make them for the account', async () => {
    const p = page('a', 'ana');
    await p.ready();
    move(p, 5);
    p.socket().onclose?.({ code: SIGN_IN_NEEDED });
    p.socket().onclose?.({ code: SIGN_IN_NEEDED });
    await settle();
    expect([p.store.ended, p.store.keptCount, p.store.keepToLeave()]).toEqual(['signed-out', 1, false]);
    const other = page('b', 'ana');
    await other.ready();
    other.socket().tell();
    other.socket().accept('a1', 3);
    p.store.left(); // it doesn't keep them again
    expect([other.socket().ops(), localStorage.length]).toEqual([['a1'], 0]);
  });
});

describe('two open tabs with the same network (#3809)', () => {
  it('neither takes the other\'s edits while it is open, and one of several gets them after that', async () => {
    vi.useFakeTimers();
    localStorage.clear();
    const { KeptEdits } = await import('./unsent');
    const locks = sharedLocks();
    const [a, b, c] = ['a', 'b', 'c'].map((name) => new KeptEdits('n1', name, locks));
    [a, b, c].forEach((p) => p.enter());
    await vi.advanceTimersByTimeAsync(0);
    a.put('ana', [{ clientOpId: 'a1', action: 'move_node', args: {}, baseVersion: 1 }]);
    a.put(BROWSER, [{ clientOpId: 'a2', action: 'move_node', args: {}, baseVersion: 1 }]);
    const found: Record<string, string[]> = { b: [], c: [] };
    const look = async () => {
      b.take(['ana', BROWSER], (kept) => found.b.push(...kept.map((k) => k.op.clientOpId)));
      c.take(['ana', BROWSER], (kept) => found.c.push(...kept.map((k) => k.op.clientOpId)));
      await vi.advanceTimersByTimeAsync(0);
    };
    await look();
    expect(found).toEqual({ b: [], c: [] });
    a.release();
    await vi.advanceTimersByTimeAsync(0);
    await look();
    expect(found).toEqual({ b: ['a1', 'a2'], c: [] });
    vi.useRealTimers();
  });
});
