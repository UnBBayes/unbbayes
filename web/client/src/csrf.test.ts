import { describe, expect, it, vi } from 'vitest';
import { csrfToken, installCsrf, withCsrf } from './csrf';

const ORIGIN = 'https://web.example';

describe('csrfToken', () => {
  it('reads the __Host-XSRF-TOKEN cookie among others, decoded', () => {
    expect(csrfToken('a=1; __Host-XSRF-TOKEN=abc%2Bdef; b=2')).toBe('abc+def');
  });

  it('is null when the server set none (sign-in off)', () => {
    expect(csrfToken('a=1; b=2')).toBeNull();
    expect(csrfToken('')).toBeNull();
  });
});

describe('withCsrf', () => {
  it('adds the header to a same-origin state change', () => {
    for (const method of ['POST', 'PUT', 'PATCH', 'DELETE']) {
      const init = withCsrf('/api/networks', { method }, 'tok', ORIGIN)!;
      expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBe('tok');
    }
  });

  it('keeps the headers the caller set', () => {
    const init = withCsrf('/api/networks', { method: 'POST', headers: { Accept: 'application/json' } }, 'tok', ORIGIN)!;
    expect(new Headers(init.headers).get('Accept')).toBe('application/json');
  });

  it('leaves reads alone', () => {
    expect(withCsrf('/api/networks', undefined, 'tok', ORIGIN)).toBeUndefined();
    expect(withCsrf('/api/networks', { method: 'GET' }, 'tok', ORIGIN)).toEqual({ method: 'GET' });
  });

  it('does nothing without a token (sign-in off)', () => {
    const init = { method: 'POST' };
    expect(withCsrf('/api/networks', init, null, ORIGIN)).toBe(init);
  });

  it('never sends the token to another site', () => {
    const init = { method: 'POST' };
    expect(withCsrf('https://other.example/count', init, 'tok', ORIGIN)).toBe(init);
    expect(withCsrf(`${ORIGIN}/api/networks`, init, 'tok', ORIGIN)).not.toBe(init);
  });

  it('does not overwrite a header the caller sent', () => {
    const init = withCsrf('/api/networks', { method: 'POST', headers: { 'X-XSRF-TOKEN': 'mine' } }, 'tok', ORIGIN)!;
    expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBe('mine');
  });
});

describe('installCsrf', () => {
  it('wraps fetch so a POST carries the cookie’s token', async () => {
    const calls: RequestInit[] = [];
    const target = {
      fetch: vi.fn(async (_input: RequestInfo | URL, init?: RequestInit) => {
        calls.push(init ?? {});
        return new Response('{}');
      }) as unknown as typeof fetch,
      location: { origin: ORIGIN },
    };
    // only a server can set a __Host- cookie, and only over https, so the test's page is given one to read
    const cookie = vi.spyOn(document, 'cookie', 'get').mockReturnValue('__Host-XSRF-TOKEN=tok9');
    installCsrf(target);
    await target.fetch('/api/networks', { method: 'POST' });
    expect(new Headers(calls[0].headers).get('X-XSRF-TOKEN')).toBe('tok9');
    cookie.mockRestore();
  });
});
