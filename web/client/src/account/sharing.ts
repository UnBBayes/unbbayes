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

/** What a link or a member may do. */
export type Role = 'viewer' | 'editor';

export interface ShareLink {
  id: string;
  role: Role;
  createdAt: string;
  /** Missing for one that works until it is revoked. */
  expiresAt?: string;
}

/** A link just made: the only time its token is known. */
export interface NewShareLink extends ShareLink {
  token: string;
}

export interface Member {
  id: string;
  displayName: string;
  /** The ids of the providers they sign in with. */
  providers: string[];
  role: Role;
  addedAt: string;
}

const of = (id: string, what: string) => `/api/networks/${encodeURIComponent(id)}/${what}`;

/** The links that work now, the oldest first. Only the network's owner may ask, as for all that follows. */
export async function listLinks(id: string, fetcher: typeof fetch): Promise<ShareLink[]> {
  return (await (await call(fetcher, 'GET', of(id, 'share-links'))).json()) as ShareLink[];
}

export async function makeLink(id: string, role: Role, end: Date | null, fetcher: typeof fetch): Promise<NewShareLink> {
  return (await (await call(fetcher, 'POST', of(id, 'share-links'), { role, ...(end ? { expiresAt: end.toISOString() } : {}) })).json()) as NewShareLink;
}

/** Does `run`, content if what it takes away is gone already: another tab was faster. */
async function gone(code: string, run: Promise<unknown>): Promise<void> {
  await run.catch((error: unknown) => {
    if (!(error instanceof AccountError && error.code === code)) {
      throw error;
    }
  });
}

export async function revokeLink(id: string, link: string, fetcher: typeof fetch): Promise<void> {
  await gone('unknown_link', call(fetcher, 'DELETE', of(id, `share-links/${encodeURIComponent(link)}`)));
}

/** The people who joined, the first at the top. */
export async function listMembers(id: string, fetcher: typeof fetch): Promise<Member[]> {
  return (await (await call(fetcher, 'GET', of(id, 'members'))).json()) as Member[];
}

export async function changeRole(id: string, member: string, role: Role, fetcher: typeof fetch): Promise<Member> {
  return (await (await call(fetcher, 'PATCH', of(id, `members/${encodeURIComponent(member)}`), { role })).json()) as Member;
}

export async function removeMember(id: string, member: string, fetcher: typeof fetch): Promise<void> {
  await gone('unknown_member', call(fetcher, 'DELETE', of(id, `members/${encodeURIComponent(member)}`)));
}

/** Class mode (#3888): with `onlyOwner`, nobody but the owner may edit the network, whatever a link or a role says. */
export async function switchEditing(id: string, onlyOwner: boolean, fetcher: typeof fetch): Promise<void> {
  await call(fetcher, 'PUT', of(id, 'editing'), { onlyOwner });
}

/** Whether a link still opens the network. */
export const works = (link: ShareLink, now = Date.now()) => !link.expiresAt || Date.parse(link.expiresAt) > now;

/** Whether somebody besides the owner may edit, by a link or a role. */
export const someoneEdits = (links: ShareLink[], members: Member[]) => [...links.filter((l) => works(l)), ...members].some((who) => who.role === 'editor');

/** Whether somebody besides the owner may edit once editing is on; yes if the server doesn't say, as then nothing is claimed about it. */
export async function someoneCanEdit(id: string, fetcher: typeof fetch): Promise<boolean> {
  try {
    return someoneEdits(...(await Promise.all([listLinks(id, fetcher), listMembers(id, fetcher)])));
  } catch {
    return true;
  }
}

/** The address of a share link. The token is after the #, which a browser sends to no server. */
export function linkAddress(id: string, token: string, origin: string = location.origin): string {
  return `${origin}/n/${encodeURIComponent(id)}#s=${token}`;
}

/** How many days a link can last, besides never ending and a date of the person's choice. */
export const LINK_DAYS = [7, 30, 90] as const;
export type LinkEnd = 'never' | 'pick' | (typeof LINK_DAYS)[number];

/** When a new link ends: null for never, undefined if no day still to come was picked. A picked day is included. */
export function linkEnd(ends: LinkEnd, day: string, now: Date = new Date()): Date | null | undefined {
  if (ends === 'never') {
    return null;
  }
  if (ends !== 'pick') {
    return new Date(now.getTime() + ends * 24 * 60 * 60 * 1000);
  }
  const end = new Date(`${day}T23:59:59`); // no zone: the person's own
  return end > now ? end : undefined;
}

/** Copies a text, and answers whether the browser let it. */
export async function copyText(text: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    return false;
  }
}

/** A day written out, in the page's language. */
export const longDay = (at: string) => new Date(at).toLocaleDateString(document.documentElement.lang || undefined, { dateStyle: 'long' });
