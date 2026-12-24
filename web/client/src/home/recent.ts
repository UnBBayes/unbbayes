// The networks this browser has opened, kept in local storage (#1332). A public server lists no one's
// networks but the gallery's (unbbayes.web.list-networks=gallery), because with no login a network
// is as private as its id; so the start page shows "my networks" from here, and the server's list.

const KEY = 'unbbayes.recent';
/** How many it keeps, besides those this browser has the key of. */
const LIMIT = 30;

/** A network this browser opened: its id, the name it had then, and when it was last opened. */
export interface RecentNetwork {
  id: string;
  name: string | null;
  /** ISO time of the last open. */
  openedAt: string;
  /** The account that opened somebody's private network by a link (#1349): the entry goes when that sign-in ends. */
  account?: string;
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

/**
 * Notes a network that the editor opened, by the rules of docs/design/web-sign-in-ux.md §6: on a shared computer the next
 * person must not find the names of private networks. While somebody is signed in, their own networks and those they joined
 * come from the server and leave this list; one that only a link opens (`link`) is noted for that account.
 */
export function noteOpened(id: string, name: string | null, account: string | null, how: 'own' | 'legacy' | 'link'): void {
  if (account === null || how === 'legacy') {
    rememberNetwork(id, name);
  } else if (how === 'link') {
    rememberNetwork(id, name, new Date(), account);
  } else {
    forgetNetwork(id);
  }
}

/** Drops what was noted for any account but this one; null when nobody is signed in. */
export function forgetOtherAccounts(account: string | null): void {
  const all = read();
  const left = all.filter((n) => n.account === undefined || n.account === account);
  if (left.length < all.length) {
    write(left);
  }
}

function write(networks: RecentNetwork[]): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(networks));
  } catch {
    // storage full or off: the start page just lists less
  }
}

/**
 * Whether this browser has the network's key. Then its entry must stay: only this browser knows the key, and without the
 * entry nothing offers to claim the network before it is deleted (#1349).
 */
function hasKey(id: string): boolean {
  try {
    return localStorage.getItem('unbbayes.owner.' + id) !== null;
  } catch {
    return false;
  }
}

/** The latest 30, and any older one that this browser has the key of. */
function trimmed(networks: RecentNetwork[]): RecentNetwork[] {
  let others = 0;
  return networks.filter((n) => hasKey(n.id) || ++others <= LIMIT);
}

/** Drops a network that did not open when it was tried, unless this browser has its key: then it can still be claimed. */
export function forgetUnopenable(id: string): void {
  if (!hasKey(id)) {
    forgetNetwork(id);
  }
}

/** Clears the list of networks that somebody's link opened here. The networks stay. */
export function clearOpened(): void {
  write(read().filter((n) => hasKey(n.id)));
}

/** Notes that a network was opened (or renamed), moving it to the front; see {@link trimmed} for how many are kept. */
export function rememberNetwork(id: string, name: string | null, now: Date = new Date(), account?: string): void {
  const rest = read().filter((n) => n.id !== id);
  write(trimmed([{ id, name, openedAt: now.toISOString(), ...(account === undefined ? {} : { account }) }, ...rest]));
}

/** Drops a network from the list (it was purged or can no longer be opened). */
export function forgetNetwork(id: string): void {
  write(read().filter((n) => n.id !== id));
}
