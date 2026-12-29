import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AccountProvider } from '../account/AccountProvider';
import { App } from '../App';
import { messagesFor, type Locale } from '../i18n';
import type { Account } from '../account/account';
import { SignInDialog, type DialogReason } from '../account/SignInDialog';
import { NARROW } from '../shell/MoreMenu';
import { TopBar } from '../shell/Shell';
import { PrivacyProvider } from './PrivacyProvider';

const NOTICE = 'https://uni.example/privacy';
const COUNTER = 'https://count.example/count';

/** A server whose /api/info says this, besides what every server says. */
function server(info: Record<string, unknown>) {
  return (async (path: string) => {
    if (path === '/api/info') {
      return Response.json({ service: 'unbbayes-web-server', actions: ['query'], staticBuffersOff: true, version: '1.2.0', coreVersion: '4.50', ...info });
    }
    if (path === '/api/account') {
      return Response.json({ signedIn: false, providers: [{ id: 'google', name: 'Google' }] });
    }
    return Response.json([]);
  }) as typeof fetch;
}

function show(info: Record<string, unknown>, path = '/', locale: Locale = 'en') {
  const messages = messagesFor(locale);
  const fetcher = server(info);
  return render(
    <AccountProvider messages={messages} fetcher={fetcher}>
      <PrivacyProvider messages={messages}>
        <App messages={messages} fetcher={fetcher} path={path} />
      </PrivacyProvider>
    </AccountProvider>,
  );
}

const bar = () => screen.queryByRole('region', { name: 'Cookies' });
const footer = () => screen.queryByRole('contentinfo');

beforeEach(() => localStorage.clear());
afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('without a privacy notice', () => {
  it.each([
    ['sign-in off', {}],
    // the server never says this; if it did, a site without accounts still shows nothing new
    ['sign-in off and an address', { privacyNotice: NOTICE }],
    ['sign-in on and no address', { signIn: true }],
  ])('%s: no footer, no bar, and the note of before', async (_, info) => {
    show({ ...info, analytics: COUNTER });
    expect((await screen.findByRole('link', { name: 'What it counts and stores' })).getAttribute('href')).toBe(messagesFor('en').privacyUrl);
    await waitFor(() => expect(screen.getByTestId('versions').closest('.home-status')).toBeTruthy());
    expect(bar()).toBeNull();
    expect(footer()).toBeNull();
    expect(document.querySelector('.page-top')).toBeNull();
    expect(document.body.innerHTML).not.toContain(NOTICE);
  });

  it('the Help menu has only the guide and the shortcuts', async () => {
    const messages = messagesFor('en');
    render(
      <AccountProvider messages={messages} fetcher={server({ signIn: true })}>
        <PrivacyProvider messages={messages}>
          <TopBar messages={messages} title="Asia" onShortcuts={() => undefined} />
        </PrivacyProvider>
      </AccountProvider>,
    );
    await screen.findByRole('button', { name: 'Sign in' });
    fireEvent.keyDown(screen.getByRole('button', { name: 'Help' }), { key: 'Enter' });
    expect((await screen.findAllByRole('menuitem')).length).toBe(2);
  });
});

describe('with a privacy notice', () => {
  const ON = { signIn: true, privacyNotice: NOTICE };

  it.each(['/', '/account', '/account/tokens', '/n/abc'])('%s has the footer, with the links as designed', async (path) => {
    show(ON, path);
    const site = within(await screen.findByRole('contentinfo', { name: 'About this site' }));
    expect(site.getAllByRole('link').map((a) => [a.firstChild!.textContent, a.getAttribute('href')])).toEqual([
      ['Privacy', NOTICE],
      ['Licence', 'https://github.com/UnBBayes/unbbayes/blob/main/LICENSE.txt'],
      ['Source', 'https://github.com/UnBBayes/unbbayes'],
      ['User guide', messagesFor('en').userGuideUrl],
    ]);
    expect((await site.findByTestId('versions')).textContent).toContain('1.2.0');
    expect(screen.getAllByTestId('versions')).toHaveLength(1);
  });

  it('names the terms of use after the cookies, only where the server has them (#3863)', async () => {
    document.documentElement.lang = 'pt';
    show({ ...ON, termsOfUse: '/terms' });
    const site = within(await screen.findByRole('contentinfo'));
    expect(site.getAllByRole('listitem').map((li) => (li.querySelector('a, button') as Element).firstChild!.textContent)).toEqual([
      'Privacy', 'Cookies', 'Terms of use', 'Licence', 'Source', 'User guide',
    ]);
    expect(site.getByRole('link', { name: /Terms of use/ }).getAttribute('href')).toBe('/terms?lang=pt');
    document.documentElement.lang = '';
  });

  it('the Help menu has the terms at the same place (#3863)', async () => {
    const messages = messagesFor('pt');
    render(
      <AccountProvider messages={messages} fetcher={server({ ...ON, termsOfUse: 'https://uni.example/terms' })}>
        <PrivacyProvider messages={messages}>
          <TopBar messages={messages} title="Asia" onShortcuts={() => undefined} />
        </PrivacyProvider>
      </AccountProvider>,
    );
    await screen.findByRole('region', { name: 'Cookies' });
    fireEvent.keyDown(screen.getByRole('button', { name: 'Ajuda' }), { key: 'Enter' });
    const items = await screen.findAllByRole('menuitem');
    expect(items.slice(2).map((i) => i.textContent)).toEqual(['Privacidade', 'Cookies', 'Termos de uso', 'Licença', 'Código-fonte']);
    expect(items[4].getAttribute('href')).toBe('https://uni.example/terms');
  });

  it.each([
    ['en', 'By signing in, you accept the Terms of use'],
    ['pt', 'Ao entrar, você aceita os Termos de uso'],
  ] as const)('the sign-in dialog says that people accept the terms, and nothing without terms (#3863, %s)', (locale, line) => {
    const messages = messagesFor(locale);
    const dialog = (terms?: string) =>
      render(<SignInDialog messages={messages} account={null} reason={{ kind: 'start' }} refresh={async () => null} termsOfUse={terms} onClose={() => undefined} />);
    dialog();
    expect(document.body.textContent).not.toContain(messages.privacy.terms);
    cleanup();
    dialog('/terms?lang=pt');
    expect(document.body.textContent).toContain(line);
    const link = screen.getByRole('link', { name: new RegExp(`^${messages.privacy.terms}`) });
    expect([link.getAttribute('href'), link.getAttribute('target')]).toEqual(['/terms?lang=pt', '_blank']);
  });

  it.each([
    ['en', 'To make an account, you must be at least 17.'],
    ['pt', 'Para criar uma conta, é preciso ter pelo menos 17 anos.'],
  ] as const)('the sign-in dialog says the minimum age above the buttons, only on the public copy and to whoever is not signed in (#3892, %s)', (locale, line) => {
    const messages = messagesFor(locale);
    const guest: Account = { signedIn: false, providers: [{ id: 'google', name: 'Google' }] };
    const dialog = (account: Account, termsOfUse: string | null, reason: DialogReason = { kind: 'start' }) => {
      cleanup();
      render(<SignInDialog messages={messages} account={account} reason={reason} refresh={async () => null} termsOfUse={termsOfUse} onClose={() => undefined} />);
      return screen.getByRole('dialog');
    };
    const shown = dialog(guest, `/terms?lang=${locale}`);
    const text = within(shown).getByText(line);
    expect(text.compareDocumentPosition(within(shown).getByRole('button', { name: /Google/ })) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(shown.getAttribute('aria-describedby')!.split(' ')).toContain(text.id);
    expect(dialog(guest, 'https://uni.example/terms').textContent).not.toContain('17');
    expect(dialog(guest, null).textContent).not.toContain('17');
    const ana: Account = { ...guest, signedIn: true, identities: [{ provider: 'google', linkedAt: '2026-12-20T10:00:00Z' }] };
    expect(dialog(ana, '/terms', { kind: 'again' }).textContent).not.toContain('17');
  });

  it('/account links it at the top (#3830)', async () => {
    show(ON, '/account');
    const link = await within(await screen.findByRole('main')).findByRole('link', { name: /^Privacy notice ?\(opens in a new tab\)/ });
    expect(link.getAttribute('href')).toBe(NOTICE);
  });

  it("the server's own page opens in the editor's language (#3830)", async () => {
    document.documentElement.lang = 'pt';
    show({ ...ON, privacyNotice: '/privacy' });
    const site = within(await screen.findByRole('contentinfo'));
    expect(site.getByRole('link', { name: /Privacy/ }).getAttribute('href')).toBe('/privacy?lang=pt');
    document.documentElement.lang = '';
  });

  it('the bar replaces the note of the start page, and says that visits are counted only where they are', async () => {
    show({ ...ON, analytics: COUNTER });
    const region = await screen.findByRole('region', { name: 'Cookies' });
    expect(region.textContent).toContain('No ads. Page views are counted without cookies.');
    expect(within(region).getByRole('link', { name: /Privacy notice/ }).getAttribute('href')).toBe(NOTICE);
    expect(screen.queryByText(messagesFor('en').privacyNote, { exact: false })).toBeNull();
    cleanup();
    show(ON);
    expect((await screen.findByRole('region', { name: 'Cookies' })).textContent).not.toContain('Page views');
  });

  it('comes first in the tab order, takes no focus, and goes with OK until somebody asks for it', async () => {
    show(ON);
    const region = await screen.findByRole('region', { name: 'Cookies' });
    expect(document.activeElement).toBe(document.body);
    expect(document.querySelector('a[href], button, input')!.closest('section')).toBe(region);
    expect(within(region).getAllByRole('button')).toHaveLength(1);
    fireEvent.click(within(region).getByRole('button', { name: 'OK' }));
    expect(bar()).toBeNull();
    const top = document.activeElement!;
    expect(top.className).toBe('page-top');
    expect(top.compareDocumentPosition(document.querySelector('header')!)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);

    cleanup();
    show(ON);
    fireEvent.click(within(await screen.findByRole('contentinfo')).getByRole('button', { name: 'Cookies' }));
    expect(document.activeElement).toBe(bar());
  });

  it('gives the focus back to whoever asked for it', async () => {
    localStorage.setItem('unbbayes.cookie-bar', '1');
    show(ON);
    const cookies = within(await screen.findByRole('contentinfo')).getByRole('button', { name: 'Cookies' });
    cookies.focus();
    fireEvent.click(cookies);
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    expect(document.activeElement).toBe(cookies);
  });

  it.each([[false, 'Help'], [true, 'More']])("the editor's Help has the site's links, with a short bar (%s) or the whole one", async (short, menu) => {
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: short && query === NARROW, addEventListener: () => {}, removeEventListener: () => {} }));
    const messages = messagesFor('en');
    render(
      <AccountProvider messages={messages} fetcher={server(ON)}>
        <PrivacyProvider messages={messages}>
          <TopBar messages={messages} title="Asia" commands={[]} onShortcuts={() => {}} />
        </PrivacyProvider>
      </AccountProvider>,
    );
    await screen.findByRole('region', { name: 'Cookies' });
    fireEvent.keyDown(screen.getByRole('button', { name: menu }), { key: 'Enter' });
    if (short) {
      fireEvent.click(screen.getByRole('menuitem', { name: 'Help' }));
    }
    const links = screen.getAllByRole('menuitem').filter((i) => /^(Privacy|Cookies|Licence|Source)$/.test(i.textContent!));
    expect(links.map((i) => [i.textContent, i.getAttribute('href')])).toEqual([
      ['Privacy', NOTICE],
      ['Cookies', null],
      ['Licence', 'https://github.com/UnBBayes/unbbayes/blob/main/LICENSE.txt'],
      ['Source', 'https://github.com/UnBBayes/unbbayes'],
    ]);
    vi.unstubAllGlobals();
  });

  it('comes back when the choices have changed', async () => {
    localStorage.setItem('unbbayes.cookie-bar', '0');
    show(ON);
    expect(await screen.findByRole('region', { name: 'Cookies' })).toBeTruthy();
  });

  it('closes also where the browser keeps nothing', async () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('storage off');
    });
    show(ON);
    fireEvent.click(await screen.findByRole('button', { name: 'OK' }));
    expect(bar()).toBeNull();
  });

  it('is in Portuguese too', async () => {
    show(ON, '/', 'pt');
    const site = await screen.findByRole('contentinfo', { name: 'Sobre este site' });
    expect(site.textContent).toMatch(/Privacidade.*Cookies.*Licença.*Código-fonte/);
    expect(bar()!.textContent).toContain('Sem anúncios.');
  });

  it('is what the sign-in dialog links', async () => {
    show(ON);
    fireEvent.click(await screen.findByRole('button', { name: 'Sign in' }));
    expect(within(screen.getByRole('dialog')).getByRole('link', { name: /Privacy notice/ }).getAttribute('href')).toBe(NOTICE);
  });

  it('the Help menu of the editor has the same links, and its Cookies shows the bar', async () => {
    localStorage.setItem('unbbayes.cookie-bar', '1');
    const messages = messagesFor('en');
    render(
      <AccountProvider messages={messages} fetcher={server(ON)}>
        <PrivacyProvider messages={messages}>
          <TopBar messages={messages} title="Asia" onShortcuts={() => undefined} />
        </PrivacyProvider>
      </AccountProvider>,
    );
    await screen.findByRole('button', { name: 'Sign in' });
    fireEvent.keyDown(screen.getByRole('button', { name: 'Help' }), { key: 'Enter' });
    expect((await screen.findAllByRole('menuitem')).slice(2).map((i) => [i.textContent, i.getAttribute('href')])).toEqual([
      ['Privacy', NOTICE],
      ['Cookies', null],
      ['Licence', 'https://github.com/UnBBayes/unbbayes/blob/main/LICENSE.txt'],
      ['Source', 'https://github.com/UnBBayes/unbbayes'],
    ]);
    fireEvent.click(screen.getByRole('menuitem', { name: 'Cookies' }));
    await waitFor(() => expect(document.activeElement).toBe(bar()));
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Help' }));
  });
});

// The bar speaks for what the site stores, so what it stores has to be on the list (#1341). The browser test
// e2e-auth/privacy.e2e.ts compares the list with a real browser; this one finds a key that no browser test comes across.
it('every key that the editor stores is in the privacy inventory', () => {
  const inventory = readFileSync('../../docs/privacy-inventory-web.yaml', 'utf8');
  const listed = [...inventory.matchAll(/^ {2}- key: "?([^"\n]+?)"?$/gm)].map((m) => m[1]!);
  const files = (readdirSync('src', { recursive: true }) as string[]).filter((f) => /\.tsx?$/.test(f) && !f.includes('.test.'));
  const used = new Set(files.flatMap((f) => [...readFileSync(join('src', f), 'utf8').matchAll(/['"`](unbbayes\.[\w.-]+)/g)].map((m) => m[1]!)));
  expect(used.size).toBeGreaterThan(10);
  expect([...used].filter((key) => !listed.includes(key.endsWith('.') ? `${key}*` : key))).toEqual([]);
});
