// The networks this browser made before somebody signed in, which their account can take over (issue #1348,
// docs/design/web-login.md §3 "Claiming", docs/design/web-sign-in-ux.md §5).
import { ownerToken } from '../api';
import { forgetNetwork, recentNetworks } from '../home/recent';
import { AccountError, call } from './account';

export interface Claimable {
  id: string;
  name: string | null;
  /** From before accounts: this browser has its owner token, and until it is claimed anybody with its link opens it. */
  openByLink: boolean;
  /** When it was last edited; null for one from before accounts, of which the server says only that it can be claimed. */
  lastChange: string | null;
  /** How many edits it has; null if not known. */
  version: number | null;
}

/** The most owner tokens the server takes in one question. This browser may keep more (home/recent.ts). */
const MOST_KEYS = 100;

/** What the signed-in account can claim: what this browser made as a guest, then what it holds an owner token for. */
export async function fetchClaimable(fetcher: typeof fetch): Promise<Claimable[]> {
  const mine = recentNetworks().filter((n) => ownerToken(n.id));
  type Offer = { guest: { id: string; name: string | null; version: number; lastChange: string }[]; owned: string[] };
  const ask = async (some: typeof mine) =>
    (await (await call(fetcher, 'POST', '/api/account/claimable', { owned: Object.fromEntries(some.map((n) => [n.id, ownerToken(n.id)])) })).json()) as Offer;
  const offer = await ask(mine.slice(0, MOST_KEYS));
  for (let i = MOST_KEYS; i < mine.length; i += MOST_KEYS) {
    offer.owned.push(...(await ask(mine.slice(i, i + MOST_KEYS))).owned);
  }
  return [
    ...offer.guest.map(({ id, name, version, lastChange }) => ({ id, name, version, lastChange, openByLink: false })),
    ...mine.filter((n) => offer.owned.includes(n.id)).map((n) => ({ id: n.id, name: n.name, version: null, lastChange: null, openByLink: true })),
  ];
}

/** Moves one network to the account. The guest cookie or the owner token shows whose it was. */
export async function claimNetwork(id: string, fetcher: typeof fetch): Promise<void> {
  const token = ownerToken(id);
  await call(fetcher, 'POST', `/api/networks/${encodeURIComponent(id)}/claim`, undefined, token ? { 'X-Owner-Token': token } : {});
  forgetNetwork(id); // the account's list has it from now on, and its name must not stay here after signing out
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

/**
 * Whether its box is ticked when the dialog opens (§5). Not that of a network from before accounts: keeping it closes a link
 * that others may be using. Nor that of an unnamed network with fewer than two edits after it was made: there is nothing in it.
 */
export function tickedAtFirst(network: Claimable, untitled: string[]): boolean {
  return !network.openByLink && ((network.version ?? 0) > 2 || !(network.name === null || untitled.includes(network.name)));
}
