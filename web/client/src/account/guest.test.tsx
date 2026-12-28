import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ServiceError } from '../api';
import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import type { Account, GuestLimit } from './account';
import { AccountProvider, useAccount } from './AccountProvider';
import { GuestBanner } from './GuestBanner';

const GUEST: Account = {
  signedIn: false,
  providers: [{ id: 'google', name: 'Google' }],
  guest: {
    networksUsed: 2,
    keptDays: 7,
    limits: { networks: 3, nodes: 50, compileCells: 1_000_000, importBytes: 262_144 },
    signedInLimits: { networks: 200, nodes: 1000, compileCells: 10_000_000, importBytes: 5 * 1024 * 1024 },
  },
};
const LISTED = [
  { id: 'mine', name: 'Mine', version: 3, created: '2026-12-20T10:00:00Z', lastChange: '2026-12-20T10:00:00Z' },
  { id: 'gone', name: 'Gone', version: 3, created: '2026-12-20T10:00:00Z', lastChange: '2026-12-20T10:00:00Z', deletedAt: '2026-12-21T10:00:00Z', restorableUntil: '2026-12-28T10:00:00Z' },
];

/** A server with sign-in on; `answer` is for everything but the account, the info and the list. */
function server(answer: () => Response, account = GUEST, signIn = true, privacyNotice?: string, termsOfUse?: string) {
  const calls: string[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    calls.push(`${init?.method ?? 'GET'} ${path}`);
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn, deleteAllowed: true, privacyNotice, termsOfUse });
    }
    if (path === '/api/account') {
      return Response.json(account);
    }
    return path.startsWith('/api/networks?') ? Response.json(LISTED) : answer();
  }) as typeof fetch;
  return { calls, fetcher };
}

const limited = (guestLimit: GuestLimit) =>
  Response.json({ code: 'login_required', message: 'a guest can keep 3', hint: 'Sign in', details: { guestLimit } }, { status: 401 });

function home(fetcher: typeof fetch, locale: Locale = 'en') {
  const messages = messagesFor(locale);
  return render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <App messages={messages} fetcher={fetcher} open={vi.fn()} />
    </AccountProvider>,
  );
}

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('a guest (#1348)', () => {
  it.each([
    ['/privacy', '/privacy?lang=en#guests'],
    // another operator's notice has no such section that we know of
    ['https://uni.example/privacy#web', 'https://uni.example/privacy#web'],
  ])('can read more in the notice %s, from the start page', async (notice, href) => {
    document.documentElement.lang = 'en';
    home(server(() => new Response(null, { status: 204 }), GUEST, true, notice).fetcher);
    const banner = await screen.findByRole('complementary', { name: 'Guest' });
    expect(within(banner).getByRole('link', { name: /^Learn more ?\(opens in a new tab\)/ }).getAttribute('href')).toBe(href);
  });

  it.each([
    ['en', 'Guest', 'By using this site, you accept the Terms of use', 0],
    ['pt', 'Visitante', 'Ao usar este site, você aceita os Termos de uso', 2],
  ] as const)('reads that using the site accepts the terms, on the start page and in the editor (#3863, %s)', async (locale, name, line, networksUsed) => {
    document.documentElement.lang = locale;
    const messages = messagesFor(locale);
    const { fetcher } = server(() => new Response(null, { status: 204 }), { ...GUEST, guest: { ...GUEST.guest!, networksUsed } }, true, '/privacy', '/terms');
    const editor = () =>
      render(
        <AccountProvider messages={messages} fetcher={fetcher}>
          <GuestBanner messages={messages} />
        </AccountProvider>,
      );
    for (const place of [() => home(fetcher, locale), editor]) {
      place();
      const banner = await screen.findByRole('complementary', { name });
      expect(banner.textContent).toContain(line);
      const link = within(banner).getByRole('link', { name: new RegExp(`^${messages.privacy.terms} ?\\(${messages.account.opensInNewTab}\\)`) });
      expect([link.getAttribute('href'), link.getAttribute('target')]).toEqual([`/terms?lang=${locale}`, '_blank']);
      cleanup();
    }
  });

  it('reads nothing about terms where the server has none (#3863)', async () => {
    home(server(() => new Response(null, { status: 204 }), GUEST, true, '/privacy').fetcher);
    expect((await screen.findByRole('complementary', { name: 'Guest' })).textContent).not.toContain('accept');
  });

  it('reads how long networks are kept and how many are used, until the banner is dismissed for the session', async () => {
    const { fetcher } = server(() => new Response(null, { status: 204 }));
    home(fetcher);
    const banner = await screen.findByRole('complementary', { name: 'Guest' });
    expect((banner).textContent).toContain('kept for 7 days after your last edit, in this browser only. 2 of 3 networks used.');
    expect(within(banner).queryByRole('link')).toBeNull(); // this server has no notice
    expect(await screen.findByRole('heading', { name: "This browser's networks" })).toBeTruthy();
    fireEvent.click(within(banner).getByRole('button', { name: 'Sign in to keep them' }));
    expect(screen.getByRole('dialog')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Keep using as a guest' }));
    fireEvent.click(within(banner).getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('complementary')).toBeNull();
    cleanup();
    home(fetcher);
    await screen.findByRole('heading', { name: "This browser's networks" });
    expect(screen.queryByRole('complementary')).toBeNull();
  });

  it('is not one when signed in, or where nobody can sign in', async () => {
    for (const [account, signIn] of [[{ signedIn: true, displayName: 'Ana', providers: [] }, true], [GUEST, false]] as [Account, boolean][]) {
      home(server(() => new Response(), account, signIn).fetcher);
      await screen.findByText('Mine');
      expect(screen.queryByRole('complementary')).toBeNull();
      cleanup();
    }
  });

  it('is offered to sign in for a fourth network, or to go and delete one', async () => {
    home(server(() => limited('networks')).fetcher);
    await screen.findByRole('complementary');
    fireEvent.click(screen.getByRole('button', { name: 'New network' }));
    const dialog = await screen.findByRole('dialog');
    expect(document.getElementById(dialog.getAttribute('aria-describedby')!)?.textContent).toBe('Guests can keep 3 networks at a time. Sign in for up to 200, or delete one first.');
    expect(screen.queryByText(/The service refused it/)).toBeNull();
    expect(within(dialog).getByRole('button', { name: 'Continue with Google' })).toBeTruthy();
    const mine = within(dialog).getByRole('link', { name: 'Open my networks' });
    expect(mine.getAttribute('href')).toBe('/#home-networks');
    fireEvent.click(mine);
    expect(screen.queryByRole('dialog')).toBeNull();
    // the page works again
    expect((screen.getByRole('button', { name: 'New network' }) as HTMLButtonElement).disabled).toBe(false);
  });

  it('deletes a network of theirs with no owner token', async () => {
    const { calls, fetcher } = server(() => new Response(null, { status: 204 }));
    home(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: /^Delete.*: Mine$/ }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Delete' }));
    await waitFor(() => expect(calls).toContain('DELETE /api/networks/mine'));
    // the count is asked for again
    await waitFor(() => expect(calls.filter((c) => c === 'GET /api/account')).toHaveLength(2));
  });

  it('is offered to sign in when restoring a network would be one too many', async () => {
    const { calls, fetcher } = server(() => limited('networks'));
    home(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Restore: Gone' }));
    expect(within(await screen.findByRole('dialog')).getByText(/^Guests can keep 3 networks at a time/)).toBeTruthy();
    expect(calls).toContain('POST /api/networks/gone/restore');
    // the dialog says it, not the row, which can still be restored
    expect(screen.queryByText(messagesFor('en').restoreFailed)).toBeNull();
    expect(screen.getByText(messagesFor('en').restoreNetwork)).toBeTruthy();
  });

  it('reads on the start page how large a file may be for a guest, and for everyone else', async () => {
    for (const [locale, guests, others] of [['en', 'file of up to 256 KB as', 'file of up to 5 MB as'], ['pt', 'de até 256 KB como', 'de até 5 MB como']] as const) {
      const { fetcher } = server(() => new Response());
      home(fetcher, locale);
      expect(await screen.findByText(new RegExp(guests))).toBeTruthy();
      expect(screen.queryByText(new RegExp(others))).toBeNull();
      cleanup();
      home(server(() => new Response(), { signedIn: true, displayName: 'Ana', providers: [] }).fetcher, locale);
      await screen.findByText('Mine');
      expect(screen.getByText(new RegExp(others))).toBeTruthy();
      cleanup();
    }
  });

  it('is offered to sign in even before the page has heard that people can', async () => {
    const { fetcher } = server(() => limited('import'));
    // /api/info never answers
    home(((path: string, init?: RequestInit) => (path === '/api/info' ? new Promise(() => undefined) : fetcher(path, init))) as typeof fetch);
    fireEvent.click(screen.getByRole('button', { name: 'New network' }));
    expect(await screen.findByText(/^Guests can import files up to 256 KB/)).toBeTruthy();
  });

  it('reads the server\'s own words for any other refusal', async () => {
    home(server(() => Response.json({ code: 'network_limit', message: 'the server is full', hint: null }, { status: 507 })).fetcher);
    await screen.findByText('Mine');
    fireEvent.click(screen.getByRole('button', { name: 'New network' }));
    expect(await screen.findByText(/the server is full/)).toBeTruthy();
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('reads each limit with this server\'s numbers, in both languages', () => {
    const { limit } = messagesFor('en').account;
    expect(limit.nodes(GUEST.guest!)).toBe('Guest networks can have up to 50 nodes. Sign in to build up to 1000.');
    expect(limit.import(GUEST.guest!)).toBe('Guests can import files up to 256 KB. Sign in to import up to 5 MB.');
    expect(limit.compile(GUEST.guest!)).toContain('over 1,000,000 cells). Sign in to compile networks up to 10 times larger.');
    const pt = messagesFor('pt').account;
    expect(pt.limit.networks(GUEST.guest!)).toBe('Visitantes podem ter 3 redes por vez. Entre para ter até 200 ou exclua uma antes.');
    expect(pt.guestBanner(7)).toContain('7 dias');
  });

  it('who goes too fast sees the seconds count down, and the toast goes away', async () => {
    let refused: ReturnType<typeof useAccount>['refused'] = () => false;
    let state = '';
    function Probe() {
      ({ refused, state } = useAccount());
      return null;
    }
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={server(() => new Response()).fetcher}>
        <Probe />
      </AccountProvider>,
    );
    await waitFor(() => expect(state).toBe('on'));
    vi.useFakeTimers();
    act(() => void expect(refused(new ServiceError(429, 'rate_limited', 'too many', null, 3))).toBe(true));
    const seen = () => document.querySelector('.ub-toast [aria-hidden]')?.textContent;
    expect(seen()).toBe("You're going a bit fast. Try again in 3 s.");
    act(() => void vi.advanceTimersByTime(1000));
    expect(seen()).toBe("You're going a bit fast. Try again in 2 s.");
    act(() => void vi.advanceTimersByTime(1000));
    act(() => void vi.advanceTimersByTime(1000));
    expect(document.querySelector('.ub-toast')).toBeNull();
    expect(refused(new Error('other'))).toBe(false);
  });
});
