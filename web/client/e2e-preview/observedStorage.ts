// What a real browser ended up with on the hosted preview, in the shape agent-org's core/privacycheck.py reads as its
// `observed_storage` block (#2142): the privacy check compares it with the privacy inventory (docs/privacy-inventory-web.yaml).
// Every key is always present: an empty list or string is the claim "none", and a missing key means "not observed" and fails the check.

/** The block, in the shape privacycheck.py documents. */
export interface ObservedStorage {
  /** Set-Cookie header values of the real responses, per URL path (the page and the info call). */
  set_cookie: Record<string, string[]>;
  /** document.cookie as a script sees it (HttpOnly cookies are not in it). */
  document_cookie: string;
  /** Names of every cookie in the browser's jar after the flow. */
  cookies: string[];
  local_storage: string[];
  session_storage: string[];
  /** Every outside host (not the preview's own origin) the page requested. */
  hosts: string[];
  /** Not observed: a page writes files only through user downloads, which this flow does not trigger. */
  files: string[];
}

/** The paths whose Set-Cookie headers are recorded. */
export const COOKIE_PATHS = ['/', '/api/info'] as const;

/** An observation with every key present and nothing seen yet. */
export function emptyObserved(): ObservedStorage {
  return {
    set_cookie: Object.fromEntries(COOKIE_PATHS.map((p) => [p, [] as string[]])),
    document_cookie: '',
    cookies: [],
    local_storage: [],
    session_storage: [],
    hosts: [],
    files: [],
  };
}

/** The host of {@code url} when it is a web request to a different origin than {@code origin}; null otherwise. */
export function outsideHost(url: string, origin: string): string | null {
  let u: URL;
  try {
    u = new URL(url);
  } catch {
    return null;
  }
  if (u.protocol !== 'http:' && u.protocol !== 'https:') {
    return null;
  }
  return u.origin === origin ? null : u.host;
}

/** The names of keys that are missing or of the wrong type; empty when the block is complete and well formed. */
export function problems(block: unknown): string[] {
  const out: string[] = [];
  const o = (block ?? {}) as Record<string, unknown>;
  const lists = ['cookies', 'local_storage', 'session_storage', 'hosts', 'files'];
  for (const key of lists) {
    if (!Array.isArray(o[key]) || !(o[key] as unknown[]).every((x) => typeof x === 'string')) {
      out.push(key);
    }
  }
  if (typeof o.document_cookie !== 'string') {
    out.push('document_cookie');
  }
  const sc = o.set_cookie as Record<string, unknown> | undefined;
  if (!sc || typeof sc !== 'object') {
    out.push('set_cookie');
  } else {
    for (const path of COOKIE_PATHS) {
      if (!Array.isArray(sc[path])) {
        out.push(`set_cookie[${path}]`);
      }
    }
  }
  return out;
}
