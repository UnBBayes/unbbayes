import { vi } from 'vitest';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';

import { AccountProvider } from '../account/AccountProvider';
import { messagesFor } from '../i18n';
import { NetworkStore } from '../protocol/store';
import { FakeSocket } from '../test/fakeSocket';
import type { NetworkDoc } from '../protocol/types';
import { Canvas } from './Canvas';
import { cardSize, spreadFor, fromView } from './spread';

// React Flow measures with ResizeObserver and DOMMatrixReadOnly, which jsdom lacks.
class NoResize {
  observe() {}
  unobserve() {}
  disconnect() {}
}

class Matrix {
  m22: number;
  constructor(transform?: string) {
    const scale = transform?.match(/scale\(([0-9.]+)\)/);
    this.m22 = scale ? Number(scale[1]) : 1;
  }
}

beforeAll(() => {
  globalThis.ResizeObserver = NoResize as unknown as typeof ResizeObserver;
  globalThis.DOMMatrixReadOnly = Matrix as unknown as typeof DOMMatrixReadOnly;
});

const table = { rows: [], defaultTable: true };

const garden: NetworkDoc = {
  networkId: 'n1',
  version: 3,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, table },
    { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 100, y: 240, table },
  ],
  edges: [{ from: 'Rain', to: 'WetGrass' }],
  evidence: {},
  defaultTables: [],
};

describe('Canvas', () => {
  let socket: FakeSocket;
  let store: NetworkStore;

  beforeEach(() => {
    // these tests click the cards; the evidence panel, which repeats the states, has its own below
    localStorage.setItem('unbbayes.leftPanel', 'closed');
    let ids = 0;
    store = new NetworkStore({
      networkId: 'n1',
      author: 'ana',
      url: () => 'ws://test',
      socketFactory: () => (socket = new FakeSocket()),
      newId: () => `id${++ids}`,
    });
    store.connect();
  });

  function join() {
    socket.push({ type: 'state', ...garden });
    socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    socket.push({
      type: 'beliefs',
      networkId: 'n1',
      version: 3,
      posteriors: [
        { node: 'Rain', states: ['yes', 'no'], probabilities: [0.2, 0.8] },
        { node: 'WetGrass', states: ['wet', 'dry'], probabilities: [0.35, 0.65] },
      ],
    });
  }

  it("tells a homework's teacher whose copy it is, and offers no copy of it (#3892)", () => {
    render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
    act(() => {
      socket.push({ type: 'state', ...garden });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, teacher: true, shared: { role: 'viewer', member: false } });
    });

    fireEvent.click(screen.getByRole('button', { name: 'View only' }));

    const note = screen.getByRole('dialog', { name: 'View only' });
    expect(note.textContent).toContain('You can look at this copy, not change it.');
    expect(within(note).queryByRole('button', { name: 'Open a copy' })).toBeNull();
  });

  it("keeps no trace of a student's copy in the teacher's browser (#3892)", async () => {
    localStorage.setItem('unbbayes.recent', JSON.stringify([{ id: 'n1', name: 'Garden', openedAt: '2026-01-01T00:00:00.000Z' }]));
    const fetcher = ((path: string) =>
      Promise.resolve(Response.json(path === '/api/info' ? { service: 's', actions: [], signIn: true } : { signedIn: true, id: 'ana', displayName: 'Ana', providers: [] }))) as typeof fetch;
    const messages = messagesFor('en');
    store.signedInAs('ana');
    render(
      <AccountProvider messages={messages} fetcher={fetcher}>
        <Canvas store={store} messages={messages} fitView={false} />
      </AccountProvider>,
    );

    act(() => {
      socket.push({ type: 'state', ...garden });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, teacher: true, shared: { role: 'viewer', member: false } });
    });

    // noted as a link's network, it would stay with the account's name on it
    await waitFor(() => expect(localStorage.getItem('unbbayes.recent')).toBe('[]'));
  });

  it("gives a homework's teacher nothing to take away: no copied nodes, no export, no print (#3892)", () => {
    render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
    act(() => {
      const withRow = { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false };
      socket.push({ type: 'state', ...garden, nodes: [{ ...garden.nodes[0]!, table: withRow }, garden.nodes[1]!] });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, teacher: true, shared: { role: 'viewer', member: false } });
    });

    expect(screen.queryByRole('button', { name: /export/i })).toBeNull();

    fireEvent.click(screen.getByTestId('node-Rain'));
    const data = { setData: vi.fn(), getData: vi.fn(() => '') };
    fireEvent.copy(window, { clipboardData: data });
    expect(data.setData).not.toHaveBeenCalled();
    expect(screen.getByText("Nodes of this copy can't be copied.")).toBeTruthy();

    fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
    const palette = screen.getByRole('dialog');
    expect(palette.textContent).toContain('Fit');
    expect(palette.textContent).not.toMatch(/SVG|PNG|Print/);
    // a table's own *Print* is offered once the node is searched for
    fireEvent.change(within(palette).getByRole('combobox'), { target: { value: 'rain' } });
    expect(palette.textContent).toContain('Rain');
    expect(palette.textContent).not.toMatch(/Print/);
  });

  it("leaves out of a teacher's view what changes a student's copy, and says why ⌘P prints nothing (#3892)", () => {
    render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
    act(() => {
      socket.push({ type: 'state', ...garden, evidence: { Rain: 'yes' } });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, teacher: true, shared: { role: 'viewer', member: false } });
    });

    const gone = /undo|redo|arrange|clear|load evidence|save evidence|auto layout|node \(/i;
    const show = screen.queryByRole('button', { name: 'Show the evidence panel' });
    if (show) {
      fireEvent.click(show);
    }
    expect(screen.getAllByRole('button', { name: 'Hide the evidence panel' }).length).toBeGreaterThan(0);
    expect(screen.queryAllByRole('button', { name: gone })).toEqual([]);
    // nor in the panel of a node, once one is picked
    fireEvent.click(screen.getByTestId('node-Rain'));
    expect(screen.getByRole('complementary', { name: /Rain/ })).toBeTruthy();
    expect(screen.queryByRole('button', { name: /soft evidence|conditional|^clear/i })).toBeNull();
    fireEvent.keyDown(window, { key: 'p', ctrlKey: true });
    expect(screen.getByText("This copy can't be printed.")).toBeTruthy();
  });

  it("shows a homework's teacher a node as text and plain tables, with nothing to type in (#3892)", () => {
    render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
    const rows = (given: Record<string, string>[], values: number[][]) => ({ rows: given.map((g, i) => ({ given: g, probabilities: values[i]! })), defaultTable: false });
    act(() => {
      socket.push({
        type: 'state', ...garden, evidence: {}, edges: [{ from: 'Rain', to: 'Pay' }],
        nodes: [
          { name: 'Rain', type: 'chance', description: 'Rain today', states: ['yes', 'no'], parents: [], children: ['Pay'], x: 100, y: 80, table: rows([{}], [[0.2, 0.8]]) },
          { name: 'Pay', type: 'utility', states: [], parents: ['Rain'], children: [], x: 100, y: 240, table: rows([{ Rain: 'yes' }, { Rain: 'no' }], [[-7], [15]]) },
        ],
      });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, teacher: true, shared: { role: 'viewer', member: false } });
    });

    const fields = (panel: HTMLElement) => panel.querySelectorAll('input, textarea, select');
    fireEvent.click(screen.getByTestId('node-Rain'));
    let panel = screen.getByRole('complementary', { name: /Rain/ });
    expect(fields(panel)).toHaveLength(0);
    expect(within(panel).getByText('Rain today')).toBeTruthy();
    expect(within(panel).getByText('0.2')).toBeTruthy();
    expect(within(panel).queryByRole('button', { name: /uniform|normalize|zeros|apply|reset|save|move|default/i })).toBeNull();
    expect(within(panel).getByRole('region', { name: 'Probability table' }).getAttribute('tabindex')).toBe('0');
    // how the table is laid out is this browser's own choice, and stays
    fireEvent.click(within(panel).getByRole('button', { name: /states as columns/i }));
    expect(fields(panel)).toHaveLength(0);
    expect(within(panel).getByText('0.8')).toBeTruthy();

    fireEvent.click(screen.getByTestId('node-Pay'));
    panel = screen.getByRole('complementary', { name: /Pay/ });
    expect(fields(panel)).toHaveLength(0);
    expect(within(panel).getByText('-7')).toBeTruthy();
    expect(within(panel).queryByRole('button', { name: /apply|reset/i })).toBeNull();
  });

  it.each([
    ['en', 4401, "You've been signed out. Sign in again to keep editing.", 'Sign in', 'Set Rain\'s table'],
    ['pt', 4401, 'Sua sessão terminou. Entre de novo para continuar editando.', 'Entrar', 'Definir a tabela de Rain'],
    ['en', 4403, 'You no longer have access to this network.', null, ''],
    ['pt', 4403, 'Você não tem mais acesso a esta rede.', null, ''],
  ] as const)('says in %s why it stopped after a %i, and lists the edits that were lost (#3075)', (locale, code, text, signIn, line) => {
    const messages = messagesFor(locale);
    store.signedInAs('ana');
    render(<Canvas store={store} messages={messages} fitView={false} />);
    act(join);
    act(() => socket.onclose?.({ code }));
    act(() => socket.onclose?.({ code }));
    const strip = screen.getByText(text).closest('[role="alert"]') as HTMLElement;
    if (signIn) {
      expect(within(strip).getByRole('button', { name: signIn })).toBeTruthy();
      act(() => {
        store.dropped = [{ clientOpId: 'x', action: 'set_cpt', args: { node: 'Rain' }, baseVersion: 1 }];
        store.connect(); // any change makes the page look again
        socket.push({ type: 'pong' });
      });
      fireEvent.click(screen.getByRole('button', { name: messages.account.show }));
      expect(screen.getByText(line)).toBeTruthy();
      fireEvent.click(within(document.querySelector('.dropped-edits') as HTMLElement).getByRole('button', { name: messages.account.close }));
      expect(document.querySelector('.dropped-edits')).toBeNull();
    } else {
      expect(within(strip).getByRole('link').getAttribute('href')).toBe('/#home-networks');
    }
  });

  it.each([
    ['en', 4429, 'You have UnBBayes open in too many tabs or windows. Close one, and this one connects by itself.'],
    ['en', 4430, "Too many people are using UnBBayes from the same internet connection, such as a school's or a company's. This page connects by itself when there is room."],
    ['en', 4431, 'Too many people are using UnBBayes right now. This page connects by itself when there is room.'],
    ['pt', 4431, 'Há pessoas demais usando o UnBBayes neste momento. Esta página se conecta sozinha quando houver lugar.'],
    ['pt', 4429, 'Você está com o UnBBayes aberto em abas ou janelas demais. Feche uma, e esta se conecta sozinha.'],
    ['pt', 4430, 'Há pessoas demais usando o UnBBayes pela mesma conexão de internet, como a de uma escola ou empresa. Esta página se conecta sozinha quando houver lugar.'],
  ] as const)('says in %s why there is no room after a second %i, until there is (#3592)', (locale, code, text) => {
    const [status, keep] = locale === 'en'
      ? ['Waiting for room', 'Keep this page open: your latest changes are sent then.']
      : ['Aguardando lugar', 'Deixe esta página aberta: suas últimas alterações serão enviadas nesse momento.'];
    render(<Canvas store={store} messages={messagesFor(locale)} fitView={false} />);
    expect(screen.queryByText(messagesFor(locale).canvasHint)).toBeNull(); // no network yet to add a node to
    act(join);
    expect(screen.getByText(messagesFor(locale).canvasHint)).toBeTruthy();
    const refuse = () => act(() => {
      socket.onclose?.({ code });
      store.connect();
    });
    refuse();
    expect(screen.queryByText(text)).toBeNull();
    refuse();
    expect(screen.getByText(text).closest('[role="status"]')).toBeTruthy();
    expect(screen.getByText(status)).toBeTruthy();
    act(() => void store.edit('move_node', { name: 'Rain', x: 1, y: 2 }));
    expect(screen.getByText(`${text} ${keep}`)).toBeTruthy();
    expect(screen.queryByText(messagesFor(locale).updating)).toBeNull(); // nothing is, until it connects
    act(join);
    expect(document.querySelector('.guest-banner')).toBeNull();
    expect(screen.queryByText(status)).toBeNull();
  });

  it.each([
    ['en', 1, "You've been signed out. 1 change is kept in this browser for 30 days. Sign in with the same account to save it."],
    ['en', 2, "You've been signed out. 2 changes are kept in this browser for 30 days. Sign in with the same account to save them."],
    ['pt', 1, 'Sua sessão terminou. 1 alteração fica guardada neste navegador por 30 dias. Entre com a mesma conta para salvá-la.'],
    ['pt', 2, 'Sua sessão terminou. 2 alterações ficam guardadas neste navegador por 30 dias. Entre com a mesma conta para salvá-las.'],
  ] as const)('says in %s that %i edits wait for the account (#3376)', (locale, count, text) => {
    store.signedInAs('ana');
    render(<Canvas store={store} messages={messagesFor(locale)} fitView={false} />);
    act(join);
    act(() => {
      for (let i = 1; i <= count; i++) {
        void store.edit('move_node', { name: 'Rain', x: i, y: 2 });
      }
    });
    act(() => socket.onclose?.({ code: 4401 }));
    act(() => socket.onclose?.({ code: 4401 }));
    expect(screen.getByText(text)).toBeTruthy();
    localStorage.clear();
  });

  it('does not promise to keep edits that the browser does not store (#3376)', () => {
    store.signedInAs('ana');
    render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
    act(join);
    act(() => void store.edit('move_node', { name: 'Rain', x: 1, y: 2 }));
    const full = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('full');
    });
    act(() => socket.onclose?.({ code: 4401 }));
    act(() => socket.onclose?.({ code: 4401 }));
    full.mockRestore();
    expect(screen.getByText("You've been signed out. Sign in again to keep editing.")).toBeTruthy();
  });

  it.each([
    ['en', ["Set Rain's table (someone changed it since)", 'Move Sun (Sun was deleted)', 'Move Rain']],
    ['pt', ['Definir a tabela de Rain (alguém a mudou depois)', 'Mover Sun (Sun foi excluído)', 'Mover Rain']],
  ] as const)('says in %s why each edit was not made (#3376)', (locale, lines) => {
    const messages = messagesFor(locale);
    render(<Canvas store={store} messages={messages} fitView={false} />);
    act(join);
    act(() => {
      store.dropped = [
        { clientOpId: 'x', action: 'set_cpt', args: { node: 'Rain' }, baseVersion: 1, why: 'changed' },
        { clientOpId: 'y', action: 'move_node', args: { name: 'Sun' }, baseVersion: 1, why: { gone: 'Sun' } },
        { clientOpId: 'z', action: 'move_node', args: { name: 'Rain' }, baseVersion: 1 },
      ];
      socket.push({ type: 'pong' });
    });
    fireEvent.click(screen.getByRole('button', { name: messages.account.show }));
    expect([...document.querySelectorAll('.dropped-edits li')].map((li) => li.textContent)).toEqual(lines);
  });

  it.each([
    ['en', 'Saving changes…', 'Connecting… changes not saved yet', 'Connected'],
    ['pt', 'Salvando alterações…', 'Conectando… alterações ainda não salvas', 'Conectado'],
  ] as const)('says in %s in the status line that an edit waits (#3809)', (locale, saving, notSaved, connected) => {
    vi.useFakeTimers();
    try {
      const messages = messagesFor(locale);
      render(<Canvas store={store} messages={messages} fitView={false} />);
      act(join);
      const line = () => document.querySelector('.ub-connection')!;
      act(() => void store.edit('move_node', { name: 'Rain', x: 1, y: 2 }));
      expect(line().textContent).toBe(connected);
      act(() => vi.advanceTimersByTime(2000));
      expect(line().querySelector('[role="status"]')!.textContent).toBe(saving);
      expect(line().classList.contains('ok')).toBe(false);
      expect(screen.queryByText(messages.updating)).toBeNull();
      act(() => socket.onclose?.({ code: 1006 }));
      expect(line().textContent).toBe(notSaved);
    } finally {
      vi.useRealTimers();
    }
  });

  it.each([
    ['en', "Your last changes here hadn't been saved. They are now.", "2 changes kept in this browser couldn't be made."],
    ['pt', 'Suas últimas alterações aqui não tinham sido salvas. Agora estão.', '2 alterações guardadas neste navegador não puderam ser feitas.'],
  ] as const)('says in %s, also with sign-in off, that edits from an earlier visit are made or not (#3809)', async (locale, made, notMade) => {
    const messages = messagesFor(locale);
    const fetcher = (() => Promise.resolve(Response.json({ service: 's', actions: [] }))) as typeof fetch;
    render(
      <AccountProvider messages={messages} fetcher={fetcher}>
        <Canvas store={store} messages={messages} fitView={false} />
      </AccountProvider>,
    );
    await act(async () => join());
    act(() => {
      store.keptMade = 1;
      store.dropped = ['x', 'y'].map((clientOpId) => ({ clientOpId, action: 'move_node', args: { name: 'Rain' }, baseVersion: 1 }));
      socket.push({ type: 'pong' });
    });
    expect(screen.getByText(made).closest('[role="status"]')).toBeTruthy();
    expect(screen.getByText(notMade).closest('[role="alert"]')).toBeTruthy();
  });

  it.each([
    ['en', '1 change may not have been saved.'],
    ['pt', '1 alteração pode não ter sido salva.'],
  ] as const)('says in %s that an edit without an answer may be lost when the access ends (#3075)', (locale, text) => {
    const messages = messagesFor(locale);
    render(<Canvas store={store} messages={messages} fitView={false} />);
    act(join);
    act(() => void store.edit('move_node', { name: 'Rain', x: 1, y: 2 }));
    act(() => socket.onclose?.({ code: 4403 }));
    expect(screen.getByText(text).closest('[role="alert"]')).toBeTruthy();
  });

  it('asks again who is signed in when the network opens again without the account (#3075)', async () => {
    let asked = 0;
    const fetcher = ((path: string) => {
      asked += path === '/api/account' ? 1 : 0;
      return Promise.resolve(Response.json(path === '/api/info' ? { service: 's', actions: [], signIn: true } : { signedIn: false, providers: [] }));
    }) as typeof fetch;
    store.signedInAs('ana');
    render(
      <AccountProvider messages={messagesFor('en')} fetcher={fetcher}>
        <Canvas store={store} messages={messagesFor('en')} fitView={false} />
      </AccountProvider>,
    );
    await screen.findByRole('button', { name: 'Sign in' });
    act(join);
    const before = asked;
    act(() => socket.onclose?.({ code: 4401 }));
    expect(asked).toBe(before);
    await act(async () => join());
    expect(asked).toBe(before + 1);
  });

  it('offers a guest to sign in for a limit, once, and keeps the network as it was (#1348)', async () => {
    const guest = {
      networksUsed: 1,
      keptDays: 7,
      limits: { networks: 3, nodes: 50, compileCells: 1_000_000, importBytes: 262_144 },
      signedInLimits: { networks: 200, nodes: 1000, compileCells: 10_000_000, importBytes: 5_242_880 },
    };
    const fetcher = ((path: string) =>
      Promise.resolve(Response.json(path === '/api/info' ? { service: 's', actions: [], signIn: true } : { signedIn: false, providers: [], guest }))) as typeof fetch;
    const messages = messagesFor('en');
    render(
      <AccountProvider messages={messages} fetcher={fetcher}>
        <Canvas store={store} messages={messages} fitView={false} />
      </AccountProvider>,
    );
    act(join);
    // the banner is for a guest's network only
    await screen.findByRole('button', { name: 'Sign in' });
    expect(screen.queryByRole('complementary', { name: 'Guest' })).toBeNull();
    act(() => socket.push({ type: 'ready', networkId: 'n1', version: 3, guest: true }));
    expect(screen.getByRole('complementary', { name: 'Guest' })).toBeTruthy();

    act(() => void store.edit('add_node', { name: 'X', states: ['a', 'b'] }));
    const sent = socket.sent.find((m) => m.action === 'add_node')!;
    const error = { code: 'login_required', message: 'm', hint: 'h', guestLimit: 'nodes' };
    act(() => socket.push({ type: 'rejected', networkId: 'n1', version: 3, clientOpId: sent.clientOpId, logged: false, duplicate: false, error }));
    expect(screen.getByRole('dialog').textContent).toContain('Guest networks can have up to 50 nodes.');
    expect(store.view()!.nodes).toHaveLength(2);
    fireEvent.click(screen.getByRole('button', { name: 'Not now' }));

    // too large to compile: the dialog once, and the reason stays on the canvas
    const beliefs = { type: 'beliefs', networkId: 'n1', version: 3, error: { ...error, guestLimit: 'compile' } };
    act(() => socket.push(beliefs));
    expect(screen.getByRole('dialog').textContent).toContain('too large for a guest to compile');
    fireEvent.click(screen.getByRole('button', { name: 'Not now' }));
    act(() => socket.push(beliefs));
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getAllByRole('alert').some((a) => a.textContent?.includes('too large for a guest to compile'))).toBe(true);
  });

  it('shows the network with its belief bars and the connection status', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    expect(screen.getByRole('status').textContent).toBe('Connecting…');
    join();

    expect(screen.getByRole('heading').textContent).toBe('Garden');
    expect(screen.getByRole('status').textContent).toBe('Connected');
    const rain = screen.getByTestId('node-Rain');
    expect(rain.textContent).toContain('20.0%');
    expect(rain.textContent).toContain('80.0%');
    expect(screen.getByTestId('node-WetGrass').textContent).toContain('65.0%');
  });

  it('gives every icon-only button in the top bar, tool rail and panels a tooltip with its name (#1264)', () => {
    localStorage.setItem('unbbayes.leftPanel', 'open');
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    // icon-only: no text of its own (an icon, or a "×"), so its name is all it has to say
    const iconOnly = screen
      .getAllByRole('button')
      .filter((b) => !b.closest('.react-flow__node') && (b.textContent ?? '').replace('×', '').trim() === '');
    expect(iconOnly.length).toBeGreaterThan(10);
    for (const button of iconOnly) {
      const name = button.getAttribute('aria-label');
      expect(name, button.outerHTML).toBeTruthy();
      // the native title it replaces is gone, so there is one tooltip, not two
      expect(button.hasAttribute('title'), name!).toBe(false);
      if ((button as HTMLButtonElement).disabled) {
        // can't take focus: the wrapper that takes its hover is the tooltip's trigger
        expect(button.parentElement!.classList.contains('ub-tip-wrap'), name!).toBe(true);
        continue;
      }
      act(() => button.focus());
      expect(screen.getByRole('tooltip').textContent, name!).toContain(name!);
      act(() => button.blur());
    }
  });

  describe('renaming the network in place (#1262)', () => {
    it('renames from the title: Enter keeps the trimmed name as one rename_network edit', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByRole('button', { name: 'Rename network: Garden' }));
      const field = screen.getByRole('textbox', { name: 'Network name' }) as HTMLInputElement;
      expect(field.value).toBe('Garden');
      fireEvent.change(field, { target: { value: '  Chest clinic ' } });
      fireEvent.keyDown(field, { key: 'Enter' });
      expect(socket.ops()).toHaveLength(1);
      expect(socket.ops()[0]).toMatchObject({ action: 'rename_network', args: { name: 'Chest clinic' } });
      // the preview shows the new name before the service answers
      expect(screen.getByRole('heading').textContent).toBe('Chest clinic');
      expect(screen.queryByRole('textbox', { name: 'Network name' })).toBeNull();
    });

    it('Esc cancels, and an empty or unchanged name sends nothing', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.keyDown(window, { key: 'F2' });
      let field = screen.getByRole('textbox', { name: 'Network name' });
      fireEvent.change(field, { target: { value: 'Other' } });
      fireEvent.keyDown(field, { key: 'Escape' });
      expect(screen.getByRole('heading').textContent).toBe('Garden');

      fireEvent.keyDown(window, { key: 'F2' });
      field = screen.getByRole('textbox', { name: 'Network name' });
      fireEvent.change(field, { target: { value: '   ' } });
      fireEvent.blur(field);

      fireEvent.keyDown(window, { key: 'F2' });
      fireEvent.keyDown(screen.getByRole('textbox', { name: 'Network name' }), { key: 'Enter' });
      expect(socket.ops()).toHaveLength(0);
      expect(screen.getByRole('heading').textContent).toBe('Garden');
    });

    it('the palette offers Rename network, and ⌘Z takes the rename back', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.keyDown(window, { key: 'k', metaKey: true });
      fireEvent.click(await screen.findByRole('option', { name: /Rename network/ }));
      const field = screen.getByRole('textbox', { name: 'Network name' });
      fireEvent.change(field, { target: { value: 'Jardim' } });
      fireEvent.keyDown(field, { key: 'Enter' });
      expect(socket.ops()[0]).toMatchObject({ action: 'rename_network', args: { name: 'Jardim' } });
      act(() => socket.push({ type: 'accepted', networkId: 'n1', version: 4, clientOpId: socket.ops()[0].clientOpId, logged: true, duplicate: false }));
      fireEvent.keyDown(window, { key: 'z', metaKey: true });
      await waitFor(() => expect(socket.ops()[1]).toMatchObject({ action: 'rename_network', args: { name: 'Garden' } }));
    });
  });

  it('offers no rename where the server wants an owner token this browser does not have (#2972)', async () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    expect(screen.getByRole('button', { name: 'Rename network: Garden' })).toBeTruthy();
    socket.push({ type: 'ready', networkId: 'n1', version: 3, renameNeedsToken: true });
    // the name stays, as plain text
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Rename network: Garden' })).toBeNull());
    expect(screen.getByRole('heading').textContent).toBe('Garden');
    fireEvent.keyDown(window, { key: 'F2' });
    expect(screen.queryByRole('textbox', { name: 'Network name' })).toBeNull();
    fireEvent.keyDown(window, { key: 'k', metaKey: true });
    await screen.findByRole('option', { name: /New network/ });
    expect(screen.queryByRole('option', { name: /Rename network/ })).toBeNull();
  });

  it('adds a node where the empty canvas is double-clicked', () => {
    const { container } = render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.doubleClick(container.querySelector('.react-flow__pane')!, { clientX: 400, clientY: 300 });
    const [op] = socket.ops();
    expect(op).toMatchObject({ action: 'add_node', args: { name: 'Node1', states: ['yes', 'no'] } });
    expect(typeof (op.args as { x: unknown }).x).toBe('number');
    // shown at once, before the service answers
    expect(screen.getByTestId('node-Node1')).toBeTruthy();
  });

  it('places a node with the chance tool on one click, then goes back to select (#898)', () => {
    const { container } = render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    const pane = container.querySelector('.react-flow__pane')!;

    fireEvent.click(pane, { clientX: 300, clientY: 200 });
    expect(socket.ops()).toHaveLength(0);

    const chance = screen.getByRole('button', { name: /^Chance node/ });
    fireEvent.click(chance);
    expect(chance.getAttribute('aria-pressed')).toBe('true');
    fireEvent.click(pane, { clientX: 300, clientY: 200 });
    expect(socket.ops()[0]).toMatchObject({ action: 'add_node', args: { name: 'Node1' } });
    expect(chance.getAttribute('aria-pressed')).toBe('false');
    expect(screen.getByRole('button', { name: 'Select (V)' }).getAttribute('aria-pressed')).toBe('true');
  });

  it('picks the chance tool with N and drops it with Escape, but not while typing', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    const chance = screen.getByRole('button', { name: /^Chance node/ });

    fireEvent.keyDown(window, { key: 'n' });
    expect(chance.getAttribute('aria-pressed')).toBe('true');
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(chance.getAttribute('aria-pressed')).toBe('false');

    fireEvent.click(screen.getByTestId('node-Rain'));
    fireEvent.keyDown(screen.getByLabelText('Name'), { key: 'n' });
    expect(chance.getAttribute('aria-pressed')).toBe('false');
  });

  it('keeps the chance tool off without a network or a connection', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    const chance = screen.getByRole('button', { name: /^Chance node/ });
    fireEvent.keyDown(window, { key: 'n' });
    expect(chance.getAttribute('aria-pressed')).toBe('false');

    join();
    act(() => store.close());
    fireEvent.keyDown(window, { key: 'n' });
    expect(chance.getAttribute('aria-pressed')).toBe('false');
    expect(socket.ops()).toHaveLength(0);
  });

  describe('continuous nodes (#1207)', () => {
    it('draws a continuous node as its own kind, with no bars, and does not take evidence by click', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      socket.push({
        type: 'state', networkId: 'n1', version: 3, name: 'Hybrid',
        nodes: [
          { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: ['X'], x: 100, y: 80, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
          { name: 'X', type: 'continuous', readOnly: true, states: [], parents: ['C'], children: [], x: 100, y: 240, distribution: { kind: 'normal', discreteParents: ['C'], continuousParents: [], functions: [] } },
        ],
        edges: [{ from: 'C', to: 'X' }], evidence: {}, defaultTables: [],
      });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
      const card = screen.getByTestId('node-X');
      expect(card.className).toContain('kind-continuous');
      expect(card.querySelectorAll('.belief-bar')).toHaveLength(0);
      expect(screen.getByTestId('node-C').className).toContain('kind-chance');
    });

    it('says beliefs need the desktop app, as a note and not an alert, instead of the core\'s Global Options advice (#2423)', () => {
      const hybrid = {
        type: 'state', networkId: 'n1', version: 3, name: 'Hybrid',
        nodes: [
          { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: ['X'], x: 100, y: 80, table: { rows: [{ given: {}, probabilities: [0.5, 0.5] }], defaultTable: false } },
          { name: 'X', type: 'continuous', readOnly: true, states: [], parents: ['C'], children: [], x: 100, y: 240, distribution: { kind: 'normal', discreteParents: ['C'], continuousParents: [], functions: [] } },
        ],
        edges: [{ from: 'C', to: 'X' }], evidence: {}, defaultTables: [],
      } as const;
      const failed = { type: 'beliefs', networkId: 'n1', version: 3, error: { code: 'compile_failed', message: 'Junction tree cannot handle continuous nodes. Please, go to the Global Options and choose another inference algorithm.', hint: null } } as const;
      for (const [locale, note] of [['en', 'Beliefs for a network with continuous nodes need the UnBBayes desktop app'], ['pt', 'As crenças de uma rede com nós contínuos precisam do aplicativo UnBBayes']] as const) {
        const { unmount } = render(<Canvas store={store} messages={messagesFor(locale)} />);
        socket.push(hybrid);
        socket.push({ type: 'ready', networkId: 'n1', version: 3 });
        socket.push(failed);
        expect(screen.queryByRole('alert')).toBeNull();
        expect(screen.getByText(new RegExp(note))).toBeTruthy();
        expect(document.body.textContent).not.toContain('Global Options');
        unmount();
      }
    });

    it('still shows the beliefs error on a network without continuous nodes (#2423)', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      socket.push({ type: 'state', ...garden });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
      socket.push({ type: 'beliefs', networkId: 'n1', version: 3, error: { code: 'compile_failed', message: 'a table is empty', hint: null } });
      expect(screen.getByRole('alert').textContent).toBe('Beliefs could not be computed: a table is empty');
    });
  });

  describe('influence diagrams (#908)', () => {
    const oil: NetworkDoc = {
      networkId: 'n1',
      version: 3,
      name: 'Oil',
      nodes: [
        { name: 'Oil', type: 'chance', states: ['dry', 'wet'], parents: [], children: ['Pay'], x: 100, y: 80, table: { rows: [{ given: {}, probabilities: [0.6, 0.4] }], defaultTable: false } },
        { name: 'Drill', type: 'decision', states: ['yes', 'no'], parents: [], children: ['Pay'], x: 300, y: 80 },
        {
          name: 'Pay', type: 'utility', states: ['Utility'], parents: ['Drill', 'Oil'], children: [], x: 200, y: 240,
          table: { rows: [{ given: { Drill: 'yes', Oil: 'dry' }, probabilities: [-70] }, { given: { Drill: 'yes', Oil: 'wet' }, probabilities: [150] }, { given: { Drill: 'no', Oil: 'dry' }, probabilities: [0] }, { given: { Drill: 'no', Oil: 'wet' }, probabilities: [0] }], defaultTable: false },
        },
      ],
      edges: [{ from: 'Oil', to: 'Pay' }, { from: 'Drill', to: 'Pay' }],
      evidence: {},
      defaultTables: [],
    };

    function joinOil() {
      socket.push({ type: 'state', ...oil });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    }

    it('places decision and utility nodes from the rail and with D and U', () => {
      const { container } = render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const pane = container.querySelector('.react-flow__pane')!;
      fireEvent.click(screen.getByRole('button', { name: /^Decision node/ }));
      fireEvent.click(pane, { clientX: 300, clientY: 200 });
      const adds = () => socket.ops().filter((o) => o.action === 'add_node');
      expect(adds().at(-1)).toMatchObject({ action: 'add_node', args: { name: 'Decision1', type: 'decision', states: ['yes', 'no'] } });
      fireEvent.keyDown(window, { key: 'u' });
      expect(screen.getByRole('button', { name: /^Utility node/ }).getAttribute('aria-pressed')).toBe('true');
      fireEvent.click(pane, { clientX: 300, clientY: 300 });
      const added = adds().at(-1)!;
      expect(added).toMatchObject({ action: 'add_node', args: { name: 'Utility1', type: 'utility' } });
      expect(added.args).not.toHaveProperty('states');
      fireEvent.keyDown(window, { key: 'd' });
      expect(screen.getByRole('button', { name: /^Decision node/ }).getAttribute('aria-pressed')).toBe('true');
    });

    it('shows each option\'s expected utility on the decision card, the best one marked, and no bars on a utility card', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      joinOil();
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      expect(read).toBeTruthy();
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [18, 0], best: 'yes', fixedByEvidence: false }] } } }),
      );
      const drill = screen.getByTestId('node-Drill');
      const rows = drill.querySelectorAll('.belief-bar');
      expect(rows[0].className).toContain('best');
      expect(rows[0].querySelector('.belief-value')!.textContent).toBe('18');
      expect(rows[1].querySelector('.belief-value')!.textContent).toBe('0');
      expect(rows[1].className).not.toContain('best');
      expect(screen.getByTestId('node-Pay').querySelector('.belief-bars')).toBeNull();
      // nothing leaves a utility node
      expect(screen.getByTestId('node-Pay').querySelector('.react-flow__handle.source')).toBeNull();
    });

    it('shows the expected utilities in the evidence panel too, not as percentages', async () => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor('en')} />);
      joinOil();
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [18.25, -4], best: 'yes', fixedByEvidence: false }] } } }),
      );
      const panel = within(screen.getByRole('complementary', { name: 'Evidence and nodes' }));
      expect(panel.getByLabelText('Observe Drill = yes').textContent).toContain('18.25');
      expect(panel.getByLabelText('Observe Drill = no').textContent).toContain('-4');
      expect(panel.getByLabelText('Observe Drill = no').textContent).not.toContain('%');
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it('says that an option is impossible with the evidence, on the card and in the panel (#3490)', async () => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor('pt')} />);
      joinOil();
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [-30, null], impossible: ['no'], best: 'yes', fixedByEvidence: false }] } } }),
      );
      const row = screen.getByTestId('node-Drill').querySelectorAll('.belief-bar')[1];
      expect(row.querySelector('.belief-value')!.textContent).toBe('impossível');
      expect(row.getAttribute('title')).toBe('Drill = no é impossível com estas evidências e por isso não tem utilidade esperada.');
      expect(row.className).not.toContain('best');
      // no empty track, which would look like 0; and a screen reader hears the reason with the button's name
      expect(row.querySelector('.belief-track')).toBeNull();
      const buttons = screen.getAllByLabelText(/Drill = no\. Drill = no é impossível com estas evidências/);
      expect(buttons).toHaveLength(2);
      buttons.forEach((button) => expect(button.querySelector('.belief-track')).toBeNull());
      const values = [...document.querySelectorAll('.evidence-value')].map((v) => v.textContent);
      expect(values).toContain('impossível');
      expect(values).toContain('-30');
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it.each([
      ['en', {}, 'Observe Drill = no', 'Not chosen: you decided Drill = yes.'],
      ['pt', {}, 'Observar Drill = no', 'Não escolhida: você decidiu Drill = yes.'],
      // the label of somebody who may only view names the option, not what a click would do
      ['en', { shared: { role: 'viewer', member: true, by: 'Ana', byProviders: [] } }, 'no', 'Not chosen: you decided Drill = yes.'],
    ] as const)('has a dash for the options not chosen once a decision is made, on the card and in the panel (%s, %o, #3521)', async (locale, access, label, why) => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor(locale)} />);
      socket.push({ type: 'state', ...oil, evidence: { Drill: 'yes' } });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, ...access });
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [18, 0], impossible: [], best: 'yes', fixedByEvidence: true }] } } }),
      );
      const card = screen.getByTestId('node-Drill').querySelectorAll('.belief-bar');
      const panel = [...document.querySelectorAll('.evidence-node')].find((n) => n.textContent!.includes('Drill'))!.querySelectorAll('.evidence-row');
      for (const [rows, value] of [[card, '.belief-value'], [panel, '.evidence-value']] as const) {
        expect(rows[0].querySelector(value)!.textContent).toBe('18');
        expect(rows[0].querySelector('.belief-track')).toBeTruthy();
        expect(rows[1].querySelector(value)!.textContent).toBe('–');
        expect(rows[1].querySelector('.belief-track')).toBeNull();
        expect(rows[1].getAttribute('title')).toBe(why);
        expect(rows[1].querySelector('button')!.getAttribute('title')).toBeNull(); // it would hide the row's
        expect(rows[1].querySelector('button')!.getAttribute('aria-label')).toBe(`${label}. ${why}`);
      }
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it.each([
      ['en', 18, 'Expected utility of Drill = yes: 18'],
      ['en', -4, 'Expected utility of Drill = yes: -4'],
      ['pt', 18, 'Utilidade esperada de Drill = yes: 18'],
    ] as const)('marks the option chosen as observed and not as the best, on the card and in the panel (%s, %d, #3609)', async (locale, utility, title) => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor(locale)} />);
      socket.push({ type: 'state', ...oil, evidence: { Drill: 'yes' } });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [utility, 0], impossible: [], best: 'yes', bestOptions: ['yes'], fixedByEvidence: true }] } } }),
      );
      const card = screen.getByTestId('node-Drill');
      const panel = [...document.querySelectorAll('.evidence-node')].find((n) => n.textContent!.includes('Drill'))!;
      for (const [node, row, value] of [[card, '.belief-bar', '.belief-value'], [panel, '.evidence-row', '.evidence-value']] as const) {
        const chosen = node.querySelector(row)!;
        expect(chosen.className).toContain('observed');
        expect(chosen.querySelector('button')!.getAttribute('aria-pressed')).toBe('true');
        expect(chosen.querySelector(value)!.textContent).toBe(String(utility));
        expect(node.querySelector('.best')).toBeNull();
        expect(node.outerHTML).not.toMatch(/\((best|melhor)\)/);
      }
      expect(card.querySelector('.belief-bar')!.getAttribute('title')).toBe(title);
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it.each([
      ['en', {}, 'Observe Drill = no. ', 'Expected utility of Drill = no: not known yet.', 'No expected utilities for Drill yet. Decide Test, add evidence on Oil, or remove the evidence on Review.'],
      ['pt', {}, 'Observar Drill = no. ', 'Utilidade esperada de Drill = no: ainda desconhecida.', 'Ainda não há utilidades esperadas para Drill. Decida Test, adicione uma evidência em Oil ou remova a evidência de Review.'],
    ] as const)('has a question mark while the expected utilities can be wrong, and says what to do (%s, %o, #3528)', async (locale, access, observe, label, why) => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor(locale)} />);
      socket.push({ type: 'state', ...oil });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, ...access });
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      const noUtilities = { reason: 'the English words', decide: 'Test', enter: ['Oil'], remove: ['Review'] };
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [null, null], impossible: ['yes'], best: null, bestOptions: [], noUtilities, noBest: null, fixedByEvidence: false }] } } }),
      );
      const card = screen.getByTestId('node-Drill').querySelectorAll('.belief-bar');
      const panel = [...document.querySelectorAll('.evidence-node')].find((n) => n.textContent!.includes('Drill'))!.querySelectorAll('.evidence-row');
      for (const [rows, value] of [[card, '.belief-value'], [panel, '.evidence-value']] as const) {
        expect(rows[0].querySelector(value)!.textContent).toBe(locale === 'en' ? 'impossible' : 'impossível');
        expect(rows[1].querySelector(value)!.textContent).toBe('?');
        expect(rows[1].querySelector('.belief-track')).toBeNull();
        expect(rows[1].getAttribute('title')).toBe(why);
        expect(rows[1].querySelector('button')!.getAttribute('aria-label')).toBe(`${observe}${label} ${why}`);
      }
      expect(screen.getByText(why).className).toBe('ub-status-note');
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it.each([
      [{}, 'Observe Drill = yes. '],
      [{ shared: { role: 'viewer', member: true, by: 'Ana', byProviders: [] } }, 'yes. '],
    ] as const)('marks no option as the best while the evidence depends on the decision, draws no bars, and says so (%o, #3528)', async (access, observe) => {
      localStorage.removeItem('unbbayes.leftPanel');
      render(<Canvas store={store} messages={messagesFor('en')} />);
      socket.push({ type: 'state', ...oil });
      socket.push({ type: 'ready', networkId: 'n1', version: 3, ...access });
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () =>
        socket.answer('accepted', read, 3, { logged: false, result: { ok: true, action: 'expected_utilities', data: { decisions: [{ node: 'Drill', options: ['yes', 'no'], expectedUtilities: [59.3, 45.3], impossible: [], best: null, bestOptions: [], noUtilities: null, noBest: { reason: 'x', evidence: ['Review'] }, fixedByEvidence: false }] } } }),
      );
      const card = screen.getByTestId('node-Drill');
      expect([...card.querySelectorAll('.belief-value')].map((v) => v.textContent)).toEqual(['59.3', '45.3']);
      expect(card.querySelector('.best')).toBeNull();
      const note = "No best option for Drill: the evidence on Review depends on this decision. The numbers answer a what-if. They don't say which option to choose.";
      expect(screen.getByText(note)).toBeTruthy();
      const panel = [...document.querySelectorAll('.evidence-node')].find((n) => n.textContent!.includes('Drill'))!.querySelectorAll('.evidence-row');
      for (const rows of [card.querySelectorAll('.belief-bar'), panel]) {
        expect(rows[0].querySelector('.belief-track')).toBeNull();
        expect(rows[0].getAttribute('title')).toBe(`Expected utility of Drill = yes: 59.3. ${note}`);
        expect(rows[0].querySelector('button')!.getAttribute('title')).toBeNull(); // it would hide the row's
        expect(rows[0].querySelector('button')!.getAttribute('aria-label')).toBe(`${observe}Expected utility of Drill = yes: 59.3. ${note}`);
      }
      localStorage.setItem('unbbayes.leftPanel', 'closed');
    });

    it('says why there are no expected utilities when the read fails', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      joinOil();
      const read = socket.sent.filter((m) => m.action === 'expected_utilities').at(-1)!;
      await act(async () => socket.answer('rejected', read, 3, { error: { code: 'unsupported_node', message: 'no utility node' } }));
      expect(screen.getByText('No expected utilities yet: no utility node')).toBeTruthy();
    });

    it('edits a utility table: one number per row, negative values fine', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      joinOil();
      fireEvent.click(screen.getByTestId('node-Pay').querySelector('.belief-title')!);
      const panel = within(screen.getByRole('complementary', { name: 'Node Pay' }));
      expect(panel.getByRole('heading', { name: 'Utility table' })).toBeTruthy();
      expect(panel.queryByRole('heading', { name: 'States' })).toBeNull();
      const cell = panel.getByLabelText('Utility, row 2');
      fireEvent.change(cell, { target: { value: 'x' } });
      expect(panel.getByText('Each utility must be a number (negative values are fine).')).toBeTruthy();
      expect((panel.getByRole('button', { name: 'Apply table' }) as HTMLButtonElement).disabled).toBe(true);
      fireEvent.change(cell, { target: { value: '-12,5' } });
      fireEvent.click(panel.getByRole('button', { name: 'Apply table' }));
      expect(socket.ops().filter((o) => o.action === 'set_cpt').at(-1)).toEqual(
        expect.objectContaining({
          action: 'set_cpt',
          args: {
            node: 'Pay',
            rows: [
              { given: { Drill: 'yes', Oil: 'dry' }, probabilities: [-70] },
              { given: { Drill: 'yes', Oil: 'wet' }, probabilities: [-12.5] },
              { given: { Drill: 'no', Oil: 'dry' }, probabilities: [0] },
              { given: { Drill: 'no', Oil: 'wet' }, probabilities: [0] },
            ],
          },
        }),
      );
    });

    it('shows a decision\'s options and says it has no table', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      joinOil();
      expect(screen.getByTestId('node-Drill').querySelector('.react-flow__handle.source')).not.toBeNull();
      fireEvent.click(screen.getByTestId('node-Drill').querySelector('.belief-title')!);
      const panel = within(screen.getByRole('complementary', { name: 'Node Drill' }));
      expect(panel.getByRole('heading', { name: 'Options' })).toBeTruthy();
      expect(panel.getByText(/A decision has no table/)).toBeTruthy();
    });
  });

  it('lays the network out as one step with the Auto layout button and L (#903)', async () => {
    const layouter = vi.fn(async (nodes: { name: string }[], _edges: unknown) => new Map(nodes.map((n, i) => [n.name, { x: 100 * i, y: 500 }])));
    render(<Canvas store={store} messages={messagesFor('en')} layouter={layouter} />);
    const button = screen.getByRole('button', { name: 'Auto layout (L)' });
    expect((button as HTMLButtonElement).disabled).toBe(true);
    join();
    expect((button as HTMLButtonElement).disabled).toBe(false);

    fireEvent.click(button);
    await waitFor(() => expect(socket.ops()).toHaveLength(1));
    const [op] = socket.ops();
    expect(op.action).toBe('batch');
    expect(op.args).toMatchObject({ name: 'Auto layout' });
    const moves = (op.args as { actions: { action: string; args: { name: string; y: number } }[] }).actions;
    expect(moves.length).toBeGreaterThan(0);
    expect(moves.every((m) => m.action === 'move_node' && m.args.y === 500)).toBe(true);
    expect(layouter.mock.calls[0][1]).toEqual(garden.edges);

    fireEvent.keyDown(window, { key: 'l' });
    await waitFor(() => expect(layouter).toHaveBeenCalledTimes(2));
  });

  it('sizes the nodes of the Auto layout by the card of the current view (#1257)', async () => {
    const layouter = vi.fn(async (nodes: { name: string }[], _edges: unknown) => new Map(nodes.map((n, i) => [n.name, { x: 100 * i, y: 500 }])));
    render(<Canvas store={store} messages={messagesFor('en')} layouter={layouter} />);
    join();
    const sizes = (call: number) => (layouter.mock.calls[call][0] as { name: string; width: number; height: number }[]).map((n) => [n.name, n.width, n.height]);
    // jsdom measures no card, so the sizes are the estimates of the view's cards
    fireEvent.click(screen.getByRole('button', { name: 'Auto layout (L)' }));
    await waitFor(() => expect(layouter).toHaveBeenCalledTimes(1));
    expect(sizes(0)).toEqual(garden.nodes.map((n) => [n.name, cardSize(n, 'beliefs').width, cardSize(n, 'beliefs').height]));
    fireEvent.click(screen.getByRole('button', { name: 'Compact' }));
    await waitFor(() => expect(screen.getByRole('button', { name: 'Compact' }).getAttribute('aria-pressed')).toBe('true'));
    fireEvent.click(screen.getByRole('button', { name: 'Auto layout (L)' }));
    await waitFor(() => expect(layouter).toHaveBeenCalledTimes(2));
    expect(sizes(1)).toEqual(garden.nodes.map((n) => [n.name, cardSize(n, 'compact').width, cardSize(n, 'compact').height]));
    expect(cardSize(garden.nodes[0], 'beliefs').height).toBeGreaterThan(cardSize(garden.nodes[0], 'compact').height);
    fireEvent.click(screen.getByRole('button', { name: 'Beliefs' })); // the view is remembered: leave it as the other tests expect
  });

  it('says why when the layout fails', async () => {
    const layouter = vi.fn(async () => {
      throw new Error('ELK broke');
    });
    render(<Canvas store={store} messages={messagesFor('en')} layouter={layouter} />);
    join();
    fireEvent.click(screen.getByRole('button', { name: 'Auto layout (L)' }));
    expect((await screen.findByRole('alert')).textContent).toBe('The layout failed: ELK broke');
    expect(socket.ops()).toHaveLength(0);
  });

  it('names and fills new nodes in Portuguese', () => {
    const { container } = render(<Canvas store={store} messages={messagesFor('pt')} />);
    join();

    fireEvent.doubleClick(container.querySelector('.react-flow__pane')!, { clientX: 10, clientY: 10 });
    expect(socket.ops()[0]).toMatchObject({ args: { name: 'No1', states: ['sim', 'não'] } });
  });

  it('does not add a node when a node is double-clicked', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.doubleClick(screen.getByTestId('node-Rain'));
    expect(socket.ops()).toHaveLength(0);
  });

  it('undoes and redoes with the top bar buttons and with Ctrl+Z / Ctrl+Y, and says when it can not', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    const undo = screen.getByRole('button', { name: 'Undo' }) as HTMLButtonElement;
    const redo = screen.getByRole('button', { name: 'Redo' }) as HTMLButtonElement;
    expect(undo.disabled).toBe(true);
    expect(redo.disabled).toBe(true);

    // each op is answered before the next undo or redo, which waits for it (#941 review)
    const last = () => socket.answer('accepted', socket.ops()[socket.ops().length - 1], 3 + socket.ops().length);
    act(() => void store.edit('move_node', { name: 'Rain', x: 5, y: 6 }));
    expect(undo.disabled).toBe(true); // not answered yet
    last();
    expect(undo.disabled).toBe(false);
    fireEvent.click(undo);
    expect(socket.ops()[1]).toEqual(expect.objectContaining({ action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } }));
    last();
    expect(redo.disabled).toBe(false);

    fireEvent.keyDown(window, { key: 'y', ctrlKey: true });
    expect(socket.ops()[2]).toEqual(expect.objectContaining({ action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } }));
    last();
    fireEvent.keyDown(window, { key: 'z', ctrlKey: true });
    expect(socket.ops()).toHaveLength(4);
    last();
    fireEvent.keyDown(window, { key: 'Z', metaKey: true, shiftKey: true });
    expect(socket.ops()).toHaveLength(5);
    last();

    // someone else moves Rain: undoing our move would overwrite theirs
    socket.push({ type: 'op', networkId: 'n1', version: 9, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'Rain', x: 7, y: 7 } });
    fireEvent.click(undo);
    expect(socket.ops()).toHaveLength(5);
    expect(screen.getByRole('alert').textContent).toContain('Rain was changed by someone else');
  });

  it('opens the panel of the one selected node, and keeps it open across a rename', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    expect(screen.queryByRole('complementary')).toBeNull();

    fireEvent.click(screen.getByTestId('node-Rain'));
    expect(screen.getByRole('complementary', { name: 'Node Rain' })).toBeTruthy();

    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Storm' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(socket.ops()).toEqual([expect.objectContaining({ action: 'rename_node', args: { name: 'Rain', new_name: 'Storm' } })]);
    expect(screen.getByRole('complementary', { name: 'Node Storm' })).toBeTruthy();
  });

  describe('with measured nodes (150 x 80)', () => {
    const sizes: PropertyDescriptor[] = [];
    beforeEach(() => {
      sizes.push(Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'offsetWidth')!);
      sizes.push(Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'offsetHeight')!);
      Object.defineProperty(HTMLElement.prototype, 'offsetWidth', { configurable: true, get: () => 150 });
      Object.defineProperty(HTMLElement.prototype, 'offsetHeight', { configurable: true, get: () => 80 });
      // report each observed element at once, so React Flow measures the nodes
      globalThis.ResizeObserver = class {
        constructor(private readonly callback: ResizeObserverCallback) {}
        observe(target: Element) {
          this.callback([{ target } as ResizeObserverEntry], this as unknown as ResizeObserver);
        }
        unobserve() {}
        disconnect() {}
      } as unknown as typeof ResizeObserver;
    });
    afterEach(() => {
      globalThis.ResizeObserver = NoResize as unknown as typeof ResizeObserver;
      Object.defineProperty(HTMLElement.prototype, 'offsetHeight', sizes.pop()!);
      Object.defineProperty(HTMLElement.prototype, 'offsetWidth', sizes.pop()!);
    });

    it('aligns the selection by its edges as one step (#964)', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const arrange = screen.getByRole('button', { name: 'Arrange' }) as HTMLButtonElement;
      expect(arrange.disabled).toBe(true);
      fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
      expect(arrange.disabled).toBe(false);
      fireEvent.keyDown(arrange, { key: 'Enter' });
      // two nodes: aligning works, distributing needs three
      expect(screen.getByRole('menuitem', { name: 'Distribute horizontally' }).getAttribute('aria-disabled')).toBe('true');
      fireEvent.click(screen.getByRole('menuitem', { name: 'Align top' }));
      // Rain's top edge is 80 - 40 = 40, so WetGrass's centre moves up to 80; Rain stays
      expect(socket.ops()).toHaveLength(1);
      expect(socket.ops()[0]).toMatchObject({ action: 'move_node', args: { name: 'WetGrass', x: 100, y: 80 } });
    });

    it("places a node by its centre, as the core stores it", () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const rain = screen.getByTestId('node-Rain').closest('.react-flow__node') as HTMLElement;
      // Rain's centre is (100, 80): its top-left corner is half the size up and to the left
      expect(rain.style.transform).toBe('translate(25px, 40px)');
    });

    it('sends the centre where a dragged node is dropped, and draws it centred there', async () => {
      const { container } = render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
      join();
      // Without a size every point is at the canvas's edge, where React Flow pans. As the events below come in one go, that
      // panning would go on after the drop and move the node 15 px further in every frame (#3899).
      vi.spyOn(container.querySelector('.react-flow')!, 'getBoundingClientRect')
        .mockReturnValue({ x: 0, y: 0, left: 0, top: 0, right: 1000, bottom: 800, width: 1000, height: 800 } as DOMRect);
      const rain = screen.getByTestId('node-Rain').closest('.react-flow__node') as HTMLElement;
      // d3-drag reads event.view, which jsdom will not take in the MouseEvent constructor here
      const mouse = (type: string, target: Element, x: number, y: number) => {
        const event = new MouseEvent(type, { bubbles: true, cancelable: true, clientX: x, clientY: y, button: 0, buttons: 1 });
        Object.defineProperty(event, 'view', { value: window });
        fireEvent(target, event);
      };
      await act(async () => {
        mouse('mousedown', rain, 100, 80);
        mouse('mousemove', document.body, 130, 100);
        mouse('mousemove', document.body, 150, 110);
        mouse('mouseup', document.body, 150, 110);
      });
      // grabbed at its centre (100, 80); React Flow starts the drag at the first move past its
      // threshold (130, 100), so the node moves by (20, 10) and its new centre is (120, 90)
      const moves = socket.ops().filter((op) => op.action === 'move_node');
      expect(moves).toEqual([expect.objectContaining({ args: { name: 'Rain', x: 120, y: 90 } })]);
      // and it is drawn centred there: top-left corner at (120 - 75, 90 - 40)
      expect(rain.style.transform).toBe('translate(45px, 50px)');
      // after a drag, d3-drag swallows the next click until a 0 ms timer runs; let it run
      await act(() => new Promise((resolve) => setTimeout(resolve, 0)));
    });
  });

  describe('spread (#1257)', () => {
    const crowded: NetworkDoc = {
      ...garden,
      nodes: [
        { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, table },
        { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 130, y: 110, table },
      ],
    };
    const topLeft = (name: string) => {
      const m = ((screen.getByTestId(`node-${name}`).closest('.react-flow__node') as HTMLElement).style.transform).match(/translate\((-?[\d.]+)px, (-?[\d.]+)px\)/)!;
      return { x: Number(m[1]), y: Number(m[2]) };
    };
    const joinCrowded = () => {
      socket.push({ type: 'state', ...crowded });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    };

    it('draws cards that overlap at the file positions apart, without sending an edit', () => {
      render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
      joinCrowded();
      const spread = spreadFor(crowded.nodes, 'beliefs')!;
      expect(spread.factor).toBeGreaterThan(1);
      // the centres are spread about (115, 95); the file's 30 x 30 px gap grows by the factor
      const a = topLeft('Rain');
      const b = topLeft('WetGrass');
      expect(Math.round(b.x - a.x)).toBe(Math.round(30 * spread.factor));
      expect(Math.round(b.y - a.y)).toBe(Math.round(30 * spread.factor));
      // a view change: nothing was sent
      expect(socket.ops()).toEqual([]);
    });

    it('does not spread a network whose cards already clear each other', () => {
      render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
      join();
      expect(topLeft('Rain')).toEqual({ x: 100, y: 80 }); // jsdom measures no card: the corner is the centre
    });

    it('sends the file position, not the spread one, when a node is dropped', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} fitView={false} />);
      joinCrowded();
      const spread = spreadFor(crowded.nodes, 'beliefs')!;
      const rain = screen.getByTestId('node-Rain').closest('.react-flow__node') as HTMLElement;
      const at = { x: spread.cx + (100 - spread.cx) * spread.factor, y: spread.cy + (80 - spread.cy) * spread.factor };
      const mouse = (type: string, target: Element, x: number, y: number) => {
        const event = new MouseEvent(type, { bubbles: true, cancelable: true, clientX: x, clientY: y, button: 0, buttons: 1 });
        Object.defineProperty(event, 'view', { value: window });
        fireEvent(target, event);
      };
      await act(async () => {
        mouse('mousedown', rain, at.x, at.y);
        mouse('mousemove', document.body, at.x + 30, at.y + 20);
        mouse('mousemove', document.body, at.x + 50, at.y + 30);
        mouse('mouseup', document.body, at.x + 50, at.y + 30);
      });
      // it moved by (20, 10) on the canvas, so to where the file's position maps back from
      const expected = fromView(spread, { x: at.x + 20, y: at.y + 10 });
      const moves = socket.ops().filter((op) => op.action === 'move_node');
      expect(moves).toEqual([expect.objectContaining({ args: { name: 'Rain', ...expected } })]);
      await act(() => new Promise((resolve) => setTimeout(resolve, 0)));
    });
  });

  it('deletes the selected node with the Delete key and rolls it back when refused', async () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.click(screen.getByTestId('node-WetGrass'));
    // React Flow deletes asynchronously
    await act(async () => {
      fireEvent.keyDown(document.body, { key: 'Delete', code: 'Delete' });
    });
    await waitFor(() => expect(socket.ops()).toHaveLength(1));
    const [op] = socket.ops();
    expect(op).toMatchObject({ action: 'remove_node', args: { name: 'WetGrass' } });
    expect(screen.queryByTestId('node-WetGrass')).toBeNull();

    socket.push({
      type: 'rejected',
      networkId: 'n1',
      version: 3,
      clientOpId: op.clientOpId,
      logged: false,
      duplicate: false,
      error: { code: 'busy_node', message: 'no', hint: null },
    });
    expect(screen.getByTestId('node-WetGrass')).toBeTruthy();
    expect(screen.getByRole('alert').textContent).toBe('The service refused remove_node: no');
  });

  // React Flow keeps nodes hidden until it has measured them, which jsdom never does, so the
  // state buttons are found by their labels rather than by role.
  function accept(op: Record<string, unknown>, version: number) {
    socket.push({ type: 'accepted', networkId: 'n1', version, clientOpId: op.clientOpId, logged: true, duplicate: false });
  }

  it('rules a state out with Alt-click on a card, and clears it with another', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByLabelText('Observe WetGrass = wet'), { altKey: true });
    expect(socket.ops()[0]).toMatchObject({ action: 'set_evidence', args: { evidence: { WetGrass: { not: 'wet' } } } });
    const ruled = screen.getByLabelText('WetGrass = wet is ruled out. Click to observe it instead.');
    expect(ruled.title).toContain('Alt-click');
    fireEvent.click(ruled, { altKey: true });
    expect(socket.ops()[1]).toMatchObject({ action: 'clear_evidence', args: { nodes: ['WetGrass'] } });
  });

  it('enters a conditional likelihood from the inspector (#966)', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByTestId('node-WetGrass').querySelector('.belief-title')!);
    const inspector = within(screen.getByRole('complementary', { name: 'Node WetGrass' }));
    fireEvent.click(inspector.getByRole('button', { name: 'Conditional likelihood…' }));
    const dialog = within(screen.getByRole('dialog', { name: 'Conditional likelihood: WetGrass' }));
    fireEvent.change(dialog.getByLabelText('Weight of WetGrass = dry given Rain = yes'), { target: { value: '3' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Apply' }));
    expect(socket.ops()[0]).toMatchObject({
      action: 'set_evidence',
      args: { evidence: { WetGrass: { conditional: [{ given: { Rain: 'yes' }, weights: [1, 3] }, { given: { Rain: 'no' }, weights: [1, 1] }] } } },
    });
    expect(inspector.getByText('Conditional likelihood given Rain')).toBeTruthy();
  });

  it('colours a node from the inspector and puts the default back (#964)', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
    const inspector = within(screen.getByRole('complementary', { name: 'Node Rain' }));
    const picker = inspector.getByLabelText('Node color') as HTMLInputElement;
    expect(picker.value).toBe('#ffff00');
    expect((inspector.getByRole('button', { name: 'Default color' }) as HTMLButtonElement).disabled).toBe(true);
    fireEvent.change(picker, { target: { value: '#336699' } });
    fireEvent.click(inspector.getByRole('button', { name: 'Apply color' }));
    expect(socket.ops()[0]).toMatchObject({ action: 'set_node_color', args: { name: 'Rain', color: '#336699' } });
    const card = screen.getByTestId('node-Rain');
    expect(card.classList.contains('coloured')).toBe(true);
    expect(card.style.getPropertyValue('--ub-node-color')).toBe('#336699');

    fireEvent.click(inspector.getByRole('button', { name: 'Default color' }));
    expect(socket.ops()[1]).toMatchObject({ action: 'set_node_color', args: { name: 'Rain', color: null } });
    expect(screen.getByTestId('node-Rain').classList.contains('coloured')).toBe(false);
  });

  it('enters soft evidence from the inspector and reopens it from the card badge (#906)', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
    const inspector = within(screen.getByRole('complementary', { name: 'Node Rain' }));
    expect(inspector.getByText('No evidence on this node.')).toBeTruthy();
    fireEvent.click(inspector.getByRole('button', { name: 'Soft evidence…' }));

    const dialog = within(screen.getByRole('dialog', { name: 'Soft evidence: Rain' }));
    fireEvent.change(dialog.getByLabelText('Weight of Rain = yes'), { target: { value: '0.8' } });
    fireEvent.change(dialog.getByLabelText('Weight of Rain = no'), { target: { value: '0.2' } });
    fireEvent.click(dialog.getByRole('button', { name: 'Apply' }));
    expect(socket.ops()[0]).toMatchObject({ action: 'set_evidence', args: { evidence: { Rain: { likelihood: [0.8, 0.2] } } } });
    expect(screen.queryByRole('dialog')).toBeNull();

    // shown at once: on the card as a badge with the ratios, and in the inspector
    expect(inspector.getByText('Soft evidence (0.8 : 0.2)')).toBeTruthy();
    const badge = within(screen.getByTestId('node-Rain')).getByLabelText('Soft evidence on Rain…');
    expect(badge.textContent).toBe('≈ soft evidence');
    // its outline is dashed and its bars stay neutral and blue (#3034)
    expect(screen.getByTestId('node-Rain').className).toContain('soft');
    expect(badge.title).toContain('0.8 : 0.2');
    fireEvent.click(badge);
    const again = within(screen.getByRole('dialog', { name: 'Soft evidence: Rain' }));
    expect((again.getByLabelText('Weight of Rain = yes') as HTMLInputElement).value).toBe('0.8');
    fireEvent.click(again.getByRole('button', { name: 'Clear' }));
    expect(socket.ops()[1]).toMatchObject({ action: 'clear_evidence', args: { nodes: ['Rain'] } });
    expect(inspector.getByText('No evidence on this node.')).toBeTruthy();
  });

  it('offers no soft evidence while disconnected (#906)', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
    act(() => store.close());
    const inspector = within(screen.getByRole('complementary', { name: 'Node Rain' }));
    expect((inspector.getByRole('button', { name: 'Soft evidence…' }) as HTMLButtonElement).disabled).toBe(true);
  });

  it('opens the analysis panel from the rail in place of the inspector, and rings the nodes a result is about (#907)', async () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
    expect(screen.getByRole('complementary', { name: 'Node Rain' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Show the analysis panel' }));
    expect(screen.queryByRole('complementary', { name: 'Node Rain' })).toBeNull();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));

    fireEvent.click(panel.getByRole('tab', { name: 'Check' }));
    fireEvent.click(panel.getByRole('button', { name: 'Check network' }));
    const op = socket.sent.filter((m) => m.action === 'check_network').at(-1)!;
    await act(async () =>
      socket.answer('accepted', op, 3, { logged: false, result: { ok: true, action: 'check_network', data: { count: 1, compiles: true, notListed: 0, problems: [{ node: 'WetGrass', kind: 'default_table', problem: 'p', fix: 'f' }] } } }),
    );
    expect(screen.getByTestId('node-WetGrass').className).toContain('highlighted');
    expect(screen.getByTestId('node-Rain').className).not.toContain('highlighted');

    fireEvent.click(screen.getByRole('button', { name: 'Hide the analysis panel', pressed: true }));
    expect(screen.getByTestId('node-WetGrass').className).not.toContain('highlighted');
    expect(screen.getByRole('complementary', { name: 'Node Rain' })).toBeTruthy();
  });

  describe('back to New network and Open a file (#1256)', () => {
    const created = () => new Response(JSON.stringify({ id: 'n9', version: 1, summary: null, data: {} }), { status: 201, headers: { 'Content-Type': 'application/json' } });

    it('links the logo to the start page and puts New network and Open a file in a File menu and in the palette', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const brand = screen.getByRole('link', { name: /start page/i });
      expect(brand.getAttribute('href')).toBe(location.pathname);
      fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
      fireEvent.change(screen.getByRole('combobox', { name: 'Command palette' }), { target: { value: 'network' } });
      expect(screen.getByRole('option', { name: /^New network/ })).toBeTruthy();
      fireEvent.change(screen.getByRole('combobox', { name: 'Command palette' }), { target: { value: 'open a file' } });
      expect(screen.getByRole('option', { name: /^Open a file/ })).toBeTruthy();
    });

    it('creates a network from the palette and goes to it', async () => {
      const fetcher = vi.fn(async () => created());
      const go = vi.fn();
      render(<Canvas store={store} messages={messagesFor('en')} start={{ fetcher: fetcher as unknown as typeof fetch, go }} />);
      join();
      fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
      fireEvent.change(screen.getByRole('combobox', { name: 'Command palette' }), { target: { value: 'new network' } });
      fireEvent.click(screen.getByRole('option', { name: /^New network/ }));
      await waitFor(() => expect(go).toHaveBeenCalledWith('n9'));
      expect(fetcher).toHaveBeenCalledWith('/api/networks', expect.objectContaining({ method: 'POST' }));
    });

    it('opens a chosen or dropped file as a new network, and refuses a file of another kind with a notice', async () => {
      const fetcher = vi.fn(async () => created());
      const go = vi.fn();
      const { container } = render(<Canvas store={store} messages={messagesFor('en')} start={{ fetcher: fetcher as unknown as typeof fetch, go }} />);
      join();
      // chosen
      const picker = container.querySelector('input[type="file"]') as HTMLInputElement;
      fireEvent.change(picker, { target: { files: [new File(['<BIF/>'], 'asia.xml')] } });
      await waitFor(() => expect(go).toHaveBeenCalledWith('n9'));
      expect(fetcher).toHaveBeenCalledWith('/api/networks/import', expect.objectContaining({ method: 'POST' }));
      // dropped
      go.mockClear();
      const editor = container.querySelector('.editor')!;
      fireEvent.drop(editor, { dataTransfer: { files: [new File(['x'], 'sprinkler.net')], types: ['Files'] } });
      await waitFor(() => expect(go).toHaveBeenCalledWith('n9'));
      // another kind of file
      go.mockClear();
      fireEvent.drop(editor, { dataTransfer: { files: [new File(['x'], 'notes.txt')], types: ['Files'] } });
      await screen.findByText('notes.txt is not a .net, .net.gz, .dne or .xml file.');
      expect(go).not.toHaveBeenCalled();
    });
  });

  describe('command palette and shortcuts (#905)', () => {
    it('opens with Ctrl+K, finds a node and asks for its evidence impact', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
      const input = screen.getByRole('combobox', { name: 'Command palette' });
      fireEvent.change(input, { target: { value: 'rain impact' } });
      fireEvent.click(screen.getByRole('option', { name: /Evidence impact on it/ }));
      expect(screen.queryByRole('dialog')).toBeNull();
      const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
      expect((panel.getByLabelText('Target') as HTMLSelectElement).value).toBe('Rain');
      expect(socket.sent.filter((m) => m.action === 'evidence_impact').at(-1)).toMatchObject({ args: { target: 'Rain', state: 'yes' } });
    });

    it('goes to a node from the palette, which opens its inspector', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByRole('button', { name: /^Find/ }));
      fireEvent.change(screen.getByRole('combobox'), { target: { value: 'wetgrass' } });
      fireEvent.keyDown(screen.getByRole('combobox'), { key: 'Enter' });
      expect(screen.getByRole('complementary', { name: 'Node WetGrass' })).toBeTruthy();
    });

    it('prints a node table from the palette, alone on the page (#958)', async () => {
      let printed = '';
      const print = vi.spyOn(window, 'print').mockImplementation(() => {
        printed = document.querySelector('.ub-print-root')?.textContent ?? '';
      });
      const rows = [
        { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
        { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
      ];
      render(<Canvas store={store} messages={messagesFor('en')} />);
      socket.push({ type: 'state', ...garden, nodes: garden.nodes.map((n) => (n.name === 'WetGrass' ? { ...n, table: { rows, defaultTable: false } } : n)) });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
      fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
      fireEvent.change(screen.getByRole('combobox', { name: 'Command palette' }), { target: { value: 'wetgrass print' } });
      fireEvent.click(screen.getByRole('option', { name: /Print table/ }));
      await waitFor(() => expect(print).toHaveBeenCalledTimes(1));
      expect(printed).toContain('WetGrass');
      expect(printed).toContain('0.9000');
      window.dispatchEvent(new Event('afterprint'));
      expect(document.querySelector('.ub-print-root')).toBeNull();
      print.mockRestore();
    });

    it('clears evidence with Ctrl+R, selects all with Ctrl+A and lists the shortcuts with ?', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByLabelText('Observe Rain = yes'));
      fireEvent.keyDown(window, { key: 'r', ctrlKey: true });
      expect(socket.ops()[1]).toMatchObject({ action: 'clear_evidence', args: {} });

      fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
      expect(screen.getByTestId('node-Rain').className).toContain('selected');
      expect(screen.getByTestId('node-WetGrass').className).toContain('selected');

      fireEvent.keyDown(window, { key: '?' });
      const dialog = within(screen.getByRole('dialog', { name: 'Keyboard shortcuts' }));
      expect(dialog.getByText('Find a node (the command palette)')).toBeTruthy();
      fireEvent.click(dialog.getByRole('button', { name: 'Close' }));
      expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('leaves Ctrl+R and Ctrl+A to a field being typed in', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
      fireEvent.keyDown(screen.getByLabelText('Name'), { key: 'a', ctrlKey: true });
      expect(screen.getByTestId('node-WetGrass').className).not.toContain('selected');
    });
  });

  describe('copy, cut and paste (#909)', () => {
    /** A clipboard event with its own data, as the browser gives one. */
    function clipboardEvent(type: 'copy' | 'cut' | 'paste', text = '') {
      const store: Record<string, string> = { 'text/plain': text };
      const event = new Event(type, { bubbles: true, cancelable: true }) as ClipboardEvent;
      Object.defineProperty(event, 'clipboardData', {
        value: { setData: (k: string, v: string) => (store[k] = v), getData: (k: string) => store[k] ?? '' },
      });
      act(() => {
        window.dispatchEvent(event);
      });
      return { event, text: () => store['text/plain'] };
    }

    it('copies the selected nodes with the arcs between them and pastes them as one batch, selected', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
      const copy = clipboardEvent('copy');
      expect(copy.event.defaultPrevented).toBe(true);
      expect(JSON.parse(copy.text())).toMatchObject({ kind: 'unbbayes/nodes', edges: [{ from: 'Rain', to: 'WetGrass' }] });

      const paste = clipboardEvent('paste', copy.text());
      expect(paste.event.defaultPrevented).toBe(true);
      const op = socket.ops().at(-1)!;
      expect(op).toMatchObject({ action: 'batch', args: { name: 'Paste' } });
      const actions = (op.args as { actions: { action: string; args: Record<string, unknown> }[] }).actions;
      expect(actions.map((a) => a.action)).toEqual(['add_node', 'add_node', 'add_edge']);
      expect(actions[0].args).toMatchObject({ name: 'Rain_copy', x: 140, y: 120 });
      expect(actions[2].args).toEqual({ from: 'Rain_copy', to: 'WetGrass_copy' });

      // the copies show at once, selected, and the originals are not
      expect(screen.getByTestId('node-Rain_copy').className).toContain('selected');
      expect(screen.getByTestId('node-WetGrass_copy').className).toContain('selected');
      expect(screen.getByTestId('node-Rain').className).not.toContain('selected');
    });

    it('cuts as one delete step, and ignores clipboard text that is not nodes', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
      clipboardEvent('cut');
      expect(socket.ops().at(-1)).toMatchObject({ action: 'remove_node', args: { name: 'Rain' } });
      const sent = socket.ops().length;
      expect(clipboardEvent('paste', 'hello').event.defaultPrevented).toBe(false);
      expect(socket.ops()).toHaveLength(sent);
    });

    it('refuses a paste too large to send, with a notice, and sends nothing', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const sent = socket.ops().length;
      // small enough to read, too large to send: a huge table
      const probabilities = Array.from({ length: 90_000 }, () => 0.0123456789);
      const nodes = [{ name: 'Big', states: ['a'], x: 0, y: 0, rows: [{ given: {}, probabilities }] }];
      const text = JSON.stringify({ kind: 'unbbayes/nodes', nodes, edges: [] });
      expect(text.length).toBeLessThan(2_000_000);
      expect(clipboardEvent('paste', text).event.defaultPrevented).toBe(true);
      expect(socket.ops()).toHaveLength(sent);
      expect(screen.getByText(messagesFor('en').pasteTooLarge)).toBeTruthy();

      // and a clip too long to read at all says the same
      const huge = JSON.stringify({ kind: 'unbbayes/nodes', nodes: [{ name: 'A', states: ['a'], x: 0, y: 0, description: 'x'.repeat(2_000_000) }], edges: [] });
      expect(clipboardEvent('paste', huge).event.defaultPrevented).toBe(true);
      expect(socket.ops()).toHaveLength(sent);
    });

    describe('of more than one message can hold (#3670)', () => {
      const en = messagesFor('en');
      /** A server that takes little, with a table that is too large to put back. */
      function joinSmall(limit = 3000) {
        const probabilities = Array.from({ length: 400 }, () => 0.123456);
        const large = { ...garden, nodes: garden.nodes.map((n) => (n.name === 'Rain' ? { ...n, table: { rows: [{ given: {}, probabilities }], defaultTable: false } } : n)) };
        act(() => {
          socket.push({ type: 'state', ...large });
          socket.push({ type: 'ready', networkId: 'n1', version: 3, maxMessage: limit });
        });
      }
      const select = (name: string) => fireEvent.click(screen.getByTestId(`node-${name}`).querySelector('.belief-title')!);
      const pressDelete = async () => {
        await act(async () => void fireEvent.keyDown(document.body, { key: 'Delete', code: 'Delete' }));
        await act(async () => void fireEvent.keyUp(document.body, { key: 'Delete', code: 'Delete' }));
      };

      it.each(['en', 'pt'] as const)('asks before a delete that can not be undone, and Cancel leaves everything (%s)', async (locale) => {
        const words = messagesFor(locale);
        render(<Canvas store={store} messages={words} />);
        joinSmall();
        select('Rain');
        await pressDelete();
        const dialog = await screen.findByRole('alertdialog');
        expect(dialog.textContent).toContain(words.deleteForGood);
        expect(document.activeElement?.textContent).toBe(words.cancel);
        await act(async () => {
          fireEvent.click(within(dialog).getByRole('button', { name: words.cancel }));
        });
        expect(screen.queryByRole('alertdialog')).toBeNull();
        expect(socket.ops()).toHaveLength(0);
        expect(screen.getByTestId('node-Rain').className).toContain('selected');

        await pressDelete();
        await act(async () => {
          fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: words.deleteStep }));
        });
        await waitFor(() => expect(socket.ops()).toHaveLength(1));
        expect(socket.ops()[0]).toMatchObject({ action: 'remove_node', args: { name: 'Rain' } });
        expect(screen.queryByTestId('node-Rain')).toBeNull();
        expect(screen.queryByText(words.undoReset), 'the question said it').toBeNull();
      });

      it('does not ask before a delete that can be undone', async () => {
        render(<Canvas store={store} messages={en} />);
        joinSmall();
        select('WetGrass');
        await pressDelete();
        await waitFor(() => expect(socket.ops()).toHaveLength(1));
        expect(screen.queryByRole('alertdialog')).toBeNull();
      });

      it('asks before such a cut, with the nodes already on the clipboard', async () => {
        render(<Canvas store={store} messages={en} />);
        joinSmall();
        select('Rain');
        const cut = clipboardEvent('cut');
        expect(JSON.parse(cut.text()).nodes[0].name).toBe('Rain');
        expect(screen.getByRole('alertdialog').textContent).toContain(en.cutForGood);
        expect(socket.ops()).toHaveLength(0);
        await act(async () => {
          fireEvent.click(screen.getByRole('button', { name: en.cutStep }));
        });
        expect(socket.ops()).toMatchObject([{ action: 'remove_node', args: { name: 'Rain' } }]);
      });

      it('takes away only what is still there when the person says yes', async () => {
        render(<Canvas store={store} messages={en} />);
        joinSmall();
        fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
        clipboardEvent('cut');
        act(() => socket.push({ type: 'op', networkId: 'n1', version: 4, clientOpId: 'x', author: 'bob', action: 'remove_node', args: { name: 'WetGrass' }, result: { ok: true } }));
        await act(async () => {
          fireEvent.click(screen.getByRole('button', { name: en.cutStep }));
        });
        expect(socket.ops()).toMatchObject([{ action: 'remove_node', args: { name: 'Rain' } }]);
      });

      it('closes the question and deletes nothing when the person can not edit any more', async () => {
        render(<Canvas store={store} messages={en} />);
        joinSmall();
        select('Rain');
        await pressDelete();
        expect(screen.getByRole('alertdialog')).toBeTruthy();
        await act(async () => {
          socket.onclose?.({ code: 4403 });
          socket.onclose?.({ code: 4403 });
        });
        expect(screen.queryByRole('alertdialog')).toBeNull();
        expect(socket.ops()).toHaveLength(0);
        expect(screen.getByTestId('node-Rain')).toBeTruthy();
      });

      it('says that a change was not made until the person closes it, next to any other message', async () => {
        render(<Canvas store={store} messages={en} />);
        joinSmall();
        await act(async () => void store.edit('rename_node', { name: 'Rain', new_name: 'Rain', description: 'd'.repeat(4000) }));
        const text = en.notMade('change', 1, null, 0);
        expect(screen.getByText(text).closest('[role="alert"]')).toBeTruthy();
        // an edit without a way back brings the other message
        await act(async () => void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [1, 0] }] }));
        expect(screen.queryByText(en.undoReset), 'the server has not made it yet (#3742)').toBeNull();
        socket.answer('accepted', socket.ops()[0], 4);
        expect(screen.getByText(en.undoReset)).toBeTruthy();
        const box = screen.getByText(text).closest('[role="alert"]') as HTMLElement;
        expect(box.contains(screen.getByText(en.undoReset))).toBe(false);
        fireEvent.click(within(box).getByRole('button', { name: en.dismiss }));
        expect(screen.queryByText(text)).toBeNull();
      });
    });

    it('ignores a malformed clip without throwing', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const sent = socket.ops().length;
      for (const text of ['{"kind":"unbbayes/nodes","nodes":[{"name":"A","states":["a"],"x":0,"y":0,"rows":5}],"edges":[]}', '{"kind":"unbbayes/nodes","nodes":[],"edges":[null]}']) {
        expect(() => clipboardEvent('paste', text)).not.toThrow();
      }
      expect(socket.ops()).toHaveLength(sent);
    });

    it('copies selected page text as text, not as nodes', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
      const text = document.createElement('p');
      text.textContent = 'some text';
      document.body.appendChild(text);
      window.getSelection()!.selectAllChildren(text);
      try {
        expect(clipboardEvent('copy').event.defaultPrevented).toBe(false);
      } finally {
        window.getSelection()!.removeAllRanges();
        text.remove();
      }
    });

    it('leaves copy and paste to a field being typed in', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(screen.getByTestId('node-Rain').querySelector('.belief-title')!);
      const field = screen.getByLabelText('Name');
      const event = new Event('copy', { bubbles: true, cancelable: true });
      Object.defineProperty(event, 'clipboardData', { value: { setData: () => {}, getData: () => '' } });
      act(() => {
        field.dispatchEvent(event);
      });
      expect(event.defaultPrevented).toBe(false);
    });
  });

  describe('evidence panel (#900)', () => {
    beforeEach(() => localStorage.removeItem('unbbayes.leftPanel'));
    afterEach(() => localStorage.removeItem('unbbayes.leftPanel'));
    const panel = () => within(screen.getByRole('complementary', { name: 'Evidence and nodes' }));

    describe('on a phone (#3658)', () => {
      let width = 375;
      /** Answers the two queries about the window's width for a window of this many pixels. */
      const windowOf = (px: number) => {
        width = px;
        vi.stubGlobal('matchMedia', (query: string) => ({
          get matches() {
            const [, side, limit] = /\((min|max)-width: (\d+)px\)/.exec(query) ?? [];
            return side === 'min' ? width >= Number(limit) : side === 'max' && width <= Number(limit);
          },
          addEventListener: () => {},
          removeEventListener: () => {},
        }));
      };
      const shown = () => screen.queryByRole('complementary', { name: 'Evidence and nodes' }) !== null;
      const remembered = () => localStorage.getItem('unbbayes.leftPanel');
      const load = () => {
        render(<Canvas store={store} messages={messagesFor('en')} />);
        join();
      };
      afterEach(() => vi.unstubAllGlobals());

      it.each([
        [375, null, false], [375, 'open', false], [375, 'closed', false], [599, 'open', false],
        [600, null, true], [600, 'open', true], [600, 'closed', false], [1280, null, true],
      ])('at %d px with %s remembered, the panel is there at the start: %s', (px, kept, there) => {
        windowOf(px);
        if (kept) {
          localStorage.setItem('unbbayes.leftPanel', kept);
        }
        load();
        expect(shown()).toBe(there);
        expect(remembered()).toBe(kept);
      });

      it.each(['open', 'closed'])('opens and closes there without changing the choice of a wide window (%s)', (kept) => {
        localStorage.setItem('unbbayes.leftPanel', kept);
        windowOf(375);
        load();
        fireEvent.click(screen.getAllByRole('button', { name: 'Show the evidence panel' })[0]);
        expect(shown()).toBe(true);
        expect(remembered()).toBe(kept);
        fireEvent.click(panel().getByRole('button', { name: 'Hide the evidence panel' }));
        expect(shown()).toBe(false);
        expect(remembered()).toBe(kept);
        fireEvent.keyDown(document.body, { key: 'l', ctrlKey: true });
        expect(shown()).toBe(true);
        expect(remembered()).toBe(kept);
      });

      it('counts the width at the moment of the click: a window made wide remembers again', () => {
        windowOf(375);
        load();
        width = 1280;
        fireEvent.click(screen.getAllByRole('button', { name: 'Show the evidence panel' })[0]);
        expect(remembered()).toBe('open');
      });
    });

    describe('one side panel at a time below 960 px (#3745)', () => {
      const load = (width: number) => {
        vi.stubGlobal('matchMedia', (query: string) => {
          const [, side, limit] = /\((min|max)-width: (\d+)px\)/.exec(query) ?? [];
          return { matches: side === 'min' ? width >= Number(limit) : side === 'max' && width <= Number(limit), addEventListener: () => {}, removeEventListener: () => {} };
        });
        render(<Canvas store={store} messages={messagesFor('en')} />);
        join();
      };
      afterEach(() => vi.unstubAllGlobals());
      /** The panels in sight; one that waits is hidden, so it has no role. */
      const inSight = () => screen.queryAllByRole('complementary').map((panel) => panel.getAttribute('aria-label'));
      const choose = (node: string, more = {}) => fireEvent.click(screen.getByTestId(`node-${node}`).querySelector('.belief-title')!, more);
      const rail = (name: string) => fireEvent.click(within(screen.getByRole('navigation')).getByRole('button', { name }));

      it.each([[959, ['Node Rain']], [960, ['Evidence and nodes', 'Node Rain']]])('at %d px, choosing a node leaves in sight: %s', (width, there) => {
        load(width);
        expect(inSight()).toEqual(['Evidence and nodes']);
        choose('Rain');
        expect(inSight()).toEqual(there);
      });

      it('brings the evidence panel back when the chosen node is deleted, by anybody, or a second one is chosen', () => {
        load(800);
        choose('Rain');
        expect(inSight()).toEqual(['Node Rain']);
        socket.push({ type: 'state', ...garden, version: 4, nodes: [{ ...garden.nodes[1], parents: [] }], edges: [] });
        expect(inSight()).toEqual(['Evidence and nodes']);
        socket.push({ type: 'state', ...garden, version: 5 });
        choose('Rain');
        expect(inSight()).toEqual(['Node Rain']);
        fireEvent.keyDown(window, { key: 'a', ctrlKey: true });
        expect(inSight()).toEqual(['Evidence and nodes']);
      });

      it.each(['Enter', ' '])('brings the panel of a node that is chosen already into sight with the key "%s" on its card, not on a state', (key) => {
        load(800);
        choose('Rain');
        rail('Show the evidence panel');
        expect(inSight()).toEqual(['Evidence and nodes']);
        const card = screen.getByTestId('node-Rain');
        fireEvent.keyDown(card.querySelector('.belief-state-button')!, { key });
        fireEvent.keyDown(card.closest('.react-flow__node')!, { key: 'ArrowRight' });
        expect(inSight()).toEqual(['Evidence and nodes']);
        fireEvent.keyDown(card.closest('.react-flow__node')!, { key });
        expect(inSight()).toEqual(['Node Rain']);
      });

      it('remembers a panel that is opened or closed, not one that waits or comes back', () => {
        localStorage.removeItem('unbbayes.leftPanel');
        load(800);
        const kept = () => localStorage.getItem('unbbayes.leftPanel');
        choose('Rain');
        rail('Show the evidence panel');
        choose('Rain');
        fireEvent.keyDown(window, { key: 'l', ctrlKey: true });
        expect(inSight()).toEqual(['Evidence and nodes']);
        expect(kept()).toBeNull();
        rail('Hide the evidence panel');
        expect(kept()).toBe('closed');
        expect(inSight()).toEqual(['Node Rain']);
      });
    });

    it('lists every node with its beliefs; click observes, Alt-click rules out, Clear all clears', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      expect(panel().getByText('No evidence')).toBeTruthy();
      expect((panel().getByRole('button', { name: 'Clear all' }) as HTMLButtonElement).disabled).toBe(true);
      expect(panel().getByLabelText('Observe Rain = no').textContent).toContain('80.0%');

      fireEvent.click(panel().getByLabelText('Observe Rain = yes'));
      expect(socket.ops()[0]).toMatchObject({ action: 'set_evidence', args: { evidence: { Rain: 'yes' } } });
      // the card shows it too
      expect(within(screen.getByTestId('node-Rain')).getByLabelText('Rain = yes is observed. Click to clear it.')).toBeTruthy();

      fireEvent.click(panel().getByLabelText('Observe WetGrass = dry'), { altKey: true });
      expect(socket.ops()[1]).toMatchObject({ action: 'set_evidence', args: { evidence: { WetGrass: { not: 'dry' } } } });
      expect(panel().getByLabelText('WetGrass = dry is ruled out. Click to observe it instead.')).toBeTruthy();

      socket.ops().forEach((op, i) => accept(op, 4 + i));
      socket.push({
        type: 'beliefs', networkId: 'n1', version: 5, probabilityOfEvidence: 0.07,
        posteriors: [
          { node: 'Rain', states: ['yes', 'no'], probabilities: [1, 0] },
          { node: 'WetGrass', states: ['wet', 'dry'], probabilities: [1, 0] },
        ],
      });
      expect(panel().getByText('P(evidence) = 0.07')).toBeTruthy();
      fireEvent.click(panel().getByRole('button', { name: 'Clear all' }));
      expect(socket.ops()[2]).toMatchObject({ action: 'clear_evidence', args: {} });
    });

    it('opens the soft evidence dialog from a node in the panel (#906)', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.click(panel().getByRole('button', { name: 'Soft evidence on WetGrass…' }));
      const dialog = within(screen.getByRole('dialog', { name: 'Soft evidence: WetGrass' }));
      fireEvent.change(dialog.getByLabelText('Weight of WetGrass = dry'), { target: { value: '3' } });
      fireEvent.click(dialog.getByRole('button', { name: 'Apply' }));
      expect(socket.ops()[0]).toMatchObject({ action: 'set_evidence', args: { evidence: { WetGrass: { likelihood: [1, 3] } } } });

      // the weights are not probabilities, so the service's number is called a likelihood
      accept(socket.ops()[0], 4);
      socket.push({
        type: 'beliefs', networkId: 'n1', version: 4, probabilityOfEvidence: 1.4,
        posteriors: [
          { node: 'Rain', states: ['yes', 'no'], probabilities: [0.3, 0.7] },
          { node: 'WetGrass', states: ['wet', 'dry'], probabilities: [0.2, 0.8] },
        ],
      });
      expect(panel().getByText('Likelihood of the evidence = 1.4')).toBeTruthy();
    });

    it('loads an evidence file in the desktop format and saves the observed states (#962)', async () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      expect((panel().getByRole('button', { name: 'Save evidence' }) as HTMLButtonElement).disabled).toBe(true);
      const file = new File(['Rain: yes\nMoon: full\n'], 'case.txt');
      await act(async () => {
        fireEvent.change(panel().getByLabelText('Load evidence…'), { target: { files: [file] } });
      });
      await waitFor(() => expect(socket.ops()[0]).toMatchObject({ action: 'set_evidence', args: { evidence: { Rain: 'yes' } } }));
      expect(screen.getByText('Loaded 1 finding. Skipped: Moon.')).toBeTruthy();
      expect((panel().getByRole('button', { name: 'Save evidence' }) as HTMLButtonElement).disabled).toBe(false);
    });

    it('orders the tree as chosen and keeps the choice (#963)', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      const tree = () => panel().getByRole('tabpanel', { name: 'Evidence' });
      const order = () => Array.from(tree().querySelectorAll(':scope > li')).map((li) => (li.textContent ?? '').match(/^(Rain|WetGrass)/)?.[1]);
      const select = panel().getByLabelText('Order') as HTMLSelectElement;
      expect(select.value).toBe('graph');
      expect(order()).toEqual(['Rain', 'WetGrass']);

      fireEvent.change(select, { target: { value: 'evidenceFirst' } });
      fireEvent.click(panel().getByLabelText('Observe WetGrass = dry'));
      expect(order()).toEqual(['WetGrass', 'Rain']);
      expect(localStorage.getItem('unbbayes.evidenceOrder')).toBe('evidenceFirst');
      localStorage.removeItem('unbbayes.evidenceOrder');
    });

    it('groups the nodes by the hierarchy\'s folders, and lists matches flat while filtering (#969)', () => {
      render(<Canvas store={store} messages={messagesFor('en')} />);
      socket.push({ type: 'state', ...garden, hierarchy: [{ folder: 'Lawn', items: ['WetGrass'] }, 'Rain'] });
      socket.push({ type: 'ready', networkId: 'n1', version: 3 });
      const tree = () => panel().getByRole('tabpanel', { name: 'Evidence' });
      const folder = tree().querySelector(':scope > li.evidence-folder')!;
      expect(folder.querySelector('summary')?.textContent).toBe('Lawn');
      expect(within(folder as HTMLElement).getByLabelText('Observe WetGrass = wet')).toBeTruthy();
      expect(within(folder as HTMLElement).queryByLabelText('Observe Rain = yes')).toBeNull();
      fireEvent.click(panel().getByRole('tab', { name: 'Nodes' }));
      expect(panel().getByText('Lawn')).toBeTruthy();
      fireEvent.change(panel().getByLabelText('Filter nodes'), { target: { value: 'wet' } });
      expect(panel().queryByText('Lawn')).toBeNull();
      expect(panel().getByRole('button', { name: 'WetGrass' })).toBeTruthy();
    });

    it('filters nodes, finds one from the Nodes outline, and stays hidden once hidden', () => {
      const { unmount } = render(<Canvas store={store} messages={messagesFor('en')} />);
      join();
      fireEvent.change(panel().getByLabelText('Filter nodes'), { target: { value: 'wet' } });
      expect(panel().queryByText('Rain')).toBeNull();
      fireEvent.click(panel().getByRole('tab', { name: 'Nodes' }));
      fireEvent.click(panel().getByRole('button', { name: 'WetGrass' }));
      expect(screen.getByRole('complementary', { name: 'Node WetGrass' })).toBeTruthy();
      fireEvent.change(panel().getByLabelText('Filter nodes'), { target: { value: 'zzz' } });
      expect(panel().getByText('No node matches the filter.')).toBeTruthy();

      fireEvent.click(panel().getByRole('button', { name: 'Hide the evidence panel' }));
      expect(screen.queryByRole('complementary', { name: 'Evidence and nodes' })).toBeNull();
      unmount();
      render(<Canvas store={store} messages={messagesFor('en')} />);
      expect(screen.queryByRole('complementary', { name: 'Evidence and nodes' })).toBeNull();
      fireEvent.click(screen.getByRole('button', { name: 'Show the evidence panel' }));
      expect(screen.getByRole('complementary', { name: 'Evidence and nodes' })).toBeTruthy();
    });
  });

  it('observes a clicked state at once, and clears it when clicked again', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    const wet = screen.getByLabelText('Observe WetGrass = wet');
    expect(wet.getAttribute('aria-pressed')).toBe('false');
    fireEvent.click(wet);
    const [set] = socket.ops();
    expect(set).toMatchObject({ action: 'set_evidence', args: { evidence: { WetGrass: 'wet' } } });
    // shown before the service answers, with the old bars marked as updating
    const observed = screen.getByLabelText('WetGrass = wet is observed. Click to clear it.');
    expect(observed.getAttribute('aria-pressed')).toBe('true');
    expect(screen.getByTestId('node-WetGrass').getAttribute('aria-busy')).toBe('true');
    expect(screen.getByText('Updating beliefs…')).toBeTruthy();

    accept(set, 4);
    socket.push({
      type: 'beliefs',
      networkId: 'n1',
      version: 4,
      probabilityOfEvidence: 0.35,
      posteriors: [
        { node: 'Rain', states: ['yes', 'no'], probabilities: [0.4571, 0.5429] },
        { node: 'WetGrass', states: ['wet', 'dry'], probabilities: [1, 0] },
      ],
    });
    expect(screen.getByTestId('node-WetGrass').getAttribute('aria-busy')).toBe('false');
    expect(screen.getByTestId('node-Rain').textContent).toContain('45.7%');
    expect(screen.getByText('P(evidence) = 0.35')).toBeTruthy();
    expect(screen.queryByText('Updating beliefs…')).toBeNull();

    fireEvent.click(screen.getByLabelText('WetGrass = wet is observed. Click to clear it.'));
    expect(socket.ops()[1]).toMatchObject({ action: 'clear_evidence', args: { nodes: ['WetGrass'] } });
    expect(screen.getByLabelText('Observe WetGrass = wet')).toBeTruthy();
  });

  it('clears all evidence with one op, and is disabled when there is none', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    socket.push({ type: 'state', ...garden, evidence: { Rain: 'yes', WetGrass: { not: 'dry' } } });
    socket.push({ type: 'ready', networkId: 'n1', version: 3 });

    expect(screen.getByLabelText('Rain = yes is observed. Click to clear it.')).toBeTruthy();
    expect(screen.getByLabelText('WetGrass = dry is ruled out. Click to observe it instead.')).toBeTruthy();
    const clear = screen.getByRole('button', { name: 'Clear evidence' }) as HTMLButtonElement;
    expect(clear.disabled).toBe(false);
    fireEvent.click(clear);
    expect(socket.ops()).toEqual([expect.objectContaining({ action: 'clear_evidence', args: {} })]);
    expect(clear.disabled).toBe(true);
    expect(screen.getByLabelText('Observe Rain = yes')).toBeTruthy();
  });

  it('draws an observed node as the desktop does: green ring and check, one blue bar (#899, #3034)', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    const rain = screen.getByTestId('node-Rain');
    expect(rain.className).toContain('kind-chance');
    expect(rain.querySelector('.belief-check')).toBeNull();
    // only the most likely state is blue, here the second one
    expect([...rain.querySelectorAll('.belief-bar')].map((row) => row.classList.contains('most'))).toEqual([false, true]);

    fireEvent.click(screen.getByLabelText('Observe Rain = yes'));
    expect(screen.getByTestId('node-Rain').className).toContain('observed');
    expect(screen.getByTestId('node-Rain').querySelector('.belief-check')).toBeTruthy();
  });

  it('marks observed with a green check and uncertain evidence with ≈ beside the names (#3034)', () => {
    localStorage.removeItem('unbbayes.leftPanel');
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    const panel = () => within(screen.getByRole('complementary', { name: 'Evidence and nodes' }));
    // the panel has the card's blue bar: Rain's two rows come first, and only the likelier one is marked
    const rows = [...screen.getByRole('complementary', { name: 'Evidence and nodes' }).querySelectorAll('.evidence-row')];
    expect(rows.slice(0, 2).map((row) => row.classList.contains('most'))).toEqual([false, true]);
    act(() => socket.push({ type: 'state', ...garden, version: 4, evidence: { Rain: { likelihood: [0.8, 0.2] }, WetGrass: 'yes' } }));
    const marks = () => ['Rain', 'WetGrass'].map((name) => {
      const row = panel().getByText(name, { selector: 'span' }).parentElement!;
      return [row.querySelector('.finding-soft') !== null, row.querySelector(':scope > svg') !== null];
    });
    expect(marks()).toEqual([[true, false], [false, true]]);
    fireEvent.click(panel().getByRole('tab', { name: 'Nodes' }));
    expect(marks()).toEqual([[true, false], [false, true]]);
    localStorage.setItem('unbbayes.leftPanel', 'closed');
  });

  it('switches to the compact view without beliefs and keeps the choice (#899)', () => {
    localStorage.removeItem('unbbayes.nodeView');
    const { unmount } = render(<Canvas store={store} messages={messagesFor('en')} />);
    join();
    fireEvent.click(screen.getByRole('button', { name: 'Compact' }));
    expect(screen.getByTestId('node-Rain').className).toContain('compact');
    expect(screen.getByTestId('node-Rain').textContent).not.toContain('20.0%');
    expect(localStorage.getItem('unbbayes.nodeView')).toBe('compact');
    unmount();

    render(<Canvas store={store} messages={messagesFor('en')} />);
    expect(screen.getByRole('button', { name: 'Compact' }).getAttribute('aria-pressed')).toBe('true');
    fireEvent.click(screen.getByRole('button', { name: 'Beliefs' }));
    localStorage.removeItem('unbbayes.nodeView');
  });

  it('rolls back refused evidence and says why', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    fireEvent.click(screen.getByLabelText('Observe Rain = yes'));
    const [op] = socket.ops();
    socket.push({
      type: 'rejected',
      networkId: 'n1',
      version: 3,
      clientOpId: op.clientOpId,
      logged: false,
      duplicate: false,
      error: { code: 'impossible_evidence', message: 'this evidence is impossible', hint: null },
    });
    expect(screen.getByLabelText('Observe Rain = yes').getAttribute('aria-pressed')).toBe('false');
    expect(screen.getByRole('alert').textContent).toBe('The service refused set_evidence: this evidence is impossible');
  });

  it('shows an error the beliefs carry, only while they are for the network shown', () => {
    render(<Canvas store={store} messages={messagesFor('pt')} />);
    socket.push({ type: 'state', ...garden });
    socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    socket.push({
      type: 'beliefs',
      networkId: 'n1',
      version: 3,
      error: { code: 'compile_failed', message: 'a table is empty', hint: null },
    });
    expect(screen.getByRole('alert').textContent).toBe('Não foi possível calcular as crenças: a table is empty');

    fireEvent.click(screen.getByLabelText('Observar Rain = yes'));
    expect(screen.queryByRole('alert')).toBeNull();
    expect(screen.getByText('Atualizando crenças…')).toBeTruthy();
  });

  it('offers no state buttons on a utility node', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    socket.push({
      type: 'state',
      ...garden,
      nodes: [...garden.nodes, { name: 'Cost', type: 'utility', states: ['utility'], parents: [], children: [], x: 300, y: 80 }],
    });
    socket.push({ type: 'ready', networkId: 'n1', version: 3 });
    expect(screen.queryByLabelText(/Cost/)).toBeNull();
    expect(screen.getAllByLabelText(/^Observe /)).toHaveLength(4);
  });

  it('links to the export of the network as .net and .xml', () => {
    render(<Canvas store={store} messages={messagesFor('en')} />);
    join();

    // the links are in the top bar's Export menu (#898)
    fireEvent.keyDown(screen.getByRole('button', { name: 'Export' }), { key: 'Enter' });
    const net = screen.getByRole('menuitem', { name: 'Export .net' });
    expect(net.getAttribute('href')).toBe('/api/networks/n1/export?format=net');
    expect(net.hasAttribute('download')).toBe(true);
    expect(screen.getByRole('menuitem', { name: 'Export .xml' }).getAttribute('href')).toBe('/api/networks/n1/export?format=xml');
    expect(screen.getByRole('menuitem', { name: 'Export .net.gz' }).getAttribute('href')).toBe('/api/networks/n1/export?format=net.gz');
    expect(screen.getByRole('menuitem', { name: 'Export .dne (Netica)' }).getAttribute('href')).toBe('/api/networks/n1/export?format=dne');
  });
});
