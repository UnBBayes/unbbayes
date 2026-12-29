import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import type { Account, Outcome } from './account';
import { AccountProvider } from './AccountProvider';
import { claimFailure, tickedAtFirst, type Claimable } from './claim';
import { EndedStrip } from './SessionStrips';

const ANA: Account = { signedIn: true, id: 'ana', displayName: 'Ana', provider: 'google', providers: [{ id: 'google', name: 'Google' }] };
const DONE: Outcome = { kind: 'done', provider: 'google' };
const NOW = new Date().toISOString();
const ASIA = { id: 'asia', name: 'Asia', version: 9, created: NOW, lastChange: NOW };
const BLANK = { id: 'blank', name: 'Untitled', version: 2, created: NOW, lastChange: NOW };

/** A server on which Ana is signed in, and this browser has made `guest` before. `claim` answers each claim. */
function server(guest: object[], claim: (id: string) => Response = () => Response.json({ id: 'x', version: 1 }), account = ANA) {
  const calls: { path: string; init?: RequestInit }[] = [];
  const fetcher = (async (path: string, init?: RequestInit) => {
    calls.push({ path, init });
    if (path === '/api/info') {
      return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true });
    }
    if (path === '/api/account') {
      return Response.json(account);
    }
    if (path === '/api/account/claimable') {
      // the server's rule: an owner token counts if it is the right one
      const { owned } = JSON.parse(init!.body as string) as { owned: Record<string, string> };
      return Response.json({ guest, owned: Object.keys(owned).filter((id) => owned[id] === 'right') });
    }
    const claimed = /^\/api\/networks\/(.*)\/claim$/.exec(path);
    return claimed ? claim(claimed[1]) : Response.json([]);
  }) as typeof fetch;
  const claims = () => calls.filter((c) => c.path.endsWith('/claim')).map((c) => c.path.split('/')[3]);
  return { calls, claims, fetcher };
}

function home(fetcher: typeof fetch, outcome: Outcome | null = DONE, locale: Locale = 'en') {
  const messages = messagesFor(locale);
  const reload = vi.fn();
  render(
    <AccountProvider messages={messages} fetcher={fetcher} outcome={outcome} reload={reload}>
      <App messages={messages} fetcher={fetcher} open={vi.fn()} />
      {new URLSearchParams(location.search).has('network') && <EndedStrip messages={messages} ended="no-access" />}
    </AccountProvider>,
  );
  return reload;
}

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});
afterEach(() => {
  cleanup();
  history.replaceState(null, '', '/');
});

describe('keeping the networks from before the sign-in (#1348)', () => {
  it('is offered right after signing in, all chosen but an unnamed empty one, and moves the chosen ones', async () => {
    const { claims, calls, fetcher } = server([ASIA, BLANK]);
    const reload = home(fetcher);
    const dialog = await screen.findByRole('dialog', { name: 'Keep the networks you made here?' });
    const boxes = within(dialog).getAllByRole('checkbox') as HTMLInputElement[];
    expect(boxes.map((b) => b.checked)).toEqual([true, false]);
    expect(document.activeElement).toBe(within(dialog).getByRole('button', { name: 'Keep 1 network' }));
    fireEvent.click(boxes[1]);
    const lists = () => calls.filter((c) => c.path.startsWith('/api/networks?')).length;
    const before = lists();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Keep 2 networks' }));
    expect(await screen.findByText("Kept 2 networks. They're in My networks.")).toBeTruthy();
    expect(claims()).toEqual(['asia', 'blank']);
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.queryByText(/from before you signed in/)).toBeNull();
    await waitFor(() => expect(lists()).toBe(before + 2)); // their own and those shared with them, so that they show
    expect(reload).not.toHaveBeenCalled();
  });

  it('calls off the way back to Share when it is put off', async () => {
    sessionStorage.setItem('unbbayes.share', 'asia');
    home(server([ASIA]).fetcher);
    const dialog = await screen.findByRole('dialog', { name: 'Keep the networks you made here?' });
    expect(sessionStorage.getItem('unbbayes.share')).toBe('asia');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Not now' }));
    expect(sessionStorage.getItem('unbbayes.share')).toBeNull();
  });

  it('can wait: the start page says how many there are and opens the dialog again', async () => {
    const { claims, fetcher } = server([ASIA, BLANK]);
    home(fetcher);
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Not now' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    const strip = screen.getByRole('complementary', { name: 'Networks from before you signed in' });
    expect(strip.textContent).toContain('2 networks from before you signed in.');
    fireEvent.click(within(strip).getByRole('button', { name: 'Keep…' }));
    expect(screen.getByRole('dialog')).toBeTruthy();
    expect(claims()).toEqual([]);
  });

  it('is not offered by itself on a later visit, nor with nothing to keep, nor to a guest', async () => {
    home(server([ASIA]).fetcher, null);
    expect(await screen.findByText('1 network from before you signed in. Guest networks are deleted 7 days after their last edit.')).toBeTruthy();
    expect(screen.queryByRole('dialog')).toBeNull();
    cleanup();
    const none = server([]);
    home(none.fetcher);
    await waitFor(() => expect(none.calls.some((c) => c.path === '/api/account/claimable')).toBe(true));
    await screen.findByText('Signed in as Ana.');
    expect(screen.queryByRole('dialog')).toBeNull();
    cleanup();
    const guest = server([ASIA], undefined, { signedIn: false, providers: ANA.providers });
    home(guest.fetcher, null);
    await screen.findByRole('button', { name: 'Sign in' });
    expect(guest.calls.some((c) => c.path === '/api/account/claimable')).toBe(false);
  });

  it('sends the owner token of a network from before accounts, and forgets it afterwards', async () => {
    localStorage.setItem('unbbayes.recent', JSON.stringify(['old', 'taken', 'linked'].map((id) => ({ id, name: `The ${id}`, openedAt: NOW }))));
    localStorage.setItem('unbbayes.owner.old', 'right');
    localStorage.setItem('unbbayes.owner.taken', 'wrong');
    const { calls, claims, fetcher } = server([]);
    home(fetcher);
    const dialog = await screen.findByRole('dialog');
    // not the one somebody else has, nor the one it only has the link of
    expect(within(dialog).getAllByRole('checkbox')).toHaveLength(1);
    expect(within(dialog).getByText('The old')).toBeTruthy();
    fireEvent.click(within(dialog).getByRole('checkbox'));
    expect(JSON.parse(calls.find((c) => c.path === '/api/account/claimable')!.init!.body as string)).toEqual({ owned: { old: 'right', taken: 'wrong' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Keep 1 network' }));
    await screen.findByText("Kept 1 network. It's in My networks.");
    expect(claims()).toEqual(['old']);
    expect((calls.find((c) => c.path.endsWith('/claim'))!.init!.headers as Record<string, string>)['X-Owner-Token']).toBe('right');
    expect(localStorage.getItem('unbbayes.owner.old')).toBeNull();
  });

  it('says which one could not be moved and why, and tries only that one again', async () => {
    let broken = true;
    const { claims, fetcher } = server([ASIA, { ...ASIA, id: 'sprinkler', name: 'Sprinkler' }], (id) =>
      id === 'sprinkler' && broken ? Response.json({ code: 'storage_error', message: 'no' }, { status: 503 }) : Response.json({ id, version: 1 }));
    home(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Keep 2 networks' }));
    expect(await screen.findByText(`Kept 1 of 2. "Sprinkler" couldn't be moved: the server had a problem. Try again.`)).toBeTruthy();
    expect(screen.getAllByRole('checkbox')).toHaveLength(1);
    broken = false;
    fireEvent.click(screen.getByRole('button', { name: 'Keep 1 network' }));
    await screen.findByText("Kept 1 network. It's in My networks.");
    expect(claims()).toEqual(['asia', 'sprinkler', 'sprinkler']);
  });

  it('asks to sign in again if the sign-in ended meanwhile', async () => {
    const { fetcher } = server([ASIA], () => Response.json({ code: 'login_required', message: 'no' }, { status: 401 }));
    home(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Keep 1 network' }));
    expect(await screen.findByText(messagesFor('en').account.signedOutElsewhere)).toBeTruthy();
    expect(screen.queryByText('Keep the networks you made here?')).toBeNull();
  });

  it('opens the network the editor was refused, once it is the account\'s', async () => {
    history.replaceState(null, '', '/?network=asia');
    const { fetcher } = server([ASIA]);
    const reload = home(fetcher);
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Not now' }));
    // not "You no longer have access"
    const strip = screen.getByText('This network is from before you signed in. Keep it to open it with your account.').closest('[role="alert"]') as HTMLElement;
    fireEvent.click(within(strip).getByRole('button', { name: 'Keep…' }));
    fireEvent.click(screen.getByRole('button', { name: 'Keep 1 network' }));
    await waitFor(() => expect(reload).toHaveBeenCalledTimes(1));
    // the message goes along to the new page (#4039)
    expect(sessionStorage.getItem('unbbayes.notice')).toContain("Kept 1 network. It's in My networks.");
  });

  it.each(['Keep 1 network', 'Not now'])('opens it also when another one failed first, once the dialog is closed (%s)', async (then) => {
    history.replaceState(null, '', '/?network=asia');
    let broken = true;
    const { fetcher } = server([ASIA, { ...ASIA, id: 'sprinkler', name: 'Sprinkler' }], (id) =>
      id === 'sprinkler' && broken ? Response.json({ code: 'storage_error', message: 'no' }, { status: 503 }) : Response.json({ id, version: 1 }));
    const reload = home(fetcher);
    fireEvent.click(await screen.findByRole('button', { name: 'Keep 2 networks' }));
    await screen.findByText(/^Kept 1 of 2/);
    expect(reload).not.toHaveBeenCalled(); // the message would be gone
    broken = false;
    fireEvent.click(screen.getByRole('button', { name: then }));
    await waitFor(() => expect(reload).toHaveBeenCalledTimes(1));
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('stays open, with the focus, while it moves them', async () => {
    let answer: (response: Response) => void = () => undefined;
    const { claims, fetcher } = server([ASIA], () => new Promise<Response>((resolve) => (answer = resolve)) as unknown as Response);
    home(fetcher);
    const go = await screen.findByRole<HTMLButtonElement>('button', { name: 'Keep 1 network' });
    fireEvent.click(go);
    await waitFor(() => expect(claims()).toEqual(['asia']));
    expect(go.disabled).toBe(false); // a browser takes the focus from a disabled button
    expect(go.getAttribute('aria-disabled')).toBe('true');
    fireEvent.click(go);
    fireEvent.keyDown(go, { key: 'Escape' });
    expect(claims()).toEqual(['asia']);
    expect(screen.getByRole('dialog')).toBeTruthy();
    answer(Response.json({ code: 'storage_error', message: 'no' }, { status: 503 }));
    await screen.findByText(/^Kept 0 of 1/);
    fireEvent.keyDown(go, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it.each([['en', 'Keep'], ['pt', 'Manter']] as const)('has in %s a button without a number, turned off, when nothing is ticked (#3448)', async (locale, name) => {
    home(server([{ ...BLANK, name: null }]).fetcher, DONE, locale);
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByRole<HTMLButtonElement>('button', { name }).disabled).toBe(true);
  });

  it('has the focus also when nothing is chosen, so Escape closes it', async () => {
    home(server([BLANK]).fetcher);
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByRole<HTMLButtonElement>('button', { name: /^Keep/ }).disabled).toBe(true);
    expect(document.activeElement).toBe(within(dialog).getByRole('button', { name: 'Not now' }));
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  /** This browser also holds the key of a network from before accounts. */
  const classExample = () => {
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id: 'old', name: 'Class example', openedAt: NOW }]));
    localStorage.setItem('unbbayes.owner.old', 'right');
  };
  const about = (dialog: HTMLElement) => {
    expect(dialog.getAttribute('aria-describedby')).toBe('keep-who keep-about');
    return document.getElementById('keep-about')!.textContent!;
  };
  const rows = (dialog: HTMLElement) => within(dialog).getAllByRole('listitem').map((li) => [li.textContent, within(li).getByRole<HTMLInputElement>('checkbox').checked]);

  it.each([
    ['en', 'open by link', '"Open by link" networks become private: their present link stops working for everyone else at once. You can share them again with a new link.', "Guest networks you don't keep are deleted 7 days after their last edit. You can't open them while signed in.", 'Guest networks are deleted 7 days after their last edit.'],
    ['pt', 'aberta por link', 'As redes "abertas por link" passam a ser privadas: o link atual deixa de funcionar para todos os outros na hora. Você pode compartilhá-las de novo com um link novo.', 'As redes de visitante que você não mantiver são excluídas 7 dias depois da última edição. Você não consegue abri-las com a conta aberta.', 'As redes de visitante são excluídas 7 dias depois da última edição.'],
  ] as const)('does not tick a network from before accounts, and says in %s what keeping it does (#3448)', async (locale, mark, linksStop, notKept, expire) => {
    const words = messagesFor(locale).account;
    classExample();
    home(server([ASIA]).fetcher, DONE, locale);
    let dialog = await screen.findByRole('dialog');
    expect(rows(dialog)).toEqual([[expect.stringContaining('Asia'), true], [`Class example${mark}`, false]]);
    expect(about(dialog)).toContain(linksStop);
    expect(about(dialog)).toContain(notKept);
    fireEvent.click(within(dialog).getByRole('button', { name: words.notNow }));
    expect(screen.getByRole('complementary', { name: words.keepLabel }).textContent).toContain(`${words.fromBefore(2)} ${expire}`);
    cleanup();
    // only guest networks: nothing about links
    localStorage.clear();
    home(server([ASIA]).fetcher, DONE, locale);
    dialog = await screen.findByRole('dialog');
    expect(about(dialog)).not.toContain(linksStop);
    expect(about(dialog)).toContain(notKept);
    cleanup();
    // only one from before accounts: nothing about 7 days, in the dialog and on the strip
    classExample();
    home(server([]).fetcher, DONE, locale);
    dialog = await screen.findByRole('dialog');
    expect(about(dialog)).toContain(linksStop);
    expect(about(dialog)).not.toContain(notKept);
    fireEvent.click(within(dialog).getByRole('button', { name: words.notNow }));
    expect(screen.getByRole('complementary', { name: words.keepLabel }).textContent).not.toContain(expire);
  });

  it.each([
    ['en', "Only your account can open the networks you keep. On a shared computer, untick any that aren't yours."],
    ['pt', 'Só a sua conta poderá abrir as redes que você mantiver. Em um computador compartilhado, desmarque as que não são suas.'],
  ] as const)('always says in %s that only the account opens them afterwards, last before the buttons (#3448)', async (locale, text) => {
    home(server([ASIA]).fetcher, DONE, locale);
    const dialog = await screen.findByRole('dialog');
    expect(about(dialog).endsWith(text)).toBe(true);
    expect(document.getElementById('keep-about')!.nextElementSibling!.nextElementSibling!.className).toBe('keep-actions'); // after the place for messages
  });

  it.each([
    ['sprinkler', ['Sprinkleropen now', 'Asianow', 'Class exampleopen by link'], true],
    ['old', ['Class exampleopen by link · open now', 'Asianow', 'Sprinklernow'], false],
  ])('puts the network that is open first, as open now (%s) (#3448)', async (open, texts, ticked) => {
    history.replaceState(null, '', `/?network=${open}`);
    classExample();
    home(server([ASIA, { ...ASIA, id: 'sprinkler', name: 'Sprinkler' }]).fetcher);
    const shown = rows(await screen.findByRole('dialog'));
    expect(shown.map(([text]) => text)).toEqual(texts);
    expect(shown[0][1]).toBe(ticked);
  });

  it('reads in Portuguese', async () => {
    home(server([ASIA]).fetcher, DONE, 'pt');
    const dialog = await screen.findByRole('dialog', { name: 'Manter as redes que você criou aqui?' });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Manter 1 rede' }));
    expect(await screen.findByText('1 rede mantida. Ela está em Minhas redes.')).toBeTruthy();
    expect(messagesFor('pt').account.keptSome(1, 2, ['Asia'], 'gone')).toBe('1 de 2 mantidas. Não foi possível mover "Asia": excluída ou mantida por outra pessoa.');
  });

  it('knows what is worth keeping, and what a failure means', () => {
    const network = (name: string | null, version: number | null, openByLink = false): Claimable => ({ id: 'n', name, version, lastChange: null, openByLink });
    expect(tickedAtFirst(network('Untitled', 2), ['Untitled'])).toBe(false);
    expect(tickedAtFirst(network(null, 1), ['Untitled'])).toBe(false);
    expect(tickedAtFirst(network('Untitled', 3), ['Untitled'])).toBe(true);
    expect(tickedAtFirst(network('Asia', 1), ['Untitled'])).toBe(true);
    expect(tickedAtFirst(network('Asia', null, true), ['Untitled'])).toBe(false);
    expect(claimFailure(new Error('offline'))).toBe('failed');
  });
});
