// Deleting the account (issue #3824): the dialog, what the page does afterwards, and what the strip in an open network says.
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { messagesFor, type Locale } from '../i18n';
import { rememberNetwork, recentNetworks } from '../home/recent';
import { keepAs } from '../test/unsent';
import type { Account, Deletion } from './account';
import { AccountPage } from './AccountPage';
import { AccountProvider } from './AccountProvider';
import { sameName } from './DeleteAccount';
import { EndedStrip } from './SessionStrips';

const PROVIDERS = [{ id: 'google', name: 'Google' }];
const ANA: Account = {
  signedIn: true,
  id: 'ana',
  displayName: 'Ana Souza',
  provider: 'google',
  identities: [{ provider: 'google', linkedAt: '2026-12-20T10:00:00Z' }],
  providers: PROVIDERS,
};
const NOTHING: Deletion = { networks: 0, shared: [], deletedBefore: false };
const NOTE = 'unbbayes.deleted-account.ana';
const OP = { clientOpId: 'a1', action: 'move_node', args: {}, baseVersion: 1 };

const refusal = (status: number, code: string) => () => Response.json({ code, message: 'no' }, { status });

/** The account page of Ana, with what deleting her account would delete, and the server's answer to doing it. */
function page(what: Deletion | (() => Response), answer: () => Response = () => new Response(null, { status: 204 }), { locale = 'en' as Locale, days = 7 as number | undefined } = {}) {
  const deletes: string[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true, deleteRetentionDays: days });
    }
    if (path === '/api/account/deletion') {
      return typeof what === 'function' ? what() : Response.json(what);
    }
    if (path === '/api/account' && init?.method === 'DELETE') {
      deletes.push(path);
      return answer();
    }
    return Response.json(path === '/api/account' ? ANA : { guest: [], owned: [] });
  }) as typeof fetch;
  const leave = vi.fn();
  const messages = messagesFor(locale);
  render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <AccountPage messages={messages} fetcher={fetcher} leave={leave} />
    </AccountProvider>,
  );
  return { deletes, leave };
}

async function open(name = 'Delete account') {
  fireEvent.click(await screen.findByRole('button', { name: `${name}…` }));
  return screen.findByRole('dialog', { name });
}

const field = (dialog: HTMLElement) => within(dialog).getByRole('textbox') as HTMLInputElement;
const danger = (dialog: HTMLElement) => within(dialog).getByRole('button', { name: 'Delete account' });

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});
afterEach(cleanup);

describe('the dialog that deletes the account', () => {
  it('says only what applies to an account without networks', async () => {
    page(NOTHING);
    const dialog = await open();
    expect([...dialog.querySelectorAll('p, label')].map((p) => p.textContent)).toEqual([
      "This deletes your account. Share links and API tokens stop working now. This can't be undone.",
      'To confirm, type your display name: Ana Souza',
      'Your name and the IDs from your sign-in providers are deleted now.',
    ]);
    expect(document.activeElement).toBe(field(dialog));
  });

  it('names the first five shared networks and counts the rest', async () => {
    page({ networks: 8, shared: ['Chest clinic', 'Fire alarm', null, 'C', 'D', 'E', 'F'], deletedBefore: true });
    const dialog = await open();
    expect([...dialog.querySelectorAll('p')].map((p) => p.textContent)).toEqual([
      "This deletes your account and 8 networks. Share links and API tokens stop working now. This can't be undone.",
      "Networks you deleted before can't be restored any more.",
      `The people you shared these with can't open them any more: "Chest clinic", "Fire alarm", "Untitled", "C", "D" and 2 more. If someone still needs one, ask them to export it first.`,
      'To keep a network, export it first. Go to My networks',
      'Your name and the IDs from your sign-in providers are deleted now, and your networks after 7 days.',
    ]);
    expect(within(dialog).getByRole('link', { name: 'Go to My networks' }).getAttribute('href')).toBe('/#home-networks');
  });

  it('speaks Portuguese, of one network', async () => {
    page({ networks: 1, shared: ['Alarme'], deletedBefore: false }, undefined, { locale: 'pt', days: 1 });
    const text = (await open('Excluir conta')).textContent;
    expect(text).toContain('Isto exclui sua conta e 1 rede.');
    expect(text).toContain('As pessoas com quem você compartilhou esta rede não conseguem mais abri-la: "Alarme".');
    expect(text).toContain('e suas redes, depois de 1 dia.');
  });

  it.each([
    [0, 'Your name, your networks and the IDs from your sign-in providers are deleted now.'],
    [1, 'and your networks after 1 day.'],
    [undefined, 'and your networks after 7 days.'],
  ])('says when the networks go (%s days)', async (days, words) => {
    // a default would replace undefined, which is what an older server's answer has
    page({ networks: 2, shared: [], deletedBefore: false }, undefined, Object.assign({ locale: 'en' as Locale }, days === undefined ? {} : { days }));
    expect((await open()).textContent).toContain(words);
  });

  it('deletes only once the name fits, then forgets the account in this browser and says so on the start page', async () => {
    keepAs('ana', 'n1', [OP]);
    const gone = keepAs('anabel', 'n1', [OP]);
    rememberNetwork('n1', 'Asia', new Date(), 'ana');
    const { deletes, leave } = page(NOTHING);
    const dialog = await open();
    expect(danger(dialog).getAttribute('aria-disabled')).toBe('true');
    fireEvent.change(field(dialog), { target: { value: 'Ana' } });
    fireEvent.submit(field(dialog).form!);
    fireEvent.click(danger(dialog));
    expect(deletes).toEqual([]);
    fireEvent.change(field(dialog), { target: { value: ' ana souza ' } });
    expect(danger(dialog).getAttribute('aria-disabled')).toBe('false');
    fireEvent.click(danger(dialog));
    fireEvent.click(danger(dialog)); // a double-click deletes once
    await waitFor(() => expect(leave).toHaveBeenCalledWith('/'));
    expect(deletes).toHaveLength(1);
    expect(Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.'))).toEqual([`unbbayes.unsent.anabel.n1.${gone}`]);
    expect(recentNetworks()).toEqual([]);

    cleanup();
    page(NOTHING);
    await waitFor(() => expect(sessionStorage.getItem('unbbayes.notice')).toBeNull()); // the start page shows it, see notices.test.tsx
  });

  it('notes the deleted account before it clears what is kept, for tabs that were offline (#3848)', async () => {
    keepAs('ana', 'n1', [OP]);
    const steps: string[] = [];
    const [set, remove] = [Storage.prototype.setItem, Storage.prototype.removeItem];
    const spies = [
      vi.spyOn(Storage.prototype, 'setItem').mockImplementation(function (this: Storage, key, value) {
        steps.push(`set ${key}`);
        set.call(this, key, value);
      }),
      vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(function (this: Storage, key) {
        steps.push(`remove ${key}`);
        remove.call(this, key);
      }),
    ];
    const { leave } = page(NOTHING);
    const dialog = await open();
    expect(localStorage.getItem(NOTE)).toBeNull();
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    await waitFor(() => expect(leave).toHaveBeenCalled());
    spies.forEach((spy) => spy.mockRestore());
    expect(steps.filter((s) => s.includes('unsent') || s.includes(NOTE)).map((s) => s.replace(/\.gone\d+$/, ''))).toEqual([`set ${NOTE}`, 'remove unbbayes.unsent.ana.n1']);
    expect(localStorage.getItem(NOTE)).not.toBeNull();
  });

  it.each([
    ['refused', refusal(503, 'unavailable')],
    ['lost', () => {
      throw new TypeError('Failed to fetch');
    }],
  ])('notes nothing and clears nothing if the answer is %s (#3848)', async (_what, answer) => {
    keepAs('ana', 'n1', [OP]);
    page(NOTHING, answer as () => Response);
    const dialog = await open();
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    await within(dialog).findByRole('alert');
    expect(localStorage.getItem(NOTE)).toBeNull();
    expect(Object.keys(localStorage).filter((k) => k.startsWith('unbbayes.unsent.ana.'))).toHaveLength(1);
  });

  it('stays open and says so when it fails', async () => {
    const { leave } = page(NOTHING, refusal(503, 'unavailable'));
    const dialog = await open();
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    expect((await within(dialog).findByRole('alert')).textContent).toBe("That didn't work. Try again in a minute.");
    expect(danger(dialog).getAttribute('aria-disabled')).toBe('false');
    expect(leave).not.toHaveBeenCalled();
    fireEvent.keyDown(field(dialog), { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('asks for a fresh sign-in in its own words', async () => {
    page(NOTHING, refusal(403, 'recent_sign_in_required'));
    const dialog = await open();
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    expect(await screen.findByText('To delete your account, first sign in again. This keeps someone else from deleting it if you left a browser open.')).toBeTruthy();
    expect(screen.getAllByRole('dialog')).toHaveLength(1);
  });

  it.each([
    [401, 'login_required', "You've been signed out. Sign in again to go on."],
    [500, '', "That didn't work. Try again in a minute."],
  ])('does not open without knowing what would be deleted (%i)', async (status, code, words) => {
    page(refusal(status, code));
    fireEvent.click(await screen.findByRole('button', { name: 'Delete account…' }));
    expect(await screen.findByText(words)).toBeTruthy();
    expect(screen.queryByRole('dialog', { name: 'Delete account' })).toBeNull();
  });

  it('compares names as people read them', () => {
    expect(sameName('  JOSÉ  lima ', 'José Lima')).toBe(true);
    expect(sameName('Jose\u0301 Lima', 'Jos\u00e9 Lima')).toBe(true);
    expect(sameName('Jose Lima', 'José Lima')).toBe(false);
    expect(sameName('', 'José')).toBe(false);
  });
});

describe('the strip in an open network once the account is gone', () => {
  it.each([
    ['en', 0, "Your account was deleted, so you can't edit this network any more.", 'Sign in'],
    ['en', 1, "Your account was deleted, so you can't edit this network any more. 1 change wasn't saved.", 'Sign in'],
    ['pt', 3, 'Sua conta foi excluída, então você não pode mais editar esta rede. 3 alterações não foram salvas.', 'Entrar'],
  ] as const)('says how many edits were lost (%s, %i)', (locale, lost, words, signIn) => {
    render(<EndedStrip messages={messagesFor(locale)} ended="account-deleted" lost={lost} />);
    const strip = screen.getByRole('alert');
    expect(strip.querySelector('p')!.textContent!.trim()).toBe(words);
    expect(within(strip).getAllByRole('button').map((b) => b.textContent)).toEqual([signIn]);
    expect(within(strip).queryByRole('link')).toBeNull();
  });
});
