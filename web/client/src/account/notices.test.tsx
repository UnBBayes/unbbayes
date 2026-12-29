// Where the short messages show (issue #4039): never over a window, and a deleted account at the top of the start page.
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import { findModel } from '../gallery/gallery';
import { OpenedToast } from '../gallery/OpenedToast';
import type { Account, Outcome } from './account';
import { AccountProvider, GREETING_MS, leaveNotice, NOTICE_MS, useAccount, type AccountContextValue } from './AccountProvider';
import { WindowNotices } from './WindowNotices';

const PROVIDERS = [{ id: 'google', name: 'Google' }];
const ANA: Account = { signedIn: true, id: 'ana', displayName: 'Ana Souza', provider: 'google', providers: PROVIDERS };
const GUEST = { signedIn: false, providers: PROVIDERS, guest: { networksUsed: 0, keptDays: 7, limits: { networks: 20 } } } as unknown as Account;
const DONE: Outcome = { kind: 'done', provider: 'google' };
const NOW = new Date().toISOString();
const ASIA = { id: 'asia', name: 'Asia', version: 9, created: NOW, lastChange: NOW };

let says: AccountContextValue;

/** A page with a window that the test opens and closes. */
function Page() {
  says = useAccount();
  const [open, setOpen] = useState(0);
  return (
    <>
      <button onClick={() => setOpen((n) => n + 1)}>Open</button>
      {Array.from({ length: open }, (_, i) => (
        <div key={i} role="dialog" aria-modal="true" aria-label={`Window ${i + 1}`}>
          <WindowNotices />
          <button onClick={() => setOpen(i)}>Done {i + 1}</button>
        </div>
      ))}
    </>
  );
}

function server(account: Account, claimable: () => Response | Promise<Response> = () => Response.json({ guest: [], owned: [] })) {
  return (async (path: string) => {
    switch (path) {
      case '/api/info':
        return Response.json({ service: 's', actions: [], staticBuffersOff: true, signIn: true });
      case '/api/account':
        return Response.json(account);
      case '/api/account/claimable':
        return claimable();
      default:
        return Response.json([]);
    }
  }) as typeof fetch;
}

const toasts = () => document.querySelector('.ub-toasts')!.textContent;
const inWindow = (n = 1) => within(screen.getByRole('dialog', { name: `Window ${n}` })).getByRole('status').textContent;
const press = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const pass = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));
const say = (notice: Parameters<AccountContextValue['notify']>[0]) => act(() => says.notify(notice));

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  vi.useFakeTimers();
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('a message and a window', () => {
  beforeEach(async () => {
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={server(GUEST)}>
        <Page />
      </AccountProvider>,
    );
    await pass(0);
  });

  it('waits until the window is closed, and then has its full time', async () => {
    press('Open');
    say({ text: 'Saved.' });
    await pass(3 * NOTICE_MS);
    expect(document.body.textContent).not.toContain('Saved.');
    press('Done 1');
    expect(toasts()).toContain('Saved.');
    await pass(NOTICE_MS - 1);
    expect(toasts()).toContain('Saved.');
    await pass(1);
    expect(toasts()).toBe('');
  });

  it('steps aside if it was there before, and comes back with the time it had left', async () => {
    say({ text: 'Saved.' });
    await pass(4000);
    press('Open');
    expect(document.body.textContent).not.toContain('Saved.');
    await pass(3 * NOTICE_MS);
    press('Done 1');
    expect(toasts()).toContain('Saved.');
    await pass(NOTICE_MS - 4001);
    expect(toasts()).toContain('Saved.');
    press('Open'); // once more
    await pass(NOTICE_MS);
    press('Done 1');
    expect(toasts()).toContain('Saved.');
    await pass(1);
    expect(toasts()).toBe('');
  });

  it.each([
    ['a problem', { text: 'It failed.', problem: true }],
    ['something taken away', { text: 'It failed.', window: 'now' as const }],
  ])('shows %s in the window at once, in the topmost one, and at the bottom when that closes first', async (_, notice) => {
    press('Open');
    say(notice);
    expect(inWindow()).toContain('It failed.');
    expect(toasts()).toBe('');
    await pass(3 * NOTICE_MS);
    expect(inWindow()).toContain('It failed.');
    press('Open');
    expect(inWindow(2)).toContain('It failed.');
    expect(inWindow(1)).toBe('');
    press('Done 1');
    expect(toasts()).toContain('It failed.');
  });

  it('hides a problem from before while a window is open, and it stays afterwards', async () => {
    say({ text: 'It failed.', problem: true });
    press('Open');
    expect(document.body.textContent).not.toContain('It failed.');
    press('Done 1');
    await pass(3 * NOTICE_MS);
    expect(toasts()).toContain('It failed.');
  });

  it('goes on counting a wait, wherever it shows and also while nobody sees it', async () => {
    say({ text: '', seconds: 30 });
    expect(toasts()).toMatch(/\b30\b/);
    await pass(5000);
    press('Open');
    expect(inWindow()).toBe('');
    await pass(5000);
    press('Done 1');
    expect(toasts()).toMatch(/\b20\b/);
    press('Open');
    await pass(20_000);
    press('Done 1');
    expect(toasts()).toBe('');

    press('Open');
    say({ text: '', seconds: 10 });
    await pass(3000);
    expect(inWindow()).toMatch(/\b7\b/);
    press('Done 1'); // as the gallery's window does by itself
    expect(toasts()).toMatch(/\b7\b/);
    await pass(7000);
    expect(toasts()).toBe('');
  });

  it('lets only the newest wait, which takes an older one out of the window', async () => {
    press('Open');
    say({ text: 'You can only view.', window: 'now' });
    say({ text: 'You can edit.' });
    expect(inWindow()).toBe('');
    say({ text: 'You can still edit.' });
    press('Done 1');
    expect(toasts()).toContain('You can still edit.');
    expect(toasts()).not.toContain('You can edit.');
  });
});

it('the credit of a gallery model waits for a window like the others', async () => {
  const messages = messagesFor('en');
  render(
    <AccountProvider messages={messages} fetcher={server(GUEST)}>
      <Page />
      <OpenedToast messages={messages} model={findModel('asia')!} />
    </AccountProvider>,
  );
  await pass(0);
  expect(toasts()).toContain('Credit:');
  press('Open');
  expect(document.body.textContent).not.toContain('Credit:');
  press('Done 1');
  expect(toasts()).toContain('Credit:');
});

/** The start page. */
function start(locale: Locale, account: Account, outcome: Outcome | null = null, claimable?: () => Response | Promise<Response>) {
  const messages = messagesFor(locale);
  const fetcher = server(account, claimable);
  return render(
    <AccountProvider messages={messages} fetcher={fetcher} outcome={outcome}>
      <App messages={messages} fetcher={fetcher} open={vi.fn()} />
    </AccountProvider>,
  );
}

describe('a deleted account', () => {
  it.each([
    ['en', 'Your account was deleted. Your share links and API tokens no longer work.', 'Close'],
    ['pt', 'Sua conta foi excluída. Seus links de compartilhamento e tokens de API não funcionam mais.', 'Fechar'],
  ] as const)('is confirmed at the top in %s until it is closed; then the line for guests comes', async (locale, text, close) => {
    leaveNotice({ text: 'x', accountDeleted: true });
    start(locale, GUEST);
    const region = document.querySelector('main.home')!.firstElementChild!;
    expect(region.getAttribute('role')).toBe('status');
    expect(region.textContent, 'the region is there before its text').toBe('');
    const guests = () => screen.queryByRole('complementary', { name: messagesFor(locale).account.guestBannerLabel });
    await pass(0);
    expect(document.querySelector('main.home')!.firstElementChild).toBe(region);
    expect(region.textContent).toContain(text);
    expect(region.querySelector('strong')!.textContent).toBe(text.slice(0, text.indexOf('.') + 1));
    expect(guests()).toBeNull();
    expect(toasts()).toBe('');
    await pass(10_000);
    expect(region.textContent).toContain(text);
    fireEvent.click(within(region as HTMLElement).getByRole('button', { name: close }));
    expect(region.textContent).toBe('');
    expect(guests()).toBeTruthy();

    cleanup();
    start(locale, GUEST);
    await pass(0);
    expect(document.body.textContent).not.toContain(text);
  });
});

it('a problem that the page before left comes after its region', async () => {
  leaveNotice({ text: 'It failed.', problem: true });
  // what the region had in it when it came
  const added: string[] = [];
  const append = Element.prototype.appendChild;
  const spy = vi.spyOn(Element.prototype, 'appendChild').mockImplementation(function (this: Element, node) {
    if (node instanceof Element && node.getAttribute('role') === 'alert') {
      added.push(node.textContent!);
    }
    return append.call(this, node) as typeof node;
  });
  start('en', GUEST);
  await pass(0);
  spy.mockRestore();
  expect(added).toEqual(['']);
  expect(document.querySelector('.ub-toasts [role=alert]')!.textContent).toContain('It failed.');
});

describe('Signed in as …', () => {
  const hello = 'Signed in as Ana Souza.';
  const later = (ms: number, answer: () => Response) => () => new Promise<Response>((resolve) => setTimeout(() => resolve(answer()), ms));
  const kept = () => screen.queryByRole('dialog', { name: 'Keep the networks you made here?' });

  it('stands in the window that offers to keep networks, and not at the bottom', async () => {
    start('en', ANA, DONE, later(1500, () => Response.json({ guest: [ASIA], owned: [] })));
    await pass(1499);
    expect(document.body.textContent).not.toContain(hello);
    await pass(1);
    const dialog = kept()!;
    expect(dialog.querySelector('h2')!.nextElementSibling!.textContent).toBe(hello);
    expect(document.getElementById(dialog.getAttribute('aria-describedby')!.split(' ')[0]!)!.textContent).toBe(hello);
    fireEvent.click(within(dialog).getByRole('button', { name: 'Not now' }));
    await pass(NOTICE_MS);
    expect(document.body.textContent).not.toContain(hello);
  });

  it('comes at the bottom after 2 seconds, and goes when the window comes later', async () => {
    start('en', ANA, DONE, later(GREETING_MS + 500, () => Response.json({ guest: [ASIA], owned: [] })));
    await pass(GREETING_MS - 1);
    expect(toasts()).toBe('');
    await pass(1);
    expect(toasts()).toContain(hello);
    await pass(500);
    expect(kept()).toBeTruthy();
    fireEvent.click(within(kept()!).getByRole('button', { name: 'Not now' }));
    expect(toasts()).toBe('');
  });

  it.each([
    ['there is nothing to keep', () => Response.json({ guest: [], owned: [] })],
    ['the question fails', () => new Response('', { status: 503 })],
  ])('comes at once if %s', async (_, answer) => {
    start('en', ANA, DONE, later(300, answer));
    await pass(300);
    expect(toasts()).toContain(hello);
    await pass(NOTICE_MS);
    expect(toasts()).toBe('');
  });

  it.each([
    ['a problem', { text: 'It failed.', problem: true }],
    ['any other message', { text: 'It is saved now.' }],
  ])('never takes the place of %s that came while it waited', async (_, notice) => {
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={server(ANA, later(1500, () => Response.json({ guest: [], owned: [] })))} outcome={DONE}>
        <Page />
      </AccountProvider>,
    );
    await pass(500);
    say(notice);
    await pass(GREETING_MS);
    expect(toasts()).toContain(notice.text);
    expect(toasts()).not.toContain(hello);
  });
});
