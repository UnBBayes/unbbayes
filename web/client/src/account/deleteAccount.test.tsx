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
const BEN = { id: 'ben', name: 'Ben', providers: ['google'], joined: '2026-12-01T10:00:00Z' };
/** Three networks: two shared, of which one has somebody who can edit it. */
const SHARED: Deletion = {
  networks: 3,
  shared: ['Chest clinic', 'Fire alarm'],
  deletedBefore: false,
  handOver: [
    { id: 'n1', name: 'Chest clinic', editors: [BEN] },
    { id: 'n2', name: 'Fire alarm', editors: [] },
  ],
};
const NOTE = 'unbbayes.deleted-account.ana';
const OP = { clientOpId: 'a1', action: 'move_node', args: {}, baseVersion: 1 };

const refusal = (status: number, code: string) => () => Response.json({ code, message: 'no' }, { status });

/** The account page of Ana, with what deleting her account would delete, and the server's answer to doing it. */
function page(what: Deletion | (() => Response), answer: () => Response = () => new Response(null, { status: 204 }), { locale = 'en' as Locale, days = 7 as number | undefined } = {}) {
  const deletes: string[] = [];
  const sent: unknown[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true, deleteRetentionDays: days });
    }
    if (path === '/api/account/deletion') {
      return typeof what === 'function' ? what() : Response.json(what);
    }
    if (path === '/api/account' && init?.method === 'DELETE') {
      deletes.push(path);
      sent.push(JSON.parse(String(init.body)));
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
  return { deletes, sent, leave };
}

async function open(name = 'Delete account') {
  fireEvent.click(await screen.findByRole('button', { name: `${name}…` }));
  return screen.findByRole('dialog', { name });
}

/** What the dialog says will happen. */
const outcome = (dialog: HTMLElement) => dialog.querySelector('[id$="-lead"] [role="status"]')!.textContent;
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

  it('gives every shared network a row, and waits until each one with an editor has a choice (#3825)', async () => {
    const { sent, leave } = page(SHARED);
    const dialog = await open();
    const list = within(dialog).getByRole('combobox', { name: 'Chest clinic' }) as HTMLSelectElement;
    expect(document.activeElement).toBe(list);
    expect([...list.options].map((o) => o.textContent)).toEqual(['Choose…', 'Give to Ben (Google)', 'Delete for everybody']);
    expect(dialog.textContent).toContain('Fire alarm Will be deleted for everybody');
    expect(dialog.textContent).toContain("Nobody who joined Fire alarm can edit it, so you can't give it to anybody.");
    expect(outcome(dialog)).toContain('1 network still needs a choice.This deletes your account and 2 networks.');
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    expect(danger(dialog).getAttribute('aria-disabled')).toBe('true');

    fireEvent.change(list, { target: { value: 'ben' } });
    expect(outcome(dialog)).toBe(
      "This deletes your account and 2 networks. 1 network goes to the person you chose. Your API tokens and the share links of the deleted networks stop working now. This can't be undone.",
    );
    expect(dialog.textContent).toContain('and the deleted networks after 7 days.');
    fireEvent.click(danger(dialog));
    await waitFor(() => expect(leave).toHaveBeenCalled());
    // a network nobody can edit is not a choice and stays out
    expect(sent).toEqual([{ handOver: { n1: 'ben' }, delete: [] }]);
    expect(JSON.parse(sessionStorage.getItem('unbbayes.notice')!).gave).toBe(1);
    expect(sessionStorage.getItem('unbbayes.deletion-choices.ana')).toBeNull();
  });

  it('keeps the choices over a new sign-in and forgets them when the dialog is closed', async () => {
    page(SHARED, refusal(403, 'recent_sign_in_required'));
    let dialog = await open();
    fireEvent.change(within(dialog).getByRole('combobox'), { target: { value: 'delete' } });
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    await screen.findByText(/first sign in again/);
    cleanup();

    page(SHARED);
    dialog = await open();
    expect((within(dialog).getByRole('combobox') as HTMLSelectElement).value).toBe('delete');
    expect(field(dialog).value).toBe('');
    fireEvent.keyDown(field(dialog), { key: 'Escape' });
    expect(sessionStorage.getItem('unbbayes.deletion-choices.ana')).toBeNull();
  });

  it.each([
    ['recipient_full', 'Ben has no room for another network. Choose somebody else, or delete it.'],
    ['not_an_editor', "The person you chose can't edit this network any more. Choose again."],
  ])('says beside the network why nothing happened and takes the choice back (%s)', async (code, words) => {
    page(SHARED, () => Response.json({ code, message: 'no', network: 'n1' }, { status: 409 }));
    const dialog = await open();
    const list = () => within(dialog).getByRole('combobox') as HTMLSelectElement;
    fireEvent.change(list(), { target: { value: 'ben' } });
    fireEvent.change(field(dialog), { target: { value: 'Ana Souza' } });
    fireEvent.click(danger(dialog));
    expect((await within(dialog).findByRole('alert')).textContent).toBe(words);
    expect(list().value).toBe('');
    expect(dialog.textContent).not.toContain('goes to the person you chose');
    expect(document.activeElement).toBe(list());
    expect(field(dialog).value).toBe('Ana Souza');
  });

  it('offers to delete the others at once while more than five have no choice', async () => {
    const handOver = Array.from({ length: 6 }, (_, i) => ({ id: `n${i}`, name: `N${i}`, editors: [BEN] }));
    page({ networks: 6, shared: handOver.map((n) => n.name), deletedBefore: false, handOver });
    const dialog = await open();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Delete the other 6 for everybody' }));
    expect(within(dialog).getAllByRole('combobox').map((l) => (l as HTMLSelectElement).value)).toEqual(Array(6).fill('delete'));
  });

  it('speaks Portuguese, of one network', async () => {
    page({ ...SHARED, networks: 1, handOver: [SHARED.handOver![0]!] }, undefined, { locale: 'pt', days: 1 });
    const dialog = await open('Excluir conta');
    expect(dialog.textContent).toContain('Falta escolher o que fazer com 1 rede.');
    expect(dialog.textContent).toContain('e as redes excluídas, depois de 1 dia.');
    fireEvent.change(within(dialog).getByRole('combobox'), { target: { value: 'ben' } });
    expect(dialog.textContent).toContain('Isto exclui sua conta. 1 rede passa para a pessoa que você escolheu. Seus tokens de API deixam de funcionar agora.');
    expect(dialog.textContent).toContain('excluídos agora.Cancelar');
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
