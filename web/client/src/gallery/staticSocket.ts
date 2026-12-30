// The "connection" of a model's page (#1339): a model never changes, so the editor's store is told once what the model is
// and never asks a server again. It says that the person may only view, and answers the one read that the editor makes.
import type { SocketLike } from '../protocol/store';
import type { Model } from './model';

export function staticSocket(first: Model): SocketLike & { update(model: Model): void } {
  let model = first;
  const { doc } = first;
  const socket: SocketLike & { update(model: Model): void } = {
    // the same model read again, for the beliefs that could not be loaded the first time
    update(next) {
      model = next;
      say({ type: 'beliefs', networkId: doc.networkId, version: doc.version, ...model.beliefs });
    },
    send(data) {
      const sent = JSON.parse(data) as { type: string; action?: string; clientOpId?: string };
      if (sent.type !== 'op') {
        return;
      }
      const answered = sent.action === 'expected_utilities' && model.utilities;
      say({
        type: answered ? 'accepted' : 'rejected',
        networkId: doc.networkId,
        version: doc.version,
        clientOpId: sent.clientOpId,
        logged: false,
        duplicate: false,
        ...(answered ? { result: answered } : { error: { code: 'forbidden_role', message: 'A gallery model is for looking only.', hint: null } }),
      });
    },
    close() {},
    onopen: null,
    onmessage: null,
    onclose: null,
  };
  function say(message: Record<string, unknown>) {
    queueMicrotask(() => socket.onmessage?.({ data: JSON.stringify(message) }));
  }
  // the store sets onmessage right after it has the socket; these arrive after that
  say({ type: 'state', ...doc });
  say({ type: 'ready', networkId: doc.networkId, version: doc.version, shared: { role: 'viewer', member: false } });
  say({ type: 'beliefs', networkId: doc.networkId, version: doc.version, ...model.beliefs });
  return socket;
}
