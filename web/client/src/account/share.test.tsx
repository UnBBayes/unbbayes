import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { Canvas } from '../canvas/Canvas';
import { messagesFor, type Locale } from '../i18n';
import { connectedStore } from '../test/fakeSocket';
import type { Account, Outcome } from './account';
import { AccountProvider, NOTICE_MS } from './AccountProvider';
import { linkAddress, linkEnd, type Member, type ShareLink } from './sharing';

const PROVIDERS = [
  { id: 'google', name: 'Google' },
  { id: 'github', name: 'GitHub' },
];
const RITA: Account = { signedIn: true, id: 'rita', displayName: 'Rita', provider: 'google', providers: PROVIDERS };
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const VIEW: ShareLink = { id: 'l1', role: 'viewer', createdAt: '2026-12-20T09:12:00Z' };
const EDIT: ShareLink = { id: 'l2', role: 'editor', createdAt: '2026-12-21T09:12:00Z', expiresAt: '2099-01-20T12:00:00Z' };
const ANA: Member = { id: 'ana', displayName: 'Ana', providers: ['github'], role: 'editor', addedAt: '2026-12-20T10:00:00Z' };
const DOC = { networkId: 'n1', version: 1, name: 'Asia', nodes: [], edges: [], evidence: {}, defaultTables: [] };

const no = (status: number, code: string) => () => Response.json({ code, message: code, hint: null }, { status });
const day = (at: string) => new Date(at).toLocaleDateString('en', { dateStyle: 'medium' });
const time = (at: string) => new Date(at).toLocaleTimeString('en', { timeStyle: 'short' });

// React Flow measures with these, which jsdom lacks
beforeAll(() => {
  vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} });
  vi.stubGlobal('DOMMatrixReadOnly', class { m22 = 1; });
});
const copied = vi.fn<(text: string) => Promise<void>>();
beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  copied.mockReset().mockResolvedValue(undefined);
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: copied } });
  history.replaceState(null, '', '/?network=n1');
});
afterEach(() => {
  cleanup();
  history.replaceState(null, '', '/');
});

interface Setup {
  account?: Account;
  links?: ShareLink[];
  members?: Member[];
  /** Answers instead of the server above, by "METHOD path". */
  instead?: Record<string, () => Response>;
  ready?: object;
  locale?: Locale;
  outcome?: Outcome;
}

/** The editor on network n1, which is the account's unless `ready` says otherwise. */
async function open({ account = RITA, links = [], members = [], instead = {}, ready = {}, locale = 'en', outcome }: Setup = {}) {
  const calls: { call: string; body: unknown }[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET';
    calls.push({ call: `${method} ${path}`, body: init?.body ? JSON.parse(String(init.body)) : undefined });
    const other = instead[`${method} ${path}`];
    if (other) {
      return other();
    }
    switch (`${method} ${path}`) {
      case 'GET /api/info':
        return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true });
      case 'GET /api/account':
        return Response.json(account);
      case 'POST /api/account/claimable':
        return Response.json({ guest: [], owned: [] });
      case 'GET /api/networks/n1/share-links':
        return Response.json(links);
      case 'GET /api/networks/n1/members':
        return Response.json(members);
      case 'POST /api/networks/n1/share-links':
        return Response.json({ id: 'new', createdAt: '2026-12-24T14:05:00Z', ...JSON.parse(String(init!.body)), token: 'tok-1_' }, { status: 201 });
      case 'PATCH /api/networks/n1/members/ana':
        return Response.json({ ...ANA, ...JSON.parse(String(init!.body)) });
      default:
        return method === 'DELETE' ? new Response(null, { status: 204 }) : Response.json({});
    }
  }) as typeof fetch;
  vi.stubGlobal('fetch', fetcher); // for what the editor does not hand its fetcher to
  const { store, socket } = connectedStore();
  const messages = messagesFor(locale);
  render(
    <AccountProvider messages={messages} fetcher={fetcher} outcome={outcome}>
      <Canvas store={store} messages={messages} fitView={false} start={{ fetcher }} />
    </AccountProvider>,
  );
  const say = (more: object) => socket().push({ type: 'ready', networkId: 'n1', version: 1, ...more });
  socket().push({ type: 'state', ...DOC });
  say(ready);
  const button = await screen.findByRole('button', { name: messages.account.share });
  return { button, say, sent: (call: string) => calls.filter((c) => c.call === call) };
}

/** Opens the dialog of the network's owner, and waits for its lists. */
async function share(setup: Setup = {}) {
  const page = await open(setup);
  fireEvent.click(page.button);
  const dialog = await screen.findByRole('dialog', { name: messagesFor(setup.locale ?? 'en').account.shareTitle('Asia') });
  await waitFor(() => expect(dialog.querySelector('[aria-busy=true]')).toBeNull());
  return { ...page, dialog, inside: within(dialog) };
}

const rows = (dialog: HTMLElement) => [...dialog.querySelectorAll('.share-rows li')].map((li) => li.querySelector(':scope > :first-child')!.textContent);

describe('the owner\'s Share dialog (#1349)', () => {
  it('lists the links that work, the newest first, and the people', async () => {
    const { dialog, inside } = await share({ links: [VIEW, { ...VIEW, id: 'old', expiresAt: '2026-01-01T00:00:00Z' }, EDIT], members: [ANA] });
    expect(rows(dialog)).toEqual([
      `Can edit · made ${day(EDIT.createdAt)}, ${time(EDIT.createdAt)} · until ${day(EDIT.expiresAt!)}`,
      `Can view · made ${day(VIEW.createdAt)}, ${time(VIEW.createdAt)} · no end date`,
      'Rita (you)',
      `Ana (GitHub) · joined ${day(ANA.addedAt)}`,
    ]);
    expect(inside.getByText('Lost a link? Revoke it and make a new one.')).toBeTruthy();
    expect(dialog.textContent).toContain('Anyone with a link can view or edit the network, as the link says, without signing in. They can also copy the network and pass the link on. Copies stay,');
    expect(dialog.textContent).toContain('People who can edit can also read its earlier versions.'); // (#3885)
    expect(inside.queryByRole('button', { name: 'Copy' })).toBeNull();
  });

  it('makes a link and shows it once, with the focus on Copy', async () => {
    const { inside, sent } = await share();
    expect(inside.queryByText(/Lost a link/)).toBeNull();
    fireEvent.change(inside.getByRole('combobox', { name: 'What the link allows' }), { target: { value: 'editor' } });
    fireEvent.change(inside.getByRole('combobox', { name: 'ends' }), { target: { value: '7' } });
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    fireEvent.click(inside.getByRole('button', { name: 'New link' })); // a double click makes one
    const copy = await inside.findByRole('button', { name: 'Copy' });
    expect(document.activeElement).toBe(copy);
    const field = inside.getByRole('textbox', { name: "Copy this link now. You won't see it again." }) as HTMLInputElement;
    expect(field.value).toBe(`${location.origin}/n/n1#s=tok-1_`);
    const made = sent('POST /api/networks/n1/share-links');
    expect(made).toHaveLength(1);
    const { role, expiresAt } = made[0].body as { role: string; expiresAt: string };
    expect(role).toBe('editor');
    expect(Math.round((Date.parse(expiresAt) - Date.now()) / 86_400_000)).toBe(7);
    fireEvent.click(copy);
    // in the window, below the button, until the next action there (#4039)
    expect((await inside.findByText('Link copied. Anyone with it can edit the network.')).closest('.share-once [role=status]')).toBeTruthy();
    expect(document.querySelector('.ub-toasts')!.textContent).toBe('');
    expect(copied).toHaveBeenCalledWith(field.value);
    expect(inside.queryByText(/Lost a link/)).toBeNull(); // the only link is the one shown
    expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain('tok-1_');
    copied.mockRejectedValue(new Error('denied'));
    fireEvent.click(copy);
    expect(inside.queryByText(/^Link copied/)).toBeNull(); // gone at once, so that the same answer is read again
    expect((await inside.findByText("The browser didn't allow copying. Select the link and copy it yourself.")).closest('.share-once [role=alert]')).toBeTruthy();
    expect(inside.queryByText(/^Link copied/)).toBeNull();
    expect(field.selectionEnd).toBe(field.value.length);
    fireEvent.click(inside.getByRole('switch'));
    expect(inside.queryByText(/allow copying/)).toBeNull();
  });

  it('asks for the day before it makes a link that ends on one', async () => {
    const { inside, sent } = await share();
    fireEvent.change(inside.getByRole('combobox', { name: 'ends' }), { target: { value: 'pick' } });
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    const date = inside.getByLabelText('ends', { selector: 'input' });
    expect(document.activeElement).toBe(date);
    expect(sent('POST /api/networks/n1/share-links')).toHaveLength(0);
    fireEvent.change(date, { target: { value: '2099-03-14' } });
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    await inside.findByRole('button', { name: 'Copy' });
    expect((sent('POST /api/networks/n1/share-links')[0].body as { expiresAt: string }).expiresAt).toBe(new Date('2099-03-14T23:59:59').toISOString());
  });

  it('asks before it revokes, and then keeps the focus in the dialog', async () => {
    const { dialog, inside, sent } = await share({ links: [VIEW] });
    const revoke = inside.getByRole('button', { name: 'Revoke' });
    revoke.focus();
    fireEvent.click(revoke);
    let ask = screen.getByRole('alertdialog', { name: 'Revoke' });
    expect(ask.textContent).toContain('Revoke this link? It stops working now, for everyone who opened it. People who joined stay under People: remove them there.');
    fireEvent.click(within(ask).getByRole('button', { name: 'Cancel' }));
    expect(document.activeElement).toBe(revoke);
    expect(sent('DELETE /api/networks/n1/share-links/l1')).toHaveLength(0);
    fireEvent.click(revoke);
    ask = screen.getByRole('alertdialog', { name: 'Revoke' });
    fireEvent.click(within(ask).getByRole('button', { name: 'Revoke' }));
    await waitFor(() => expect(rows(dialog)).toEqual(['Rita (you)']));
    expect(sent('DELETE /api/networks/n1/share-links/l1')).toHaveLength(1);
    await waitFor(() => expect(document.activeElement).toBe(inside.getByRole('heading', { name: 'Links' })));
  });

  it('counts a link that another tab revoked as revoked', async () => {
    const { dialog, inside } = await share({ links: [VIEW], instead: { 'DELETE /api/networks/n1/share-links/l1': no(404, 'unknown_link') } });
    fireEvent.click(inside.getByRole('button', { name: 'Revoke' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Revoke' }));
    await waitFor(() => expect(rows(dialog)).toEqual(['Rita (you)']));
    expect(inside.getAllByRole('alert').map((a) => a.textContent).join('')).toBe('');
  });

  it('takes the new link away once it is revoked', async () => {
    const { inside } = await share();
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    await inside.findByRole('button', { name: 'Copy' });
    fireEvent.click(inside.getByRole('button', { name: 'Revoke' }));
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Revoke' }));
    await waitFor(() => expect(inside.queryByRole('button', { name: 'Copy' })).toBeNull());
    expect(inside.queryByRole('textbox')).toBeNull();
  });

  it('takes somebody who is gone already off the list when their role changes', async () => {
    const { dialog, inside } = await share({ members: [ANA], instead: { 'PATCH /api/networks/n1/members/ana': no(404, 'unknown_member') } });
    fireEvent.change(inside.getByRole('combobox', { name: /^Ana/ }), { target: { value: 'viewer' } });
    await waitFor(() => expect(rows(dialog)).toEqual(['Rita (you)']));
    expect(inside.getAllByRole('alert').map((a) => a.textContent).join('')).toBe(''); // the owner did not lose the network
    await waitFor(() => expect(document.activeElement).toBe(inside.getByRole('heading', { name: 'People' })));
  });

  it('changes a role, and warns while an edit link still works', async () => {
    const { inside, sent } = await share({ links: [EDIT], members: [ANA] });
    const role = inside.getByRole('combobox', { name: /^Ana/ }) as HTMLSelectElement;
    fireEvent.change(role, { target: { value: 'viewer' } });
    expect(await inside.findByText('Ana can edit again with an edit link that still works. Revoke it first.')).toBeTruthy();
    expect(role.value).toBe('viewer');
    expect(sent('PATCH /api/networks/n1/members/ana')[0].body).toEqual({ role: 'viewer' });
    fireEvent.change(role, { target: { value: 'editor' } });
    await waitFor(() => expect(inside.queryByText(/can edit again/)).toBeNull());
  });

  it.each([
    [[VIEW], 'Remove Ana? Ana can come back with a link that still works. To keep Ana out, revoke the links Ana may have first.'],
    [[], "Remove Ana? Ana can't open this network any more."],
  ])('says before it removes somebody whether a link lets them back (%#)', async (links, text) => {
    const { dialog, inside, sent } = await share({ links, members: [ANA] });
    fireEvent.click(inside.getByRole('button', { name: 'Remove' }));
    const ask = screen.getByRole('alertdialog', { name: 'Remove' });
    expect(ask.querySelector('p')!.textContent).toBe(text);
    fireEvent.click(within(ask).getByRole('button', { name: 'Remove' }));
    await waitFor(() => expect(rows(dialog).at(-1)).toBe('Rita (you)'));
    expect(sent('DELETE /api/networks/n1/members/ana')).toHaveLength(1);
    // the focus is on the heading, with no button after it: Tab still stays in the dialog
    const people = inside.getByRole('heading', { name: 'People' });
    await waitFor(() => expect(document.activeElement).toBe(people));
    fireEvent.keyDown(people, { key: 'Tab' });
    expect(document.activeElement).toBe(inside.getByRole('button', { name: 'Close' }));
  });

  it('points out two people with the same name, the owner included', async () => {
    const { inside } = await share({ members: [ANA, { ...ANA, id: 'x', displayName: 'rita ' }, { ...ANA, id: 'y', displayName: 'Bia' }] });
    expect(inside.getAllByText('Another person here has the same name.')).toHaveLength(1);
  });

  it('says that a network has as many links as it can have', async () => {
    const { inside } = await share({ instead: { 'POST /api/networks/n1/share-links': no(400, 'not_allowed') } });
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    expect(await inside.findByText('This network has 20 links, the most it can have. Revoke one first.')).toBeTruthy();
  });

  it('offers to read the lists again, and asks to sign in once the sign-in has ended', async () => {
    let members = no(503, 'unavailable');
    const { inside } = await share({ instead: { 'GET /api/networks/n1/members': () => members() } });
    members = no(401, 'login_required');
    fireEvent.click(await inside.findByRole('button', { name: 'Try again' }));
    expect(await screen.findByText("You've been signed out. Sign in again to go on.")).toBeTruthy();
    expect(screen.queryByRole('dialog', { name: 'Share "Asia"' })).toBeNull();
  });

  it('reads well in Portuguese', async () => {
    const { dialog, inside } = await share({ locale: 'pt', links: [VIEW], members: [ANA] });
    expect(dialog.textContent).toContain('Quem pode editar também pode ler as versões anteriores.');
    expect(rows(dialog)[2]).toBe(`Ana (GitHub) · participa desde ${new Date(ANA.addedAt).toLocaleDateString('pt-BR', { dateStyle: 'medium' })}`);
    fireEvent.click(inside.getByRole('button', { name: 'Remover' }));
    expect(screen.getByRole('alertdialog').querySelector('p')!.textContent).toBe(
      'Remover Ana? Ana pode voltar com um link que ainda funciona. Para impedir isso, revogue antes os links que Ana possa ter.',
    );
  });
});

describe('Share for somebody who can\'t (#1349)', () => {
  const note = () => screen.getByRole('dialog', { name: 'Share' });

  it.each([
    [RITA, { role: 'editor', member: true, by: 'Ana', byProviders: ['github'] }, 'Only the owner can share this network. Ask Ana.'],
    [GUEST, { role: 'viewer', member: false }, 'Only the owner can share this network.'],
  ])('names the owner only to somebody who is signed in (%#)', async (account, shared, text) => {
    const { button, sent } = await open({ account, ready: { shared } });
    fireEvent.click(button);
    expect(note().textContent).toBe(text);
    fireEvent.keyDown(note(), { key: 'Escape' });
    expect(document.activeElement).toBe(button);
    expect(sent('GET /api/networks/n1/share-links')).toHaveLength(0);
  });

  it('offers to claim a network from before accounts first', async () => {
    localStorage.setItem('unbbayes.owner.n1', 'key');
    const { button, say } = await open({ ready: { legacy: true } });
    fireEvent.click(button);
    expect(note().textContent).toContain('Claim this network first to share it.');
    fireEvent.click(within(note()).getByRole('button', { name: 'Claim it' }));
    const timers = vi.spyOn(globalThis, 'setTimeout');
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Claim it' }));
    // the toast leads to the dialog, once the editor has heard that the network is the account's
    const toast = (await screen.findByText('"Asia" is yours now. Only you can open it.')).parentElement!;
    expect(timers.mock.calls.map(([, ms]) => ms)).not.toContain(NOTICE_MS); // it stays until it is dismissed
    timers.mockRestore();
    fireEvent.click(within(toast).getByRole('button', { name: 'Share' }));
    expect(screen.queryByRole('dialog', { name: 'Share "Asia"' })).toBeNull();
    say({});
    expect(await screen.findByRole('dialog', { name: 'Share "Asia"' })).toBeTruthy();
    expect(sessionStorage.getItem('unbbayes.share')).toBeNull();
  });

  it('gives the address of such a network to somebody without its key', async () => {
    const { button } = await open({ account: GUEST, ready: { legacy: true, linkEnds: '2027-03-14T12:00:00Z' } });
    fireEvent.click(button);
    expect(note().textContent).toContain('Anyone with the address can open this network until March 14, 2027.');
    fireEvent.click(within(note()).getByRole('button', { name: 'Copy the address' }));
    await waitFor(() => expect(copied).toHaveBeenCalledWith(`${location.origin}/?network=n1`));
  });

  it('asks a guest to sign in, and forgets it when they don\'t', async () => {
    const { button } = await open({ account: GUEST, ready: { guest: true } });
    fireEvent.click(button);
    const dialog = screen.getByRole('dialog', { name: 'Sign in to UnBBayes' });
    expect(dialog.textContent).toContain('Sign in to share this network with links and roles.');
    expect(sessionStorage.getItem('unbbayes.share')).toBe('n1');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Not now' }));
    expect(sessionStorage.getItem('unbbayes.share')).toBeNull();
  });
});

describe('the way back to Share after signing in', () => {
  it('opens the dialog once the network is the account\'s, and only then', async () => {
    sessionStorage.setItem('unbbayes.share', 'n1');
    const { say } = await open({ ready: { shared: { role: 'editor', member: true, by: 'Ana' } } });
    expect(screen.queryByRole('dialog')).toBeNull();
    say({});
    expect(await screen.findByRole('dialog', { name: 'Share "Asia"' })).toBeTruthy();
    expect(sessionStorage.getItem('unbbayes.share')).toBeNull();
  });

  it.each([
    ['for another network', 'n2', undefined],
    ['after a sign-in that was called off', 'n1', { kind: 'failed', provider: 'google' } as Outcome],
  ])('does not open %s', async (_why, wanted, outcome) => {
    sessionStorage.setItem('unbbayes.share', wanted);
    await open({ outcome });
    await act(() => new Promise((resolve) => setTimeout(resolve, 20)));
    expect(screen.queryByRole('dialog', { name: 'Share "Asia"' })).toBeNull();
  });
});

describe('a link\'s address and end', () => {
  it('has the token only after the #', () => {
    expect(linkAddress('a b', 'T', 'https://x.org')).toBe('https://x.org/n/a%20b#s=T');
  });

  it('ends at the end of the picked day, never in the past', () => {
    const now = new Date('2026-12-24T12:00:00');
    expect(linkEnd('never', '', now)).toBeNull();
    expect(linkEnd(30, '', now)!.getTime() - now.getTime()).toBe(30 * 86_400_000);
    expect(linkEnd('pick', '2026-12-24', now)).toEqual(new Date('2026-12-24T23:59:59'));
    expect(linkEnd('pick', '2026-12-23', now)).toBeUndefined();
    expect(linkEnd('pick', '', now)).toBeUndefined();
  });
});
