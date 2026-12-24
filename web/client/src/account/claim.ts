// The networks this browser made before somebody signed in, which their account can take over (issue #1348,
// docs/design/web-login.md §3 "Claiming", docs/design/web-sign-in-ux.md §5).
import { ownerToken } from '../api';
import { recentNetworks } from '../home/recent';
import { AccountError, call } from './account';

export interface Claimable {
  id: string;
  name: string | null;
  /** When it was last edited; null for one from before accounts, which only its owner token tells apart. */
  lastChange: string | null;
  /** How many edits it has; null if not known. */
  version: number | null;
}

/** What the signed-in account can claim: what this browser made as a guest, then what it holds an owner token for. */
export async function fetchClaimable(fetcher: typeof fetch): Promise<Claimable[]> {
  const mine = recentNetworks().filter((n) => ownerToken(n.id));
  const owned = Object.fromEntries(mine.map((n) => [n.id, ownerToken(n.id)]));
  const offer = (await (await call(fetcher, 'POST', '/api/account/claimable', { owned })).json()) as {
    guest: { id: string; name: string | null; version: number; lastChange: string }[];
    owned: string[];
  };
  return [
    ...offer.guest.map(({ id, name, version, lastChange }) => ({ id, name, version, lastChange })),
    ...mine.filter((n) => offer.owned.includes(n.id)).map((n) => ({ id: n.id, name: n.name, version: null, lastChange: null })),
  ];
}

/** Moves one network to the account. The guest cookie or the owner token shows whose it was. */
export async function claimNetwork(id: string, fetcher: typeof fetch): Promise<void> {
  const token = ownerToken(id);
  await call(fetcher, 'POST', `/api/networks/${encodeURIComponent(id)}/claim`, undefined, token ? { 'X-Owner-Token': token } : {});
  try {
    localStorage.removeItem('unbbayes.owner.' + id); // it opens nothing any more
  } catch {
    // storage off: there was none
  }
}

/** Why a claim failed, for the message: the network is out of reach for good, or trying again may work. */
export function claimFailure(error: unknown): 'gone' | 'signed-out' | 'failed' {
  if (error instanceof AccountError) {
    return error.status === 401 ? 'signed-out' : error.status === 404 || error.status === 410 || error.status === 403 ? 'gone' : 'failed';
  }
  return 'failed';
}

/** Whether there is anything in it to keep: an unnamed network with fewer than two edits after it was made has not (§5). */
export function worthKeeping(network: Claimable, untitled: string[]): boolean {
  return network.version === null || network.version > 2 || !(network.name === null || untitled.includes(network.name));
}
