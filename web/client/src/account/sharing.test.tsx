import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { Canvas } from '../canvas/Canvas';
import { recentNetworks, rememberNetwork } from '../home/recent';
import { Home } from '../home/Home';
import { messagesFor, type Locale } from '../i18n';
import { NETWORK_DELETED, NO_ACCESS, SIGN_IN_NEEDED } from '../protocol/store';
import { connectedStore } from '../test/fakeSocket';
import { returnTo, type Account } from './account';
import { AccountProvider } from './AccountProvider';
import { SharedLinkPage } from './SharedLinkPage';
import { SharedStrip } from './SharedStrip';
import { linkToken, linkedNetwork, type Shared } from './sharing';

const PROVIDERS = [
  { id: 'google', name: 'Google' },
  { id: 'github', name: 'GitHub' },
];
const BRUNO: Account = {
  signedIn: true,
  id: 'bruno',
  displayName: 'Bruno',
  provider: 'google',
  identities: [
    { provider: 'google', linkedAt: '2026-12-01T00:00:00Z' },
    { provider: 'github', linkedAt: '2026-12-02T00:00:00Z' },
  ],
  providers: PROVIDERS,
};
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const BY_LINK: Shared = { role: 'viewer', member: false, by: 'Ana', byProviders: ['github'] };

const refusal = (status: number, code: string, headers: Record<string, string> = {}) => () =>
  Response.json({ code, message: code, hint: null }, { status, headers });

/** A server with sign-in on, or off with a null account; `redeem` and `join` answer those two calls. */
function server(account: Account | null, { redeem = () => Response.json({ networkId: 'n1', role: 'viewer' }), join = () => Response.json({ role: 'viewer' }), list = [] as object[] } = {}) {
  const calls: { path: string; init?: RequestInit }[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    calls.push({ path, init });
    switch (path) {
      case '/api/info':
        return Response.json({ service: 's', actions: [], staticBuffersOff: true, ...(account ? { signIn: true } : {}) });
      case '/api/account':
        return Response.json(account);
      case '/api/account/claimable':
        return Response.json({ guest: [], owned: [] });
      case '/api/share-links/redeem':
        return redeem();
      case '/api/networks/n1/members':
        return join();
      default:
        return Response.json(list);
    }
  }) as typeof fetch;
  return { fetcher, sent: (path: string) => calls.filter((c) => c.path === path) };
}

// React Flow, in the editor, measures with these, which jsdom lacks
beforeAll(() => {
  vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} });
  vi.stubGlobal('DOMMatrixReadOnly', class { m22 = 1; });
});

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  location.hash = '';
});
afterEach(cleanup);

describe('a share link\'s address (#1349)', () => {
  it('names the network in the path and has the token after #', () => {
    expect(linkedNetwork('/n/abc-1')).toBe('abc-1');
    expect(linkedNetwork('/n/%E0%A4%A')).toBeNull();
    expect(linkedNetwork('/n/')).toBeNull();
    expect(linkedNetwork('/account')).toBeNull();
    expect(linkToken('#s=t_0-k')).toBe('t_0-k');
    expect(linkToken('#s=')).toBeNull();
    expect(linkToken('')).toBeNull();
  });

  it('is not where a sign-in comes back to: the token would be missing', () => {
    expect(returnTo({ pathname: '/n/abc', search: '' })).toBe('/');
  });
});

describe('the page of a share link', () => {
  function open(fetcher: typeof fetch, hash = '#s=token', locale: Locale = 'en') {
    location.hash = hash;
    const enter = vi.fn();
    render(
      <AccountProvider messages={messagesFor(locale)} fetcher={fetcher}>
        <SharedLinkPage messages={messagesFor(locale)} networkId="typed" fetcher={fetcher} enter={enter} />
      </AccountProvider>,
    );
    return enter;
  }

  it('opens the network the server names, without the token in the address', async () => {
    const { fetcher, sent } = server(GUEST);
    const enter = open(fetcher);
    await waitFor(() => expect(enter).toHaveBeenCalledWith('/?network=n1'));
    expect(sent('/api/share-links/redeem').map((c) => c.init!.body)).toEqual(['{"token":"token"}']);
  });

  it('goes to the editor when the address has no token', async () => {
    const { fetcher, sent } = server(GUEST);
    const enter = open(fetcher, '');
    await waitFor(() => expect(enter).toHaveBeenCalledWith('/?network=typed'));
    expect(sent('/api/share-links/redeem')).toHaveLength(0);
  });

  it.each([
    [GUEST, refusal(404, 'unknown_link')],
    [GUEST, refusal(400, 'invalid_arguments')],
    [null, refusal(400, 'not_allowed')], // a server without accounts has no links
  ])('says that a link does not work, with the way to the start page (%#)', async (account, redeem) => {
    const enter = open(server(account, { redeem }).fetcher);
    expect(await screen.findByRole('heading', { name: "This link doesn't work" })).toBeTruthy();
    expect(screen.getByRole('main').textContent).toContain('Ask the person who sent it for a new one.');
    expect(screen.getByRole('link', { name: 'Go to the start page' }).getAttribute('href')).toBe('/');
    expect(screen.queryByRole('button', { name: 'Try again' })).toBeNull();
    expect(enter).not.toHaveBeenCalled();
  });

  it.each([
    [refusal(400, 'not_allowed'), 'Too many people have this link open. Try again later, or ask for a new link.'],
    [refusal(429, 'rate_limited', { 'Retry-After': '7' }), "You're going a bit fast. Try again in 7 s."],
    [refusal(503, 'unavailable'), "That didn't work. Try again in a minute."],
    [() => { throw new TypeError('offline'); }, "We couldn't reach the server. Check your connection and try again."],
  ])('says what may pass, and tries again on request (%#)', async (problem, text) => {
    let answer: () => Response = problem;
    const enter = open(server(GUEST, { redeem: () => answer() }).fetcher);
    expect(await screen.findByText(text)).toBeTruthy();
    answer = () => Response.json({ networkId: 'n1', role: 'viewer' });
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    await waitFor(() => expect(enter).toHaveBeenCalledWith('/?network=n1'));
  });

  it('opens another link pasted into the same tab', async () => {
    let answer = refusal(404, 'unknown_link');
    const { fetcher, sent } = server(GUEST, { redeem: () => answer() });
    const enter = open(fetcher, '#s=old', 'pt');
    expect(await screen.findByRole('heading', { name: 'Este link não funciona' })).toBeTruthy();
    answer = () => Response.json({ networkId: 'n1', role: 'viewer' });
    location.hash = '#s=new';
    act(() => void window.dispatchEvent(new HashChangeEvent('hashchange')));
    await waitFor(() => expect(enter).toHaveBeenCalled());
    expect(sent('/api/share-links/redeem').at(-1)!.init!.body).toBe('{"token":"new"}');
  });
});

describe('the strip on a network somebody shared', () => {
  function show(account: Account, shared: Shared, { join = undefined as (() => Response) | undefined, locale = 'en' as Locale } = {}) {
    const { fetcher, sent } = server(account, join && { join });
    const onJoined = vi.fn();
    render(
      <AccountProvider messages={messagesFor(locale)} fetcher={fetcher}>
        <SharedStrip messages={messagesFor(locale)} networkId="n1" shared={shared} onJoined={onJoined} fetcher={fetcher} />
        <p>the page</p>
      </AccountProvider>,
    );
    return { onJoined, sent };
  }

  it('says before Join whose it is and what the owner will see, and joins only on the click', async () => {
    const { onJoined, sent } = show(BRUNO, BY_LINK);
    const strip = await screen.findByRole('complementary', { name: 'Shared with you' });
    const said = 'Ana (GitHub) shared this network. You can view it. Join to find it in Shared with me. Ana will see your name and that you sign in with Google and GitHub.';
    expect(strip.textContent).toBe(said);
    const join = screen.getByRole('button', { name: 'Join' });
    // whoever comes to the button with a screen reader hears all of it too
    expect(document.getElementById(join.getAttribute('aria-describedby')!)!.textContent).toBe(said);
    expect(sent('/api/networks/n1/members')).toHaveLength(0);
    fireEvent.click(join);
    fireEvent.click(join); // a double click joins once
    expect(await screen.findByText('Added to Shared with me.')).toBeTruthy();
    expect(sent('/api/networks/n1/members').map((c) => c.init!.method)).toEqual(['POST']);
    expect(onJoined).toHaveBeenCalledOnce();
  });

  it('offers a visitor without an account to sign in, and names nobody', async () => {
    show(GUEST, { role: 'editor', member: false });
    expect((await screen.findByRole('complementary')).textContent).toBe(
      'Someone shared this network with you. You can edit it without signing in. Sign in to add it to your account.',
    );
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('dialog', { name: 'Sign in to UnBBayes' })).toBeTruthy();
  });

  it('reads well in Portuguese', async () => {
    document.documentElement.lang = 'pt-BR';
    show(BRUNO, { ...BY_LINK, role: 'editor' }, { locale: 'pt' });
    expect((await screen.findByRole('complementary')).textContent).toBe(
      'Ana (GitHub) compartilhou esta rede. Você pode editá-la. Participar para encontrá-la em Compartilhadas comigo. Ana vai ver seu nome e que você entra com Google e GitHub.',
    );
    document.documentElement.lang = '';
  });

  it('is not there for a member', async () => {
    const { sent } = show(BRUNO, { ...BY_LINK, member: true });
    await waitFor(() => expect(sent('/api/account')).toHaveLength(1));
    await screen.findByText('the page');
    expect(screen.queryByRole('complementary')).toBeNull();
  });

  it.each([
    [refusal(400, 'not_allowed'), 'This network has 200 members, the most it can have. The link still opens it.'],
    [refusal(404, 'unknown_link'), "This link doesn't work. It may have been revoked, or its end date has passed. Ask the person who sent it for a new one."],
    [refusal(503, 'unavailable'), "That didn't work. Try again in a minute."],
    [refusal(401, 'login_required'), "You've been signed out. Sign in again to go on."],
  ])('says why joining failed (%#)', async (join, text) => {
    const { onJoined } = show(BRUNO, BY_LINK, { join });
    fireEvent.click(await screen.findByRole('button', { name: 'Join' }));
    expect(await screen.findByText(text)).toBeTruthy();
    expect(onJoined).not.toHaveBeenCalled();
  });
});

describe('the list of networks opened in this browser', () => {
  const doc = { networkId: 'n1', version: 1, name: 'Secret', nodes: [], edges: [], evidence: {}, defaultTables: [] };

  it('has a private network opened by a link while its sign-in lasts, and not once joined', async () => {
    rememberNetwork('n1', 'Secret'); // opened by the same link before signing in
    const { fetcher } = server(BRUNO);
    const { store, socket } = connectedStore();
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <Canvas store={store} messages={messagesFor('en')} fitView={false} />
      </AccountProvider>,
    );
    socket().push({ type: 'state', ...doc });
    socket().push({ type: 'ready', networkId: 'n1', version: 1, shared: BY_LINK });
    expect(await screen.findByRole('button', { name: 'Join' })).toBeTruthy();
    await waitFor(() => expect(recentNetworks()).toMatchObject([{ id: 'n1', account: 'bruno' }]));
    socket().push({ type: 'ready', networkId: 'n1', version: 1, shared: { ...BY_LINK, member: true } });
    await waitFor(() => expect(recentNetworks()).toEqual([]));
    expect(screen.queryByRole('button', { name: 'Join' })).toBeNull();
  });

  it.each([
    ['you no longer have access', [NO_ACCESS], []],
    ['it was deleted', [NETWORK_DELETED], []],
    // signing in again may open it
    ['the sign-in ended', [SIGN_IN_NEEDED, SIGN_IN_NEEDED], ['n1']],
  ])('drops one that does not open any more, unless only the sign-in ended (%s)', async (_why, codes, left) => {
    const { fetcher } = server(BRUNO);
    const { store, socket } = connectedStore();
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <Canvas store={store} messages={messagesFor('en')} fitView={false} />
      </AccountProvider>,
    );
    socket().push({ type: 'state', ...doc });
    socket().push({ type: 'ready', networkId: 'n1', version: 1, shared: BY_LINK });
    await waitFor(() => expect(recentNetworks()).toHaveLength(1));
    for (const code of codes) {
      act(() => socket().onclose!({ code }));
    }
    expect(store.status).toBe('closed');
    await act(() => new Promise((resolve) => setTimeout(resolve, 20)));
    expect(recentNetworks().map((n) => n.id)).toEqual(left);
  });

  it.each([
    ['nobody is signed in any more', GUEST],
    ['somebody else is signed in', { ...BRUNO, id: 'carla', displayName: 'Carla' }],
  ])('leaves a private name out when the sign-in ended but the editor is still connected (%s)', async (_who, next) => {
    let account: Account = BRUNO;
    const { fetcher } = server(BRUNO, { join: refusal(401, 'login_required') });
    const changing = (async (path: string, init?: RequestInit) => (path === '/api/account' ? Response.json(account) : fetcher(path, init))) as typeof fetch;
    const real = globalThis.fetch;
    vi.stubGlobal('fetch', changing); // the strip in the editor calls this one
    const { store, socket } = connectedStore();
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={changing}>
        <Canvas store={store} messages={messagesFor('en')} fitView={false} />
      </AccountProvider>,
    );
    socket().push({ type: 'state', ...doc });
    socket().push({ type: 'ready', networkId: 'n1', version: 1, shared: BY_LINK });
    await waitFor(() => expect(recentNetworks()).toMatchObject([{ id: 'n1', account: 'bruno' }]));
    account = next;
    // the answer to Join is the first this page hears of it
    fireEvent.click(await screen.findByRole('button', { name: 'Join' }));
    await screen.findByText("You've been signed out. Sign in again to go on.");
    await waitFor(() => expect(recentNetworks()).toEqual([]));
    // nor does it come back with the next change
    socket().push({ type: 'op', networkId: 'n1', version: 2, clientOpId: 'x', author: 'ana', action: 'rename_network', args: { name: 'Secret 2' } });
    expect(await screen.findByRole('heading', { level: 1, name: /Secret 2/ })).toBeTruthy();
    expect(store.status).toBe('ready');
    expect(recentNetworks()).toEqual([]);
    vi.stubGlobal('fetch', real);
  });

  it('never shows the next person a private name, not even before the server has answered', async () => {
    rememberNetwork('n1', 'Secret', new Date(), 'bruno');
    rememberNetwork('n2', 'Class example');
    let answer = (_: Response) => undefined as void;
    const { fetcher } = server(GUEST);
    const slow = ((path: string, init?: RequestInit) =>
      path === '/api/account' ? new Promise<Response>((resolve) => (answer = resolve)) : fetcher(path, init)) as typeof fetch;
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={slow}>
        <Home messages={messagesFor('en')} fetcher={slow} open={() => undefined} openedFromGallery={() => undefined} />
      </AccountProvider>,
    );
    await waitFor(() => expect(screen.getByRole('button', { name: 'New network' })).toBeTruthy());
    expect(screen.queryByText('Secret')).toBeNull();
    act(() => answer(Response.json(GUEST)));
    expect(await screen.findByText('Class example')).toBeTruthy();
    await waitFor(() => expect(recentNetworks().map((n) => n.id)).toEqual(['n2']));
    expect(screen.queryByText('Secret')).toBeNull();
  });
});
