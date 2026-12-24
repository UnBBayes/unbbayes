// Edits the server had not answered when the sign-in ended (issue #3075, docs/design/web-sign-in-ux.md §12): kept in this
// browser until the same account is back. They are kept per account, so that on a shared computer the next person neither
// sees them nor makes them.

import type { PendingOp } from './store';

const PREFIX = 'unbbayes.unsent.';
/** Edits nobody came back for are forgotten after this long. */
export const UNSENT_KEPT_MS = 30 * 24 * 3600 * 1000;

interface Kept {
  at: number;
  ops: PendingOp[];
}

const keyOf = (account: string, networkId: string) => `${PREFIX}${account}.${networkId}`;

function read(storage: Storage, key: string, now: number): PendingOp[] {
  try {
    const kept = JSON.parse(storage.getItem(key) ?? 'null') as Kept | null;
    return kept && now - kept.at < UNSENT_KEPT_MS && Array.isArray(kept.ops)
      ? kept.ops.filter((op) => typeof op?.clientOpId === 'string' && typeof op.action === 'string')
      : [];
  } catch {
    return [];
  }
}

/** The account's kept edits to the network, in the order they were made. */
export function unsentEdits(account: string, networkId: string, storage: Storage = localStorage, now = Date.now()): PendingOp[] {
  return read(storage, keyOf(account, networkId), now);
}

/** Keeps edits, after those another tab kept, and forgets everybody's old ones. */
export function keepUnsent(account: string, networkId: string, ops: PendingOp[], storage: Storage = localStorage, now = Date.now()): void {
  try {
    for (const key of Object.keys(storage).filter((k) => k.startsWith(PREFIX))) {
      if (read(storage, key, now).length === 0) {
        storage.removeItem(key);
      }
    }
    const before = unsentEdits(account, networkId, storage, now);
    const more = ops.filter((op) => !before.some((b) => b.clientOpId === op.clientOpId));
    storage.setItem(keyOf(account, networkId), JSON.stringify({ at: now, ops: [...before, ...more] } satisfies Kept));
  } catch {
    // storage off or full: they stay on this page only
  }
}

/** Forgets one kept edit, which the server has answered. */
export function forgetUnsent(account: string, networkId: string, clientOpId: string, storage: Storage = localStorage, now = Date.now()): void {
  try {
    const left = unsentEdits(account, networkId, storage, now).filter((op) => op.clientOpId !== clientOpId);
    if (left.length === 0) {
      storage.removeItem(keyOf(account, networkId));
    } else {
      storage.setItem(keyOf(account, networkId), JSON.stringify({ at: now, ops: left } satisfies Kept));
    }
  } catch {
    // storage off: nothing was kept
  }
}
