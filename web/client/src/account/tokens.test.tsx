import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import type { Account } from './account';
import { AccountProvider } from './AccountProvider';
import type { ApiToken } from './tokens';

const TEXT = `ubb_pat_abcdefghijkl_${'s'.repeat(43)}`;
const ANA: Account = { signedIn: true, displayName: 'Ana', provider: 'google', identities: [], providers: [{ id: 'google', name: 'Google' }] };
const LAPTOP: ApiToken = {
  id: 'abcdefghijkl',
  name: 'Laptop',
  scopes: ['read', 'write'],
  createdAt: '2026-12-20T12:00:00Z',
  lastUsedAt: null,
  expiresAt: '2999-03-20T12:00:00Z',
};

/** A server that keeps the tokens; `refuse` answers the next change instead of doing it. */
function open(tokens: ApiToken[], account: Account = ANA, locale: Locale = 'en') {
  const state = { tokens, refuse: null as Response | null, sent: [] as unknown[] };
  const fetcher = (async (path: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET';
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true });
    }
    if (path === '/api/account') {
      return Response.json(account);
    }
    if (path === '/api/account/claimable') {
      return Response.json({ guest: [], owned: [] }); // nothing from before the sign-in (#1348)
    }
    if (method === 'GET') {
      return Response.json(state.tokens);
    }
    state.sent.push(init?.body ? JSON.parse(init.body as string) : `${method} ${path}`);
    if (state.refuse) {
      return state.refuse;
    }
    if (method === 'DELETE') {
      state.tokens = state.tokens.filter((t) => !path.endsWith(`/${t.id}`));
      return new Response(null, { status: 204 });
    }
    const made = { ...LAPTOP, ...(JSON.parse(init!.body as string) as object) };
    state.tokens = [made, ...state.tokens];
    return Response.json({ ...made, token: TEXT }, { status: 201 });
  }) as typeof fetch;
  const messages = messagesFor(locale);
  const { container } = render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <App messages={messages} fetcher={fetcher} path="/account/tokens" />
    </AccountProvider>,
  );
  return { state, container };
}

const create = () => fireEvent.click(screen.getByRole('button', { name: 'Create token' }));
const name = (text: string) => fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), { target: { value: text } });

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('the API tokens page', () => {
  it('makes a token that only reads, for 90 days, unless told otherwise, and shows it once', async () => {
    const writeText = vi.fn(() => Promise.resolve());
    vi.stubGlobal('navigator', { ...navigator, clipboard: { writeText } });
    const { state, container } = open([]);
    await screen.findByText('No tokens. Create one to use UnBBayes from Python or scripts.');
    name(' Laptop ');
    create();
    const shown = await screen.findByRole<HTMLInputElement>('textbox', { name: 'Token Laptop' });
    expect(state.sent).toEqual([{ name: 'Laptop', scopes: ['read'], expiresInDays: 90 }]);
    expect(shown.value).toBe(TEXT);
    expect(shown).toBe(document.activeElement);
    const heading = screen.getByRole('heading', { name: "Copy your token now. You won't see it again." });
    expect(shown.getAttribute('aria-describedby')).toBe(heading.id);
    fireEvent.click(screen.getByRole('button', { name: 'Copy' }));
    await screen.findByText('Copied.');
    expect(writeText).toHaveBeenCalledWith(TEXT);
    // it is in the list too, without its text; after Done the text is nowhere
    expect(await screen.findByRole('button', { name: 'Revoke Laptop' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Done' }));
    expect(container.innerHTML).not.toContain(TEXT);
    expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain(TEXT);
  });

  it('says so when the browser does not copy', async () => {
    vi.stubGlobal('navigator', { ...navigator, clipboard: { writeText: () => Promise.reject(new Error('no')) } });
    open([]);
    await screen.findByText(/^No tokens/);
    name('x');
    create();
    fireEvent.click(await screen.findByRole('button', { name: 'Copy' }));
    await screen.findByText(/didn't allow copying/);
  });

  it('includes reading in writing, and takes another end', async () => {
    const { state } = open([]);
    await screen.findByText(/^No tokens/);
    name('CI');
    fireEvent.click(screen.getByRole('checkbox', { name: /^write/ }));
    const read = screen.getByRole<HTMLInputElement>('checkbox', { name: /^read/ });
    expect([read.checked, read.disabled]).toEqual([true, true]);
    fireEvent.change(screen.getByRole('combobox', { name: 'Expires after' }), { target: { value: '365' } });
    create();
    await waitFor(() => expect(state.sent).toEqual([{ name: 'CI', scopes: ['read', 'write'], expiresInDays: 365 }]));
  });

  it('asks for a name and for something to allow before it asks the server', async () => {
    const { state } = open([]);
    await screen.findByText(/^No tokens/);
    create();
    await screen.findByText(/^Use 1 to 40 characters/);
    name('x');
    fireEvent.click(screen.getByRole('checkbox', { name: /^read/ }));
    create();
    await screen.findByText('Choose what the token can do.');
    expect(state.sent).toEqual([]);
    fireEvent.click(screen.getByRole('checkbox', { name: /^read/ }));
    state.refuse = Response.json({ code: 'too_many_tokens', message: 'no' }, { status: 409 });
    create();
    await screen.findByText(/^You have 20 tokens that work/);
  });

  it('lists each token with its scopes, use and end, and revokes one', async () => {
    const old = { ...LAPTOP, id: 'old', name: 'Old', scopes: ['read' as const], lastUsedAt: '2026-01-10T12:00:00Z', expiresAt: '2026-02-01T12:00:00Z' };
    const { state } = open([LAPTOP, old]);
    const [laptop, expired] = await screen.findAllByRole('listitem');
    expect(within(laptop!).getByText('write')).toBeTruthy();
    expect(laptop!.textContent).toContain('Last used: never');
    expect(laptop!.textContent).toMatch(/Expires .*2999/);
    expect(expired!.textContent).toMatch(/Last used .*2026/);
    expect(expired!.textContent).toContain('it no longer works');
    fireEvent.click(screen.getByRole('button', { name: 'Revoke Laptop' }));
    await screen.findByText('Laptop no longer works.');
    await waitFor(() => expect(screen.getAllByRole('listitem')).toHaveLength(1));
    expect(state.sent).toEqual(['DELETE /api/account/tokens/abcdefghijkl']);
  });

  it('asks a visitor to sign in, in Portuguese too', async () => {
    open([], { signedIn: false, providers: ANA.providers }, 'pt');
    await screen.findByText('Entre para usar tokens de API.');
    expect(screen.queryByRole('button', { name: 'Criar token' })).toBeNull();
  });
});
