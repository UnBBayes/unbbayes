// The page of class mode (issue #3888): the owner's switch, chip and commands, and what everybody else sees.
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { Canvas } from '../canvas/Canvas';
import { AccountNetworks } from '../home/AccountNetworks';
import { messagesFor, type Locale } from '../i18n';
import { connectedStore } from '../test/fakeSocket';
import type { Account } from './account';
import { AccountProvider, NOTICE_MS } from './AccountProvider';
import type { Member, Shared, ShareLink } from './sharing';

const PROVIDERS = [{ id: 'google', name: 'Google' }];
const RITA: Account = { signedIn: true, id: 'rita', displayName: 'Rita', provider: 'google', providers: PROVIDERS, identities: [{ provider: 'google' }] } as Account;
const GUEST: Account = { signedIn: false, providers: PROVIDERS };
const EDIT: ShareLink = { id: 'l2', role: 'editor', createdAt: '2026-12-21T09:12:00Z' };
const VIEW: ShareLink = { id: 'l1', role: 'viewer', createdAt: '2026-12-20T09:12:00Z' };
const ENDED: ShareLink = { ...EDIT, id: 'l3', expiresAt: '2026-01-01T00:00:00Z' };
const ANA: Member = { id: 'ana', displayName: 'Ana', providers: ['google'], role: 'editor', addedAt: '2026-12-20T10:00:00Z' };
const table = { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false };
const RAIN = { networkId: 'n1', version: 1, name: 'Asia', edges: [], evidence: {}, defaultTables: [], nodes: [{ name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: [], x: 0, y: 0, table }] };

const EDITOR: Shared = { role: 'editor', member: false };
const VIEWER: Shared = { role: 'viewer', member: false };
const WATCHING = 'You can only watch for now. The owner switched editing off for everybody.';
const WHY = 'You can only watch for now. You can edit when the owner switches editing on. To try evidence, open a copy.';
const AGAIN = 'You can edit this network again.';

// React Flow measures with these, which jsdom lacks
beforeAll(() => {
  vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} });
  vi.stubGlobal('DOMMatrixReadOnly', class { m22 = 1; });
});
beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: () => Promise.resolve() } });
});
afterEach(() => {
  vi.useRealTimers();
  cleanup();
});

interface Setup {
  account?: Account;
  links?: ShareLink[];
  members?: Member[];
  /** Answers the switch. */
  put?: () => Response | Promise<Response>;
  ready?: object;
  locale?: Locale;
}

function server({ account = RITA, links = [], members = [], put = () => new Response(null, { status: 204 }) }: Setup) {
  const switched: boolean[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    switch (`${init?.method ?? 'GET'} ${path.replace(/\?.*/, '')}`) {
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
        return Response.json({ id: 'new', createdAt: '2026-12-24T14:05:00Z', ...JSON.parse(String(init!.body)), token: 'tok' }, { status: 201 });
      case 'PUT /api/networks/n1/editing':
        switched.push(JSON.parse(String(init!.body)).onlyOwner);
        return put();
      default:
        return Response.json({});
    }
  }) as typeof fetch;
  vi.stubGlobal('fetch', fetcher); // for what the editor does not hand its fetcher to
  return { fetcher, switched };
}

/** The editor on network n1: the account's own, unless `ready` says that it is shared with this person. */
async function open(setup: Setup = {}) {
  const { fetcher, switched } = server(setup);
  const { store, socket } = connectedStore();
  const messages = messagesFor(setup.locale ?? 'en');
  render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <Canvas store={store} messages={messages} fitView={false} start={{ fetcher }} />
    </AccountProvider>,
  );
  const ready = (more: object) => socket().push({ type: 'ready', networkId: 'n1', version: 1, ...more });
  const editing = (onlyOwnerEdits: boolean, role?: string) => socket().push({ type: 'editing', networkId: 'n1', onlyOwnerEdits, ...(role ? { role } : {}) });
  socket().push({ type: 'state', ...RAIN });
  ready(setup.ready ?? {});
  await screen.findByRole('button', { name: messages.account.share });
  return { store, socket, ready, editing, switched };
}

const chip = (name = 'Others only watch') => screen.queryByRole('button', { name });
const viewOnly = () => screen.queryByRole('button', { name: 'View only' });
const toast = () => document.querySelector('.ub-toasts')!.textContent;

describe("the owner's switch", () => {
  async function dialog(setup: Setup = {}) {
    const page = await open(setup);
    fireEvent.click(screen.getByRole('button', { name: 'Share' }));
    const inside = within(await screen.findByRole('dialog', { name: 'Share "Asia"' }));
    await waitFor(() => expect(inside.getByRole('region', { name: 'People' }).getAttribute('aria-busy')).toBe('false'));
    return { ...page, inside, button: inside.getByRole('switch', { name: 'Everybody else only watches' }) };
  }
  const says = (button: HTMLElement) => document.getElementById(button.getAttribute('aria-describedby')!)!.textContent;

  it('switches editing off and on for everybody else, and says so below it', async () => {
    const { button, inside, switched } = await dialog({ links: [EDIT] });
    expect(document.activeElement).toBe(inside.getByRole('button', { name: 'New link' }));
    expect(button.getAttribute('aria-checked')).toBe('false');
    expect(says(button)).toBe('People can view or edit, as their link or role says.');
    fireEvent.click(button);
    expect(button.getAttribute('aria-checked'), 'at once').toBe('true');
    fireEvent.click(button); // one change at a time
    const said = await inside.findByText('Everybody else only watches now.');
    expect(said.closest('[role=status]')).toBeTruthy();
    expect(said.className, 'the text above it already says so').toBe('ub-visually-hidden');
    expect(switched).toEqual([true]);
    expect(says(button)).toMatch(/^Nobody but you can change this network now, not even with a link/);
    expect(chip()).toBeTruthy();
    fireEvent.click(button);
    expect(await inside.findByText('People can edit again, as their link or role says.')).toBeTruthy();
    expect(switched).toEqual([true, false]);
    expect(chip()).toBeNull();
  });

  it.each([
    [{ links: [VIEW, ENDED] }, 'Switched off. Nobody else can edit yet: your links and people only have Can view.'],
    [{ links: [VIEW], members: [ANA] }, 'People can edit again, as their link or role says.'],
  ])('says after switching off whether somebody can edit (%#)', async (lists, text) => {
    const { button, inside } = await dialog({ ...lists, ready: { onlyOwnerEdits: true } });
    fireEvent.click(button);
    // shown only if the text below the switch doesn't say the same
    expect((await inside.findByText(text)).className).toBe(text.startsWith('Switched off') ? 'share-switched' : 'ub-visually-hidden');
  });

  it('goes back, and says why, when the server does not do it', async () => {
    const { button, inside } = await dialog({ put: () => Promise.reject(new TypeError('offline')) });
    fireEvent.click(button);
    expect(button.getAttribute('aria-checked')).toBe('true');
    expect((await inside.findByText(messagesFor('en').account.unreachable)).closest('[role=alert]')).toBeTruthy();
    expect(button.getAttribute('aria-checked')).toBe('false');
    expect(chip()).toBeNull();
  });

  it('offers to sign in again when the sign-in has ended', async () => {
    const { button } = await dialog({ put: () => Response.json({ code: 'login_required', message: 'm', hint: null }, { status: 401 }) });
    fireEvent.click(button);
    expect(await screen.findByText(messagesFor('en').account.signedOutElsewhere)).toBeTruthy();
    expect(screen.queryByRole('switch')).toBeNull();
  });

  it.each([
    [true, 'editor', 'Link copied. Anyone with it can edit the network once you switch editing back on.'],
    [true, 'viewer', messagesFor('en').account.linkCopied(false)],
    [false, 'editor', messagesFor('en').account.linkCopied(true)],
  ])('says what a copied link allows (%s, %s)', async (onlyOwnerEdits, role, text) => {
    const { inside } = await dialog({ ready: { onlyOwnerEdits } });
    fireEvent.change(inside.getByRole('combobox', { name: 'What the link allows' }), { target: { value: role } });
    fireEvent.click(inside.getByRole('button', { name: 'New link' }));
    fireEvent.click(await inside.findByRole('button', { name: 'Copy' }));
    expect(await screen.findByText(text)).toBeTruthy();
  });

  it('is also at the network in My networks, whose row then says so', async () => {
    const { fetcher } = server({});
    const listed = (async (path: string, init?: RequestInit) =>
      path.startsWith('/api/networks?') ? Response.json(path.includes('mine') ? [{ id: 'n1', name: 'Asia', version: 3, lastChange: new Date().toISOString() }] : []) : fetcher(path, init)) as typeof fetch;
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={listed}>
        <AccountNetworks messages={messagesFor('en')} fetcher={listed} gallery={null} models={4} browsed={0} onBrowse={() => undefined} />
      </AccountProvider>,
    );
    fireEvent.click(await screen.findByRole('button', { name: 'Share: Asia' }));
    const button = await screen.findByRole('switch');
    fireEvent.click(button);
    await screen.findByText('Everybody else only watches now.');
    expect(button.getAttribute('aria-checked')).toBe('true');
    expect(document.querySelector('li[data-network=n1]')!.textContent).toContain('· others only watch');
  });
});

describe("the owner's chip and commands", () => {
  it('shows from the start while it is on, and its text switches it off', async () => {
    const { switched } = await open({ links: [EDIT], ready: { onlyOwnerEdits: true } });
    fireEvent.click(chip()!);
    const note = within(screen.getByRole('dialog', { name: 'Others only watch' }));
    expect(note.getByText('Nobody else can change this network now.')).toBeTruthy();
    // the tooltip is on the eye, which a screen reader skips, or it would read the words twice
    expect(chip()!.title).toBe('');
    expect(within(chip()!).getByTitle('Others only watch').getAttribute('aria-hidden')).toBe('true');
    fireEvent.click(note.getByRole('button', { name: 'Switch off' }));
    expect(await screen.findByText('People can edit again, as their link or role says.')).toBeTruthy();
    expect(switched).toEqual([false]);
    expect(chip()).toBeNull();
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Share' }));
  });

  it('follows another window of the owner, without a word', async () => {
    const { editing, store } = await open();
    editing(true);
    expect(chip()).toBeTruthy();
    expect(store.viewOnly).toBe(false);
    fireEvent.click(chip()!);
    editing(false);
    expect(chip()).toBeNull();
    editing(true);
    expect(screen.queryByRole('dialog'), 'its text does not open again by itself').toBeNull();
    expect(toast()).toBe('');
  });

  it('is in Search', async () => {
    const { switched } = await open({ links: [VIEW] });
    const run = (command: string) => {
      fireEvent.click(screen.getByRole('button', { name: new RegExp(`^${messagesFor('en').paletteOpen}`) }));
      fireEvent.click(screen.getByRole('option', { name: command }));
    };
    run('Let everybody else only watch');
    expect(await screen.findByText('Everybody else only watches now.')).toBeTruthy();
    run('Let people edit again');
    expect(await screen.findByText(/^Switched off\. Nobody else can edit yet/)).toBeTruthy();
    expect(switched).toEqual([true, false]);
  });

  it('is not offered to somebody else', async () => {
    await open({ ready: { shared: { ...EDITOR, member: true } } });
    fireEvent.click(screen.getByRole('button', { name: new RegExp(`^${messagesFor('en').paletteOpen}`) }));
    expect(screen.queryByRole('option', { name: 'Let everybody else only watch' })).toBeNull();
  });
});

describe('everybody else', () => {
  const guest = (ready: object, locale?: Locale) => open({ account: GUEST, ready, locale });
  const strip = () => screen.getByRole('complementary', { name: 'Shared with you' }).textContent;

  it('who could edit reads that they only watch, and later that they can edit again', async () => {
    const { editing } = await guest({ shared: EDITOR });
    editing(true, 'viewer');
    expect(toast()).toContain(WATCHING);
    expect(document.getElementById(viewOnly()!.getAttribute('aria-describedby')!)!.textContent).toBe(WHY);
    fireEvent.click(viewOnly()!);
    expect(within(screen.getByRole('dialog', { name: 'View only' })).getByText(WHY)).toBeTruthy();
    expect(strip()).toBe('Someone shared this network with you. You can only watch for now. Sign in to add it to your account.');
    editing(false, 'editor');
    expect(toast()).toContain(AGAIN);
    expect(viewOnly()).toBeNull();
    expect(strip()).toContain('You can edit it without signing in.');
  });

  it('who comes while it is on watches from the start, without a toast', async () => {
    const { editing } = await guest({ shared: VIEWER, onlyOwnerEdits: true });
    expect(toast()).toBe('');
    expect(strip()).toContain('You can only watch for now.');
    editing(false, 'editor');
    expect(toast()).toContain(AGAIN);
  });

  it('who may only view notices nothing', async () => {
    const { ready } = await guest({ shared: VIEWER });
    const before = document.body.innerHTML;
    ready({ shared: VIEWER });
    expect(toast()).toBe('');
    expect(document.body.innerHTML).toBe(before);
  });

  it('who loses the connection meanwhile reads it when it is back', async () => {
    const { ready, socket, store } = await guest({ shared: EDITOR });
    act(() => socket().onclose!({ code: 1006 }));
    act(() => store.reconnect());
    socket().push({ type: 'state', ...RAIN });
    ready({ shared: VIEWER, onlyOwnerEdits: true });
    expect(toast()).toContain(WATCHING);
  });

  it('who gets another role while it is on reads only what changes for them', async () => {
    const { ready } = await guest({ shared: VIEWER });
    ready({ shared: VIEWER, onlyOwnerEdits: true }); // now `Can edit`, but not yet
    expect(toast()).toBe('');
    ready({ shared: VIEWER });
    expect(toast()).toContain('You can now only view this network.');
  });

  it('reads that an edit on its way was not saved', async () => {
    const { editing, socket, store } = await guest({ shared: EDITOR });
    act(() => void store.edit('move_node', { name: 'Rain', x: 9, y: 9 }));
    editing(true, 'viewer');
    socket().answer('rejected', socket().ops().at(-1)!, 1, { error: { code: 'forbidden_role', message: 'm', hint: null } });
    expect(screen.getByText("1 change wasn't saved.")).toBeTruthy();
    editing(false, 'editor');
    expect(screen.getByText("1 change wasn't saved.")).toBeTruthy();
  });

  it('keeps what is typed in the node panel, to apply it afterwards', async () => {
    const { editing, socket } = await guest({ shared: EDITOR });
    fireEvent.click(screen.getByTestId('node-Rain'));
    const panel = await screen.findByRole('complementary', { name: 'Node Rain' });
    const cells = () => [...panel.querySelectorAll<HTMLInputElement>('.cpt-scroll input')];
    fireEvent.change(cells()[0], { target: { value: '0.3' } });
    fireEvent.change(cells()[1], { target: { value: '0.7' } });
    editing(true, 'viewer');
    expect(panel.textContent).toContain(WHY);
    expect(cells().map((c) => c.value)).toEqual(['0.3', '0.7']);
    editing(false, 'editor');
    expect(cells().map((c) => c.value)).toEqual(['0.3', '0.7']);
    fireEvent.click(within(panel).getByRole('button', { name: messagesFor('en').applyTable }));
    expect(socket().ops().at(-1)).toMatchObject({ action: 'set_cpt', args: { node: 'Rain' } });
  });

  it('reads the texts in Portuguese', async () => {
    const { editing } = await guest({ shared: EDITOR }, 'pt');
    editing(true, 'viewer');
    expect(toast()).toContain('Por enquanto você só pode assistir. O dono da rede desligou a edição para todos.');
    expect(document.querySelector('.shared-strip')!.textContent).toBe('Alguém compartilhou esta rede com você. Por enquanto você só pode assistir. Entrar para adicioná-la à sua conta.');
  });
});

describe('with a window open', () => {
  async function weights() {
    const page = await open({ account: GUEST, ready: { shared: EDITOR } });
    fireEvent.click(screen.getByTestId('node-Rain'));
    fireEvent.click(await screen.findByRole('button', { name: messagesFor('en').softEvidenceOpen }));
    const dialog = screen.getByRole('dialog');
    const field = within(dialog).getAllByRole('textbox')[0] as HTMLInputElement;
    fireEvent.change(field, { target: { value: '0.4' } });
    return { ...page, dialog, field, apply: within(dialog).getByRole('button', { name: messagesFor('en').applyEvidence }) };
  }

  it('says at once in the window that editing is off, and keeps what was typed until it is on again', async () => {
    const { editing, dialog, field, apply, socket } = await weights();
    vi.useFakeTimers();
    editing(true, 'viewer');
    expect(within(dialog).getByText(WATCHING).closest('[role=status]')).toBeTruthy();
    expect(toast()).toBe('');
    act(() => void vi.advanceTimersByTime(3 * NOTICE_MS));
    expect(within(dialog).getByText(WATCHING), 'it does not go away by itself').toBeTruthy();
    const sent = socket().ops().length;
    expect(apply.getAttribute('aria-disabled')).toBe('true');
    fireEvent.submit(dialog.querySelector('form')!);
    expect(socket().ops()).toHaveLength(sent);
    expect(field.value).toBe('0.4');

    editing(false, 'editor');
    expect(within(dialog).queryByText(WATCHING)).toBeNull();
    expect(document.body.textContent, 'that waits until the window is closed').not.toContain(AGAIN);
    act(() => void vi.advanceTimersByTime(3 * NOTICE_MS));
    fireEvent.click(apply);
    expect(socket().ops().at(-1)).toMatchObject({ action: 'set_evidence' });
    expect(toast()).toContain(AGAIN);
    act(() => void vi.advanceTimersByTime(NOTICE_MS));
    expect(toast()).toBe('');
  });

  it('says so too when the owner gives another role, view and then edit (#4039)', async () => {
    const { ready, dialog, field, apply } = await weights();
    ready({ shared: VIEWER });
    expect(within(dialog).getByText('You can now only view this network.')).toBeTruthy();
    expect(apply.getAttribute('aria-disabled')).toBe('true');
    ready({ shared: EDITOR });
    expect(screen.getAllByRole('dialog')).toEqual([dialog]);
    expect(field.value).toBe('0.4');
    expect(apply.getAttribute('aria-disabled')).toBe('false');
    expect(document.body.textContent).not.toMatch(/You can now/);
    fireEvent.keyDown(field, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(toast()).toContain('You can now edit this network.');
    expect(toast()).not.toContain('only view');
  });

  it('goes on below when the window is closed first, and leaves the focus in the window when it is dismissed', async () => {
    const { editing, dialog } = await weights();
    editing(true, 'viewer');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Close' }));
    expect(within(dialog).queryByText(WATCHING)).toBeNull();
    expect(dialog.contains(document.activeElement)).toBe(true);
    editing(false, 'editor');
    editing(true, 'viewer');
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(toast()).toContain(WATCHING);
  });
});
