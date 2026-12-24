// Edits the server had not answered when the sign-in ended (issue #3075, docs/design/web-sign-in-ux.md §12): kept in this
// browser until the same account is back. They are kept per account, so that on a shared computer the next person neither
// sees them nor makes them.

import type { Touched } from './kept';
import type { PendingOp } from './store';

const PREFIX = 'unbbayes.unsent.';
/** Edits nobody came back for are forgotten after this long. */
export const UNSENT_KEPT_MS = 30 * 24 * 3600 * 1000;

/** An edit, and what it touched as it looked before and after it (#3376): without that it is not made any more. */
export interface UnsentEdit extends PendingOp {
  touched?: Touched;
}

/** An edit and when it was kept, so that a later one does not make an older one stay longer. */
interface Kept {
  at: number;
  op: UnsentEdit;
}

const keyOf = (account: string, networkId: string) => `${PREFIX}${account}.${networkId}`;

/** What is stored under the key and not too old. */
function read(storage: Storage, key: string, now: number): Kept[] {
  try {
    const kept: unknown = JSON.parse(storage.getItem(key) ?? '[]');
    return Array.isArray(kept)
      ? (kept as Kept[]).filter((k) => now - k?.at < UNSENT_KEPT_MS && typeof k.op?.clientOpId === 'string' && typeof k.op.action === 'string')
      : [];
  } catch {
    return [];
  }
}

function write(storage: Storage, key: string, kept: Kept[]): void {
  if (kept.length === 0) {
    storage.removeItem(key);
  } else {
    storage.setItem(key, JSON.stringify(kept));
  }
}

/** The account's kept edits to the network, in the order they were made. */
export function unsentEdits(account: string, networkId: string, storage: Storage = localStorage, now = Date.now()): UnsentEdit[] {
  return read(storage, keyOf(account, networkId), now).map((k) => k.op);
}

/** Keeps edits, after those another tab kept. False if the browser does not store them. */
export function keepUnsent(account: string, networkId: string, ops: UnsentEdit[], storage: Storage = localStorage, now = Date.now()): boolean {
  const key = keyOf(account, networkId);
  try {
    const before = read(storage, key, now);
    const more = ops.filter((op) => !before.some((b) => b.op.clientOpId === op.clientOpId));
    write(storage, key, [...before, ...more.map((op) => ({ at: now, op }))]);
    return true;
  } catch {
    // storage off or full: they stay on this page only
    return false;
  }
}

/** Forgets one kept edit, which the server has answered. */
export function forgetUnsent(account: string, networkId: string, clientOpId: string, storage: Storage = localStorage, now = Date.now()): void {
  const key = keyOf(account, networkId);
  try {
    write(storage, key, read(storage, key, now).filter((k) => k.op.clientOpId !== clientOpId));
  } catch {
    // storage off: nothing was kept
  }
}

/** Forgets everything kept for an account that was deleted (#3824). */
export function forgetAccount(account: string, storage: Storage = localStorage): void {
  try {
    Object.keys(storage).filter((k) => k.startsWith(`${PREFIX}${account}.`)).forEach((key) => storage.removeItem(key));
  } catch {
    // storage off: nothing was kept
  }
}

/** Deletes everybody's edits that are too old. The page does it whenever it starts, whoever is signed in. */
export function forgetExpired(storage: Storage = localStorage, now = Date.now()): void {
  try {
    Object.keys(storage).filter((k) => k.startsWith(PREFIX)).forEach((key) => write(storage, key, read(storage, key, now)));
  } catch {
    // storage off: nothing was kept
  }
}
