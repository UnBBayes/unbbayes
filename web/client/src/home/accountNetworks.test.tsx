import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import type { Account } from '../account/account';
import { AccountProvider } from '../account/AccountProvider';
import type { ListedNetwork } from '../api';
import { messagesFor, type Locale } from '../i18n';
import { Home } from './Home';
import { recentNetworks, rememberNetwork } from './recent';

const PROVIDERS = [{ id: 'google', name: 'Google' }];
const RITA: Account = { signedIn: true, id: 'rita', displayName: 'Rita', provider: 'google', providers: PROVIDERS };
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const ago = (hours: number) => new Date(Date.now() - hours * 3_600_000).toISOString();
const net = (id: string, name: string | null, more: Partial<ListedNetwork> = {}): ListedNetwork => ({ id, name, version: 3, created: ago(50), lastChange: ago(2), ...more });
const GONE = { deletedAt: ago(2), restorableUntil: '2026-12-31T12:00:00Z' };

interface Setup {
  account?: Account;
  mine?: ListedNetwork[];
  shared?: ListedNetwork[];
  /** The networks from before accounts that the account can claim. */
  owned?: string[];
  /** Those made here as a guest, which the account can keep. */
  guest?: object[];
  links?: object[];
  members?: object[];
  /** Answers instead of the server, by "METHOD path" without the query. */
  instead?: Record<string, () => Response | Promise<Response>>;
  locale?: Locale;
}

/** The start page of a server with sign-in on, which deletes and restores as the real one does. */
function home({ account = RITA, mine = [], shared = [], owned = [], guest = [], links = [], members = [], instead = {}, locale = 'en' }: Setup = {}) {
  let own = mine;
  const calls: string[] = [];
  const fetcher = (async (url: string, init?: RequestInit) => {
    const [path, query] = url.split('?');
    const call = `${init?.method ?? 'GET'} ${path}`;
    calls.push(`${init?.method ?? 'GET'} ${url}`);
    if (instead[call]) {
      return instead[call]();
    }
    const id = path.split('/')[3];
    switch (call.replace(`/networks/${id}`, '/networks/*')) {
      case 'GET /api/info':
        return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true, deleteAllowed: true, deleteRetentionDays: 7 });
      case 'POST /api/networks/*/claim':
        own = [net(id, 'Lab model'), ...own];
        return Response.json({ id });
      case 'POST /api/networks/*/restore':
        own = own.map((n) => (n.id === id ? { ...n, deletedAt: undefined, restorableUntil: undefined } : n));
        return Response.json({ id });
      case 'DELETE /api/networks/*':
        own = own.map((n) => (n.id === id ? { ...n, ...GONE } : n));
        return new Response(null, { status: 204 });
      case 'GET /api/networks/*/share-links':
        return Response.json(links);
      case 'GET /api/networks/*/members':
        return Response.json(members);
    }
    if (path === '/api/account') {
      return Response.json(account);
    }
    if (path === '/api/account/claimable') {
      return Response.json({ guest, owned });
    }
    return Response.json(query?.includes('scope=shared') ? shared : own);
  }) as typeof fetch;
  render(
    <AccountProvider messages={messagesFor(locale)} fetcher={fetcher}>
      <Home messages={messagesFor(locale)} fetcher={fetcher} open={() => undefined} openedFromGallery={() => undefined} />
    </AccountProvider>,
  );
  return { calls };
}

const tab = (name: string) => screen.findByRole('tab', { name });
const row = (name: string) => screen.getByText(name).closest('li')!;
const rows = () => [...document.querySelectorAll('.home-rows li')].map((li) => li.querySelector('.home-row-name')!.textContent);

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  history.replaceState(null, '', '/');
});
afterEach(cleanup);

describe('My networks (#1349)', () => {
  it('lists the account\'s own, those it can still claim, and the deleted ones until their date', async () => {
    for (const id of ['lab', 'taken']) {
      localStorage.setItem(`unbbayes.owner.${id}`, 'key');
    }
    rememberNetwork('lab', 'Lab model');
    rememberNetwork('taken', 'Somebody claimed it');
    home({ mine: [net('a', 'Asia'), net('u', 'Untitled 3', GONE)], owned: ['lab'] });
    await screen.findByText('Lab model');
    expect((await tab('My networks (2)')).getAttribute('aria-selected')).toBe('true');
    expect(rows()).toEqual(['Asia', 'Lab model', 'Untitled 3']);
    expect(row('Asia').textContent).toContain('edited 2 hours ago');
    expect(within(row('Asia')).getByRole('link').getAttribute('href')).toContain('network=a');
    expect(row('Lab model').textContent).toContain('made before accounts');
    expect(row('Untitled 3').textContent).toContain('deleted 2 hours ago, gone on Dec 31, 2026');
    expect(within(row('Untitled 3')).queryByRole('link')).toBeNull();
  });

  it('asks before it deletes, says that people lose it, and restores, with the focus on the row', async () => {
    rememberNetwork('a', 'Asia');
    const { calls } = home({ mine: [net('a', 'Asia')], members: [{ id: 'ana' }] });
    fireEvent.click(await screen.findByRole('button', { name: 'Delete: Asia' }));
    const ask = await screen.findByRole('alertdialog');
    expect(ask.querySelector('p')!.textContent).toBe('Delete "Asia"? You can restore it for 7 days. The people you shared it with can\'t open it any more.');
    fireEvent.click(within(ask).getByRole('button', { name: 'Delete' }));
    const restore = await screen.findByRole('button', { name: 'Restore: Asia' });
    expect(calls).toContain('DELETE /api/networks/a');
    await waitFor(() => expect(document.activeElement).toBe(restore));
    expect(recentNetworks()).toEqual([]); // nor does this browser's list bring it back
    fireEvent.click(restore);
    await waitFor(() => expect(document.activeElement).toBe(within(row('Asia')).getByRole('link')));
    expect(screen.getByRole('tab', { name: 'My networks (1)' })).toBeTruthy();
  });

  it('does not speak of other people when nobody has the network, and says when deleting failed', async () => {
    home({ mine: [net('a', 'Asia')], instead: { 'DELETE /api/networks/a': () => Response.json({ code: 'x', message: 'x' }, { status: 503 }) } });
    fireEvent.click(await screen.findByRole('button', { name: 'Delete: Asia' }));
    const ask = await screen.findByRole('alertdialog');
    expect(ask.querySelector('p')!.textContent).toBe('Delete "Asia"? You can restore it for 7 days.');
    fireEvent.click(within(ask).getByRole('button', { name: 'Delete' }));
    expect(await screen.findByText(messagesFor('en').deleteNetworkFailed)).toBeTruthy();
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(rows()).toEqual(['Asia']);
  });

  it('speaks of other people when the server does not say whether there are any', async () => {
    home({ mine: [net('a', 'Asia')], instead: { 'GET /api/networks/a/members': () => new Response(null, { status: 503 }) } });
    fireEvent.click(await screen.findByRole('button', { name: 'Delete: Asia' }));
    expect((await screen.findByRole('alertdialog')).textContent).toContain("The people you shared it with can't open it any more.");
  });

  it('keeps the latest answer when an earlier one comes after it', async () => {
    const answers: ((response: Response) => void)[] = [];
    home({ instead: { 'GET /api/networks': () => new Promise<Response>((resolve) => answers.push(resolve)) } });
    await waitFor(() => expect(answers).toHaveLength(2));
    history.replaceState(null, '', '/#home-networks');
    act(() => void window.dispatchEvent(new HashChangeEvent('hashchange')));
    await waitFor(() => expect(answers).toHaveLength(4));
    const say = (at: number, networks: ListedNetwork[]) => act(async () => answers[at](Response.json(networks)));
    await say(2, [net('a', 'Asia')]);
    await say(3, []);
    expect(await screen.findByRole('link', { name: 'Asia' })).toBeTruthy();
    await say(0, [net('b', 'Before')]);
    await say(1, []);
    await act(() => new Promise((resolve) => setTimeout(resolve, 20)));
    expect(rows()).toEqual(['Asia']);
  });

  it('claims a network from before accounts, after asking', async () => {
    localStorage.setItem('unbbayes.owner.lab', 'key');
    rememberNetwork('lab', 'Lab model');
    home({ owned: ['lab'] });
    fireEvent.click(await screen.findByRole('button', { name: 'Claim it: Lab model' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Claim it' }));
    await waitFor(() => expect(row('Lab model').textContent).toContain('edited'));
    expect(rows()).toEqual(['Lab model']);
    expect(recentNetworks()).toEqual([]);
  });

  it('shares a network from its row', async () => {
    home({ mine: [net('a', 'Asia')] });
    const share = await screen.findByRole('button', { name: 'Share: Asia' });
    share.focus();
    fireEvent.click(share);
    const dialog = await screen.findByRole('dialog', { name: 'Share "Asia"' });
    fireEvent.keyDown(dialog, { key: 'Escape' });
    expect(document.activeElement).toBe(share);
  });

  it('shows 50 at first, and searches in all of them, whatever the accents', async () => {
    const { calls } = home({ mine: [...Array.from({ length: 119 }, (_, i) => net(`n${i}`, `Net ${i}`)), net('last', 'Previsão do tempo')] });
    await tab('My networks (120)');
    expect(calls).toContain('GET /api/networks?limit=200&scope=mine&deleted=true');
    expect(rows()).toHaveLength(50);
    fireEvent.click(screen.getByRole('button', { name: 'Show more' }));
    expect(rows()).toHaveLength(100);
    const search = screen.getByRole('searchbox', { name: 'Search my networks' });
    fireEvent.change(search, { target: { value: ' PREVISAO' } });
    expect(rows()).toEqual(['Previsão do tempo']);
    fireEvent.change(search, { target: { value: 'xyz' } });
    expect(screen.getByText('No network has that in its name.')).toBeTruthy();
  });

  it('says that the lists could not be read, and tries again', async () => {
    let down = true;
    home({ instead: { 'GET /api/networks': () => (down ? new Response(null, { status: 503 }) : Response.json([net('a', 'Asia')])) } });
    expect(await screen.findByText("We couldn't load your networks.")).toBeTruthy();
    expect((screen.getByRole('button', { name: 'New network' }) as HTMLButtonElement).disabled).toBe(false);
    down = false;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('link', { name: 'Asia' })).toBeTruthy();
  });

  it('says that there is nothing yet, and leads to the gallery', async () => {
    home();
    const note = await screen.findByText(/No networks yet\./);
    fireEvent.click(within(note).getByRole('button', { name: 'Browse the gallery' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(document.activeElement).toBe(await tab('Gallery (4)'));
    expect(screen.getByRole('button', { name: 'Chest clinic (Asia)' })).toBeTruthy();
  });
});

describe('the networks opened in this browser (#1349)', () => {
  it('are those of a link, and can be cleared, but not one whose key is here', async () => {
    localStorage.setItem('unbbayes.owner.lab', 'key');
    rememberNetwork('lab', 'Lab model');
    rememberNetwork('class', 'Class example', new Date('2026-12-03T12:00:00Z'));
    rememberNetwork('a', 'Asia');
    rememberNetwork('j', 'Joined');
    home({ mine: [net('a', 'Asia')], shared: [net('j', 'Joined', { role: 'viewer', by: 'Ana', byProviders: ['google'] })], owned: ['lab'] });
    const opened = (await screen.findByRole('heading', { name: 'Opened in this browser' })).closest('section')!;
    expect([...opened.querySelectorAll('li')].map((li) => li.textContent)).toEqual(['Class exampleopened Dec 3, 2026, by link']);
    fireEvent.click(within(opened).getByRole('button', { name: 'Clear list…' }));
    const ask = screen.getByRole('alertdialog');
    expect(ask.querySelector('p')!.textContent).toBe('Clear this list? The networks stay. To open one again, you need its link.');
    fireEvent.click(within(ask).getByRole('button', { name: 'Clear' }));
    await waitFor(() => expect(screen.queryByText('Class example')).toBeNull());
    expect(screen.queryByRole('heading', { name: 'Opened in this browser' })).toBeNull();
    expect(recentNetworks().map((n) => n.id)).toEqual(['lab']);
    expect(rows()).toEqual(['Asia', 'Lab model']);
    await waitFor(() => expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'My networks' })));
  });
});

it('has no network among those of a link that the person made as a guest and has not kept', async () => {
  rememberNetwork('picnic', 'Picnic');
  rememberNetwork('class', 'Class example');
  home({ guest: [{ id: 'picnic', name: 'Picnic', version: 3, created: ago(50), lastChange: ago(2) }] });
  await screen.findByRole('link', { name: 'Class example' });
  await waitFor(() => expect(screen.queryByRole('link', { name: 'Picnic' })).toBeNull()); // once the server has said that it is theirs
});

describe('the tabs', () => {
  const SHARED = [net('j', 'Trial', { role: 'viewer', by: 'Ana', byProviders: ['google'] }), net('k', 'Survey', { role: 'editor', by: 'Bia', byProviders: [] })];

  it('has what others shared, with the role and the owner, and no Delete', async () => {
    home({ shared: SHARED });
    fireEvent.click(await tab('Shared with me (2)'));
    expect(row('Trial').textContent).toBe('TrialAna (Google) · edited 2 hours agoCan view');
    expect(row('Survey').textContent).toBe('SurveyBia · edited 2 hours agoCan edit');
    expect(within(row('Trial')).queryByRole('button')).toBeNull();
    expect(location.hash).toBe('#home-shared');
  });

  it('opens the one in the address, and follows the account\'s menu', async () => {
    history.replaceState(null, '', '/#home-shared');
    home();
    expect(await screen.findByText('Nothing shared with you yet. When someone shares a network, open its link and choose Join.')).toBeTruthy();
    history.replaceState(null, '', '/#home-networks');
    act(() => void window.dispatchEvent(new HashChangeEvent('hashchange')));
    expect((await tab('My networks (0)')).getAttribute('aria-selected')).toBe('true');
  });

  it('works with the arrow keys', async () => {
    home();
    const first = await tab('My networks (0)');
    first.focus();
    fireEvent.keyDown(first, { key: 'ArrowLeft' });
    expect(document.activeElement).toBe(await tab('Shared with me (0)'));
    fireEvent.keyDown(document.activeElement!, { key: 'ArrowLeft' });
    const gallery = await tab('Gallery (4)');
    expect(document.activeElement).toBe(gallery);
    expect(gallery.tabIndex).toBe(0);
    expect(screen.getByRole('tabpanel', { name: 'Gallery (4)' }).textContent).toContain(messagesFor('en').examplesHeading);
    fireEvent.keyDown(gallery, { key: 'Home' });
    expect(document.activeElement).toBe(screen.getByRole('tab', { name: 'My networks (0)' }));
    fireEvent.keyDown(document.activeElement!, { key: 'ArrowRight' });
    expect(document.activeElement).toBe(gallery);
  });

  it('has the examples first for a guest who has nothing, and no list of shared networks', async () => {
    home({ account: GUEST });
    await tab("This browser's networks (0)");
    expect((await tab('Gallery (4)')).getAttribute('aria-selected')).toBe('true');
    expect(screen.queryByRole('tab', { name: /Shared/ })).toBeNull();
  });

  it('gives a guest their networks, with no Share, and offers to sign in to claim one', async () => {
    localStorage.setItem('unbbayes.owner.lab', 'key');
    rememberNetwork('lab', 'Laboratório');
    home({ account: GUEST, mine: [net('g', 'Rascunho'), net('d', 'Velha', GONE)], locale: 'pt' });
    await tab('As redes deste navegador (2)');
    expect(within(row('Rascunho')).getAllByRole('button')).toHaveLength(1);
    expect(row('Velha').textContent).toContain('Excluída em ');
    fireEvent.click(screen.getByRole('button', { name: 'Entrar para reivindicá-la: Laboratório' }));
    expect(screen.getByRole('dialog', { name: 'Entrar no UnBBayes' })).toBeTruthy();
  });
});

describe('Browse the gallery (#4042)', () => {
  const card = () => document.querySelector<HTMLElement>('.home-cards')!;
  const press = (name = 'Browse the gallery') => fireEvent.click(within(card()).getByRole('button', { name }));
  /** Holds back what the server says about itself, so that nobody knows yet whether there is sign-in. */
  const slow = (signIn: boolean) => {
    let answer: () => void = () => undefined;
    const said = new Promise<void>((resolve) => (answer = resolve));
    const info = () => said.then(() => Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn }));
    return { info, answer: () => act(async () => answer()) };
  };

  it.each([
    [RITA, 'en', 'My networks (1)', 'Browse the gallery', 'Gallery (4)', 'There are 9 more models, and you can open a file from any address. From the gallery or a URL…'],
    [GUEST, 'en', "This browser's networks (1)", 'Browse the gallery', 'Gallery (4)', 'There are 9 more models, and you can open a file from any address. From the gallery or a URL…'],
    [RITA, 'pt', 'Minhas redes (1)', 'Ver a galeria', 'Galeria (4)', 'Há mais 9 modelos, e você pode abrir um arquivo de qualquer endereço. Da galeria ou de uma URL…'],
  ] as const)('opens the second tab and gives it the focus, also when it is open already (%#)', async (account, locale, mine, name, gallery, more) => {
    home({ account, locale, mine: [net('a', 'Asia')] });
    expect((await tab(mine)).getAttribute('aria-selected')).toBe('true');
    expect(screen.getAllByRole('tab')[1].textContent).toBe(gallery);
    press(name);
    expect(document.activeElement).toBe(await tab(gallery));
    expect(document.activeElement!.getAttribute('aria-selected')).toBe('true');
    expect(location.hash).toBe('#home-gallery');
    expect(document.querySelector('.home-more')!.textContent).toBe(more);
    screen.getByRole('button', { name: messagesFor(locale).newNetwork }).focus();
    press(name);
    expect(document.activeElement).toBe(await tab(gallery));
  });

  it('is not lost before the server has said whether there is sign-in', async () => {
    const { info, answer } = slow(true);
    home({ mine: [net('a', 'Asia')], instead: { 'GET /api/info': info } });
    press();
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'Examples' }));
    await answer();
    const gallery = await tab('Gallery (4)');
    expect(gallery.getAttribute('aria-selected')).toBe('true');
    expect(document.activeElement).toBe(gallery);
  });

  it('leaves the focus to somebody who has gone on meanwhile', async () => {
    const { info, answer } = slow(true);
    home({ mine: [net('a', 'Asia')], instead: { 'GET /api/info': info } });
    press();
    const other = screen.getByRole('button', { name: 'New network' });
    other.focus();
    await answer();
    expect((await tab('Gallery (4)')).getAttribute('aria-selected')).toBe('true');
    expect(document.activeElement).toBe(other);
  });

  it('goes to the heading of the examples on a server without sign-in', async () => {
    const { info, answer } = slow(false);
    home({ instead: { 'GET /api/info': info } });
    await answer();
    await waitFor(() => expect(document.querySelector('h2#home-networks')).toBeTruthy()); // the list without tabs
    press();
    expect(screen.queryByRole('tab')).toBeNull();
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'Examples' }));
  });
});

it('asks about more keys than the server takes at once in several questions', async () => {
  for (let i = 0; i < 130; i++) {
    localStorage.setItem(`unbbayes.owner.o${i}`, 'key');
    rememberNetwork(`o${i}`, `Old ${i}`);
  }
  const { calls } = home({ owned: Array.from({ length: 130 }, (_, i) => `o${i}`) });
  expect(await tab('My networks (130)')).toBeTruthy();
  expect(calls.filter((c) => c === 'POST /api/account/claimable')).toHaveLength(2);

});
