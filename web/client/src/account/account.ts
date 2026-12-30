// The signed-in account (issue #1347, docs/design/web-login.md): the server's /api/account, what a sign-in came back
// with, and where to come back to.

/** The start page. Not homeUrl(), which is the current path: from /account that would lead back to /account. */
export const START_PAGE = '/';

export interface Provider {
  id: string;
  name: string;
}

/** A limit that signing in lifts (#1348), as the server names it in a refusal. */
export type GuestLimit = 'networks' | 'nodes' | 'compile' | 'import';

export interface SizeLimits {
  networks: number;
  nodes: number;
  compileCells: number;
  importBytes: number;
}

/** What a visitor may have as a guest, and what an account has here. */
export interface GuestAllowance {
  networksUsed: number;
  keptDays: number;
  limits: SizeLimits;
  signedInLimits: SizeLimits;
}

/** GET /api/account. A visitor who is not signed in gets `signedIn: false`, the providers and a guest's limits. */
export interface Account {
  signedIn: boolean;
  /** Tells one account from another, and nothing else (#3075). */
  id?: string;
  displayName?: string;
  /** The provider this browser signed in with. */
  provider?: string;
  identities?: { provider: string; linkedAt: string }[];
  /** Only for a visitor who is not signed in. */
  guest?: GuestAllowance;
  /** The providers this server has now, in the order to show them. */
  providers: Provider[];
}

/** A refusal of an account call: the HTTP status and the service's code. */
export class AccountError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    /** The network concerned, where one of several is (#3825). */
    readonly network?: string,
  ) {
    super(`${status} ${code}`);
    this.name = 'AccountError';
  }
}

/** One call of the editor's own account API; a refusal is an {@link AccountError}. */
export async function call(
  fetcher: typeof fetch,
  method: string,
  path: string,
  body?: unknown,
  headers: Record<string, string> = {},
): Promise<Response> {
  const response = await fetcher(path, {
    method,
    headers: { ...headers, Accept: 'application/json', ...(body === undefined ? {} : { 'Content-Type': 'application/json' }) },
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  if (!response.ok) {
    const refusal = (await response.json().catch(() => null)) as { code?: unknown; network?: unknown } | null;
    throw new AccountError(response.status, typeof refusal?.code === 'string' ? refusal.code : '', typeof refusal?.network === 'string' ? refusal.network : undefined);
  }
  return response;
}

export async function fetchAccount(fetcher: typeof fetch): Promise<Account> {
  return (await (await call(fetcher, 'GET', '/api/account')).json()) as Account;
}

export async function rename(fetcher: typeof fetch, displayName: string): Promise<void> {
  await call(fetcher, 'PATCH', '/api/account', { displayName });
}

export async function unlink(fetcher: typeof fetch, provider: string): Promise<void> {
  await call(fetcher, 'DELETE', `/api/account/identities/${encodeURIComponent(provider)}`);
}

export async function signOut(fetcher: typeof fetch): Promise<void> {
  await call(fetcher, 'POST', '/auth/logout');
}

export async function signOutEverywhere(fetcher: typeof fetch): Promise<void> {
  await call(fetcher, 'POST', '/api/account/sign-out-everywhere');
}

/** What goes with the account (#3824): its networks, the names of the shared ones (null if it has none), and whether some are deleted already. */
export interface Deletion {
  networks: number;
  shared: (string | null)[];
  deletedBefore: boolean;
  /** The networks that others can open, each with who could take it over (#3825). */
  handOver?: SharedNetwork[];
}

export interface SharedNetwork {
  id: string;
  name: string | null;
  /** Whoever may edit it; with nobody it can only be deleted. */
  editors: Editor[];
}

export interface Editor {
  id: string;
  name: string;
  providers: string[];
  joined: string;
}

/** What happens to the shared networks: who gets one, by its id, and which are deleted although somebody can edit them. */
export interface Choices {
  handOver: Record<string, string>;
  delete: string[];
}

/** *Download my data* (#3825): a ZIP with what the server keeps about the account and each of its networks. */
export async function fetchData(fetcher: typeof fetch): Promise<Blob> {
  return (await call(fetcher, 'GET', '/api/account/data')).blob();
}

export async function fetchDeletion(fetcher: typeof fetch): Promise<Deletion> {
  return (await (await call(fetcher, 'GET', '/api/account/deletion')).json()) as Deletion;
}

/** Deletes the account for good and signs it out everywhere. The server asks for a recent sign-in. */
export async function deleteAccount(fetcher: typeof fetch, choices?: Choices): Promise<void> {
  await call(fetcher, 'DELETE', '/api/account', choices);
}

/** The linked providers that still open the account: one the server no longer has does not (the server's own rule). */
export function waysIn(account: Account): string[] {
  return (account.identities ?? []).map((i) => i.provider).filter((id) => account.providers.some((p) => p.id === id));
}

const OUTCOMES = ['done', 'failed', 'error', 'busy', 'expired', 'linked', 'link-failed', 'link-error', 'link-taken', 'link-exists', 'sign-in-again'] as const;
export type OutcomeKind = (typeof OUTCOMES)[number];

/** What the browser came back with from a sign-in or from linking a provider. */
export interface Outcome {
  kind: OutcomeKind;
  provider: string | null;
}

/**
 * Reads the outcome from the page's query and returns the address without it, so a reload or a shared link does not
 * repeat it. Anyone can write such a link, so the outcome only picks a message; who is signed in comes from the server.
 */
export function readOutcome(url: string): { outcome: Outcome | null; url: string } {
  const at = new URL(url);
  const kind = OUTCOMES.find((o) => o === at.searchParams.get('signin')) ?? null;
  if (!at.searchParams.has('signin')) {
    return { outcome: null, url };
  }
  const provider = at.searchParams.get('provider');
  at.searchParams.delete('signin');
  at.searchParams.delete('provider');
  return { outcome: kind && { kind, provider }, url: at.toString() };
}

/**
 * This page as the server's return path: the path and the open network, the only parameter the server takes back. From a share
 * link that did not open it is the start page, since the way back would not have the link's token.
 */
export function returnTo(at: { pathname: string; search: string } = location): string {
  const network = new URLSearchParams(at.search).get('network');
  // a model's page that asks to open a copy asks again after the sign-in (#1339)
  const copy = at.pathname.startsWith('/g/') && new URLSearchParams(at.search).get('copy') === '1';
  return (at.pathname.startsWith('/n/') ? START_PAGE : at.pathname) + (copy ? '?copy=1' : network ? `?network=${encodeURIComponent(network)}` : '');
}
