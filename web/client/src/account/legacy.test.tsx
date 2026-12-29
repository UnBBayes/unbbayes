import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { messagesFor, type Locale } from '../i18n';
import type { Account } from './account';
import { AccountProvider } from './AccountProvider';
import { LegacyBanner, useEndedLegacy } from './LegacyBanner';

const PROVIDERS = [{ id: 'google', name: 'Google' }];
const ANA: Account = { signedIn: true, id: 'ana', displayName: 'Ana', provider: 'google', providers: PROVIDERS };
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const inDays = (days: number) => new Date(Date.now() + days * 86_400_000).toISOString();
const long = (at: string, lang = 'en') => new Date(at).toLocaleDateString(lang, { dateStyle: 'long' });

/** A server with networks from before accounts. `answer` answers a claim, `imported` the import that makes a copy. */
function server(account: Account, { answer = () => Response.json({ id: 'n1', version: 1 }), imported = () => Response.json({ id: 'copy', version: 1 }, { status: 201 }), legacyLinks = undefined as object | undefined, exported = () => new Response('net { }') } = {}) {
  const calls: { path: string; init?: RequestInit }[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    calls.push({ path, init });
    switch (path) {
      case '/api/info':
        return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true, legacyLinks });
      case '/api/account':
        return Response.json(account);
      case '/api/account/claimable':
        return Response.json({ guest: [], owned: [] });
      case '/api/networks/n1/claim':
        return answer();
      case '/api/networks/n1/export?format=net':
        return exported();
      case '/api/networks/n1/export?format=xml':
        return new Response('<BIF/>');
      case '/api/networks/import':
        return imported();
      default:
        return Response.json({ id: 'copy', version: 2 });
    }
  }) as typeof fetch;
  return { calls, fetcher, sent: (path: string) => calls.find((c) => c.path === path)?.init };
}

/** As the editor shows it: for the open network, or once its link has ended. */
function Page({ locale, ends, open, onClaimed, fetcher }: { locale: Locale; ends: string | null; open: boolean; onClaimed: () => void; fetcher: typeof fetch }) {
  const over = useEndedLegacy('n1');
  const [asking, onAsking] = useState(false);
  const common = { messages: messagesFor(locale), networkId: 'n1', name: 'Asia', asking, onAsking, onClaimed, fetcher };
  if (open) {
    return <LegacyBanner {...common} ends={ends} />;
  }
  return over ? <LegacyBanner {...common} ends={over.end} claimBy={over.claimBy} /> : <p>closed</p>;
}

function show(fetcher: typeof fetch, { ends = null as string | null, open = true, locale = 'en' as Locale } = {}) {
  const [reload, go, onClaimed] = [vi.fn(), vi.fn(), vi.fn()];
  render(
    <AccountProvider messages={messagesFor(locale)} fetcher={fetcher} reload={reload} go={go}>
      <Page locale={locale} ends={ends} open={open} onClaimed={onClaimed} fetcher={fetcher} />
    </AccountProvider>,
  );
  return { reload, go, onClaimed };
}

const withKey = () => localStorage.setItem('unbbayes.owner.n1', 'key');
const banner = () => screen.findByRole('complementary', { name: 'Made before accounts' });

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});
afterEach(cleanup);

describe('the banner on a network from before accounts (#1349)', () => {
  it.each([
    [GUEST, true, 'Sign in to claim it'],
    [GUEST, false, 'Sign in to save a copy'],
    [ANA, true, 'Claim it'],
    [ANA, false, 'Save a copy to my account'],
  ])('offers what this person can do (%#)', async (account, key, label) => {
    if (key) {
      withKey();
    }
    const ends = inDays(60);
    show(server(account).fetcher, { ends });
    const shown = await banner();
    expect(shown.textContent).toBe(`This network was made before accounts. Anyone with its link can open and edit it until ${long(ends)}.${label}`);
    fireEvent.click(within(shown).getByRole('button', { name: label }));
    if (!account.signedIn) {
      expect(await screen.findByRole('dialog', { name: 'Sign in to UnBBayes' })).toBeTruthy();
    }
  });

  it('names no date if the server has none, and warns in the last 14 days', async () => {
    show(server(ANA).fetcher);
    expect((await banner()).textContent).toContain('can open and edit it.');
    cleanup();
    show(server(ANA).fetcher, { ends: inDays(14.1) });
    expect((await banner()).textContent).toContain('until');
    cleanup();
    const ends = inDays(13.9);
    show(server(ANA).fetcher, { ends });
    expect((await banner()).textContent).toContain(`stops being reachable by its link on ${long(ends)}. Claim it or save a copy to keep it.`);
    cleanup();
    show(server(ANA).fetcher, { ends, locale: 'pt' });
    expect((await screen.findByRole('complementary', { name: 'De antes das contas' })).textContent).toContain('Reivindique-a ou salve uma cópia');
  });

  it('asks before it claims, with the key, and says whose the network is now', async () => {
    withKey();
    const { fetcher, sent } = server(ANA);
    const { onClaimed, reload } = show(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Claim it' }));
    const dialog = screen.getByRole('alertdialog');
    expect(dialog.textContent).toContain('Claim "Asia"? It becomes private, and its present link stops working for everyone else now.');
    expect(document.activeElement).toBe(within(dialog).getByRole('button', { name: 'Cancel' }));
    fireEvent.keyDown(dialog, { key: 'Escape' });
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(sent('/api/networks/n1/claim')).toBeUndefined();

    fireEvent.click(screen.getByRole('button', { name: 'Claim it' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Claim it' }));
    expect(await screen.findByText('"Asia" is yours now. Only you can open it.')).toBeTruthy();
    expect((sent('/api/networks/n1/claim')!.headers as Record<string, string>)['X-Owner-Token']).toBe('key');
    expect(localStorage.getItem('unbbayes.owner.n1')).toBeNull();
    expect(onClaimed).toHaveBeenCalledOnce();
    expect(reload).not.toHaveBeenCalled();
  });

  it.each([
    [503, "That didn't work. Try again in a minute."],
    [404, 'You no longer have access to this network.'],
  ])('stays open and says why a claim failed (%i)', async (status, text) => {
    withKey();
    const { onClaimed } = show(server(ANA, { answer: () => Response.json({ code: 'x', message: 'no' }, { status }) }).fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Claim it' }));
    const dialog = screen.getByRole('alertdialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Claim it' }));
    await waitFor(() => expect(within(dialog).getByRole('alert').textContent).toBe(text));
    expect(onClaimed).not.toHaveBeenCalled();
    expect(localStorage.getItem('unbbayes.owner.n1')).toBe('key');
  });

  it('asks to sign in again if the sign-in ended meanwhile', async () => {
    withKey();
    show(server(ANA, { answer: () => Response.json({ code: 'login_required', message: 'no' }, { status: 401 }) }).fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Claim it' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Claim it' }));
    expect(await screen.findByText("You've been signed out. Sign in again to go on.")).toBeTruthy();
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('saves a copy under the same name and opens it, and the next page says what it is', async () => {
    const { fetcher, sent } = server(ANA);
    const { go } = show(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Save a copy to my account' }));
    await waitFor(() => expect(go).toHaveBeenCalledWith('copy'));
    expect(JSON.parse(sent('/api/networks/copy')!.body as string)).toEqual({ name: 'Asia' });
    cleanup();
    show(fetcher);
    expect(await screen.findByText("This is your copy, without the evidence. The original hasn't changed.")).toBeTruthy();
    cleanup();
    show(fetcher);
    await banner();
    expect(screen.queryByText(/This is your copy/)).toBeNull(); // once
  });

  it('copies a network that .net cannot hold through .xml', async () => {
    const { fetcher, sent } = server(ANA, { exported: () => Response.json({ code: 'io_error', message: 'continuous node C0' }, { status: 400 }) });
    const { go } = show(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Save a copy to my account' }));
    await waitFor(() => expect(go).toHaveBeenCalledWith('copy'));
    expect(((sent('/api/networks/import')!.body as FormData).get('file') as File).name).toBe('copy.xml');
  });

  it('does not try the other format when the network itself is refused', async () => {
    const { calls, fetcher } = server(ANA, { exported: () => Response.json({ code: 'unknown_network', message: 'no network n1' }, { status: 404 }) });
    show(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Save a copy to my account' }));
    expect(await screen.findByText(/no network n1/)).toBeTruthy();
    expect(calls.some((c) => c.path.includes('format=xml'))).toBe(false);
  });

  it('says why a copy could not be made, and lets one try again', async () => {
    const full = () => Response.json({ code: 'network_limit', message: 'you already have 200 networks', hint: 'Delete one first.' }, { status: 507 });
    const { calls, fetcher } = server(ANA, { imported: full });
    const { go } = show(fetcher);
    const button = await screen.findByRole('button', { name: 'Save a copy to my account' });
    fireEvent.click(button);
    fireEvent.click(button); // while it works
    expect(await screen.findByText(/you already have 200 networks/)).toBeTruthy();
    expect(calls.filter((c) => c.path === '/api/networks/import')).toHaveLength(1);
    fireEvent.click(button);
    await waitFor(() => expect(calls.filter((c) => c.path === '/api/networks/import')).toHaveLength(2));
    expect(go).not.toHaveBeenCalled();
  });

  it('once the link has ended, tells only whoever has the key, and opens the network after the claim', async () => {
    const legacyLinks = { end: inDays(-1), claimBy: inDays(6) };
    const { fetcher } = server(ANA, { legacyLinks });
    show(fetcher, { open: false });
    await waitFor(() => expect(screen.getByText('closed')).toBeTruthy());
    cleanup();
    withKey();
    show(server(ANA, { legacyLinks: { end: inDays(1), claimBy: inDays(8) } }).fetcher, { open: false });
    await waitFor(() => expect(screen.getByText('closed')).toBeTruthy()); // it is closed for another reason
    cleanup();
    show(fetcher, { open: false });
    expect((await banner()).textContent).toContain(`stopped working on ${long(legacyLinks.end)}. Claim it by ${long(legacyLinks.claimBy)} to keep it.`);
    cleanup();
    // later no date is sure, but until the purge a claim can still work
    show(server(ANA, { legacyLinks: { end: inDays(-9), claimBy: inDays(-2) } }).fetcher, { open: false });
    expect((await banner()).textContent).toBe(`This network's link stopped working on ${long(inDays(-9))}.Claim it`);
    cleanup();
    const { reload } = show(fetcher, { open: false });
    await banner();
    fireEvent.click(screen.getByRole('button', { name: 'Claim it' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Claim it' }));
    await waitFor(() => expect(reload).toHaveBeenCalledOnce());
    expect(sessionStorage.getItem('unbbayes.notice')).toBe('{"text":"\\"Asia\\" is yours now. Only you can open it.","share":true}');
  });
});
