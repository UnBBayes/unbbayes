import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import { UNSENT_KEPT_MS } from '../protocol/unsent';
import { keepAs } from '../test/unsent';
import { TopBar } from '../shell/Shell';
import { readOutcome, returnTo, waysIn, type Account, type Outcome } from './account';
import { AccountControl, initials, shortName } from './AccountControl';
import { AccountPage } from './AccountPage';
import { AccountProvider, NOTICE_MS } from './AccountProvider';

const PROVIDERS = [
  { id: 'google', name: 'Google' },
  { id: 'github', name: 'GitHub' },
];
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const ANA: Account = {
  signedIn: true,
  displayName: 'Ana Souza',
  provider: 'google',
  identities: [{ provider: 'google', linkedAt: '2026-12-20T10:00:00Z' }],
  providers: PROVIDERS,
};
const BOTH: Account = { ...ANA, identities: [...ANA.identities!, { provider: 'github', linkedAt: '2026-12-21T10:00:00Z' }] };

/** A server with sign-in on. `account` can be changed during a test; `answer` is for every other call. */
function server(account: Account, answer: (method: string, path: string, body: string | undefined) => Response = () => new Response(null, { status: 204 })) {
  const state = { account, calls: [] as string[] };
  const fetcher = (async (path: string, init?: RequestInit) => {
    if (path === '/api/info') {
      return Response.json({ service: 'unbbayes-web-server', actions: ['query'], staticBuffersOff: true, signIn: true });
    }
    if (path === '/api/account' && (init?.method ?? 'GET') === 'GET') {
      return Response.json(state.account);
    }
    if (path.startsWith('/api/networks')) {
      return Response.json([]);
    }
    if (path === '/api/account/claimable') {
      return Response.json({ guest: [], owned: [] });
    }
    state.calls.push(`${init?.method} ${path} ${init?.body ?? ''}`.trim());
    return answer(init?.method ?? 'GET', path, init?.body as string | undefined);
  }) as typeof fetch;
  return { state, fetcher };
}

function bar(fetcher: typeof fetch, outcome: Outcome | null = null, locale: Locale = 'en') {
  const messages = messagesFor(locale);
  return render(
    <AccountProvider messages={messages} fetcher={fetcher} outcome={outcome}>
      <TopBar messages={messages} title="Asia" />
    </AccountProvider>,
  );
}

function page(fetcher: typeof fetch, leave = vi.fn(), locale: Locale = 'en') {
  const messages = messagesFor(locale);
  render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <AccountPage messages={messages} fetcher={fetcher} leave={leave} />
    </AccountProvider>,
  );
  return leave;
}

const refusal = (status: number, code: string) => () => Response.json({ code, message: 'no' }, { status });

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('what the address says after a sign-in', () => {
  it('is read once and taken out, keeping the network', () => {
    expect(readOutcome('https://w.test/?network=abc&signin=done&provider=google')).toEqual({
      outcome: { kind: 'done', provider: 'google' },
      url: 'https://w.test/?network=abc',
    });
    expect(readOutcome('https://w.test/?signin=%3Cscript%3E')).toEqual({ outcome: null, url: 'https://w.test/' });
    expect(readOutcome('https://w.test/?provider=x')).toEqual({ outcome: null, url: 'https://w.test/?provider=x' });
  });

  it('comes back to the path and the network only', () => {
    expect(returnTo({ pathname: '/', search: '?network=abc&x=1' })).toBe('/?network=abc');
    expect(returnTo({ pathname: '/account', search: '' })).toBe('/account');
    // a model's page that asks to open a copy asks again after the sign-in; nowhere else is it kept (#1339)
    expect(returnTo({ pathname: '/g/asia@1', search: '?copy=1&x=2' })).toBe('/g/asia@1?copy=1');
    expect(returnTo({ pathname: '/g/asia@1', search: '?copy=2' })).toBe('/g/asia@1');
    expect(returnTo({ pathname: '/', search: '?copy=1' })).toBe('/');
  });
});

describe('with sign-in off', () => {
  it('shows nothing of it and asks the server for no account', async () => {
    const asked: string[] = [];
    const fetcher = (async (path: string) => {
      asked.push(path);
      return Response.json({ service: 'unbbayes-web-server', actions: [], staticBuffersOff: true });
    }) as typeof fetch;
    const { container } = bar(fetcher, { kind: 'failed', provider: 'google' });
    const before = container.innerHTML;
    await act(async () => undefined);
    expect(asked).toEqual(['/api/info']);
    expect(container.innerHTML).toBe(before);
    expect(container.querySelector('.sign-in-open, .account-chip, .ub-toast, [role="dialog"]')).toBeNull();
  });

  it('answers /account with the start page', async () => {
    const fetcher = (async (path: string) =>
      Response.json(path === '/api/info' ? { service: 's', actions: [], staticBuffersOff: true } : [])) as typeof fetch;
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <App messages={messagesFor('en')} fetcher={fetcher} path="/account" />
      </AccountProvider>,
    );
    expect(await screen.findByRole('heading', { name: 'Bayesian networks, in the browser' })).toBeTruthy();
  });
});

describe('the sign-in dialog', () => {
  it('offers the providers in order as forms, and says what is kept', async () => {
    bar(server(GUEST).fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Sign in' }));
    const dialog = screen.getByRole('dialog', { name: 'Sign in to UnBBayes' });
    const buttons = within(dialog).getAllByRole('button', { name: /^Continue with/ });
    expect(buttons.map((b) => b.textContent)).toEqual(['Continue with Google', 'Continue with GitHub']);
    expect(document.activeElement).toBe(buttons[0]);
    const form = buttons[0]!.closest('form')!;
    expect([form.getAttribute('method'), form.getAttribute('action')]).toEqual(['post', '/auth/login/google']);
    expect(within(dialog).getByText(/No e‑mail, no password/)).toBeTruthy();
    const privacy = within(dialog).getByRole('link', { name: /Privacy notice/ });
    expect(privacy.getAttribute('href')).toBe(messagesFor('en').privacyUrl);
    expect(privacy.getAttribute('target')).toBe('_blank');
  });

  it('sends the token the server set last, then waits with every button off', async () => {
    bar(server(GUEST).fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Sign in' }));
    // jsdom refuses a script-set __Host- cookie
    const cookies = vi.spyOn(document, 'cookie', 'get').mockReturnValue('__Host-XSRF-TOKEN=tok1');
    const google = screen.getByRole('button', { name: 'Continue with Google' }) as HTMLButtonElement;
    const form = google.closest('form')!;
    let sent: FormData | null = null;
    form.addEventListener('submit', (e) => {
      e.preventDefault();
    });
    document.addEventListener('submit', () => (sent = new FormData(form)), { once: true });
    fireEvent.submit(form);
    cookies.mockRestore();
    expect(Object.fromEntries(sent!)).toEqual({ _csrf: 'tok1', returnTo: '/' });
    expect(google.disabled && google.getAttribute('aria-busy') === 'true').toBe(true);
    expect((screen.getByRole('button', { name: 'Continue with GitHub' }) as HTMLButtonElement).disabled).toBe(true);
    // Back from the provider's page: the browser shows this page as it was
    act(() => void dispatchEvent(Object.assign(new Event('pageshow'), { persisted: true })));
    expect(google.disabled).toBe(false);
  });

  it('keeps Tab inside, closes with Esc and gives the focus back', async () => {
    bar(server(GUEST).fetcher);
    const opener = await screen.findByRole('button', { name: 'Sign in' });
    opener.focus();
    fireEvent.click(opener);
    const skip = screen.getByRole('button', { name: 'Keep using as a guest' });
    const close = screen.getByRole('button', { name: 'Close' });
    skip.focus();
    fireEvent.keyDown(skip, { key: 'Tab' });
    expect(document.activeElement).toBe(close);
    fireEvent.keyDown(close, { key: 'Tab', shiftKey: true });
    expect(document.activeElement).toBe(skip);
    fireEvent.keyDown(skip, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(document.activeElement).toBe(opener);
  });

  it.each([
    ['failed', "Sign-in with Google didn't finish. Try again, or use another provider."],
    ['error', "We couldn't sign you in right now. Your work here is safe; try again in a minute."],
    ['busy', 'Too many sign-ins were started from here. Wait a minute, then try again.'],
    ['expired', 'This page had been open for too long. Try again now.'],
    // "done" without a session: the browser refused the cookie
    ['done', "Sign-in with Google didn't finish. Try again, or use another provider."],
  ] as const)('reopens and explains a sign-in that came back as %s', async (kind, text) => {
    bar(server(GUEST).fetcher, { kind, provider: 'google' });
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByRole('alert').textContent).toBe(text);
  });

  it('never repeats a provider name it does not know', async () => {
    bar(server(GUEST).fetcher, { kind: 'failed', provider: 'Evil Corp, call 555' });
    expect((await screen.findByRole('dialog')).textContent).toContain("Sign-in with the provider didn't finish.");
  });

  it('says so and offers to try again when the account cannot be read', async () => {
    const up = server(GUEST);
    let down = true;
    bar(((path: string, init?: RequestInit) =>
      path === '/api/account' && down ? Promise.resolve(new Response('', { status: 503 })) : up.fetcher(path, init)) as typeof fetch);
    fireEvent.click(await screen.findByRole('button', { name: 'Sign in' }));
    expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toContain("couldn't sign you in right now");
    down = false;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('button', { name: 'Continue with Google' })).toBeTruthy();
  });
});

describe('signed in', () => {
  it('greets once, and the greeting goes away', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    bar(server(ANA).fetcher, { kind: 'done', provider: 'google' });
    expect(await screen.findByText('Signed in as Ana Souza.')).toBeTruthy();
    act(() => void vi.advanceTimersByTime(NOTICE_MS));
    expect(screen.queryByText('Signed in as Ana Souza.')).toBeNull();
  });

  it('shows the account in the top bar, with a menu', async () => {
    const { state, fetcher } = server(ANA);
    vi.stubGlobal('fetch', fetcher);
    const leave = vi.fn();
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <AccountControl messages={messagesFor('en')} leave={leave} />
      </AccountProvider>,
    );
    const chip = await screen.findByRole('button', { name: 'Account: Ana Souza' });
    expect(chip.textContent).toBe('ASAna Souza');
    fireEvent.keyDown(chip, { key: 'Enter' });
    const menu = await screen.findByRole('menu');
    expect(menu.textContent).toContain('Signed in with Google');
    expect(within(menu).getByRole('menuitem', { name: 'Account and sign-in' }).getAttribute('href')).toBe('/account');
    fireEvent.click(within(menu).getByRole('menuitem', { name: 'Sign out' }));
    await waitFor(() => expect(leave).toHaveBeenCalledWith('/'));
    expect(state.calls).toEqual(['POST /auth/logout']);
  });

  it('stays, and says so, when signing out fails', async () => {
    const { fetcher } = server(ANA, () => new Response('', { status: 503 }));
    vi.stubGlobal('fetch', fetcher);
    bar(fetcher);
    fireEvent.keyDown(await screen.findByRole('button', { name: 'Account: Ana Souza' }), { key: 'Enter' });
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Sign out' }));
    expect(await screen.findByText("We couldn't sign you out. You're still signed in; try again.")).toBeTruthy();
  });

  it('shortens names by whole characters', () => {
    expect(shortName('Ana')).toBe('Ana');
    expect(shortName('Maria Antonieta de Souza')).toBe('Maria Antonieta…');
    expect(shortName('😀'.repeat(17))).toBe(`${'😀'.repeat(15)}…`);
    expect([initials('Ana Maria Souza'), initials('ana'), initials('')]).toEqual(['AS', 'A', '']);
  });

  it.each([
    ['link-failed', "Linking GitHub didn't finish. Nothing changed; you can try again."],
    ['link-error', "We couldn't link GitHub right now. Nothing changed; try again in a minute."],
    ['link-taken', "That GitHub account already opens another UnBBayes account, so it wasn't linked."],
    ['link-exists', 'Another GitHub account is already linked. Unlink it first to use this one.'],
  ] as const)('explains %s', async (kind, text) => {
    bar(server(ANA).fetcher, { kind, provider: 'github' });
    expect((await screen.findByText(text)).closest('[role="alert"]')).toBeTruthy();
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('believes "linked" only if the server lists it', async () => {
    const view = bar(server(ANA).fetcher, { kind: 'linked', provider: 'github' });
    await screen.findByRole('button', { name: 'Account: Ana Souza' });
    expect(screen.queryByText(/You can now sign in/)).toBeNull();
    view.unmount();
    bar(server(BOTH).fetcher, { kind: 'linked', provider: 'github' });
    expect(await screen.findByText('You can now sign in with GitHub too.')).toBeTruthy();
  });
});

describe('the account page', () => {
  it('asks a guest to sign in', async () => {
    page(server(GUEST).fetcher);
    expect(await screen.findByText('Sign in to see your account.')).toBeTruthy();
    expect(screen.queryByRole('heading', { name: 'Sessions' })).toBeNull();
  });

  it('saves a new name and shows it in the top bar', async () => {
    const { state, fetcher } = server(ANA, (_m, _p, body) => {
      state.account = { ...ANA, ...(JSON.parse(body!) as object) };
      return Response.json(state.account);
    });
    page(fetcher);
    const field = (await screen.findByRole('textbox', { name: 'Display name' })) as HTMLInputElement;
    const save = screen.getByRole('button', { name: 'Save' }) as HTMLButtonElement;
    expect(save.disabled).toBe(true);
    fireEvent.change(field, { target: { value: '  ' } });
    fireEvent.click(save);
    expect(screen.getByText(/Use 1 to 40 characters/)).toBeTruthy();
    expect(state.calls).toEqual([]);
    fireEvent.change(field, { target: { value: ' Ana Lima ' } });
    fireEvent.click(save);
    expect(await screen.findByRole('button', { name: 'Account: Ana Lima' })).toBeTruthy();
    expect(state.calls).toEqual(['PATCH /api/account {"displayName":"Ana Lima"}']);
  });

  it('says when the server refuses the name', async () => {
    page(server(ANA, refusal(400, 'invalid_name')).fetcher);
    fireEvent.change(await screen.findByRole('textbox', { name: 'Display name' }), { target: { value: 'a\u200bb' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(await screen.findByText(/invisible characters/)).toBeTruthy();
  });

  it('does not let the only way in go, and says why', async () => {
    page(server(ANA).fetcher);
    const unlink = (await screen.findByRole('button', { name: 'Unlink Google' })) as HTMLButtonElement;
    expect(unlink.disabled).toBe(true);
    expect(document.getElementById(unlink.getAttribute('aria-describedby')!)?.textContent).toMatch(/only way in/);
    const link = screen.getByRole('button', { name: 'Link GitHub' }).closest('form')!;
    expect(link.getAttribute('action')).toBe('/account/link/github');
  });

  it('does not count a provider the server no longer has', async () => {
    const account = { ...BOTH, providers: [PROVIDERS[0]!] };
    expect(waysIn(account)).toEqual(['google']);
    page(server(account).fetcher);
    expect(((await screen.findByRole('button', { name: 'Unlink Google' })) as HTMLButtonElement).disabled).toBe(true);
    expect((screen.getByRole('button', { name: 'Unlink github' }) as HTMLButtonElement).disabled).toBe(false);
    expect(screen.getByText(/no longer offers it/)).toBeTruthy();
  });

  it('unlinks a second method', async () => {
    const { state, fetcher } = server(BOTH, () => {
      state.account = ANA;
      return new Response(null, { status: 204 });
    });
    page(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Unlink GitHub' }));
    expect(await screen.findByText('GitHub no longer signs you in.')).toBeTruthy();
    expect(state.calls).toEqual(['DELETE /api/account/identities/github']);
    expect(screen.queryByRole('button', { name: 'Unlink GitHub' })).toBeNull();
  });

  it('asks for a fresh sign-in, with this account’s own providers only', async () => {
    const three = { ...BOTH, providers: [...PROVIDERS, { id: 'uni', name: 'University' }] };
    page(server(three, refusal(403, 'recent_sign_in_required')).fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Unlink GitHub' }));
    const dialog = await screen.findByRole('dialog');
    expect(dialog.textContent).toContain('first sign in again');
    expect(within(dialog).getAllByRole('button', { name: /^Continue/ }).map((b) => b.textContent)).toEqual([
      'Continue with Google',
      'Continue with GitHub',
    ]);
    expect(within(dialog).getByRole('button', { name: 'Not now' })).toBeTruthy();
  });

  it('deletes unsent edits that are too old when the page starts, with nobody signed in (#3075)', () => {
    const op = { clientOpId: 'a1', action: 'move_node', args: {}, baseVersion: 1 };
    keepAs('ana', 'n1', [op], Date.now() - UNSENT_KEPT_MS);
    const page = keepAs('ana', 'n2', [op]);
    const fetcher = (() => Promise.resolve(Response.json({ service: 's', actions: [] }))) as typeof fetch;
    render(<AccountProvider messages={messagesFor('en')} fetcher={fetcher}><p>page</p></AccountProvider>);
    expect(Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.'))).toEqual([`unbbayes.unsent.ana.n2.${page}`]);
    localStorage.clear();
  });

  it('deletes what is kept for an account that was deleted here when the page starts (#3848)', () => {
    const op = { clientOpId: 'a1', action: 'move_node', args: {}, baseVersion: 1 };
    keepAs('ana', 'n1', [op]);
    const page = keepAs('bruno', 'n1', [op]);
    localStorage.setItem('unbbayes.deleted-account.ana', String(Date.now()));
    const fetcher = (() => Promise.resolve(Response.json({ service: 's', actions: [] }))) as typeof fetch;
    render(<AccountProvider messages={messagesFor('en')} fetcher={fetcher}><p>page</p></AccountProvider>);
    expect(Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.'))).toEqual([`unbbayes.unsent.bruno.n1.${page}`]);
    localStorage.clear();
  });

  it('says when the session has ended elsewhere', async () => {
    const { state, fetcher } = server(BOTH, () => {
      state.account = GUEST;
      return refusal(401, 'login_required')();
    });
    page(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Unlink GitHub' }));
    expect((await screen.findByRole('dialog')).textContent).toContain("You've been signed out.");
    expect(await screen.findByText('Sign in to see your account.')).toBeTruthy();
  });

  it.each([
    ['en', 'Sessions', 'API tokens', "after signing out. API tokens still work too: check your API tokens and revoke any you don't recognise."],
    ['pt', 'Sessões', 'tokens de API', 'depois de sair. Os tokens de API também continuam funcionando: confira seus tokens de API e revogue os que não reconhece.'],
  ] as const)('says before the button that API tokens outlive signing out everywhere (%s, #3335)', async (locale, title, link, words) => {
    page(server(ANA).fetcher, vi.fn(), locale);
    const section = within(await screen.findByRole('region', { name: title }));
    const tokens = section.getByRole('link', { name: link });
    expect(tokens.getAttribute('href')).toBe('/account/tokens');
    expect(tokens.closest('p')!.textContent).toContain(words);
    expect(tokens.compareDocumentPosition(section.getByRole('button')) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('signs out everywhere, after pointing at the sign-in methods', async () => {
    const { state, fetcher } = server(ANA);
    const leave = page(fetcher);
    expect(await screen.findByText(/a linked method still works after signing out/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Sign out everywhere' }));
    await waitFor(() => expect(leave).toHaveBeenCalledWith('/'));
    expect(state.calls).toEqual(['POST /api/account/sign-out-everywhere']);
  });

  it('speaks Portuguese', async () => {
    page(server(ANA).fetcher, vi.fn(), 'pt');
    expect(await screen.findByRole('heading', { name: 'Formas de entrar' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Vincular GitHub' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Conta: Ana Souza' })).toBeTruthy();
  });
});

describe('download my data (#3825)', () => {
  it.each<[Locale, string, string]>([
    ['en', 'Your data', 'Download my data'],
    ['pt', 'Seus dados', 'Baixar meus dados'],
  ])('saves the file the server makes (%s)', async (locale, heading, button) => {
    const clicked: string[] = [];
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      clicked.push(this.download);
    });
    URL.createObjectURL = vi.fn(() => 'blob:data');
    URL.revokeObjectURL = vi.fn();
    const { fetcher, state } = server(ANA, () => new Response('PK', { headers: { 'Content-Type': 'application/zip' } }));
    page(fetcher, vi.fn(), locale);
    expect(await screen.findByRole('heading', { name: heading })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: button }));
    await waitFor(() => expect(clicked).toEqual(['unbbayes-my-data.zip']));
    expect(state.calls).toEqual(['GET /api/account/data']);
  });
});
