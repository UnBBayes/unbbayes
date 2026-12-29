// A connection that goes silent without closing (issue #3809, section 5 of its design).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { NetworkStore, type SocketLike } from './store';

class FakeSocket implements SocketLike {
  sent: Record<string, unknown>[] = [];
  closed = false;
  onopen = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: ((event: { code: number }) => void) | null = null;

  constructor(readonly url: string) {}

  send(data: string) {
    this.sent.push(JSON.parse(data));
  }

  close() {
    this.closed = true;
  }

  push(message: Record<string, unknown>) {
    this.onmessage?.({ data: JSON.stringify(message) });
  }
}

const S = 1000;
const garden = { networkId: 'n1', version: 2, name: 'Garden', nodes: [], edges: [], evidence: {}, defaultTables: [] };

describe('a connection that goes silent', () => {
  let sockets: FakeSocket[];
  let store: NetworkStore;
  const socket = () => sockets[sockets.length - 1];
  const alive = () => socket().push({ type: 'alive' });
  const ready = (says: Record<string, unknown> = { alive: true }) => socket().push({ type: 'ready', networkId: 'n1', version: 2, ...says });

  function join(says?: Record<string, unknown>) {
    store.connect();
    alive();
    socket().push({ type: 'state', ...garden });
    ready(says);
  }

  /** So long, with a small message every 20 seconds. */
  function goOn(ms: number) {
    for (let t = 0; t < ms; t += 20 * S) {
      vi.advanceTimersByTime(20 * S);
      alive();
    }
  }

  /** The page's timers and messages stand still while the clock goes on, as in a computer that sleeps. */
  function sleep(ms: number) {
    vi.setSystemTime(Date.now() + ms);
  }

  beforeEach(() => {
    vi.useFakeTimers();
    vi.spyOn(Math, 'random').mockReturnValue(0.5);
    sockets = [];
    store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      socketFactory: (url) => {
        sockets.push(new FakeSocket(url));
        return socket();
      },
      reconnectDelay: () => 100,
    });
  });

  afterEach(() => {
    store.close();
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it('is replaced after 45 seconds and up to 5 more, and the waiting edit is sent again with its id', () => {
    join();
    goOn(200 * S);
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    const first = socket().sent.find((m) => m.type === 'op')!;
    vi.advanceTimersByTime(47 * S);
    expect(sockets).toHaveLength(1);
    vi.advanceTimersByTime(1 * S);
    expect(sockets).toHaveLength(2);
    expect(sockets[0].closed).toBe(true);
    expect(store.status).toBe('connecting');
    expect(socket().url).toContain('since=2');
    alive();
    ready();
    expect(store.status).toBe('ready');
    expect(socket().sent.filter((m) => m.type === 'op').map((m) => m.clientOpId)).toEqual([first.clientOpId]);
  });

  it('names the page with the same random id on every connection, and not with the one its edits are kept under', () => {
    join();
    vi.advanceTimersByTime(50 * S);
    const ids = sockets.map((s) => new URL(s.url).searchParams.get('page')!);
    expect(ids).toHaveLength(2);
    expect(ids[1]).toBe(ids[0]);
    expect(ids[0]).toMatch(/^[A-Za-z0-9-]{16,64}$/);
    expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain(ids[0]);
  });

  it('is not one whose answer takes longer than 45 seconds', () => {
    join();
    void store.edit('move_node', { name: 'Rain', x: 1, y: 2 });
    goOn(180 * S);
    expect(sockets).toHaveLength(1);
  });

  it('is one that sends nothing more while the network loads, and pieces are something', () => {
    store.connect();
    alive();
    for (let i = 0; i < 8; i++) {
      vi.advanceTimersByTime(40 * S);
      socket().onmessage?.({ data: '+{' });
    }
    expect(sockets).toHaveLength(1);
    vi.advanceTimersByTime(50 * S);
    expect(sockets).toHaveLength(2);
  });

  describe('with an older server', () => {
    it('counts nothing after a ready that promises no small messages, also when a piece comes', () => {
      store.connect();
      socket().push({ type: 'state', ...garden });
      ready({});
      const beliefs = JSON.stringify({ type: 'beliefs', networkId: 'n1', version: 2, posteriors: [] });
      socket().onmessage?.({ data: `+${beliefs.slice(0, 9)}` });
      socket().onmessage?.({ data: `.${beliefs.slice(9)}` });
      vi.advanceTimersByTime(3600 * S);
      expect(sockets).toHaveLength(1);
    });

    it('waits 90 seconds for the first message', () => {
      store.connect();
      vi.advanceTimersByTime(89 * S);
      expect(sockets).toHaveLength(1);
      vi.advanceTimersByTime(1 * S);
      expect(sockets).toHaveLength(2);
    });

    it('stops counting when the server went back to an older version while the page was open', () => {
      join();
      vi.advanceTimersByTime(50 * S);
      ready({});
      vi.advanceTimersByTime(3600 * S);
      expect(sockets).toHaveLength(2);
    });
  });

  describe('when the clock is late', () => {
    it('first lets the waiting messages in, and stays if there are any', () => {
      join();
      sleep(600 * S);
      vi.advanceTimersByTime(50 * S); // the timer comes, 10 minutes late
      expect(sockets).toHaveLength(1);
      alive();
      goOn(100 * S);
      expect(sockets).toHaveLength(1);
    });

    it('connects again 5 seconds later if there are none, however late that is', () => {
      join();
      sleep(600 * S);
      vi.advanceTimersByTime(48 * S);
      expect(sockets).toHaveLength(1);
      sleep(60 * S); // a tab in the background, whose timers come once a minute
      vi.advanceTimersByTime(5 * S);
      expect(sockets).toHaveLength(2);
    });

    it('looks at once when the page is shown again', () => {
      join();
      sleep(600 * S);
      document.dispatchEvent(new Event('visibilitychange'));
      vi.advanceTimersByTime(4 * S);
      expect(sockets).toHaveLength(1);
      vi.advanceTimersByTime(1 * S);
      expect(sockets).toHaveLength(2);
    });

    it('does nothing when it is shown again and messages came', () => {
      join();
      goOn(600 * S);
      document.dispatchEvent(new Event('visibilitychange'));
      vi.advanceTimersByTime(10 * S);
      expect(sockets).toHaveLength(1);
    });
  });

  describe('when the computer is online again', () => {
    const online = () => window.dispatchEvent(new Event('online'));

    it('connects at once, but not twice in 10 seconds, and offline does nothing', () => {
      join();
      window.dispatchEvent(new Event('offline'));
      expect(sockets).toHaveLength(1);
      online();
      expect(sockets).toHaveLength(2);
      alive();
      ready();
      vi.advanceTimersByTime(9 * S);
      online();
      expect(sockets).toHaveLength(2);
      vi.advanceTimersByTime(1 * S);
      online();
      expect(sockets).toHaveLength(3);
    });

    it('waits while a network loads, but not for a connection on which nothing came yet', () => {
      store.connect();
      online();
      expect(sockets).toHaveLength(2);
      vi.advanceTimersByTime(20 * S);
      alive();
      online();
      expect(sockets).toHaveLength(2);
    });

    it('does not wait for the next attempt after a lost connection, which then does not come as well', () => {
      join();
      socket().onclose?.({ code: 1006 });
      online();
      expect(sockets).toHaveLength(2);
      vi.advanceTimersByTime(1 * S);
      expect(sockets).toHaveLength(2);
    });
  });

  it('is left alone once the store is closed', () => {
    join();
    store.close();
    window.dispatchEvent(new Event('online'));
    document.dispatchEvent(new Event('visibilitychange'));
    vi.advanceTimersByTime(3600 * S);
    expect(sockets).toHaveLength(1);
  });
});
