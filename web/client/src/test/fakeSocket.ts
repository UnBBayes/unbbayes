// A WebSocket stand-in for component tests: records what the client sends and lets the test
// push server messages (wrapped in act, so React updates before the test looks).

import { act } from '@testing-library/react';

import { NetworkStore, type SocketLike } from '../protocol/store';
import type { NetworkDoc } from '../protocol/types';

export class FakeSocket implements SocketLike {
  sent: Record<string, unknown>[] = [];
  onopen: ((event: unknown) => void) | null = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: ((event: { code: number; reason?: string }) => void) | null = null;

  send(data: string) {
    this.sent.push(JSON.parse(data));
  }

  close() {}

  push(message: Record<string, unknown>) {
    act(() => this.onmessage?.({ data: JSON.stringify(message) }));
  }

  ops() {
    return this.sent.filter((m) => m.type === 'op');
  }

  /** The service's answer to one of this client's ops. */
  answer(type: 'accepted' | 'rejected', op: Record<string, unknown>, version: number, extra: Record<string, unknown> = {}) {
    this.push({ type, networkId: 'n1', version, clientOpId: op.clientOpId, logged: type === 'accepted', duplicate: false, ...extra });
  }
}

/** A connected store and its socket; call join() to send the state. */
export function connectedStore(): { store: NetworkStore; socket: () => FakeSocket; join: (doc: NetworkDoc) => void } {
  let socket: FakeSocket | null = null;
  let ids = 0;
  const store = new NetworkStore({
    networkId: 'n1',
    author: 'ana',
    url: () => 'ws://test',
    socketFactory: () => (socket = new FakeSocket()),
    newId: () => `id${++ids}`,
  });
  store.connect();
  return {
    store,
    socket: () => socket!,
    join: (doc) => {
      socket!.push({ type: 'state', ...doc });
      socket!.push({ type: 'ready', networkId: doc.networkId, version: doc.version });
    },
  };
}
