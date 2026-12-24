// Personal access tokens (issue #1352, docs/design/web-login.md §6): the signed-in person's calls to /api/account/tokens.

import { call } from './account';

/** The page's address; the account menu links to it. */
export const TOKENS_PAGE = '/account/tokens';

const PATH = '/api/account/tokens';

/** What a token allows. The server knows `mcp` too; the page offers it when /mcp takes such a token. */
export type Scope = 'read' | 'write' | 'mcp';

export interface ApiToken {
  id: string;
  name: string;
  scopes: Scope[];
  createdAt: string;
  /** To the hour; null if it was never used. */
  lastUsedAt: string | null;
  expiresAt: string;
}

/** A token just made: only this answer has its text. */
export interface NewApiToken extends ApiToken {
  token: string;
}

/** How long a token can last, in days, as the page offers it. */
export const LIFETIMES = [30, 90, 365] as const;
export type Lifetime = (typeof LIFETIMES)[number];

export async function listTokens(fetcher: typeof fetch): Promise<ApiToken[]> {
  return (await (await call(fetcher, 'GET', PATH)).json()) as ApiToken[];
}

export async function createToken(fetcher: typeof fetch, name: string, scopes: Scope[], expiresInDays: Lifetime): Promise<NewApiToken> {
  return (await (await call(fetcher, 'POST', PATH, { name, scopes, expiresInDays })).json()) as NewApiToken;
}

export async function revokeToken(fetcher: typeof fetch, id: string): Promise<void> {
  await call(fetcher, 'DELETE', `${PATH}/${encodeURIComponent(id)}`);
}
