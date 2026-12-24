// Networks that somebody else shared by a link (issue #1349, docs/design/web-login.md §5, web-sign-in-ux.md §8): opening the
// link, and joining. A link is /n/<network id>#s=<token>; a browser never sends the part after #, so the page posts the token.
import { ServiceError, failure } from '../api';
import { AccountError, call } from './account';

/** Somebody else's network as `ready` describes it: what this browser may do, and whose it is. */
export interface Shared {
  role: string;
  /** True once this account has joined, false while only a link opens the network. */
  member: boolean;
  /** The owner's display name and the ids of the providers they sign in with; missing for somebody who is not signed in. */
  by?: string;
  byProviders?: string[];
}

/** The network a share link's address names, or null for any other page. */
export function linkedNetwork(path: string): string | null {
  const id = /^\/n\/([^/]+)\/?$/.exec(path)?.[1];
  try {
    return id ? decodeURIComponent(id) : null;
  } catch {
    return null;
  }
}

/** The token in a share link's address, or null if there is none. */
export function linkToken(hash: string): string | null {
  return new URLSearchParams(hash.replace(/^#/, '')).get('s') || null;
}

/** Lets this browser open the link's network, and returns its id. */
export async function redeemLink(token: string, fetcher: typeof fetch): Promise<string> {
  const response = await fetcher('/api/share-links/redeem', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ token }),
  });
  if (!response.ok) {
    throw await failure(response);
  }
  return ((await response.json()) as { networkId: string }).networkId;
}

/** Why a link did not open: it doesn't work, too many browsers have it open, a wait in seconds, or something that may pass. */
export type LinkProblem = 'broken' | 'full' | 'failed' | 'unreachable' | { wait: number };

export function linkProblem(error: unknown, signInOn: boolean): LinkProblem {
  if (!(error instanceof ServiceError)) {
    return 'unreachable';
  }
  if (error.status === 429) {
    return error.retryAfter ? { wait: error.retryAfter } : 'failed';
  }
  if (error.code === 'not_allowed' && signInOn) {
    return 'full';
  }
  // 400 too: a token that is not even well formed, or a server without accounts, which has no links
  return error.status === 404 || error.status === 400 ? 'broken' : 'failed';
}

/** Makes the signed-in person a member of a network they opened by a link. */
export async function joinNetwork(id: string, fetcher: typeof fetch): Promise<void> {
  await call(fetcher, 'POST', `/api/networks/${encodeURIComponent(id)}/members`);
}

/** Why joining failed: the link is over, the network has as many members as it can have, the sign-in ended, or it may pass. */
export function joinFailure(error: unknown): 'broken' | 'full' | 'signed-out' | 'failed' {
  if (error instanceof AccountError) {
    return error.status === 401 ? 'signed-out' : error.status === 404 ? 'broken' : error.code === 'not_allowed' ? 'full' : 'failed';
  }
  return 'failed';
}
