// The networks this browser has opened, kept in local storage (#1332). A public server lists no one's
// networks but the gallery's (unbbayes.web.list-networks=gallery), because with no login a network
// is as private as its id; so the start page shows "my networks" from here, and the server's list.

const KEY = 'unbbayes.recent';
const LIMIT = 30;

/** A network this browser opened: its id, the name it had then, and when it was last opened. */
export interface RecentNetwork {
  id: string;
  name: string | null;
  /** ISO time of the last open. */
  openedAt: string;
}

function read(): RecentNetwork[] {
  try {
    const parsed: unknown = JSON.parse(localStorage.getItem(KEY) ?? '[]');
    return Array.isArray(parsed)
      ? parsed.filter((n): n is RecentNetwork => !!n && typeof n.id === 'string' && typeof n.openedAt === 'string')
      : [];
  } catch {
    return [];
  }
}

/** The networks opened here, the latest first. Empty when storage is off. */
export function recentNetworks(): RecentNetwork[] {
  return read();
}

/** Notes that a network was opened (or renamed), moving it to the front; at most 30 are kept. */
export function rememberNetwork(id: string, name: string | null, now: Date = new Date()): void {
  try {
    const rest = read().filter((n) => n.id !== id);
    localStorage.setItem(KEY, JSON.stringify([{ id, name, openedAt: now.toISOString() }, ...rest].slice(0, LIMIT)));
  } catch {
    // storage full or off: the start page just lists less
  }
}

/** Drops a network from the list (it was purged or can no longer be opened). */
export function forgetNetwork(id: string): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(read().filter((n) => n.id !== id)));
  } catch {
    // nothing to forget in
  }
}
