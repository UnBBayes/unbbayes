// CSRF for a server with sign-in on (login ADR docs/design/web-login.md §2, #1351). The server hands out a token in
// the `__Host-XSRF-TOKEN` cookie (readable by script on purpose) and refuses a state change that a session cookie
// authenticates unless the same token comes back in the `X-XSRF-TOKEN` header. A page of another site cannot read
// the cookie, so it cannot send the header. With sign-in off the server sets no such cookie and this does nothing.

const COOKIE = '__Host-XSRF-TOKEN';
const HEADER = 'X-XSRF-TOKEN';
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);

/** The CSRF token the server last set, or null if there is none (sign-in off, or no response seen yet). */
export function csrfToken(cookies: string = document.cookie): string | null {
  for (const part of cookies.split(';')) {
    const [name, ...value] = part.trim().split('=');
    if (name === COOKIE) {
      try {
        return decodeURIComponent(value.join('='));
      } catch {
        return value.join('=');
      }
    }
  }
  return null;
}

/** True if `url` is this page's own origin (a relative URL is): the token must never go to another site. */
function sameOrigin(url: string, origin: string): boolean {
  try {
    return new URL(url, origin).origin === origin;
  } catch {
    return false;
  }
}

/**
 * Adds `X-XSRF-TOKEN` to a same-origin state-changing request when the server has set a token and the caller did not
 * send the header itself. Returns the (possibly new) init to pass to fetch.
 */
export function withCsrf(input: RequestInfo | URL, init: RequestInit | undefined, token: string | null, origin: string): RequestInit | undefined {
  const method = (init?.method ?? (input instanceof Request ? input.method : 'GET')).toUpperCase();
  if (token === null || SAFE_METHODS.has(method)) {
    return init;
  }
  const url = input instanceof Request ? input.url : String(input);
  if (!sameOrigin(url, origin)) {
    return init;
  }
  const headers = new Headers(init?.headers ?? (input instanceof Request ? input.headers : undefined));
  if (!headers.has(HEADER)) {
    headers.set(HEADER, token);
  }
  return { ...init, headers };
}

/** Wraps `window.fetch` once, so every call of the editor sends the token without each one knowing about it. */
export function installCsrf(target: { fetch: typeof fetch; location: { origin: string } } = window): void {
  const original = target.fetch.bind(target);
  target.fetch = (input, init) => original(input, withCsrf(input, init, csrfToken(), target.location.origin));
}
